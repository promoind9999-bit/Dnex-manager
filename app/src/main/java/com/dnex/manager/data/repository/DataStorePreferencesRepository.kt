package com.dnex.manager.data.repository

import android.content.Context
import android.os.Environment
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dnex.manager.domain.model.AppLanguage
import com.dnex.manager.domain.model.PinnedFolder
import com.dnex.manager.domain.model.SortField
import com.dnex.manager.domain.model.SortOption
import com.dnex.manager.domain.model.ThemeMode
import com.dnex.manager.domain.model.ThemePreset
import com.dnex.manager.domain.model.ViewMode
import com.dnex.manager.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.dnexDataStore: DataStore<Preferences> by preferencesDataStore(name = "dnex_prefs")

class DataStorePreferencesRepository(private val context: Context) : PreferencesRepository {

    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyThemePreset = stringPreferencesKey("theme_preset")
    private val keyLanguage = stringPreferencesKey("app_language")
    private val keyViewMode = stringPreferencesKey("view_mode")
    private val keySortField = stringPreferencesKey("sort_field")
    private val keySortAsc = booleanPreferencesKey("sort_asc")
    private val keyFoldersFirst = booleanPreferencesKey("folders_first")
    private val keyShowHidden = booleanPreferencesKey("show_hidden")
    private val keyPinned = stringPreferencesKey("pinned_folders")
    private val keySafUri = stringPreferencesKey("saf_tree_uri")
    private val keyOnboardingDismissed = booleanPreferencesKey("onboarding_dismissed")
    private val keyUseTrash = booleanPreferencesKey("use_trash_default")

    override val themeMode: Flow<ThemeMode> = context.dnexDataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[keyTheme] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    override val themePreset: Flow<ThemePreset> = context.dnexDataStore.data.map { prefs ->
        runCatching { ThemePreset.valueOf(prefs[keyThemePreset] ?: ThemePreset.OBSIDIAN_GOLD.name) }
            .getOrDefault(ThemePreset.EXECUTIVE_SLATE)
    }

    override val appLanguage: Flow<AppLanguage> = context.dnexDataStore.data.map { prefs ->
        runCatching { AppLanguage.valueOf(prefs[keyLanguage] ?: AppLanguage.ENGLISH.name) }
            .getOrDefault(AppLanguage.ENGLISH)
    }

    override val viewMode: Flow<ViewMode> = context.dnexDataStore.data.map { prefs ->
        runCatching { ViewMode.valueOf(prefs[keyViewMode] ?: ViewMode.LIST.name) }
            .getOrDefault(ViewMode.LIST)
    }

    override val sortOption: Flow<SortOption> = context.dnexDataStore.data.map { prefs ->
        SortOption(
            field = runCatching { SortField.valueOf(prefs[keySortField] ?: SortField.NAME.name) }
                .getOrDefault(SortField.NAME),
            ascending = prefs[keySortAsc] ?: true,
            foldersFirst = prefs[keyFoldersFirst] ?: true
        )
    }

    override val showHiddenFiles: Flow<Boolean> = context.dnexDataStore.data.map { prefs ->
        prefs[keyShowHidden] ?: false
    }

    override val pinnedFolders: Flow<List<PinnedFolder>> = context.dnexDataStore.data.map { prefs ->
        val raw = prefs[keyPinned]
        if (raw.isNullOrBlank()) {
            defaultPinnedFolders()
        } else {
            parsePinned(raw).ifEmpty { defaultPinnedFolders() }
        }
    }

    override val safTreeUri: Flow<String?> = context.dnexDataStore.data.map { prefs ->
        prefs[keySafUri]
    }

    override val onboardingDismissed: Flow<Boolean> = context.dnexDataStore.data.map { prefs ->
        prefs[keyOnboardingDismissed] ?: false
    }

    override val useTrashByDefault: Flow<Boolean> = context.dnexDataStore.data.map { prefs ->
        prefs[keyUseTrash] ?: true
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dnexDataStore.edit { it[keyTheme] = mode.name }
    }

    override suspend fun setThemePreset(preset: ThemePreset) {
        context.dnexDataStore.edit { it[keyThemePreset] = preset.name }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        context.dnexDataStore.edit { it[keyLanguage] = language.name }
    }

    override suspend fun setViewMode(mode: ViewMode) {
        context.dnexDataStore.edit { it[keyViewMode] = mode.name }
    }

    override suspend fun setSortOption(option: SortOption) {
        context.dnexDataStore.edit {
            it[keySortField] = option.field.name
            it[keySortAsc] = option.ascending
            it[keyFoldersFirst] = option.foldersFirst
        }
    }

    override suspend fun setShowHiddenFiles(show: Boolean) {
        context.dnexDataStore.edit { it[keyShowHidden] = show }
    }

    override suspend fun addPinnedFolder(folder: PinnedFolder) {
        context.dnexDataStore.edit { prefs ->
            val existing = prefs[keyPinned]?.let { parsePinned(it) } ?: defaultPinnedFolders()
            if (existing.none { it.path == folder.path }) {
                prefs[keyPinned] = serializePinned(existing + folder)
            }
        }
    }

    override suspend fun removePinnedFolder(path: String) {
        context.dnexDataStore.edit { prefs ->
            val existing = prefs[keyPinned]?.let { parsePinned(it) } ?: defaultPinnedFolders()
            prefs[keyPinned] = serializePinned(existing.filterNot { it.path == path })
        }
    }

    override suspend fun setSafTreeUri(uri: String?) {
        context.dnexDataStore.edit { prefs ->
            if (uri == null) prefs.remove(keySafUri) else prefs[keySafUri] = uri
        }
    }

    override suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.dnexDataStore.edit { it[keyOnboardingDismissed] = dismissed }
    }

    override suspend fun setUseTrashByDefault(useTrash: Boolean) {
        context.dnexDataStore.edit { it[keyUseTrash] = useTrash }
    }

    private fun defaultPinnedFolders(): List<PinnedFolder> {
        val root = Environment.getExternalStorageDirectory() ?: context.filesDir
        return listOf(
            PinnedFolder("Downloads", File(root, "Download").absolutePath, 0xFF2563EB),
            PinnedFolder("Documents", File(root, "Documents").absolutePath, 0xFFD4AF37),
            PinnedFolder("DCIM", File(root, "DCIM").absolutePath, 0xFF7C3AED),
            PinnedFolder("Pictures", File(root, "Pictures").absolutePath, 0xFF0891B2),
            PinnedFolder("Movies", File(root, "Movies").absolutePath, 0xFF059669),
            PinnedFolder("Music", File(root, "Music").absolutePath, 0xFFDC2626)
        )
    }

    private fun parsePinned(json: String): List<PinnedFolder> {
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                PinnedFolder(
                    name = obj.getString("name"),
                    path = obj.getString("path"),
                    accentHex = obj.optLong("accentHex", 0xFF2563EB)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializePinned(items: List<PinnedFolder>): String {
        val array = JSONArray()
        items.forEach { f ->
            array.put(
                JSONObject().apply {
                    put("name", f.name)
                    put("path", f.path)
                    put("accentHex", f.accentHex)
                }
            )
        }
        return array.toString()
    }
}
