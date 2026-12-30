package com.dnex.manager

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.dnex.manager.data.local.DeviceProfileDetector
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.data.local.StoragePermissionHelper
import com.dnex.manager.domain.model.PickerRequest
import com.dnex.manager.ui.i18n.LocalAppStrings
import com.dnex.manager.ui.i18n.stringsFor
import com.dnex.manager.ui.navigation.DnexApp
import com.dnex.manager.ui.state.MainViewModel
import com.dnex.manager.ui.theme.DnexTheme
import java.io.File

/**
 * Extends FragmentActivity so BiometricPrompt works seamlessly on supported phones/tablets.
 * Also handles external ACTION_GET_CONTENT / ACTION_PICK requests returning FileProvider content:// URIs.
 */
class MainActivity : FragmentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            appContext = applicationContext,
            container = (application as DnexApplication).container
        )
    }

    private val allFilesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        mainViewModel.refreshPermissionState(promptIfMissing = false)
    }

    private val legacyPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        mainViewModel.refreshPermissionState(promptIfMissing = false)
    }

    private val safTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                }
            }
            mainViewModel.saveSafTreeUri(uri.toString())
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Notifications are optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val pickerRequest = parsePickerIntent(intent)

        setContent {
            val preset by mainViewModel.themePreset.collectAsState()
            val language by mainViewModel.appLanguage.collectAsState()
            val config = LocalConfiguration.current
            val profile = DeviceProfileDetector.detect(this, config.screenWidthDp)

            CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
                DnexTheme(preset = preset) {
                    DnexApp(
                        mainViewModel = mainViewModel,
                        deviceProfile = profile,
                        pickerRequest = pickerRequest,
                        onPickFile = ::returnPickedFile,
                        onCancelPicker = {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        },
                        onRequestAllFilesAccess = ::requestStorageAccess,
                        onLaunchSafPicker = { safTreeLauncher.launch(null) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.refreshPermissionState(promptIfMissing = false)
        mainViewModel.refreshShizukuStatus()
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock encrypted vault & purge any active Vault temp audio when leaving foreground
        if (!isChangingConfigurations) {
            mainViewModel.container.mediaPlaybackManager.stopAndRelease(clearVaultOnly = true)
            mainViewModel.autoLockVaultOnBackground()
        }
    }

    private fun parsePickerIntent(incoming: Intent?): PickerRequest {
        if (incoming == null) return PickerRequest(active = false)
        val action = incoming.action
        val isPicker = action == Intent.ACTION_GET_CONTENT || action == Intent.ACTION_PICK
        if (!isPicker) return PickerRequest(active = false)
        val mime = incoming.type?.takeIf { it.isNotBlank() } ?: "*/*"
        val allowMulti = incoming.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        return PickerRequest(active = true, mimeType = mime, allowMultiple = allowMulti)
    }

    private fun returnPickedFile(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val mimeType = FileUtils.getMimeType(file.name, false)
            val resultIntent = Intent().apply {
                setDataAndType(uri, mimeType)
                clipData = ClipData.newUri(contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            setResult(Activity.RESULT_OK, resultIntent)
            finish()
        } catch (e: Exception) {
            mainViewModel.emitMessage("Unable to return file: ${e.message ?: "FileProvider error"}")
        }
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            allFilesLauncher.launch(StoragePermissionHelper.createAllFilesAccessIntent(this))
        } else {
            legacyPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }
}
