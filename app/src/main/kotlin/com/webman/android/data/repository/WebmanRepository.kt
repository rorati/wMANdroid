package com.webman.android.data.repository

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.model.ArtemisState
import com.webman.android.model.CatalogNode
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.ExtendedSystemInfo
import com.webman.android.model.FanMode
import com.webman.android.model.FileEntry
import com.webman.android.model.GameItem
import com.webman.android.model.HexViewResult
import com.webman.android.model.KernelPluginsState
import com.webman.android.model.KlicState
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.MemoryHexResult
import com.webman.android.model.NetworkServiceStatus
import com.webman.android.model.PackageAvailability
import com.webman.android.model.PackageFileItem
import com.webman.android.model.PackageOperationResult
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.PackageSource
import com.webman.android.model.ProcessModuleInfo
import com.webman.android.model.Ps3ProcessInfo
import com.webman.android.model.Ps3Profile
import com.webman.android.model.RsxClockState
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.StorageRoot
import com.webman.android.model.SyscallsState
import com.webman.android.model.SystemStatus
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.WebmanEdition
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.model.XRegistrySummary
import com.webman.android.model.VisualResourceAction
import com.webman.android.model.VisualResourceType
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Fachada única de acesso ao webMAN MOD. */
interface WebmanRepository {

    val activeProfile: StateFlow<Ps3Profile?>
    val connectionState: StateFlow<ConnectionState>
    val cachedGames: StateFlow<List<GameItem>>
    val cachedXmbGames: StateFlow<List<GameItem>>
        get() = MutableStateFlow(emptyList())

    fun setActiveProfile(profile: Ps3Profile?)

    suspend fun ping(profile: Ps3Profile): Result<Unit>
    suspend fun getStatus(profile: Ps3Profile, includeMetrics: Boolean = false): Result<SystemStatus>
    suspend fun getStatus(includeMetrics: Boolean = false): Result<SystemStatus>
    suspend fun refreshStatusIfStale(profile: Ps3Profile, minIntervalMs: Long = 10_000L) {}
    fun resetOfflineStateForFreshLaunch() {}

    // --- Fan ---
    suspend fun setFanMode(mode: FanMode): Result<SystemStatus>
    suspend fun setManualFan(percent: Int): Result<SystemStatus>
    suspend fun setDynamicMaxTemp(tempC: Int): Result<SystemStatus>
    suspend fun stepFan(up: Boolean): Result<SystemStatus>

    // --- Disco / montagem ---
    suspend fun eject(): Result<Unit>
    suspend fun insert(): Result<Unit>
    suspend fun unmount(): Result<Unit>
    suspend fun mount(mountUrl: String, autoPlay: Boolean = false): Result<Unit>
    suspend fun mountWithOptions(
        mountUrl: String,
        autoPlay: Boolean = false,
        offline: Boolean = false,
        ps2Emu: String? = null,
        toAppHome: Boolean = false,
    ): Result<Unit>
    suspend fun play(): Result<Unit>
    suspend fun launchTitleOrSearch(query: String): Result<Unit>

    // --- Biblioteca ---
    suspend fun refreshGames(reloadXmb: Boolean = false): Result<Unit>
    suspend fun refreshWithMode(mode: LibraryRefreshMode): Result<String>
    suspend fun switchContentProfile(profileIndex: Int): Result<String>
    suspend fun getGames(forceRefresh: Boolean = false): Result<List<GameItem>>

    /** Lista jogos/aplicativos instalados na XMB (`/dev_hdd0/game/` via PARAM.SFO). */
    suspend fun getXmbGames(forceRefresh: Boolean = false): Result<List<GameItem>> = Result.success(emptyList())

    /** Inicia jogo/aplicativo instalado da XMB pelo Title ID (`/play.ps3?<id>`). */
    suspend fun launchXmbGame(titleId: String): Result<Unit> = launchTitleOrSearch(titleId)
    suspend fun mountPs2DiscSwap(isoPath: String): Result<Unit>
    suspend fun getBdInfoForPath(path: String): Result<String>

    // --- Energia / manutenção / plugin ---
    suspend fun restart(): Result<Unit>
    suspend fun shutdown(): Result<Unit>
    suspend fun reloadXmb(): Result<Unit>
    suspend fun enableAdmin(profile: Ps3Profile): Result<Unit>
    suspend fun disableAdmin(): Result<Unit>
    suspend fun toggleFullLiteEdition(): Result<Unit>
    suspend fun getPluginSettings(): Result<WebmanPluginSettings>
    suspend fun updatePluginSetting(offset: Int, value: Int): Result<WebmanPluginSettings>
    suspend fun getDeviceName(profile: Ps3Profile): String?
    suspend fun isWebmanHelpAvailable(): Result<Boolean> = Result.success(false)

