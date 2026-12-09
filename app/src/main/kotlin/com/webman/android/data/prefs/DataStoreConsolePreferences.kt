package com.webman.android.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.webman.android.model.AppLanguage
import com.webman.android.model.AppPreferences
import com.webman.android.model.DashboardBlockConfig
import com.webman.android.model.LastMountedGame
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.Ps3Profile
import com.webman.android.model.ThemeMode
import com.webman.android.model.TransferRecord
import com.webman.android.model.TransferStatus
import com.webman.android.model.normalizeDashboardBlocks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.webmanDataStore: DataStore<Preferences> by preferencesDataStore(name = "webman_prefs")

/** Implementação com DataStore Preferences; objetos compostos serializados em JSON. */
class DataStoreConsolePreferences(context: Context) : ConsolePreferences {

    private val store = context.applicationContext.webmanDataStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val consoleListSerializer = ListSerializer(Ps3Profile.serializer())
    private val blockListSerializer = ListSerializer(DashboardBlockConfig.serializer())
    private val lastGamesSerializer = MapSerializer(String.serializer(), LastMountedGame.serializer())
    private val transferListSerializer = ListSerializer(TransferRecord.serializer())

    override val preferences: Flow<AppPreferences> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val consoles = decodeList(consoleListSerializer, p[KEY_CONSOLES])
            val activeId = p[KEY_ACTIVE]?.takeIf { id -> consoles.any { it.id == id } }
                ?: consoles.firstOrNull()?.id
            val startupId = p[KEY_STARTUP_CONSOLE_ID]?.takeIf { id -> consoles.any { it.id == id } }
            val lastGames = decodeMap(p[KEY_LAST_MOUNTED_GAMES])
            AppPreferences(
                consoles = consoles.map { it.copy(isActive = it.id == activeId) },
                activeConsoleId = activeId,
                startupConsoleId = startupId,
                dynamicColor = p[KEY_DYNAMIC] ?: true,
                themeMode = p[KEY_THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                appLanguage = p[KEY_APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                    ?: AppLanguage.SYSTEM,
                experimentalCarouselEnabled = p[KEY_EXPERIMENTAL_CAROUSEL] ?: false,
                showHomePowerButtons = p[KEY_SHOW_HOME_POWER_BUTTONS] ?: true,
                libraryOrganization = p[KEY_LIBRARY_ORGANIZATION]
                    ?.let { runCatching { LibraryOrganization.valueOf(it) }.getOrNull() }
                    ?: LibraryOrganization.FULL_LIST,
                libraryGridView = p[KEY_LIBRARY_GRID_VIEW] ?: true,
                onboardingCompleted = p[KEY_ONBOARDING_COMPLETED] ?: consoles.isNotEmpty(),
                dashboardBlocks = normalizeDashboardBlocks(decodeList(blockListSerializer, p[KEY_DASHBOARD_BLOCKS])),
                lastMountedGames = lastGames,
                backgroundNotificationEnabled = p[KEY_BG_NOTIFICATION] ?: true,
                overheatNotificationEnabled = p[KEY_OVERHEAT_NOTIFICATION] ?: false,
                notifyConsoleOnConnect = p[KEY_NOTIFY_CONSOLE_ON_CONNECT] ?: true,
                defaultDownloadTreeUri = p[KEY_DOWNLOAD_TREE_URI]?.takeIf { it.isNotBlank() },
                transferHistory = decodeList(transferListSerializer, p[KEY_TRANSFER_HISTORY])
                    .sortedByDescending { it.updatedAtMs },
                autoCheckAppUpdates = p[KEY_AUTO_CHECK_APP_UPDATES] ?: true,
            )
        }

    override suspend fun upsertConsole(profile: Ps3Profile) {
        store.edit { p ->
            val list = decodeList(consoleListSerializer, p[KEY_CONSOLES]).toMutableList()
            val idx = list.indexOfFirst { it.id == profile.id }
            if (idx >= 0) list[idx] = profile else list += profile
            p[KEY_CONSOLES] = json.encodeToString(consoleListSerializer, list.map { it.copy(isActive = false) })
            if (p[KEY_ACTIVE] == null || profile.isActive) p[KEY_ACTIVE] = profile.id
        }
    }

    override suspend fun removeConsole(id: String) {
        store.edit { p ->
            val list = decodeList(consoleListSerializer, p[KEY_CONSOLES]).filterNot { it.id == id }
            p[KEY_CONSOLES] = json.encodeToString(consoleListSerializer, list.map { it.copy(isActive = false) })
            if (p[KEY_ACTIVE] == id) {
                val next = list.firstOrNull()
                if (next != null) p[KEY_ACTIVE] = next.id else p.remove(KEY_ACTIVE)
            }
            if (p[KEY_STARTUP_CONSOLE_ID] == id) {
                p.remove(KEY_STARTUP_CONSOLE_ID)
            }
            val updatedGames = decodeMap(p[KEY_LAST_MOUNTED_GAMES]).toMutableMap().apply { remove(id) }
            p[KEY_LAST_MOUNTED_GAMES] = json.encodeToString(lastGamesSerializer, updatedGames)
        }
    }

    override suspend fun setActiveConsole(id: String) {
        store.edit { it[KEY_ACTIVE] = id }
    }

    override suspend fun setStartupConsoleId(id: String?) {
        store.edit { p ->
            if (id.isNullOrBlank()) p.remove(KEY_STARTUP_CONSOLE_ID) else p[KEY_STARTUP_CONSOLE_ID] = id
        }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        store.edit { it[KEY_DYNAMIC] = enabled }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME] = mode.name }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        store.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    override suspend fun setExperimentalCarouselEnabled(enabled: Boolean) {
        store.edit { it[KEY_EXPERIMENTAL_CAROUSEL] = enabled }
    }

