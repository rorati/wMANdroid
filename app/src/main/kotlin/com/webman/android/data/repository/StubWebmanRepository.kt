package com.webman.android.data.repository

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.parser.SetupParser
import com.webman.android.model.ArtemisState
import com.webman.android.model.CatalogNode
import com.webman.android.model.CatalogNodeType
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.ExtendedSystemInfo
import com.webman.android.model.FanMode
import com.webman.android.model.FileEntry
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import com.webman.android.model.HexViewResult
import com.webman.android.model.KernelPluginSlot
import com.webman.android.model.KernelPluginsState
import com.webman.android.model.KlicState
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.MemoryHexResult
import com.webman.android.model.MountedGame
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
import com.webman.android.model.RuntimeBreakdown
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormField
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.SetupSelectOption
import com.webman.android.model.StorageRoot
import com.webman.android.model.StorageRootType
import com.webman.android.model.SyscallEntry
import com.webman.android.model.SyscallsState
import com.webman.android.model.SystemStatus
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.VisualResourceType
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.WebmanEdition
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.model.XRegistrySummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Implementação falsa em memória para previews e testes de UI/ViewModels. */
class StubWebmanRepository : WebmanRepository {

    private val _activeProfile = MutableStateFlow<Ps3Profile?>(null)
    override val activeProfile: StateFlow<Ps3Profile?> = _activeProfile.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val games = listOf(
        GameItem("1", "Grand Theft Auto V", "BLES01807", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/GTAV.iso", "/dev_hdd0/PS3ISO/GTAV.iso"),
        GameItem("2", "The Last of Us", "BCES01584", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/TLOU.iso", "/dev_hdd0/PS3ISO/TLOU.iso"),
        GameItem("3", "God of War II", "SCES54206", GamePlatform.PS2, "/mount.ps3/dev_hdd0/PS2ISO/GOW2.iso", "/dev_hdd0/PS2ISO/GOW2.iso"),
        GameItem("4", "Crash Bandicoot", "SCUS94900", GamePlatform.PS1, "/mount.ps3/dev_hdd0/PSXISO/Crash.bin", "/dev_hdd0/PSXISO/Crash.bin"),
        GameItem("5", "Patapon", "UCES00995", GamePlatform.PSP, "/mount.ps3/dev_hdd0/PSPISO/Patapon.iso", "/dev_hdd0/PSPISO/Patapon.iso"),
        GameItem("6", "Super Mario World", "", GamePlatform.ROM, "/mount.ps3/dev_hdd0/ROMS/snes/SMW.zip", "/dev_hdd0/ROMS/snes/SMW.zip"),
        GameItem("7", "Show Blu-ray", "", GamePlatform.BLURAY, "/mount.ps3/dev_hdd0/BDISO/Show.iso", "/dev_hdd0/BDISO/Show.iso"),
    )

    private val _cachedGames = MutableStateFlow(games)
    override val cachedGames: StateFlow<List<GameItem>> = _cachedGames.asStateFlow()

    private val xmbGamesList = listOf(
        GameItem("xmb:NPIA00001", "App Exemplo XMB", "NPIA00001", GamePlatform.XMB, "/play.ps3?NPIA00001", "/dev_hdd0/game/NPIA00001", "/dev_hdd0/game/NPIA00001/ICON0.PNG", isXmbInstalled = true),
    )
    private val _cachedXmbGames = MutableStateFlow(xmbGamesList)
    override val cachedXmbGames: StateFlow<List<GameItem>> = _cachedXmbGames.asStateFlow()

    private var status = SystemStatus(
        cpuTempC = 58, rsxTempC = 61, cpuTempF = 136, rsxTempF = 141,
        fanSpeedPercent = 35, fanHex = "59", fanMode = FanMode.DYNAMIC,
        dynamicMaxTempC = 68, manualFanPercent = 35, freeRamKb = 98_304,
        freeHddText = "120.5 GB", uptime = "01:23:45",
        totalRuntime = "12d 03:04:05 • 1,234 ON • 1,230 OFF (4)",
        firmware = "4.91 CEX Cobra 8.5", webmanVersion = "webMAN 1.47.50", isAdmin = true,
        webmanEdition = WebmanEdition.FULL,
        hddFreeBytes = 129_385_889_792L,
        hddTotalBytes = 500_107_862_016L,
        usedRamKb = 102_400L,
        totalRamKb = 200_704L,
        runtimeBreakdown = RuntimeBreakdown("12d 03:04:05", 1234, 1230, 4),
        mountedGame = MountedGame("BLES01807", "Grand Theft Auto V", "/dev_hdd0/PS3ISO/GTAV.iso", "", false),
        capturedAtMs = System.currentTimeMillis(),
    )

    private var pluginSettings = WebmanPluginSettings(
        disableStartupScan = false,
        groupXmbContent = true,
        showTitleId = true,
        loadLastGame = false,
        disableStartupNotify = false,
        disableTempWarnings = false,
    )

    private var setupForm = SetupFormState(
        version = "1.47.50 MOD",
        edition = WebmanEdition.FULL,
        fields = listOf(
            SetupFormField("u0", SetupFieldKind.CHECKBOX, "1", checked = true, label = "/dev_usb000", orderIndex = 0),
            SetupFormField("u1", SetupFieldKind.CHECKBOX, "1", checked = true, label = "/dev_usb001", orderIndex = 1),
            SetupFormField("ps3", SetupFieldKind.CHECKBOX, "1", checked = true, label = "Jogos do console", orderIndex = 2),
            SetupFormField("fc", SetupFieldKind.CHECKBOX, "1", checked = true, label = "Controle Dinâmico do Cooler", orderIndex = 3),
            SetupFormField(
                name = "temp",
                kind = SetupFieldKind.RADIO,
                value = "0",
                options = listOf(
                    SetupSelectOption("0", "Automático na temperatura"),
                    SetupSelectOption("1", "Manual"),
                    SetupSelectOption("3", "Automático #2"),
                    SetupSelectOption("2", "SYSCON"),
                ),
                label = "Modo do cooler",
                orderIndex = 4,
            ),
            SetupFormField("step", SetupFieldKind.NUMBER, "68", label = "Temperatura alvo", orderIndex = 5),
            SetupFormField(
                name = "ic",
                kind = SetupFieldKind.SELECT,
                value = "3",
                options = listOf(
                    SetupSelectOption("0", "MM Covers"),
                    SetupSelectOption("1", "ICON0.PNG"),
                    SetupSelectOption("2", "Ícones de disco"),
                    SetupSelectOption("3", "Capas online"),
                ),
                label = "Estilo de capas",
                orderIndex = 6,
            ),
            SetupFormField("b", SetupFieldKind.RADIO, "0", options = listOf(SetupSelectOption("0", "0 s"), SetupSelectOption("5", "5 s")), label = "Aguardar USB", orderIndex = 7),
            SetupFormField("s", SetupFieldKind.RADIO, "3", options = listOf(SetupSelectOption("0", "0 s"), SetupSelectOption("3", "3 s")), label = "Tempo adicional USB", orderIndex = 8),
        ),
        rawFieldCount = 9,
        ignoreListContent = "/dev_hdd0/tmp",
        ignoreListEditable = true,
        customComboContent = "/xmb.ps3\$block_servers",
        customComboEditable = true,
        customComboPresets = listOf("/xmb.ps3\$block_servers", "/refresh.ps3?xmb", "/cpursx.ps3?mode"),
    )

    private var fpsEnabled = false
    private var devBlindEnabled = false
    private var extgdEnabled = false
    private var syscallsDisabled = false
    private var sysBgmEnabled = true
    private var noBdEnabled = false
    private var rsxClocks = RsxClockState(coreMhz = 500, vramMhz = 650, vram2Mhz = 650, supported = true)
    private var fakeIdps = "00000001008500091002334455667788"
    private var fakePsid = "A1B2C3D4E5F60718293A4B5C6D7E8F90"
    private var syscall8Mode = 0
    private var artemisState = ArtemisState(
        running = false,
        attached = false,
        codelistPath = "/dev_hdd0/tmp/art.txt",
        codelistText = "# Códigos de exemplo",
    )
    private val serviceStates = mutableMapOf(
        "ftp" to true,
        "netsrv" to false,
        "ps3mapi" to true,
        "artemis" to false,
    )
    private var vshPlugins = mutableListOf(
        VshPluginSlot(1, "webftp_server", "/dev_hdd0/plugins/webftp_server.sprx", isWebmanCore = true),
    )

    override fun setActiveProfile(profile: Ps3Profile?) {
        _activeProfile.value = profile
        _connectionState.value = if (profile == null) {
            ConnectionState.Disconnected
        } else {
            ConnectionState.Online(status)
        }
    }

    override suspend fun ping(profile: Ps3Profile): Result<Unit> = fake { }
    override suspend fun getStatus(profile: Ps3Profile, includeMetrics: Boolean): Result<SystemStatus> =
        fake { status }.onSuccess {
            if (_activeProfile.value?.id == profile.id) {
                _connectionState.value = ConnectionState.Online(it)
            }
        }
    override suspend fun getStatus(includeMetrics: Boolean): Result<SystemStatus> =
        fake { status }.onSuccess { _connectionState.value = ConnectionState.Online(it) }

    override suspend fun setFanMode(mode: FanMode) = fake { status = status.copy(fanMode = mode); status }
    override suspend fun setManualFan(percent: Int) = fake {
        status = status.copy(fanMode = FanMode.MANUAL, manualFanPercent = percent, fanSpeedPercent = percent); status
    }
    override suspend fun setDynamicMaxTemp(tempC: Int) = fake { status = status.copy(dynamicMaxTempC = tempC); status }
    override suspend fun stepFan(up: Boolean) = fake {
        val d = if (up) 1 else -1
        status = if (status.fanMode == FanMode.MANUAL) {
            val p = ((status.manualFanPercent ?: 35) + d).coerceIn(20, 95)
            status.copy(manualFanPercent = p, fanSpeedPercent = p)
        } else {
            status.copy(dynamicMaxTempC = ((status.dynamicMaxTempC ?: 68) + d).coerceIn(40, 85))
        }
        status
    }

    override suspend fun eject() = fake { status = status.copy(mountedGame = null, canInsertDisc = true) }
    override suspend fun insert() = fake { status = status.copy(canInsertDisc = false) }
    override suspend fun unmount() = fake { status = status.copy(mountedGame = null, canInsertDisc = true) }
    override suspend fun mount(mountUrl: String, autoPlay: Boolean) = fake {
        val g = games.firstOrNull { it.mountUrl == mountUrl }
        status = status.copy(
            mountedGame = MountedGame(g?.titleId.orEmpty(), g?.title.orEmpty(), g?.path.orEmpty(), g?.iconPath.orEmpty(), autoPlay),
            canInsertDisc = false,
        )
    }
    override suspend fun mountWithOptions(
        mountUrl: String,
        autoPlay: Boolean,
        offline: Boolean,
        ps2Emu: String?,
        toAppHome: Boolean,
    ) = mount(mountUrl, autoPlay)
    override suspend fun play() = fake { }
    override suspend fun launchTitleOrSearch(query: String) = fake { }
    override suspend fun refreshGames(reloadXmb: Boolean) = fake { }
    override suspend fun refreshWithMode(mode: LibraryRefreshMode) = fake { "${mode.label} concluído (preview)." }
    override suspend fun switchContentProfile(profileIndex: Int) = fake { "Perfil $profileIndex selecionado (preview)." }
    override suspend fun getGames(forceRefresh: Boolean) = fake { games }
    override suspend fun getXmbGames(forceRefresh: Boolean) = fake { xmbGamesList }
    override suspend fun mountPs2DiscSwap(isoPath: String) = fake { }
    override suspend fun getBdInfoForPath(path: String) = fake { "Disco simulado: $path" }
    override suspend fun restart() = fake { }
    override suspend fun shutdown() = fake { }
    override suspend fun reloadXmb() = fake { }
    override suspend fun enableAdmin(profile: Ps3Profile) = fake { status = status.copy(isAdmin = true) }
    override suspend fun disableAdmin() = fake { status = status.copy(isAdmin = false) }
    override suspend fun toggleFullLiteEdition() = fake {
        val next = if (status.webmanEdition == WebmanEdition.LITE) WebmanEdition.FULL else WebmanEdition.LITE
        status = status.copy(webmanEdition = next)
    }
    override suspend fun getPluginSettings(): Result<WebmanPluginSettings> = fake { pluginSettings }
    override suspend fun updatePluginSetting(offset: Int, value: Int): Result<WebmanPluginSettings> = fake {
        val flag = value != 0
        pluginSettings = when (offset) {
            SetupParser.OFFSET_DISABLE_STARTUP_SCAN -> pluginSettings.copy(disableStartupScan = flag)
            SetupParser.OFFSET_NO_XMB_GROUP -> pluginSettings.copy(groupXmbContent = !flag)
            SetupParser.OFFSET_SHOW_TITLE_ID -> pluginSettings.copy(showTitleId = flag)
            SetupParser.OFFSET_LOAD_LAST_GAME -> pluginSettings.copy(loadLastGame = flag)
            SetupParser.OFFSET_DISABLE_STARTUP_NOTIFY -> pluginSettings.copy(disableStartupNotify = flag)
            SetupParser.OFFSET_DISABLE_TEMP_WARNINGS -> pluginSettings.copy(disableTempWarnings = flag)
            else -> pluginSettings
        }
        pluginSettings
    }
    override suspend fun getDeviceName(profile: Ps3Profile): String? = "Console Sala"

    override suspend fun listPackages(source: PackageSource): Result<List<PackageFileItem>> = fake {
        val fileName = if (source == PackageSource.THEMES) "Tema_Expressive.p3t" else "webMAN_MOD_Installer.pkg"
        val dir = if (source == PackageSource.THEMES) "/dev_hdd0/theme" else "/dev_hdd0/packages"
        listOf(
            PackageFileItem(
                name = fileName,
                path = "$dir/$fileName",
                sizeBytes = 6_291_456L,
                sizeText = "6.0 MB",
                source = source,
                originLabel = source.title,
            ),
        )
    }

    override suspend fun installPackage(path: String, deleteAfter: Boolean, conditional: Boolean): Result<String> =
        fake { "Comando de instalação enviado." }
    override suspend fun installPackageVerified(
        path: String,
        deleteAfter: Boolean,
        conditional: Boolean,
    ): PackageOperationResult {
        delay(100)
        return PackageOperationResult(
            status = if (deleteAfter) PackageOperationStatus.COMPLETED else PackageOperationStatus.IN_PROGRESS,
            detail = if (deleteAfter) {
                "Pacote instalado e arquivo removido no preview."
            } else {
                "Comando de instalação enviado. Acompanhe o progresso na TV."
            },
        )
    }
    override suspend fun installPackageFromUrl(url: String): Result<String> = fake { "Instalação via URL enviada." }
    override suspend fun installPackagesInDirectory(dirPath: String, deleteAfter: Boolean): Result<String> =
        fake { "Instalação em lote iniciada para $dirPath." }
    override suspend fun downloadRemoteFile(url: String, targetDir: String?): Result<String> =
        fake { "Download remoto enviado ao console." }
    override suspend fun deletePackage(path: String): Result<Unit> = fake { }
    override suspend fun deletePackageVerified(path: String): PackageOperationResult {
        delay(100)
        return PackageOperationResult(
            status = PackageOperationStatus.COMPLETED,
            detail = "Arquivo excluído com sucesso.",
        )
    }

    override suspend fun listStorageRoots(): Result<List<StorageRoot>> = fake {
        listOf(
            StorageRoot("Armazenamento interno", "/dev_hdd0", StorageRootType.INTERNAL, "120.5 GB", isWritable = true),
            StorageRoot("USB 000", "/dev_usb000", StorageRootType.USB, "28.4 GB", isWritable = true),
        )
    }

    override suspend fun listDirectory(path: String): Result<List<FileEntry>> = fake {
        listOf(
            FileEntry("PS3ISO", "$path/PS3ISO", isDirectory = true, isMountable = false, isWritableRoot = true),
            FileEntry("packages", "$path/packages", isDirectory = true, isMountable = false, isWritableRoot = true),
        )
    }

    override suspend fun searchInDir(dirPath: String, query: String): Result<List<FileEntry>> =
        searchFilesRecursive(dirPath, query)

    override suspend fun createDirectory(parentPath: String, name: String) = fake { }
    override suspend fun createDefaultIsoFolders() = fake { }
    override suspend fun ripDiscToHdd(dstDir: String) = fake { }
    override suspend fun readTextFile(path: String) = fake { "# Conteúdo de exemplo de $path\n/dev_hdd0/plugins/webftp_server.sprx" }
    override suspend fun saveTextFile(path: String, content: String) = fake { }
    override suspend fun searchFilesRecursive(dirPath: String, query: String) = fake {
        listOf(
            FileEntry(
                name = "Exemplo_${query}.pkg",
                path = "$dirPath/Exemplo_${query}.pkg",
                isDirectory = false,
                sizeBytes = 1_048_576L,
                sizeText = "1.0 MB",
                isMountable = false,
                isWritableRoot = true,
            ),
        )
    }
    override suspend fun loadSprxFile(path: String) = fake { "Plugin $path carregado." }
    override suspend fun renameEntry(srcPath: String, newName: String) = fake { }
    override suspend fun deleteEntry(path: String) = fake { }
    override suspend fun removeEmptyDir(path: String) = fake { }
    override suspend fun swapFiles(srcPath: String, dstPath: String) = fake { }
    override suspend fun chmodEntry(path: String, octalMode: String?) = fake { }
    override suspend fun getFolderSize(path: String) = fake { "1,2 GB (4 arquivos)" }
    override suspend fun copyEntry(srcPath: String, dstPath: String, overwrite: Boolean) = fake { }
    override suspend fun moveEntry(srcPath: String, dstPath: String) = fake { }
    override suspend fun zipFolder(srcDir: String, dstDir: String?) = fake {
        val base = srcDir.trimEnd('/').substringAfterLast('/').ifBlank { "pasta" }
        val cleanDst = dstDir?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        if (cleanDst != null) "$cleanDst/$base.zip" else "${srcDir.trimEnd('/')}.zip"
    }
    override suspend fun unzipEntry(zipPath: String, dstDir: String?) = fake { "Extraído para ${dstDir ?: "/dev_hdd0"}." }
    override suspend fun calculateMd5(path: String) = fake { "MD5: D41D8CD98F00B204E9800998ECF8427E" }
    override suspend fun viewParamSfo(path: String) = fake { "TITLE: Exemplo\nTITLE_ID: BLES01807\nAPP_VER: 01.00" }
    override suspend fun patchParamSfo(path: String, key: String, operator: String, value: String) =
        fake { "PARAM.SFO atualizado ($key$operator$value)." }
    override suspend fun inspectFileHex(path: String, offsetHex: String, find: String?) = fake {
        HexViewResult(path, offsetHex, "00000000: 00 50 53 46 01 01 00 00  .PSF....")
    }
    override suspend fun runScript(scriptPath: String) = fake { "Script $scriptPath executado (preview)." }
    override suspend fun usbFakeEject(usbPath: String) = fake { }
    override suspend fun usbFakeInsert(usbPath: String) = fake { }
    override suspend fun abortFileCopy() = fake { }
    override suspend fun ensureFtpRunning(profile: Ps3Profile?) = fake { true }

    override suspend fun sendVpad(buttonsRaw: String) = fake { }
    override suspend fun sendCombo(buttonsRaw: String) = fake { }
    override suspend fun getFpsCounterEnabled() = fake { fpsEnabled }
    override suspend fun toggleFpsCounter() = fake { fpsEnabled = !fpsEnabled }
    override suspend fun openVshMenu() = fake { }
    override suspend fun openSlaunch() = fake { }
    override suspend fun showInfoPopupOnTv() = fake { }
    override suspend fun setPersistentInfoPopup(enabled: Boolean) = fake { }
    override suspend fun showWebmanVersionOnTv() = fake { }
    override suspend fun sendCustomTvMessage(message: String, icon: Int?, sound: Int?, bottomBar: Boolean) = fake { }
    override suspend fun showOverlayMessage(text: String) = fake { }
    override suspend fun hideOverlayMessage() = fake { }
    override suspend fun openConsoleBrowser(url: String, useWebkit: Boolean) = fake { }
    override suspend fun runXmbShortcut(endpoint: String) = fake { }
    override suspend fun getSysBgmEnabled() = fake { sysBgmEnabled }
    override suspend fun setSysBgm(enable: Boolean?) = fake {
        sysBgmEnabled = enable ?: !sysBgmEnabled
        sysBgmEnabled
    }
    override suspend fun captureXmbScreenshot(fast: Boolean) = fake {
        ByteArray(58).also { bmp ->
            bmp[0] = 'B'.code.toByte()
            bmp[1] = 'M'.code.toByte()
            bmp[2] = 58
            bmp[10] = 54
            bmp[14] = 40
            bmp[18] = 1
            bmp[22] = 1
            bmp[26] = 1
            bmp[28] = 24
            bmp[34] = 4
        }
    }
    override suspend fun enableIngameScreenshot() = fake { }
    override suspend fun toggleVideoRecording() = fake { "Gravação de vídeo alternada." }
    override suspend fun toggleVideoRecordingWithPreset(presetQuery: String?) = fake { "Gravação com predefinição alternada." }
    override suspend fun exitRunningGame() = fake { }
    override suspend fun reloadRunningGame() = fake { }
    override suspend fun setRsxPaused(paused: Boolean) = fake { }
    override suspend fun getRsxClocks() = fake { rsxClocks }
    override suspend fun setRsxClocks(coreMhz: Int?, vramMhz: Int?, vram2Mhz: Int?) = fake {
        rsxClocks = rsxClocks.copy(
            coreMhz = coreMhz ?: rsxClocks.coreMhz,
            vramMhz = vramMhz ?: rsxClocks.vramMhz,
            vram2Mhz = vram2Mhz ?: vramMhz ?: rsxClocks.vram2Mhz,
        )
        rsxClocks
    }
    override suspend fun getThermalChart() = fake {
        listOf(
            ThermalChartPoint("00:05:00", 54, 57, 32),
            ThermalChartPoint("00:10:00", 57, 60, 35),
            ThermalChartPoint("00:15:00", 58, 61, 35),
        )
    }

    override suspend fun getDevBlindEnabled() = fake { devBlindEnabled }
    override suspend fun setDevBlind(enabled: Boolean) = fake { devBlindEnabled = enabled }
    override suspend fun restartWithMode(mode: WebmanEndpoints.RestartMode) = fake { }
    override suspend fun shutdownConsole(powerOff: Boolean) = fake { }
    override suspend fun fixClock() = fake { }
    override suspend fun getConsoleDiagnostics() = fake {
        ConsoleDiagnostics(
            minFirmwareVersion = "2.70",
            bdDriveInfo = "BD-450 OK",
            clockInfo = "2026-12-08 00:35:00",
        )
    }
    override suspend fun lookupErrorCode(code: String) = fake { "Código ${code.trim()}: erro simulado de ambiente de preview." }
    override suspend fun clearHistory() = fake { }
    override suspend fun clearWmtmpCache() = fake { }
    override suspend fun resetWebmanConfig() = fake { }
    override suspend fun rebuildDatabase() = fake { }
    override suspend fun enterRecoveryMode() = fake { }
    override suspend fun getNoBdEnabled() = fake { noBdEnabled }
    override suspend fun toggleNoBdPatch() = fake {
        noBdEnabled = !noBdEnabled
        if (noBdEnabled) "Patch noBD ativado." else "Patch noBD desativado."
    }

    override suspend fun listNetworkSources() = fake { emptyList<StorageRoot>() }
    override suspend fun mountNetworkSource(netPath: String) = fake { }
    override suspend fun getNetworkServicesStatus() = fake {
        listOf(
            NetworkServiceStatus("ftp", "Servidor FTP", serviceStates["ftp"] == true),
            NetworkServiceStatus("netsrv", "Servidor LAN", serviceStates["netsrv"] == true),
            NetworkServiceStatus("ps3mapi", "PS3MAPI", serviceStates["ps3mapi"] == true),
            NetworkServiceStatus("artemis", "Artemis", serviceStates["artemis"] == true),
        )
    }
    override suspend fun setNetworkService(serviceId: String, start: Boolean) = fake {
        serviceStates[serviceId] = start
        start
    }
    override suspend fun resetNetworkService(serviceId: String) = fake {
        serviceStates[serviceId] = true
        true
    }
    override suspend fun setBlockServers(block: Boolean) = fake { }
    override suspend fun setSyscallsDisabled(disable: Boolean) = fake { syscallsDisabled = disable }
    override suspend fun remapPath(src: String, dst: String) = fake { }
    override suspend fun unmapPath(src: String) = fake { }
    override suspend fun unmapUsb000All() = fake { }
    override suspend fun getExtgdEnabled() = fake { extgdEnabled }
    override suspend fun toggleExtgd(enable: Boolean?) = fake { extgdEnabled = enable ?: !extgdEnabled }
    override suspend fun fixMountedGame(path: String) = fake { "Compatibilidade verificada." }
    override suspend fun scanPrepNtfs() = fake { "NTFS VOLUMES: 1 • 12 jogos" }
    override suspend fun setUnlockHdd(enable: Boolean) = fake { if (enable) "Espaço extra do HDD liberado." else "Reserva padrão restaurada." }

    override suspend fun getUpdatesCatalog(): Result<List<CatalogNode>> = fake {
        listOf(
            CatalogNode(
                id = "wm_upd",
                title = "webMAN MOD 1.47.50",
                info = "Atualizador oficial",
                version = "1.47.50",
                type = CatalogNodeType.PACKAGE,
                pkgUrl = "https://example.org/wm.pkg",
                isWebmanCore = true,
            ),
            CatalogNode(
                id = "folder_homebrews",
                title = "Homebrews",
                type = CatalogNodeType.FOLDER,
                children = listOf(
                    CatalogNode(
                        id = "hb_1",
                        title = "App Exemplo",
                        version = "1.0",
                        type = CatalogNodeType.PACKAGE,
                        pkgUrl = "https://example.org/app.pkg",
                    ),
                ),
            ),
        )
    }

    override suspend fun checkPackageAvailability(url: String) = PackageAvailability.AVAILABLE
    override suspend fun unloadWebman() = fake { }
    override suspend fun uninstallWebman() = fake { }
    override suspend fun isWebmanHelpAvailable(): Result<Boolean> = fake { true }
    override suspend fun triggerBuzzer(soundId: Int) = fake { }
    override suspend fun setLed(color: Int, mode: Int) = fake { }
    override suspend fun mapFolderMapi(src: String, dst: String) = fake { }
    override suspend fun unmapFolderMapi(src: String) = fake { }
    override suspend fun getRunningProcesses() = fake {
        listOf(Ps3ProcessInfo("0x01010200", "vsh.self"))
    }
    override suspend fun getVshPlugins() = fake { vshPlugins.toList() }
    override suspend fun loadVshPlugin(slot: Int, prxPath: String) = fake {
        vshPlugins.removeAll { it.slot == slot }
        vshPlugins.add(VshPluginSlot(slot, prxPath.substringAfterLast('/'), prxPath, prxPath.contains("webftp", true)))
        vshPlugins.sortedBy { it.slot }
    }
    override suspend fun unloadVshPlugin(slot: Int) = fake {
        vshPlugins.removeAll { it.slot == slot }
        vshPlugins.sortedBy { it.slot }
    }
    override suspend fun saveVshPluginsBootFile(slotType: Int) = fake { "/dev_hdd0/boot_plugins.txt" }
    override suspend fun getSyscallsState() = fake {
        SyscallsState(
            entries = listOf(
                SyscallEntry(6, "LV2 Peek", !syscallsDisabled),
                SyscallEntry(7, "LV2 Poke", !syscallsDisabled),
                SyscallEntry(9, "LV1 Poke", !syscallsDisabled),
                SyscallEntry(11, "LV1 Peek", !syscallsDisabled),
            ),
            syscall8Mode = syscall8Mode,
            cobraDisableSupported = true,
        )
    }
    override suspend fun applySyscalls(disabledCodes: List<Int>, enableAll: Boolean, disableAll: Boolean) = fake {
        syscallsDisabled = disableAll || (!enableAll && disabledCodes.isNotEmpty())
        getSyscallsState().getOrThrow()
    }
    override suspend fun setSyscall8Mode(mode: Int) = fake {
        syscall8Mode = mode
        getSyscallsState().getOrThrow()
    }
    override suspend fun getIdpsPsid() = fake { fakeIdps to fakePsid }
    override suspend fun setIdpsPsid(idps1: String?, idps2: String?, psid1: String?, psid2: String?) = fake {
        if (!idps1.isNullOrBlank() && !idps2.isNullOrBlank()) fakeIdps = (idps1 + idps2).uppercase()
        if (!psid1.isNullOrBlank() && !psid2.isNullOrBlank()) fakePsid = (psid1 + psid2).uppercase()
        fakeIdps to fakePsid
    }
    override suspend fun getProcessModules(pidHex: String) = fake {
        listOf(ProcessModuleInfo(0, "0x1", "WWWD", "/dev_hdd0/plugins/webftp_server.sprx", isSystemOrCore = true))
    }
    override suspend fun loadProcessModule(pidHex: String, slot: Int, prxPath: String) = getProcessModules(pidHex)
    override suspend fun unloadProcessModule(pidHex: String, moduleSlotHex: String, sysFlag: Int) =
        getProcessModules(pidHex)
    override suspend fun getArtemisState() = fake { artemisState }
    override suspend fun artemisAttach() = fake {
        artemisState = artemisState.copy(running = true, attached = true)
        artemisState
    }
    override suspend fun artemisDetach() = fake {
        artemisState = artemisState.copy(running = true, attached = false)
        artemisState
    }
    override suspend fun artemisSaveCodes(path: String, code: String) = fake {
        artemisState = artemisState.copy(running = true, codelistPath = path, codelistText = code)
        artemisState
    }
    override suspend fun loadArtemisSlot(slot: String) = fake { artemisState }
    override suspend fun loadArtemisNcl(nclPath: String) = fake { artemisState }
    override suspend fun readArtemisLog() = fake { "# Artemis log vazio (preview)" }

    override suspend fun getExtendedSystemInfo() = fake {
        ExtendedSystemInfo("4.91", "webMAN 1.47.50", "4.91", "CEX Cobra 8.5", "NAND", "8.5", "/dev_hdd0/home/00000001", "00:11:22:33:44:55", "AA:BB:CC:DD:EE:FF")
    }
    override suspend fun getXRegistrySummary() = fake {
        XRegistrySummary(nickname = "Console Sala", languageCode = 11, enterButtonCross = true, tvSystem = 0, audioOutput = 1, netInterface = 1)
    }
    override suspend fun getKernelPlugins() = fake {
        KernelPluginsState(listOf(KernelPluginSlot(0, "cobra_stage2", "0x80000000", isFixed = true)))
    }
    override suspend fun loadKernelPlugin(slot: Int, binPath: String) = getKernelPlugins()
    override suspend fun unloadKernelPlugin(slot: Int) = getKernelPlugins()
    override suspend fun saveKernelPluginsBoot(noCobra: Boolean) = fake { "boot_plugins_kernel salvo." }
    override suspend fun inspectMemoryHex(proc: String, addrHex: String, len: Int) = fake {
        MemoryHexResult(proc, addrHex, "$addrHex: 38 60 00 00 4E 80 00 20  8`..N.. ")
    }
    override suspend fun peekLvMemory(level: Int, addrHex: String) = fake {
        MemoryHexResult(if (level <= 1) "LV1" else "LV2", addrHex, "$addrHex: 0000000000000000")
    }
    override suspend fun findLvMemory(level: Int, addrHex: String, pattern: String) = fake {
        MemoryHexResult("Busca LV$level", addrHex, "Sem ocorrências no preview.")
    }
    override suspend fun dumpMemory(target: String) = fake { "Dump $target gerado no preview." }
    override suspend fun getKlicState() = fake { KlicState(autoLogEnabled = false, latestKlicHex = "0123456789ABCDEF0123456789ABCDEF", summary = "KLIC preview") }
    override suspend fun setKlicMode(mode: String) = fake { KlicState(autoLogEnabled = mode == "auto", latestKlicHex = "0123456789ABCDEF0123456789ABCDEF", summary = "KLIC: $mode") }
    override suspend fun readKlicLog() = fake { "# klic.log (preview)" }
    override suspend fun backupConsoleId() = fake { "Backup salvo em /dev_hdd0/idps.hex" }
    override suspend fun showIdpsOnTv() = fake { }
    override suspend fun playSystemSound(soundName: String) = fake { }
    override suspend fun sendBeep(index: Int) = fake { }
    override suspend fun swapEnterButton(mode: String) = fake { "Botão de confirmação alternado (preview)." }
    override suspend fun setVisualResource(type: VisualResourceType, action: String) = fake { "${type.label} atualizado." }
    override suspend fun sendPersistentPopup(message: String) = fake { }
    override suspend fun openSilkBrowser(url: String) = fake { }
    override suspend fun saveScreenshotToDisk(path: String) = fake { "Captura salva em $path." }
    override suspend fun restartWithScan() = fake { }
    override suspend fun unloadWebmanWithFanMode(mode: Int?) = fake { }
    override suspend fun resetWebmanConfigAndCache() = fake { }
    override suspend fun setHddUnlockGranular(percent: Int, optimize: Boolean) = fake { "Reserva definida para $percent%." }
    override suspend fun togglePs2Emu(useNetEmu: Boolean) = fake { "Emulador alternado." }
    override suspend fun setClassicPs2Mode(enable: Boolean) = fake { "Modo Clássico 2 atualizado." }
    override suspend fun controlAllNetworkServices(action: String) = getNetworkServicesStatus()
    override suspend fun getConsoleNetworkEnabled() = fake { true }

    override suspend fun getFullSetupForm() = fake { setupForm }
    override suspend fun saveFullSetupForm(original: SetupFormState, updated: SetupFormState) = fake {
        setupForm = updated
        updated to SetupSaveImpact.IMMEDIATE
    }
    override suspend fun saveIgnoreList(content: String) = fake {
        setupForm = setupForm.copy(ignoreListContent = content)
    }
    override suspend fun saveCustomCombo(command: String) = fake {
        setupForm = setupForm.copy(customComboContent = command)
    }

    private suspend inline fun <T> fake(block: () -> T): Result<T> {
        delay(100)
        return runCatching(block)
    }
}
