package com.webman.android.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.prefs.DataStoreConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.data.update.AppUpdateManager
import com.webman.android.data.update.AppUpdateStatus
import com.webman.android.model.AppLanguage
import com.webman.android.model.ConnectionState
import com.webman.android.model.DashboardBlockConfig
import com.webman.android.model.DashboardBlockId
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.Ps3Profile
import com.webman.android.model.ThemeMode
import com.webman.android.model.defaultDashboardBlocks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppSettingsUiState(
    val consoles: List<Ps3Profile> = emptyList(),
    val activeConsoleId: String? = null,
    val startupConsoleId: String? = null,
    val dynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val experimentalCarouselEnabled: Boolean = false,
    val showHomePowerButtons: Boolean = true,
    val libraryOrganization: LibraryOrganization = LibraryOrganization.FULL_LIST,
    val libraryGridView: Boolean = true,
    val dashboardBlocks: List<DashboardBlockConfig> = defaultDashboardBlocks(),
    val backgroundNotificationEnabled: Boolean = true,
    val overheatNotificationEnabled: Boolean = false,
    val notifyConsoleOnConnect: Boolean = true,
    val defaultDownloadTreeUri: String? = null,
    val coverCacheSizeBytes: Long = 0L,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    // Live status for overheat notifications
    val isOverheatActive: Boolean = false,
    val autoCheckAppUpdates: Boolean = true,
    val canInstallUpdates: Boolean = false,
)