    override suspend fun setShowHomePowerButtons(enabled: Boolean) {
        store.edit { it[KEY_SHOW_HOME_POWER_BUTTONS] = enabled }
    }

    override suspend fun setLibraryOrganization(organization: LibraryOrganization) {
        store.edit { it[KEY_LIBRARY_ORGANIZATION] = organization.name }
    }

    override suspend fun setLibraryGridView(isGrid: Boolean) {
        store.edit { it[KEY_LIBRARY_GRID_VIEW] = isGrid }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        store.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setDashboardBlocks(blocks: List<DashboardBlockConfig>) {
        store.edit {
            it[KEY_DASHBOARD_BLOCKS] = json.encodeToString(blockListSerializer, normalizeDashboardBlocks(blocks))
        }
    }

    override suspend fun resetDashboardBlocks() {
        store.edit {
            it.remove(KEY_DASHBOARD_BLOCKS)
        }
    }

    override suspend fun recordLastMountedGame(consoleId: String, game: LastMountedGame) {
        if (consoleId.isBlank() || game.mountUrl.isBlank()) return
        store.edit { p ->
            val current = decodeMap(p[KEY_LAST_MOUNTED_GAMES]).toMutableMap()
            if (current[consoleId] == game) return@edit
            current[consoleId] = game
            p[KEY_LAST_MOUNTED_GAMES] = json.encodeToString(lastGamesSerializer, current)
        }
    }

    override suspend fun setBackgroundNotificationEnabled(enabled: Boolean) {
        store.edit { it[KEY_BG_NOTIFICATION] = enabled }
    }

    override suspend fun setOverheatNotificationEnabled(enabled: Boolean) {
        store.edit { it[KEY_OVERHEAT_NOTIFICATION] = enabled }
    }

    override suspend fun setNotifyConsoleOnConnect(enabled: Boolean) {
        store.edit { it[KEY_NOTIFY_CONSOLE_ON_CONNECT] = enabled }
    }

    suspend fun setAutoCheckAppUpdates(enabled: Boolean) {
        store.edit { it[KEY_AUTO_CHECK_APP_UPDATES] = enabled }
    }

    override suspend fun setDefaultDownloadTreeUri(uri: String?) {
        store.edit { p ->
            if (uri.isNullOrBlank()) p.remove(KEY_DOWNLOAD_TREE_URI) else p[KEY_DOWNLOAD_TREE_URI] = uri
        }
    }

    override suspend fun upsertTransferRecord(record: TransferRecord) {
        store.edit { p ->
            val current = decodeList(transferListSerializer, p[KEY_TRANSFER_HISTORY]).toMutableList()
            val idx = current.indexOfFirst { it.id == record.id }
            if (idx >= 0) current[idx] = record else current.add(0, record)
            val trimmed = current
                .sortedByDescending { it.updatedAtMs }
                .take(MAX_TRANSFER_HISTORY)
            p[KEY_TRANSFER_HISTORY] = json.encodeToString(transferListSerializer, trimmed)
        }
    }

    override suspend fun clearCompletedTransfers() {
        store.edit { p ->
            val activeOnly = decodeList(transferListSerializer, p[KEY_TRANSFER_HISTORY])
                .filter { it.status == TransferStatus.IN_PROGRESS }
            p[KEY_TRANSFER_HISTORY] = json.encodeToString(transferListSerializer, activeOnly)
        }
    }

    private fun <T> decodeList(
        serializer: kotlinx.serialization.KSerializer<List<T>>,
        raw: String?,
    ): List<T> = if (raw.isNullOrBlank()) {
        emptyList()
    } else {
        runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
    }

    private fun decodeMap(raw: String?): Map<String, LastMountedGame> =
        if (raw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString(lastGamesSerializer, raw) }.getOrDefault(emptyMap())
        }

    private companion object {
        const val MAX_TRANSFER_HISTORY = 100
        val KEY_CONSOLES = stringPreferencesKey("consoles_json")
        val KEY_ACTIVE = stringPreferencesKey("active_console_id")
        val KEY_STARTUP_CONSOLE_ID = stringPreferencesKey("startup_console_id")
        val KEY_DYNAMIC = booleanPreferencesKey("dynamic_color")
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_EXPERIMENTAL_CAROUSEL = booleanPreferencesKey("experimental_carousel")
        val KEY_SHOW_HOME_POWER_BUTTONS = booleanPreferencesKey("show_home_power_buttons")
        val KEY_LIBRARY_ORGANIZATION = stringPreferencesKey("library_organization")
        val KEY_LIBRARY_GRID_VIEW = booleanPreferencesKey("library_grid_view")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_DASHBOARD_BLOCKS = stringPreferencesKey("dashboard_blocks_json")
        val KEY_LAST_MOUNTED_GAMES = stringPreferencesKey("last_mounted_games_json")
        val KEY_BG_NOTIFICATION = booleanPreferencesKey("bg_notification_enabled")
        val KEY_OVERHEAT_NOTIFICATION = booleanPreferencesKey("overheat_notification_enabled")
        val KEY_NOTIFY_CONSOLE_ON_CONNECT = booleanPreferencesKey("notify_console_on_connect")
        val KEY_DOWNLOAD_TREE_URI = stringPreferencesKey("default_download_tree_uri")
        val KEY_TRANSFER_HISTORY = stringPreferencesKey("transfer_history_json")
        val KEY_AUTO_CHECK_APP_UPDATES = booleanPreferencesKey("auto_check_app_updates")
    }
}
