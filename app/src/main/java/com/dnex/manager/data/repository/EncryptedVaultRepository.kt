package com.dnex.manager.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.domain.model.VaultEntry
import com.dnex.manager.domain.repository.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM authenticated encrypted business vault with PBKDF2 PIN derivation,
 * Android KeyStore-wrapped biometric master key support, zero leftover temp cleanup,
 * and automatic locking when backgrounded.
 */
class EncryptedVaultRepository(private val context: Context) : VaultRepository {

    private val vaultDir: File by lazy {
        File(context.filesDir, "dnex_encrypted").apply { mkdirs() }
    }
    private val tempDir: File by lazy {
        File(context.cacheDir, "dnex_vault_preview").apply { mkdirs() }
    }
    private val configFile: File by lazy { File(vaultDir, "vault.meta") }
    private val wrappedKeyFile: File by lazy { File(vaultDir, "bio.wrap") }
    private val indexFile: File by lazy { File(vaultDir, "entries.json") }

    private val unlockedFlow = MutableStateFlow(false)

    @Volatile
    private var sessionKey: SecretKey? = null

    override fun isVaultInitialized(): Boolean = configFile.exists()

    override fun isUnlocked(): Flow<Boolean> = unlockedFlow.asStateFlow()

    override suspend fun setupPin(pin: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = pin.trim()
            if (cleaned.length < 4) throw IllegalArgumentException("PIN must be at least 4 characters.")
            val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
            val key = deriveKey(cleaned, salt)
            val verifierBytes = encryptBytes(VERIFIER_PLAIN.toByteArray(Charsets.UTF_8), key)

            val json = JSONObject().apply {
                put("version", 2)
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("verifier", Base64.encodeToString(verifierBytes, Base64.NO_WRAP))
            }
            configFile.writeText(json.toString())
            storeBiometricWrappedKey(key)
            sessionKey = key
            unlockedFlow.value = true
        }
    }

    override suspend fun unlock(pin: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (!configFile.exists()) return@runCatching false
            val json = JSONObject(configFile.readText())
            val salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP)
            val verifier = Base64.decode(json.getString("verifier"), Base64.NO_WRAP)
            val candidateKey = deriveKey(pin.trim(), salt)

            try {
                val decrypted = decryptBytes(verifier, candidateKey).toString(Charsets.UTF_8)
                if (decrypted == VERIFIER_PLAIN) {
                    storeBiometricWrappedKey(candidateKey)
                    sessionKey = candidateKey
                    unlockedFlow.value = true
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    override suspend fun unlockWithBiometric(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (!wrappedKeyFile.exists()) return@runCatching false
            val ks = getOrCreateKeystoreKey() ?: return@runCatching false
            val wrapped = wrappedKeyFile.readBytes()
            val rawKey = decryptBytes(wrapped, ks)
            val restored = SecretKeySpec(rawKey, "AES")
            sessionKey = restored
            unlockedFlow.value = true
            true
        }
    }

    override fun lock() {
        sessionKey = null
        unlockedFlow.value = false
        clearTempDecryptedFiles()
    }

    override suspend fun listEntries(): List<VaultEntry> = withContext(Dispatchers.IO) {
        if (sessionKey == null) return@withContext emptyList()
        loadEntries()
            .filter { File(vaultDir, "${it.id}.nvault").exists() }
            .sortedByDescending { it.addedAtMillis }
    }

    override suspend fun importAndEncrypt(
        sourcePaths: List<String>,
        deleteOriginal: Boolean,
        onProgress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val key = sessionKey ?: throw IllegalStateException("Vault is locked.")
            val validFiles = sourcePaths.map { File(it) }.filter { it.exists() && it.isFile }
            if (validFiles.isEmpty()) throw IllegalArgumentException("Select one or more files to encrypt.")

            val totalBytes = validFiles.sumOf { it.length() }.coerceAtLeast(1L)
            var processedBytes = 0L
            val entries = loadEntries().toMutableList()
            val buffer = ByteArray(16 * 1024)

            validFiles.forEachIndexed { idx, file ->
                currentCoroutineContext().ensureActive()
                val id = UUID.randomUUID().toString()
                val outBlob = File(vaultDir, "$id.nvault")
                val iv = ByteArray(IV_LENGTH).apply { SecureRandom().nextBytes(this) }

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))

                FileOutputStream(outBlob).use { fos ->
                    fos.write(iv)
                    CipherOutputStream(fos, cipher).use { cos ->
                        FileInputStream(file).use { fis ->
                            var read: Int
                            while (fis.read(buffer).also { read = it } != -1) {
                                currentCoroutineContext().ensureActive()
                                cos.write(buffer, 0, read)
                                processedBytes += read
                                onProgress(file.name, idx, validFiles.size, processedBytes, totalBytes)
                            }
                        }
                    }
                }

                entries.add(
                    0,
                    VaultEntry(
                        id = id,
                        originalName = file.name,
                        originalPath = file.absolutePath,
                        originalSizeBytes = file.length(),
                        encryptedSizeBytes = outBlob.length(),
                        mimeType = FileUtils.getMimeType(file.name, false),
                        category = FileUtils.classify(file.name, false),
                        addedAtMillis = System.currentTimeMillis()
                    )
                )

                if (deleteOriginal) file.delete()
                onProgress(file.name, idx + 1, validFiles.size, processedBytes, totalBytes)
            }

            saveEntries(entries)
            validFiles.size
        }
    }

    override suspend fun exportAndDecrypt(
        entries: List<VaultEntry>,
        destinationDir: String,
        deleteFromVault: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val key = sessionKey ?: throw IllegalStateException("Vault is locked.")
            val destFolder = File(destinationDir).apply { mkdirs() }
            val current = loadEntries().toMutableList()
            var count = 0

            for (entry in entries) {
                currentCoroutineContext().ensureActive()
                val blob = File(vaultDir, "${entry.id}.nvault")
                if (!blob.exists()) continue
                val destFile = FileUtils.resolveUniqueFile(destFolder, entry.originalName)
                decryptBlobToFile(blob, destFile, key)
                if (deleteFromVault) {
                    blob.delete()
                    current.removeAll { it.id == entry.id }
                }
                count++
            }
            if (deleteFromVault) saveEntries(current)
            count
        }
    }

    override suspend fun decryptToTempFile(entry: VaultEntry): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val key = sessionKey ?: throw IllegalStateException("Vault is locked.")
                val blob = File(vaultDir, "${entry.id}.nvault")
                if (!blob.exists()) throw IllegalArgumentException("Encrypted file is missing.")
                tempDir.mkdirs()
                val outFile = File(tempDir, "${entry.id}_${entry.originalName}")
                decryptBlobToFile(blob, outFile, key)
                outFile
            }
        }

    override suspend fun deleteEntries(entries: List<VaultEntry>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val current = loadEntries().toMutableList()
                var removed = 0
                for (entry in entries) {
                    val blob = File(vaultDir, "${entry.id}.nvault")
                    if (blob.exists()) blob.delete()
                    if (current.removeAll { it.id == entry.id }) removed++
                }
                saveEntries(current)
                removed
            }
        }

    override fun clearTempDecryptedFiles() {
        try {
            tempDir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    // Best-effort overwrite before delete
                    try {
                        FileOutputStream(file).use { it.write(ByteArray(minOf(file.length(), 4096L).toInt())) }
                    } catch (_: Exception) {
                    }
                }
                file.deleteRecursively()
            }
        } catch (_: Exception) {
        }
    }

    private fun storeBiometricWrappedKey(vaultKey: SecretKey) {
        try {
            val ksKey = getOrCreateKeystoreKey() ?: return
            val wrapped = encryptBytes(vaultKey.encoded, ksKey)
            wrappedKeyFile.writeBytes(wrapped)
        } catch (_: Exception) {
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null)
            if (existing is SecretKey) return existing
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun decryptBlobToFile(blob: File, outFile: File, key: SecretKey) {
        FileInputStream(blob).use { fis ->
            val iv = ByteArray(IV_LENGTH)
            if (fis.read(iv) != IV_LENGTH) {
                throw IllegalStateException("Corrupted vault file header.")
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            CipherInputStream(fis, cipher).use { cis ->
                FileOutputStream(outFile).use { fos ->
                    cis.copyTo(fos, bufferSize = 16 * 1024)
                }
            }
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun encryptBytes(plain: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        return iv + encrypted
    }

    private fun decryptBytes(blob: ByteArray, key: SecretKey): ByteArray {
        val iv = blob.copyOfRange(0, IV_LENGTH)
        val payload = blob.copyOfRange(IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(payload)
    }

    private fun loadEntries(): List<VaultEntry> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val array = JSONArray(indexFile.readText())
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                VaultEntry(
                    id = obj.getString("id"),
                    originalName = obj.getString("originalName"),
                    originalPath = obj.optString("originalPath", ""),
                    originalSizeBytes = obj.optLong("originalSizeBytes", 0L),
                    encryptedSizeBytes = obj.optLong("encryptedSizeBytes", 0L),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    category = runCatching {
                        FileCategory.valueOf(obj.optString("category", FileCategory.OTHER.name))
                    }.getOrDefault(FileCategory.OTHER),
                    addedAtMillis = obj.optLong("addedAtMillis", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveEntries(entries: List<VaultEntry>) {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("originalName", e.originalName)
                    put("originalPath", e.originalPath)
                    put("originalSizeBytes", e.originalSizeBytes)
                    put("encryptedSizeBytes", e.encryptedSizeBytes)
                    put("mimeType", e.mimeType)
                    put("category", e.category.name)
                    put("addedAtMillis", e.addedAtMillis)
                }
            )
        }
        indexFile.writeText(array.toString())
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val KEY_LENGTH_BITS = 256
        private const val PBKDF2_ITERATIONS = 120_000
        private const val VERIFIER_PLAIN = "DNEX_VERIFIED_V1"
        private const val KEYSTORE_ALIAS = "dnex_vault_bio_wrapper_v1"
    }
}