class AppSettingsViewModel(
    private val consolePreferences: ConsolePreferences,
    private val repository: WebmanRepository,
    private val readCoverCacheSizeBytes: () -> Long = { 0L },
    private val performClearCoverCache: () -> Unit = {},
    private val appUpdateManager: AppUpdateManager? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppSettingsUiState())
    val uiState: StateFlow<AppSettingsUiState> = _uiState.asStateFlow()
    val appUpdateStatus: StateFlow<AppUpdateStatus> =
        appUpdateManager?.status ?: MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle).asStateFlow()
    val appUpdatesEnabled: Boolean get() = appUpdateManager != null
    private var updateCheckJob: Job? = null

    init {
        // Live connection & overheat status from repository
        viewModelScope.launch {
            combine(
                consolePreferences.preferences,
                repository.connectionState,
            ) { prefs, conn ->
                val overheatActive = (conn as? ConnectionState.Online)?.status?.remoteOverheatAlert != null
                _uiState.update {
                    it.copy(
                        consoles = prefs.consoles,
                        activeConsoleId = prefs.activeConsoleId,
                        startupConsoleId = prefs.startupConsoleId,
                        dynamicColor = prefs.dynamicColor,
                        themeMode = prefs.themeMode,
                        appLanguage = prefs.appLanguage,
                        experimentalCarouselEnabled = prefs.experimentalCarouselEnabled,
                        showHomePowerButtons = prefs.showHomePowerButtons,
                        libraryOrganization = prefs.libraryOrganization,
                        libraryGridView = prefs.libraryGridView,
                        dashboardBlocks = prefs.dashboardBlocks,
                        backgroundNotificationEnabled = prefs.backgroundNotificationEnabled,
                        overheatNotificationEnabled = prefs.overheatNotificationEnabled,
                        notifyConsoleOnConnect = prefs.notifyConsoleOnConnect,
                        defaultDownloadTreeUri = prefs.defaultDownloadTreeUri,
                        connectionState = conn,
                        isOverheatActive = overheatActive,
                        autoCheckAppUpdates = prefs.autoCheckAppUpdates,
                    )
                }
            }.collect()
        }
        if (appUpdateManager != null) {
            viewModelScope.launch {
                combine(
                    consolePreferences.preferences.map { it.autoCheckAppUpdates }.distinctUntilChanged(),
                    appUpdateStatus,
                ) { enabled, status ->
                    enabled && status == AppUpdateStatus.Idle
                }.distinctUntilChanged().collect { shouldCheck ->
                    if (shouldCheck) checkForUpdates(force = false)
                }
            }
        }
    }

    fun setAutoCheckAppUpdates(enabled: Boolean) {
        val writablePreferences = consolePreferences as? DataStoreConsolePreferences ?: return
        viewModelScope.launch { writablePreferences.setAutoCheckAppUpdates(enabled) }
    }

    fun checkForUpdatesNow() = checkForUpdates(force = true)

    private fun checkForUpdates(force: Boolean) {
        val manager = appUpdateManager ?: return
        if (updateCheckJob?.isActive == true) return
        when (manager.status.value) {
            AppUpdateStatus.Checking, is AppUpdateStatus.Downloading, is AppUpdateStatus.Verifying -> return
            else -> Unit
        }
        updateCheckJob = viewModelScope.launch { manager.checkForUpdates(force = force) }
    }

    fun downloadAvailableUpdate() {
        val manager = appUpdateManager ?: return
        val info = manager.status.value as? AppUpdateStatus.UpdateAvailable ?: return
        manager.startDownload(info)
    }

    fun cancelUpdateDownload() {
        appUpdateManager?.cancelDownload()
    }

    fun refreshInstallPermission() {
        _uiState.update { it.copy(canInstallUpdates = appUpdateManager?.canRequestPackageInstalls() == true) }
    }

    fun openUnknownSourcesSettings(): Boolean = appUpdateManager?.openUnknownSourcesSettings() == true

    fun launchUpdateInstaller(): Boolean {
        val manager = appUpdateManager ?: return false
        val ready = manager.status.value as? AppUpdateStatus.ReadyToInstall ?: return false
        if (ready.sha256Verified == false) return false
        return manager.launchApkInstaller(ready.apkFilePath).isSuccess
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setDynamicColor(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { consolePreferences.setThemeMode(mode) }
    }

    fun setExperimentalCarouselEnabled(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setExperimentalCarouselEnabled(enabled) }
    }

    fun setLibraryOrganization(organization: LibraryOrganization) {
        viewModelScope.launch { consolePreferences.setLibraryOrganization(organization) }
    }

    fun setLibraryGridView(isGrid: Boolean) {
        viewModelScope.launch { consolePreferences.setLibraryGridView(isGrid) }
    }

    fun setStartupConsoleId(id: String?) {
        viewModelScope.launch { consolePreferences.setStartupConsoleId(id) }
    }

    fun setBackgroundNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setBackgroundNotificationEnabled(enabled) }
    }

    fun setOverheatNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setOverheatNotificationEnabled(enabled) }
    }

    fun setNotifyConsoleOnConnect(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setNotifyConsoleOnConnect(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { consolePreferences.setAppLanguage(language) }
    }

    fun setShowHomePowerButtons(enabled: Boolean) {
        viewModelScope.launch { consolePreferences.setShowHomePowerButtons(enabled) }
    }

    fun setDefaultDownloadTreeUri(uri: String?) {
        viewModelScope.launch { consolePreferences.setDefaultDownloadTreeUri(uri) }
    }

    fun toggleDashboardBlockVisibility(id: DashboardBlockId, visible: Boolean) {
        var nextBlocks: List<DashboardBlockConfig> = emptyList()
        _uiState.update { state ->
            nextBlocks = state.dashboardBlocks.map {
                if (it.id == id) it.copy(visible = visible) else it
            }
            state.copy(dashboardBlocks = nextBlocks)
        }
        viewModelScope.launch { consolePreferences.setDashboardBlocks(nextBlocks) }
    }

    fun moveDashboardBlock(index: Int, delta: Int) {
        var nextBlocks: List<DashboardBlockConfig>? = null
        _uiState.update { state ->
            val list = state.dashboardBlocks.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@update state
            val item = list.removeAt(index)
            list.add(target, item)
            nextBlocks = list
            state.copy(dashboardBlocks = list)
        }
        nextBlocks?.let { updated ->
            viewModelScope.launch { consolePreferences.setDashboardBlocks(updated) }
        }
    }

    fun resetDashboardLayout() {
        _uiState.update { it.copy(dashboardBlocks = defaultDashboardBlocks()) }
        viewModelScope.launch {
            consolePreferences.resetDashboardBlocks()
        }
    }

    fun refreshCoverCacheSize() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) {
                runCatching { readCoverCacheSizeBytes() }.getOrDefault(0L)
            }
            _uiState.update { it.copy(coverCacheSizeBytes = size) }
        }
    }

    fun clearCoverCache() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) {
                runCatching { performClearCoverCache() }
                runCatching { readCoverCacheSizeBytes() }.getOrDefault(0L)
            }
            _uiState.update { it.copy(coverCacheSizeBytes = size) }
        }
    }

    class Factory(
        private val consolePreferences: ConsolePreferences,
        private val repository: WebmanRepository,
        private val readCoverCacheSizeBytes: () -> Long = { 0L },
        private val performClearCoverCache: () -> Unit = {},
        private val appUpdateManager: AppUpdateManager? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppSettingsViewModel(
                consolePreferences, repository, readCoverCacheSizeBytes, performClearCoverCache, appUpdateManager,
            ) as T
    }
}