    // --- Gerenciador de pacotes (.pkg) ---
    suspend fun listPackages(source: PackageSource): Result<List<PackageFileItem>>
    suspend fun installPackage(path: String, deleteAfter: Boolean = false, conditional: Boolean = false): Result<String>
    suspend fun installPackageVerified(
        path: String,
        deleteAfter: Boolean = false,
        conditional: Boolean = false,
    ): PackageOperationResult {
        return installPackage(path, deleteAfter, conditional).fold(
            onSuccess = { msg ->
                PackageOperationResult(
                    status = PackageOperationStatus.IN_PROGRESS,
                    detail = msg,
                )
            },
            onFailure = { err ->
                PackageOperationResult(
                    status = PackageOperationStatus.FAILED,
                    detail = err.message ?: AppLocale.tr(
                        "Não foi possível enviar o comando de instalação.",
                        "Could not send the install command.",
                    ),
                )
            },
        )
    }
    suspend fun installPackageFromUrl(url: String): Result<String>
    suspend fun installPackagesInDirectory(dirPath: String, deleteAfter: Boolean = false): Result<String>
    suspend fun downloadRemoteFile(url: String, targetDir: String? = null): Result<String>
    suspend fun deletePackage(path: String): Result<Unit>
    suspend fun deletePackageVerified(path: String): PackageOperationResult {
        return deletePackage(path).fold(
            onSuccess = {
                PackageOperationResult(
                    status = PackageOperationStatus.COMPLETED,
                    detail = AppLocale.tr("Arquivo de pacote excluído com sucesso.", "Package file deleted successfully."),
                )
            },
            onFailure = { err ->
                PackageOperationResult(
                    status = PackageOperationStatus.FAILED,
                    detail = err.message ?: AppLocale.tr(
                        "Não foi possível excluir o pacote.",
                        "Could not delete the package.",
                    ),
                )
            },
        )
    }

    // --- Arquivos ---
    suspend fun listStorageRoots(): Result<List<StorageRoot>>
    suspend fun listDirectory(path: String): Result<List<FileEntry>>
    suspend fun searchInDir(dirPath: String, query: String): Result<List<FileEntry>>
    suspend fun createDirectory(parentPath: String, name: String): Result<Unit>
    suspend fun createDefaultIsoFolders(): Result<Unit>
    suspend fun ripDiscToHdd(dstDir: String = "/dev_hdd0/PS3ISO"): Result<Unit>
    suspend fun readTextFile(path: String): Result<String>
    suspend fun saveTextFile(path: String, content: String): Result<Unit>
    suspend fun searchFilesRecursive(dirPath: String, query: String): Result<List<FileEntry>>
    suspend fun loadSprxFile(path: String): Result<String>
    suspend fun renameEntry(srcPath: String, newName: String): Result<Unit>
    suspend fun deleteEntry(path: String): Result<Unit>
    suspend fun removeEmptyDir(path: String): Result<Unit>
    suspend fun swapFiles(srcPath: String, dstPath: String): Result<Unit>
    suspend fun chmodEntry(path: String, octalMode: String? = null): Result<Unit>
    suspend fun getFolderSize(path: String): Result<String>
    suspend fun copyEntry(srcPath: String, dstPath: String, overwrite: Boolean = false): Result<Unit>
    suspend fun moveEntry(srcPath: String, dstPath: String): Result<Unit>
    suspend fun zipFolder(srcDir: String, dstDir: String? = null): Result<String>
    suspend fun unzipEntry(zipPath: String, dstDir: String? = null): Result<String>
    suspend fun calculateMd5(path: String): Result<String>
    suspend fun viewParamSfo(path: String): Result<String>
    suspend fun patchParamSfo(path: String, key: String, operator: String = "=", value: String): Result<String>
    suspend fun inspectFileHex(path: String, offsetHex: String = "0", find: String? = null): Result<HexViewResult>
    suspend fun runScript(scriptPath: String): Result<String>
    suspend fun usbFakeEject(usbPath: String): Result<Unit>
    suspend fun usbFakeInsert(usbPath: String): Result<Unit>
    suspend fun abortFileCopy(): Result<Unit>
    suspend fun ensureFtpRunning(profile: Ps3Profile? = null): Result<Boolean>
    fun ftpPortFor(profile: Ps3Profile): Int = 21

    // --- Funções, exibição, diagnóstico e catálogo dinâmico ---
    suspend fun sendVpad(buttonsRaw: String): Result<Unit>
    suspend fun sendCombo(buttonsRaw: String): Result<Unit>
    suspend fun getFpsCounterEnabled(): Result<Boolean?>
    suspend fun toggleFpsCounter(): Result<Unit>
    suspend fun openVshMenu(): Result<Unit>
    suspend fun openSlaunch(): Result<Unit>
    suspend fun showInfoPopupOnTv(): Result<Unit>
    suspend fun setPersistentInfoPopup(enabled: Boolean): Result<Unit>
    suspend fun showWebmanVersionOnTv(): Result<Unit>
    suspend fun sendCustomTvMessage(
        message: String,
        icon: Int? = null,
        sound: Int? = null,
        bottomBar: Boolean = false,
    ): Result<Unit>
    suspend fun showOverlayMessage(text: String): Result<Unit>
    suspend fun hideOverlayMessage(): Result<Unit>
    suspend fun openConsoleBrowser(url: String, useWebkit: Boolean = false): Result<Unit>
    suspend fun runXmbShortcut(endpoint: String): Result<Unit>
    suspend fun getSysBgmEnabled(): Result<Boolean?>
    suspend fun setSysBgm(enable: Boolean?): Result<Boolean>
    suspend fun captureXmbScreenshot(fast: Boolean = true): Result<ByteArray>
    suspend fun enableIngameScreenshot(): Result<Unit>
    suspend fun toggleVideoRecording(): Result<String>
    suspend fun toggleVideoRecordingWithPreset(presetQuery: String? = null): Result<String>
    suspend fun exitRunningGame(): Result<Unit>
    suspend fun reloadRunningGame(): Result<Unit>
    suspend fun setRsxPaused(paused: Boolean): Result<Unit>
    suspend fun getRsxClocks(): Result<RsxClockState>
    suspend fun setRsxClocks(coreMhz: Int? = null, vramMhz: Int? = null, vram2Mhz: Int? = null): Result<RsxClockState>
    suspend fun getThermalChart(): Result<List<ThermalChartPoint>>

    suspend fun getDevBlindEnabled(): Result<Boolean?>
    suspend fun setDevBlind(enabled: Boolean): Result<Unit>
    suspend fun restartWithMode(mode: WebmanEndpoints.RestartMode): Result<Unit>
    suspend fun shutdownConsole(powerOff: Boolean): Result<Unit>
    suspend fun fixClock(): Result<Unit>
    suspend fun getConsoleDiagnostics(): Result<ConsoleDiagnostics>
    suspend fun lookupErrorCode(code: String): Result<String>
    suspend fun clearHistory(): Result<Unit>
    suspend fun clearWmtmpCache(): Result<Unit>
    suspend fun resetWebmanConfig(): Result<Unit>
    suspend fun rebuildDatabase(): Result<Unit>
    suspend fun enterRecoveryMode(): Result<Unit>
    suspend fun getNoBdEnabled(): Result<Boolean?>
    suspend fun toggleNoBdPatch(): Result<String>

    suspend fun listNetworkSources(): Result<List<StorageRoot>>
    suspend fun mountNetworkSource(netPath: String): Result<Unit>
    suspend fun getNetworkServicesStatus(): Result<List<NetworkServiceStatus>>
    suspend fun setNetworkService(serviceId: String, start: Boolean): Result<Boolean>
    suspend fun resetNetworkService(serviceId: String): Result<Boolean>
    suspend fun setBlockServers(block: Boolean): Result<Unit>
    suspend fun setSyscallsDisabled(disable: Boolean): Result<Unit>

    suspend fun remapPath(src: String, dst: String): Result<Unit>
    suspend fun unmapPath(src: String): Result<Unit>
    suspend fun unmapUsb000All(): Result<Unit>
    suspend fun getExtgdEnabled(): Result<Boolean?>
    suspend fun toggleExtgd(enable: Boolean? = null): Result<Unit>
    suspend fun fixMountedGame(path: String = "/dev_bdvd"): Result<String>
    suspend fun scanPrepNtfs(): Result<String>
    suspend fun setUnlockHdd(enable: Boolean): Result<String>

    suspend fun getUpdatesCatalog(): Result<List<CatalogNode>>
    suspend fun checkPackageAvailability(url: String): PackageAvailability
    suspend fun unloadWebman(): Result<Unit>
    suspend fun uninstallWebman(): Result<Unit>

    // --- PS3MAPI ---
    suspend fun triggerBuzzer(soundId: Int): Result<Unit>
    suspend fun setLed(color: Int, mode: Int): Result<Unit>
    suspend fun mapFolderMapi(src: String, dst: String): Result<Unit>
    suspend fun unmapFolderMapi(src: String): Result<Unit>
    suspend fun getRunningProcesses(): Result<List<Ps3ProcessInfo>>
    suspend fun getVshPlugins(): Result<List<VshPluginSlot>>
    suspend fun loadVshPlugin(slot: Int, prxPath: String): Result<List<VshPluginSlot>>
    suspend fun unloadVshPlugin(slot: Int): Result<List<VshPluginSlot>>
    suspend fun saveVshPluginsBootFile(slotType: Int = 0): Result<String>
    suspend fun getSyscallsState(): Result<SyscallsState>
    suspend fun applySyscalls(disabledCodes: List<Int>, enableAll: Boolean = false, disableAll: Boolean = false): Result<SyscallsState>
    suspend fun setSyscall8Mode(mode: Int): Result<SyscallsState>
    suspend fun getIdpsPsid(): Result<Pair<String, String>>
    suspend fun setIdpsPsid(idps1: String?, idps2: String?, psid1: String?, psid2: String?): Result<Pair<String, String>>
    suspend fun getProcessModules(pidHex: String): Result<List<ProcessModuleInfo>>
    suspend fun loadProcessModule(pidHex: String, slot: Int, prxPath: String): Result<List<ProcessModuleInfo>>
    suspend fun unloadProcessModule(pidHex: String, moduleSlotHex: String, sysFlag: Int = 0): Result<List<ProcessModuleInfo>>
    suspend fun getArtemisState(): Result<ArtemisState>
    suspend fun artemisAttach(): Result<ArtemisState>
    suspend fun artemisDetach(): Result<ArtemisState>
    suspend fun artemisSaveCodes(path: String, code: String): Result<ArtemisState>
    suspend fun loadArtemisSlot(slot: String): Result<ArtemisState>
    suspend fun loadArtemisNcl(nclPath: String): Result<ArtemisState>
    suspend fun readArtemisLog(): Result<String>

    // --- Diagnóstico estendido, xRegistry, Kernel Plugins, Memória, KLIC, Identidade e Extras 1.47.50 ---
    suspend fun getExtendedSystemInfo(): Result<ExtendedSystemInfo>
    suspend fun getXRegistrySummary(): Result<XRegistrySummary>
    suspend fun getKernelPlugins(): Result<KernelPluginsState>
    suspend fun loadKernelPlugin(slot: Int, binPath: String): Result<KernelPluginsState>
    suspend fun unloadKernelPlugin(slot: Int = 1): Result<KernelPluginsState>
    suspend fun saveKernelPluginsBoot(noCobra: Boolean = false): Result<String>
    suspend fun inspectMemoryHex(proc: String, addrHex: String, len: Int = 256): Result<MemoryHexResult>
    suspend fun peekLvMemory(level: Int, addrHex: String): Result<MemoryHexResult>
    suspend fun findLvMemory(level: Int, addrHex: String, pattern: String): Result<MemoryHexResult>
    suspend fun dumpMemory(target: String): Result<String>
    suspend fun getKlicState(): Result<KlicState>
    suspend fun setKlicMode(mode: String): Result<KlicState>
    suspend fun readKlicLog(): Result<String>
    suspend fun backupConsoleId(): Result<String>
    suspend fun showIdpsOnTv(): Result<Unit>
    suspend fun playSystemSound(soundName: String): Result<Unit>
    suspend fun sendBeep(index: Int): Result<Unit>
    suspend fun swapEnterButton(mode: String): Result<String>
    suspend fun setVisualResource(type: VisualResourceType, action: String): Result<String>
    suspend fun sendPersistentPopup(message: String): Result<Unit>
    suspend fun openSilkBrowser(url: String): Result<Unit>
    suspend fun saveScreenshotToDisk(path: String): Result<String>
    suspend fun restartWithScan(): Result<Unit>
    suspend fun unloadWebmanWithFanMode(mode: Int? = null): Result<Unit>
    suspend fun resetWebmanConfigAndCache(): Result<Unit>
    suspend fun setHddUnlockGranular(percent: Int, optimize: Boolean = false): Result<String>
    suspend fun togglePs2Emu(useNetEmu: Boolean): Result<String>
    suspend fun setClassicPs2Mode(enable: Boolean): Result<String>
    suspend fun controlAllNetworkServices(action: String): Result<List<NetworkServiceStatus>>
    suspend fun getConsoleNetworkEnabled(): Result<Boolean?>

    // --- Formulário completo /setup.ps3 ---
    suspend fun getFullSetupForm(): Result<SetupFormState>
    suspend fun saveFullSetupForm(original: SetupFormState, updated: SetupFormState): Result<Pair<SetupFormState, SetupSaveImpact>>
    suspend fun saveIgnoreList(content: String): Result<Unit>
    suspend fun saveCustomCombo(command: String): Result<Unit>

    /** Envia notificação push na tela do console ao estabelecer conexão (best-effort, sem retry Admin). */
    suspend fun sendConnectNotification(
        profile: Ps3Profile,
        message: String = defaultConnectPopupMessage(),
    ): Result<Unit> = Result.success(Unit)

    companion object {
        const val DEFAULT_CONNECT_POPUP_MESSAGE = "wMANdroid conectado com sucesso!"

        fun defaultConnectPopupMessage(): String = AppLocale.tr(
            "wMANdroid conectado com sucesso!",
            "wMANdroid connected successfully!",
        )
    }
}
