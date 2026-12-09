package com.webman.android.ui

import android.content.ContextWrapper
import com.webman.android.data.network.LocalPkgHttpServer
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanException
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.StubWebmanRepository
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.AppLanguage
import com.webman.android.model.AppPreferences
import com.webman.android.model.ArtemisState
import com.webman.android.model.CatalogNode
import com.webman.android.model.CatalogNodeType
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.DashboardBlockConfig
import com.webman.android.model.DashboardBlockId
import com.webman.android.model.FanMode
import com.webman.android.model.FileEntry
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import com.webman.android.model.LastMountedGame
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.LibraryTab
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
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormField
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.StorageRoot
import com.webman.android.model.SyscallEntry
import com.webman.android.model.SyscallsState
import com.webman.android.model.SystemStatus
import com.webman.android.model.ThemeMode
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.TransferRecord
import com.webman.android.model.VideoRecPreset
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.WebmanEdition
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.model.defaultDashboardBlocks
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.screens.dashboard.DashboardViewModel
import com.webman.android.ui.screens.device.DeviceViewModel
import com.webman.android.ui.screens.files.FilesViewModel
import com.webman.android.ui.screens.functions.FunctionsViewModel
import com.webman.android.ui.screens.library.LibraryViewModel
import com.webman.android.ui.screens.packages.PackageManagerViewModel
import com.webman.android.ui.screens.settings.AppSettingsViewModel
import com.webman.android.ui.screens.settings.WebmanSettingsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsBehaviorTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        AppLocale.currentLanguage = AppLanguage.SYSTEM
        Dispatchers.resetMain()
    }

    @Test
    fun selectingCarouselGameDoesNotMountOrPlayAndPullToRefreshDoesNotScanGames() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val games = listOf(
            GameItem("1", "Jogo A", "BLES00001", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/A.iso", "/dev_hdd0/PS3ISO/A.iso"),
            GameItem("2", "Jogo B", "BLES00002", GamePlatform.PS2, "/mount.ps3/dev_hdd0/PS2ISO/B.iso", "/dev_hdd0/PS2ISO/B.iso"),
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = games)
        val prefs = FakeConsolePreferences(
            AppPreferences(
                consoles = listOf(profile),
                activeConsoleId = profile.id,
                experimentalCarouselEnabled = true,
            ),
        )

        val dashboardVm = DashboardViewModel(repo, prefs)
        val deviceVm = DeviceViewModel(repo)
        advanceUntilIdle()

        val initialRefreshCalls = repo.refreshGamesCalls
        dashboardVm.selectCarouselGame("2")
        advanceUntilIdle()
        assertEquals("2", dashboardVm.uiState.value.selectedCarouselGameId)
        assertEquals(0, repo.mountCalls)
        assertEquals(0, repo.playCalls)

        repo.getGamesForceRefreshCalls = 0
        dashboardVm.refresh(silent = false)
        deviceVm.refreshStatus()
        advanceUntilIdle()
        assertEquals(initialRefreshCalls, repo.refreshGamesCalls)
        assertEquals(0, repo.getGamesForceRefreshCalls)

        dashboardVm.mountCarouselGame(games[1], autoPlay = true)
        advanceUntilIdle()
        assertEquals(1, repo.mountCalls)
        assertEquals("/mount.ps3/dev_hdd0/PS2ISO/B.iso" to true, repo.lastMountArgs)
        assertEquals("Jogo B", prefs.current.lastMountedGames["1"]?.title)
    }

    @Test
    fun offlineConnectionPreservesPreviousStatusAndLastReadTime() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            statusResponder = {
                Result.success(SystemStatus(cpuTempC = 63, rsxTempC = 59, capturedAtMs = 1_700_000_000_000L))
            }
        }
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val vm = DashboardViewModel(repo, prefs)
        advanceUntilIdle()
        assertEquals(63, vm.uiState.value.displayedStatus?.cpuTempC)
        assertNotNull(vm.uiState.value.lastReadFormattedTime)

        repo.statusResponder = { Result.failure(IOException("Queda de rede")) }
        vm.refresh(silent = false)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.connectionState is ConnectionState.Offline)
        assertEquals(63, vm.uiState.value.displayedStatus?.cpuTempC)
        assertNotNull(vm.uiState.value.lastReadFormattedTime)
    }

    @Test
    fun libraryRefreshPreventsDuplicateTriggersAndTabsAndFiltersCombine() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val initial = listOf(
            GameItem("1", "Alpha", "BLES00001", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/A.iso", "/dev_hdd0/PS3ISO/A.iso"),
            GameItem("2", "Beta", "SCES54206", GamePlatform.PS2, "/mount.ps3/dev_hdd0/PS2ISO/B.iso", "/dev_hdd0/PS2ISO/B.iso"),
        )
        val updated = initial + listOf(
            GameItem("3", "Gamma", "SLUS00001", GamePlatform.PS1, "/mount.ps3/dev_usb000/PSXISO/G.bin", "/dev_usb000/PSXISO/G.bin"),
            GameItem("4", "Show BD", "", GamePlatform.BLURAY, "/mount.ps3/dev_hdd0/BDISO/Show.iso", "/dev_hdd0/BDISO/Show.iso"),
        )

        val gate = CompletableDeferred<Unit>()
        val repo = FakeWebmanRepository(profile = profile, initialGames = initial).apply {
            refreshGamesGate = gate
            gamesAfterRefresh = updated
        }
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val vm = LibraryViewModel(repo, prefs)
        advanceUntilIdle()

        vm.refreshGamesOnPs3()
        vm.refreshGamesOnPs3()
        testScheduler.runCurrent()
        assertTrue(vm.uiState.value.isRefreshingPs3Games)
        assertEquals(1, repo.refreshGamesCalls)

        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshingPs3Games)
        assertEquals(1, repo.refreshGamesCalls)
        assertEquals(1, repo.getGamesForceRefreshCalls)
        assertEquals(4, vm.uiState.value.allGames.size)

        vm.onTabSelected(LibraryTab.GAMES)
        assertEquals(3, vm.uiState.value.filteredGames.size)

        vm.onTabSelected(LibraryTab.MOVIES)
        assertEquals(1, vm.uiState.value.filteredGames.size)
        assertEquals(GamePlatform.BLURAY, vm.uiState.value.filteredGames[0].platform)

        vm.onTabSelected(LibraryTab.ALL)
        vm.setOrganization(LibraryOrganization.BY_FOLDER)
        vm.toggleViewMode()
        advanceUntilIdle()
        assertEquals(LibraryOrganization.BY_FOLDER, prefs.current.libraryOrganization)
        assertFalse(prefs.current.libraryGridView)
        assertEquals(4, vm.uiState.value.folderGroups.size)

        vm.onSearchQueryChange("Gamma")
        assertEquals(1, vm.uiState.value.filteredGames.size)
        assertEquals(1, vm.uiState.value.folderGroups.size)
    }

    @Test
    fun appSettingsPersistsThemeDashboardCustomizationAndLibraryPreferences() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val prefs = FakeConsolePreferences(AppPreferences(dynamicColor = true))
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList())
        val vm = AppSettingsViewModel(prefs, repo)
        advanceUntilIdle()

        assertFalse(prefs.current.overheatNotificationEnabled)
        assertFalse(vm.uiState.value.overheatNotificationEnabled)
        assertTrue(prefs.current.showHomePowerButtons)
        assertTrue(vm.uiState.value.showHomePowerButtons)
        assertEquals(AppLanguage.SYSTEM, vm.uiState.value.appLanguage)

        vm.setThemeMode(ThemeMode.LIGHT)
        vm.setAppLanguage(AppLanguage.EN_US)
        vm.setShowHomePowerButtons(false)
        vm.setOverheatNotificationEnabled(true)
        vm.setExperimentalCarouselEnabled(true)
        vm.setLibraryOrganization(LibraryOrganization.BY_FOLDER)
        vm.setLibraryGridView(false)
        vm.toggleDashboardBlockVisibility(DashboardBlockId.PACKAGE_MANAGER, false)
        vm.moveDashboardBlock(0, 1)
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, prefs.current.themeMode)
        assertEquals(AppLanguage.EN_US, prefs.current.appLanguage)
        assertFalse(prefs.current.showHomePowerButtons)
        assertTrue(prefs.current.overheatNotificationEnabled)
        assertTrue(prefs.current.experimentalCarouselEnabled)
        assertEquals(LibraryOrganization.BY_FOLDER, prefs.current.libraryOrganization)
        assertFalse(prefs.current.libraryGridView)
        assertFalse(prefs.current.dashboardBlocks.first { it.id == DashboardBlockId.PACKAGE_MANAGER }.visible)
        assertEquals(DashboardBlockId.LAST_GAME, prefs.current.dashboardBlocks[0].id)
        assertEquals(DashboardBlockId.MOUNTED_GAME, prefs.current.dashboardBlocks[1].id)

        vm.resetDashboardLayout()
        advanceUntilIdle()
        assertEquals(defaultDashboardBlocks(), prefs.current.dashboardBlocks)
        assertEquals(7, prefs.current.dashboardBlocks.indexOfFirst { it.id == DashboardBlockId.DEVICE })
    }

    @Test
    fun offlineReconnectingAndOnlineTransitionUpdatesSemanticConnectionStates() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            statusResponder = { Result.failure(IOException("Offline")) }
        }
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val dashboardVm = DashboardViewModel(repo, prefs)
        val deviceVm = DeviceViewModel(repo)
        advanceUntilIdle()

        // Device é aba secundária: só busca na primeira visita via ensureLoaded()
        assertEquals(0, repo.getDiagnosticsCalls)
        deviceVm.ensureLoaded()
        advanceUntilIdle()

        assertTrue(dashboardVm.uiState.value.connectionState is ConnectionState.Offline)
        assertFalse(dashboardVm.uiState.value.isReconnecting)
        assertTrue(deviceVm.uiState.value.connectionState is ConnectionState.Offline)
        assertFalse(deviceVm.uiState.value.isReconnecting)

        val gate = CompletableDeferred<Result<SystemStatus>>()
        repo.statusGate = gate

        dashboardVm.refresh(silent = false)
        deviceVm.refreshStatus()
        testScheduler.runCurrent()

        assertTrue(dashboardVm.uiState.value.connectionState is ConnectionState.Connecting)
        assertTrue(dashboardVm.uiState.value.isReconnecting)
        assertTrue(deviceVm.uiState.value.connectionState is ConnectionState.Connecting)
        assertTrue(deviceVm.uiState.value.isReconnecting)

        gate.complete(Result.success(SystemStatus(cpuTempC = 62, rsxTempC = 60, webmanEdition = WebmanEdition.FULL)))
        advanceUntilIdle()

        assertTrue(dashboardVm.uiState.value.connectionState is ConnectionState.Online)
        assertFalse(dashboardVm.uiState.value.isReconnecting)
        assertTrue(deviceVm.uiState.value.connectionState is ConnectionState.Online)
        assertFalse(deviceVm.uiState.value.isReconnecting)
    }

    @Test
    fun webmanSettingsDistinguishesOfflineErrorFromAdminRequired() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            statusResponder = { Result.failure(WebmanException.Offline()) }
        }

        val vm = WebmanSettingsViewModel(repo)
        advanceUntilIdle()
        assertEquals(0, repo.getFullSetupFormCalls)

        vm.ensureLoaded()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isOnline)
        assertNull(vm.uiState.value.status)
        assertFalse(vm.uiState.value.isAdminError)
        assertNotNull(vm.uiState.value.settingsError)
        assertEquals(0, repo.getFullSetupFormCalls)

        repo.statusResponder = { Result.success(SystemStatus(cpuTempC = 60, rsxTempC = 58, isAdmin = false)) }
        repo.fullSetupFormResponder = { Result.failure(WebmanException.AdminRequired()) }

        vm.refresh()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isOnline)
        assertNotNull(vm.uiState.value.status)
        assertTrue(vm.uiState.value.isAdminError)
        assertNotNull(vm.uiState.value.settingsError)
        assertEquals(1, repo.getFullSetupFormCalls)
    }

    @Test
    fun consoleBecomingOnlineRefreshesAllTabsAutomatically() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val games = listOf(
            GameItem("1", "Jogo A", "BLES00001", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/A.iso", "/dev_hdd0/PS3ISO/A.iso"),
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = games).apply {
            statusResponder = { Result.failure(WebmanException.Offline()) }
            fullSetupFormResponder = {
                Result.success(
                    SetupFormState(
                        version = "1.47.50 MOD",
                        edition = WebmanEdition.FULL,
                        fields = listOf(SetupFormField("u0", SetupFieldKind.CHECKBOX, "1", checked = true)),
                        rawFieldCount = 1,
                    ),
                )
            }
        }
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val dashboardVm = DashboardViewModel(repo, prefs)
        val libraryVm = LibraryViewModel(repo, prefs)
        val functionsVm = FunctionsViewModel(repo)
        val deviceVm = DeviceViewModel(repo)
        val settingsVm = WebmanSettingsViewModel(repo)
        advanceUntilIdle()

        // Nenhuma aba secundária dispara HTTP antes da primeira visita (ensureLoaded)
        assertEquals(0, repo.getGamesCalls)
        assertEquals(0, repo.getFpsCalls)
        assertEquals(0, repo.getFullSetupFormCalls)
        assertEquals(0, repo.getDiagnosticsCalls)

        libraryVm.ensureLoaded()
        functionsVm.ensureLoaded()
        deviceVm.ensureLoaded()
        settingsVm.ensureLoaded()
        advanceUntilIdle()

        assertFalse(dashboardVm.uiState.value.isOnline)
        assertFalse(settingsVm.uiState.value.isOnline)

        val gamesCallsBefore = repo.getGamesCalls
        val fpsCallsBefore = repo.getFpsCalls
        val setupCallsBefore = repo.getFullSetupFormCalls
        val diagCallsBefore = repo.getDiagnosticsCalls

        repo.statusResponder = {
            Result.success(
                SystemStatus(
                    cpuTempC = 61,
                    rsxTempC = 59,
                    hddTotalBytes = 500_000_000_000L,
                    hddFreeBytes = 100_000_000_000L,
                    totalRamKb = 200_000L,
                    usedRamKb = 100_000L,
                    webmanEdition = WebmanEdition.FULL,
                ),
            )
        }
        repo.emitConnectionState(
            ConnectionState.Online(
                SystemStatus(
                    cpuTempC = 61,
                    rsxTempC = 59,
                    hddTotalBytes = 500_000_000_000L,
                    hddFreeBytes = 100_000_000_000L,
                    totalRamKb = 200_000L,
                    usedRamKb = 100_000L,
                    webmanEdition = WebmanEdition.FULL,
                ),
            ),
        )
        advanceUntilIdle()

        assertTrue(dashboardVm.uiState.value.isOnline)
        assertEquals(61, dashboardVm.uiState.value.displayedStatus?.cpuTempC)
        assertTrue(libraryVm.uiState.value.allGames.isNotEmpty())
        assertTrue(repo.getGamesCalls > gamesCallsBefore)
        assertTrue(repo.getFpsCalls > fpsCallsBefore)
        assertTrue(repo.getFullSetupFormCalls > setupCallsBefore)
        assertTrue(repo.getDiagnosticsCalls > diagCallsBefore)
        assertTrue(settingsVm.uiState.value.isOnline)
        assertEquals(1, settingsVm.uiState.value.editedForm?.rawFieldCount)
        assertTrue(deviceVm.uiState.value.connectionState is ConnectionState.Online)
        assertNotNull(deviceVm.uiState.value.diagnostics)
    }

    @Test
    fun functionsViewModelDisplayControlAndMaintenanceActions() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList())
        val vm = FunctionsViewModel(repo)
        repo.emitConnectionState(ConnectionState.Online(SystemStatus(cpuTempC = 58, rsxTempC = 56, webmanEdition = WebmanEdition.FULL)))
        advanceUntilIdle()

        vm.openSlaunch()
        advanceUntilIdle()
        vm.sendCustomTvMessage("Olá console", sound = 2, bottomBar = true)
        advanceUntilIdle()
        vm.captureXmbScreenshot(fast = true)
        advanceUntilIdle()
        vm.toggleVideoRecording()
        advanceUntilIdle()
        vm.fixClock()
        advanceUntilIdle()
        vm.scanPrepNtfs()
        advanceUntilIdle()
        vm.loadVshPlugins()
        advanceUntilIdle()

        assertEquals(1, repo.openSlaunchCalls)
        assertEquals("Olá console", repo.lastTvMessage)
        assertNotNull(vm.uiState.value.screenshotPreview)
        assertEquals("Gravação de vídeo iniciada no console.", vm.uiState.value.videoRecordingStatus)
        assertEquals(1, repo.fixClockCalls)
        assertEquals(1, repo.scanPrepNtfsCalls)
        assertEquals(1, vm.uiState.value.vshPlugins.size)
    }

    @Test
    fun webmanSettingsViewModelCouplesFanModeAndCoversAndDisablesAllCombos() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            fullSetupFormResponder = {
                Result.success(
                    SetupFormState(
                        version = "1.47.50",
                        edition = WebmanEdition.FULL,
                        fields = listOf(
                            SetupFormField("fc", SetupFieldKind.CHECKBOX, "1", checked = true),
                            SetupFormField("temp", SetupFieldKind.RADIO, "0"),
                            SetupFormField("nc", SetupFieldKind.CHECKBOX, "1", checked = false),
                            SetupFormField("ic", SetupFieldKind.SELECT, "3"),
                            SetupFormField("vs", SetupFieldKind.CHECKBOX, "1", checked = true),
                            SetupFormField("pss", SetupFieldKind.CHECKBOX, "1", checked = true),
                        ),
                        rawFieldCount = 6,
                    ),
                )
            }
        }
        val vm = WebmanSettingsViewModel(repo)
        vm.ensureLoaded()
        advanceUntilIdle()

        vm.updateFieldValue("temp", SetupFieldKind.RADIO, "2")
        assertFalse(vm.uiState.value.editedForm!!.fields.first { it.name == "fc" }.checked)

        vm.updateFieldValue("temp", SetupFieldKind.RADIO, "1")
        assertTrue(vm.uiState.value.editedForm!!.fields.first { it.name == "fc" }.checked)

        vm.updateFieldChecked("nc", true)
        assertEquals("1", vm.uiState.value.editedForm!!.fields.first { it.name == "ic" }.value)

        vm.disableAllPadShortcuts()
        assertFalse(vm.uiState.value.editedForm!!.fields.first { it.name == "vs" }.checked)
        assertFalse(vm.uiState.value.editedForm!!.fields.first { it.name == "pss" }.checked)
    }

    @Test
    fun deviceViewModelLoadsClocksChartAndResetsOnConsoleSwitch() = runTest(testDispatcher) {
        val p1 = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val p2 = Ps3Profile(id = "2", name = "Quarto", host = "192.168.1.51")
        val repo = FakeWebmanRepository(profile = p1, initialGames = emptyList())
        val vm = DeviceViewModel(repo)
        advanceUntilIdle()

        vm.loadRsxClocks()
        advanceUntilIdle()
        vm.loadThermalChart()
        advanceUntilIdle()
        assertEquals(500, vm.uiState.value.rsxClockState?.coreMhz)
        assertEquals(1, vm.uiState.value.thermalChartPoints.size)

        vm.applyRsxClocks(600, 750, 750)
        advanceUntilIdle()
        vm.disableAdminMode()
        advanceUntilIdle()
        assertEquals(600, vm.uiState.value.rsxClockState?.coreMhz)
        assertEquals(1, repo.disableAdminCalls)

        repo.setActiveProfile(p2)
        advanceUntilIdle()
        assertNull(vm.uiState.value.rsxClockState)
        assertTrue(vm.uiState.value.thermalChartPoints.isEmpty())
    }

    @Test
    fun libraryAndFunctionsProActionsInvokeExtendedRepositoryMethods() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val game = GameItem(
            id = "g1",
            title = "Clássico HD",
            titleId = "SLUS20001",
            platform = GamePlatform.PS2,
            mountUrl = "/mount.ps3/dev_hdd0/PS2ISO/classic.iso",
            path = "/dev_hdd0/PS2ISO/classic.iso",
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = listOf(game))
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val libVm = LibraryViewModel(repo, prefs)
        val fnVm = FunctionsViewModel(repo)
        repo.emitConnectionState(ConnectionState.Online(SystemStatus(cpuTempC = 60, rsxTempC = 58, webmanEdition = WebmanEdition.FULL)))
        advanceUntilIdle()

        libVm.mountWithOptions(game, autoPlay = true, offline = true, ps2Emu = "ps2_netemu.self", toAppHome = true)
        advanceUntilIdle()
        libVm.launchByTitleOrSearch("BLUS30001")
        advanceUntilIdle()
        assertEquals(1, repo.mountWithOptionsCalls)
        assertEquals("BLUS30001", repo.lastLaunchQuery)

        fnVm.toggleVpadHoldMode()
        fnVm.sendVpadWithPreview("cross")
        advanceUntilIdle()
        fnVm.loadSyscalls()
        advanceUntilIdle()
        fnVm.setSyscall8Mode(2)
        advanceUntilIdle()
        fnVm.loadIdpsPsid()
        advanceUntilIdle()
        fnVm.loadArtemis()
        advanceUntilIdle()
        fnVm.artemisAttach()
        advanceUntilIdle()
        fnVm.toggleFullLiteEdition()
        advanceUntilIdle()

        assertEquals("holdcross", repo.lastVpadSent)
        assertEquals(2, fnVm.uiState.value.syscallsState?.syscall8Mode)
        assertEquals("000000010082000B", fnVm.uiState.value.idpsPsid?.first)
        assertEquals(true, fnVm.uiState.value.artemisState?.attached)
        assertEquals(1, repo.toggleEditionCalls)
    }

    @Test
    fun dashboardHomeAppsLoadsXmbAndSyncsWithRefresh() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val xmb = listOf(
            GameItem("x1", "RetroArch", "SSNE10000", GamePlatform.XMB, "/play.ps3?SSNE10000", "/dev_hdd0/game/SSNE10000"),
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList(), initialXmbGames = xmb)
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val vm = DashboardViewModel(repo, prefs)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.xmbGames.size)

        vm.launchXmbApp(xmb[0])
        vm.refreshGames(reloadXmb = true)
        advanceUntilIdle()
        assertEquals(1, repo.launchXmbCalls)
        assertTrue(repo.getXmbForceRefreshCalls >= 1)
    }

    @Test
    fun functionsCatalogVerifiesAvailabilityHidesRemovedAndBlocksInstall() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val removedNode = CatalogNode(
            id = "pkg1",
            title = "App Antigo",
            type = CatalogNodeType.PACKAGE,
            pkgUrl = "https://example.com/old.pkg",
        )
        val availableNode = CatalogNode(
            id = "pkg2",
            title = "App Novo",
            type = CatalogNodeType.PACKAGE,
            pkgUrl = "https://example.com/new.pkg",
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            availabilityResponder = { url ->
                if (url.endsWith("old.pkg")) PackageAvailability.REMOVED else PackageAvailability.AVAILABLE
            }
        }
        val vm = FunctionsViewModel(repo)
        advanceUntilIdle()

        vm.verifyVisibleCatalogPackages(listOf(removedNode, availableNode))
        advanceUntilIdle()
        assertEquals(PackageAvailability.REMOVED, vm.uiState.value.pkgAvailability["pkg1"])
        assertEquals(PackageAvailability.AVAILABLE, vm.uiState.value.pkgAvailability["pkg2"])

        vm.installCatalogPackage(removedNode)
        advanceUntilIdle()
        assertEquals(0, repo.installPackageFromUrlCalls)
    }

    @Test
    fun packageManagerViewModelInstallAndDeleteUpdateVerifiedResultAndReload() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val pkg = PackageFileItem(
            name = "App.pkg",
            path = "/dev_hdd0/packages/App.pkg",
            sizeText = "10 MB",
            source = PackageSource.SYSTEM_STORAGE,
            originLabel = "Armazenamento",
        )
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            packagesBySource[PackageSource.SYSTEM_STORAGE] = mutableListOf(pkg)
            installVerifiedResponder = { _, _, _ ->
                PackageOperationResult(PackageOperationStatus.IN_PROGRESS, "Instalando na TV")
            }
            deleteVerifiedResponder = {
                packagesBySource[PackageSource.SYSTEM_STORAGE]?.clear()
                PackageOperationResult(PackageOperationStatus.COMPLETED, "Excluído")
            }
        }
        val vm = PackageManagerViewModel(repo, LocalPkgHttpServer(ContextWrapper(null), testDispatcher))
        advanceUntilIdle()

        vm.selectInstallSource(PackageSource.SYSTEM_STORAGE)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.items.size)

        vm.installConsolePackage(pkg)
        advanceUntilIdle()
        assertEquals(PackageOperationStatus.IN_PROGRESS, vm.uiState.value.operationResult?.status)

        vm.deletePackage(pkg)
        advanceUntilIdle()
        assertEquals(PackageOperationStatus.COMPLETED, vm.uiState.value.operationResult?.status)
        assertTrue(vm.uiState.value.items.isEmpty())
    }

    @Test
    fun appLocaleSwitchesBetweenPortugueseAndEnglishCleanly() {
        AppLocale.currentLanguage = AppLanguage.PT_BR
        assertEquals("Meus Jogos", AppLocale.tr("Meus Jogos", "My Games"))

        AppLocale.currentLanguage = AppLanguage.EN_US
        assertEquals("My Games", AppLocale.tr("Meus Jogos", "My Games"))
    }

    @Test
    fun librarySeparatesMyGamesAndXmbWithSearchAndUpdateGame() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val regularA = GameItem(
            id = "reg-1",
            title = "Gran Corsa",
            titleId = "BCUS98001",
            platform = GamePlatform.PS3,
            mountUrl = "/mount.ps3/dev_hdd0/PS3ISO/GranCorsa.iso",
            path = "/dev_hdd0/PS3ISO/GranCorsa.iso",
            iconPath = "/dev_hdd0/game/BCUS98001/ICON0.PNG",
        )
        val xmbDuplicate = GameItem(
            id = "xmb-dup",
            title = "Gran Corsa",
            titleId = "BCUS98001",
            platform = GamePlatform.XMB,
            mountUrl = "/play.ps3?BCUS98001",
            path = "/dev_hdd0/game/BCUS98001",
            isXmbInstalled = true,
        )
        val xmbUnique = GameItem(
            id = "xmb-1",
            title = "RetroArch",
            titleId = "SSNE10000",
            platform = GamePlatform.XMB,
            mountUrl = "/play.ps3?SSNE10000",
            path = "/dev_hdd0/game/SSNE10000",
            isXmbInstalled = true,
        )
        val repo = FakeWebmanRepository(
            profile = profile,
            initialGames = listOf(regularA),
            initialXmbGames = listOf(xmbDuplicate, xmbUnique),
        )
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))
        val evictedUrls = mutableListOf<String>()

        val vm = LibraryViewModel(repo, prefs, onEvictCover = { evictedUrls += it })
        advanceUntilIdle()
        // Lazy: nada carregado antes de abrir a Biblioteca
        assertEquals(0, repo.getGamesCalls)
        assertTrue(vm.uiState.value.allGames.isEmpty())

        vm.ensureLoaded()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.allGames.size)
        assertEquals(1, vm.uiState.value.myGamesFolderGames.size)
        assertEquals(1, vm.uiState.value.rootXmbGames.size)
        assertEquals("RetroArch", vm.uiState.value.rootXmbGames[0].title)

        // Busca na raiz alcanca titulos dentro de Meus Jogos
        vm.onSearchQueryChange("Gran")
        assertEquals(1, vm.uiState.value.filteredGames.size)
        assertEquals("Gran Corsa", vm.uiState.value.filteredGames[0].title)
        vm.clearFilters()

        // Entrar em Meus Jogos e recarregar preserva isInMyGamesFolder
        vm.enterMyGamesFolder()
        assertTrue(vm.uiState.value.isInMyGamesFolder)
        assertEquals(1, vm.uiState.value.filteredGames.size)
        vm.loadGames(forceRefresh = true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isInMyGamesFolder)

        // Atualizar jogo na ficha limpa capa e reescaneia catalogo no console
        vm.selectGame(regularA)
        val refreshedRegular = regularA.copy(title = "Gran Corsa Spec II")
        repo.gamesAfterRefresh = listOf(refreshedRegular)
        vm.updateSelectedGame()
        advanceUntilIdle()

        assertTrue(evictedUrls.any { it.contains("BCUS98001/ICON0.PNG") })
        assertEquals("Gran Corsa Spec II", vm.uiState.value.selectedGame?.title)

        vm.exitMyGamesFolder()
        assertFalse(vm.uiState.value.isInMyGamesFolder)
    }

    @Test
    fun libraryUpdateSelectedGameDoesNotReopenOrOverwriteChangedSelection() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val gameA = GameItem(
            id = "reg-a",
            title = "Jogo A",
            titleId = "BLUS00001",
            platform = GamePlatform.PS3,
            mountUrl = "/mount.ps3/dev_hdd0/PS3ISO/A.iso",
            path = "/dev_hdd0/PS3ISO/A.iso",
        )
        val gameB = GameItem(
            id = "reg-b",
            title = "Jogo A (USB)",
            titleId = gameA.titleId,
            platform = GamePlatform.PS3,
            mountUrl = "/mount.ps3/dev_usb000/PS3ISO/A.iso",
            path = "/dev_usb000/PS3ISO/A.iso",
        )

        // Fechar a ficha durante a atualização a mantém fechada.
        val gate1 = CompletableDeferred<Unit>()
        val repo1 = FakeWebmanRepository(profile = profile, initialGames = listOf(gameA, gameB)).apply {
            refreshGamesGate = gate1
            gamesAfterRefresh = listOf(gameA.copy(title = "Jogo A Atualizado"), gameB)
        }
        val prefs1 = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))
        val vm1 = LibraryViewModel(repo1, prefs1)
        advanceUntilIdle()
        vm1.ensureLoaded()
        advanceUntilIdle()

        vm1.selectGame(gameA)
        vm1.updateSelectedGame()
        testScheduler.runCurrent()
        assertTrue(vm1.uiState.value.isUpdatingSelectedGame)

        vm1.selectGame(null)
        gate1.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm1.uiState.value.isUpdatingSelectedGame)
        assertNull(vm1.uiState.value.selectedGame)

        // Selecionar a cópia no USB durante a atualização preserva a ficha atual.
        val gate2 = CompletableDeferred<Unit>()
        val repo2 = FakeWebmanRepository(profile = profile, initialGames = listOf(gameA, gameB)).apply {
            refreshGamesGate = gate2
            gamesAfterRefresh = listOf(gameB, gameA.copy(title = "Jogo A Atualizado"))
        }
        val prefs2 = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))
        val vm2 = LibraryViewModel(repo2, prefs2)
        advanceUntilIdle()
        vm2.ensureLoaded()
        advanceUntilIdle()

        vm2.selectGame(gameA)
        vm2.updateSelectedGame()
        testScheduler.runCurrent()

        vm2.selectGame(gameB)
        gate2.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm2.uiState.value.isUpdatingSelectedGame)
        assertEquals(gameB, vm2.uiState.value.selectedGame)

        vm2.selectGame(gameA)
        vm2.updateSelectedGame()
        advanceUntilIdle()
        assertEquals(gameA.copy(title = "Jogo A Atualizado"), vm2.uiState.value.selectedGame)
    }

    @Test
    fun libraryInitialFailureShowsOfflineWithoutPersistedGames() = runTest(testDispatcher) {
        val profile = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val repo = FakeWebmanRepository(profile = profile, initialGames = emptyList()).apply {
            gamesResponder = { Result.failure(WebmanException.Offline()) }
        }
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(profile), activeConsoleId = profile.id))

        val vm = LibraryViewModel(repo, prefs)
        advanceUntilIdle()
        vm.ensureLoaded()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.allGames.isEmpty())
        assertTrue(vm.uiState.value.myGamesFolderGames.isEmpty())
        assertTrue(vm.uiState.value.rootXmbGames.isEmpty())
        assertTrue(vm.uiState.value.connectionState is ConnectionState.Offline)
    }

    @Test
    fun dashboardSyncsWithCachedCatalogAndResetsOnConsoleSwitch() = runTest(testDispatcher) {
        val console1 = Ps3Profile(id = "1", name = "Sala", host = "192.168.1.50")
        val console2 = Ps3Profile(id = "2", name = "Quarto", host = "192.168.1.51")
        val regGame = GameItem("g1", "Alpha", "BLES00001", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/A.iso", "/dev_hdd0/PS3ISO/A.iso")
        val xmbDup = GameItem("x0", "Alpha", "BLES00001", GamePlatform.XMB, "/play.ps3?BLES00001", "/dev_hdd0/game/BLES00001", isXmbInstalled = true)
        val xmbApp = GameItem("x1", "RetroArch", "SSNE10000", GamePlatform.XMB, "/play.ps3?SSNE10000", "/dev_hdd0/game/SSNE10000", isXmbInstalled = true)

        val repo = FakeWebmanRepository(
            profile = console1,
            initialGames = listOf(regGame),
            initialXmbGames = listOf(xmbDup, xmbApp),
        )
        val prefs = FakeConsolePreferences(AppPreferences(consoles = listOf(console1, console2), activeConsoleId = console1.id))

        val vm = DashboardViewModel(repo, prefs)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.webmanGamesCount)
        assertEquals(1, vm.uiState.value.xmbGames.size)
        assertEquals("RetroArch", vm.uiState.value.xmbGames[0].title)

        repo.setActiveProfile(console2)
        advanceUntilIdle()
        assertEquals(console2.id, vm.uiState.value.activeProfile?.id)
    }
}

private class FakeConsolePreferences(initial: AppPreferences) : ConsolePreferences {
    private val state = MutableStateFlow(initial)
    val current: AppPreferences get() = state.value
    override val preferences: Flow<AppPreferences> = state.asStateFlow()

    override suspend fun upsertConsole(profile: Ps3Profile) {}
    override suspend fun removeConsole(id: String) {}
    override suspend fun setActiveConsole(id: String) {}
    override suspend fun setStartupConsoleId(id: String?) { state.value = state.value.copy(startupConsoleId = id) }
    override suspend fun setDynamicColor(enabled: Boolean) { state.value = state.value.copy(dynamicColor = enabled) }
    override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
    override suspend fun setAppLanguage(language: AppLanguage) {
        state.value = state.value.copy(appLanguage = language)
    }
    override suspend fun setExperimentalCarouselEnabled(enabled: Boolean) {
        state.value = state.value.copy(experimentalCarouselEnabled = enabled)
    }
    override suspend fun setShowHomePowerButtons(enabled: Boolean) {
        state.value = state.value.copy(showHomePowerButtons = enabled)
    }
    override suspend fun setLibraryOrganization(organization: LibraryOrganization) {
        state.value = state.value.copy(libraryOrganization = organization)
    }
    override suspend fun setLibraryGridView(isGrid: Boolean) {
        state.value = state.value.copy(libraryGridView = isGrid)
    }
    override suspend fun setOnboardingCompleted(completed: Boolean) {
        state.value = state.value.copy(onboardingCompleted = completed)
    }
    override suspend fun setDashboardBlocks(blocks: List<DashboardBlockConfig>) {
        state.value = state.value.copy(dashboardBlocks = blocks)
    }
    override suspend fun resetDashboardBlocks() {
        state.value = state.value.copy(dashboardBlocks = defaultDashboardBlocks())
    }
    override suspend fun recordLastMountedGame(consoleId: String, game: LastMountedGame) {
        state.value = state.value.copy(lastMountedGames = state.value.lastMountedGames + (consoleId to game))
    }
    override suspend fun setBackgroundNotificationEnabled(enabled: Boolean) {
        state.value = state.value.copy(backgroundNotificationEnabled = enabled)
    }
    override suspend fun setOverheatNotificationEnabled(enabled: Boolean) {
        state.value = state.value.copy(overheatNotificationEnabled = enabled)
    }
    override suspend fun setNotifyConsoleOnConnect(enabled: Boolean) {
        state.value = state.value.copy(notifyConsoleOnConnect = enabled)
    }
    override suspend fun setDefaultDownloadTreeUri(uri: String?) {
        state.value = state.value.copy(defaultDownloadTreeUri = uri)
    }
    override suspend fun upsertTransferRecord(record: TransferRecord) {}
    override suspend fun clearCompletedTransfers() {}
}

private class FakeWebmanRepository(
    profile: Ps3Profile,
    initialGames: List<GameItem>,
    initialXmbGames: List<GameItem> = emptyList(),
) : WebmanRepository by StubWebmanRepository() {
    private val _activeProfile = MutableStateFlow<Ps3Profile?>(profile)
    override val activeProfile: StateFlow<Ps3Profile?> = _activeProfile.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Connecting)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _cachedGames = MutableStateFlow(initialGames)
    override val cachedGames: StateFlow<List<GameItem>> = _cachedGames.asStateFlow()

    private val _cachedXmbGames = MutableStateFlow(initialXmbGames)
    override val cachedXmbGames: StateFlow<List<GameItem>> = _cachedXmbGames.asStateFlow()

    var gamesAfterRefresh: List<GameItem>? = null
    var gamesResponder: (suspend (Boolean) -> Result<List<GameItem>>)? = null
    var refreshGamesGate: CompletableDeferred<Unit>? = null
    var statusGate: CompletableDeferred<Result<SystemStatus>>? = null
    var statusResponder: suspend () -> Result<SystemStatus> = {
        Result.success(SystemStatus(cpuTempC = 60, rsxTempC = 58, webmanEdition = WebmanEdition.FULL))
    }

    var mountCalls = 0
    var lastMountArgs: Pair<String, Boolean>? = null
    var playCalls = 0
    var refreshGamesCalls = 0
    var getGamesCalls = 0
    var getGamesForceRefreshCalls = 0
    var getXmbForceRefreshCalls = 0
    var launchXmbCalls = 0
    var installPackageFromUrlCalls = 0
    val packagesBySource = mutableMapOf<PackageSource, MutableList<PackageFileItem>>()
    var availabilityResponder: suspend (String) -> PackageAvailability = { PackageAvailability.AVAILABLE }
    var installVerifiedResponder: suspend (String, Boolean, Boolean) -> PackageOperationResult = { _, _, _ ->
        PackageOperationResult(PackageOperationStatus.IN_PROGRESS, "ok")
    }
    var deleteVerifiedResponder: suspend (String) -> PackageOperationResult = {
        PackageOperationResult(PackageOperationStatus.COMPLETED, "ok")
    }
    var getPluginSettingsCalls = 0
    var getFullSetupFormCalls = 0
    var getFpsCalls = 0
    var getDiagnosticsCalls = 0
    var openSlaunchCalls = 0
    var lastTvMessage: String? = null
    var fixClockCalls = 0
    var scanPrepNtfsCalls = 0
    var mountWithOptionsCalls = 0
    var lastLaunchQuery: String? = null
    var disableAdminCalls = 0
    var toggleEditionCalls = 0
    var lastVpadSent: String? = null
    var pluginSettingsResponder: suspend () -> Result<WebmanPluginSettings> = {
        Result.success(WebmanPluginSettings())
    }
    var fullSetupFormResponder: suspend () -> Result<SetupFormState> = {
        Result.failure(WebmanException.AdminRequired())
    }

    fun emitConnectionState(state: ConnectionState) {
        _connectionState.value = state
    }

    override fun setActiveProfile(profile: Ps3Profile?) {
        _activeProfile.value = profile
        _connectionState.value = if (profile == null) ConnectionState.Disconnected else ConnectionState.Connecting
    }
    override suspend fun ping(profile: Ps3Profile) = Result.success(Unit)
    override suspend fun getStatus(profile: Ps3Profile, includeMetrics: Boolean): Result<SystemStatus> {
        val res = statusGate?.await() ?: statusResponder()
        _connectionState.value = res.fold(
            onSuccess = { ConnectionState.Online(it) },
            onFailure = { ConnectionState.Offline(it.message ?: "Offline") },
        )
        return res
    }
    override suspend fun getStatus(includeMetrics: Boolean) = getStatus(_activeProfile.value!!, includeMetrics)
    override suspend fun setFanMode(mode: FanMode) = Result.success(SystemStatus(fanMode = mode))
    override suspend fun setManualFan(percent: Int) = Result.success(SystemStatus(fanMode = FanMode.MANUAL, manualFanPercent = percent))
    override suspend fun setDynamicMaxTemp(tempC: Int) = Result.success(SystemStatus(fanMode = FanMode.DYNAMIC, dynamicMaxTempC = tempC))
    override suspend fun stepFan(up: Boolean) = Result.success(SystemStatus())
    override suspend fun eject() = Result.success(Unit)
    override suspend fun insert() = Result.success(Unit)
    override suspend fun unmount() = Result.success(Unit)
    override suspend fun mount(mountUrl: String, autoPlay: Boolean): Result<Unit> {
        mountCalls++
        lastMountArgs = mountUrl to autoPlay
        return Result.success(Unit)
    }
    override suspend fun mountWithOptions(
        mountUrl: String,
        autoPlay: Boolean,
        offline: Boolean,
        ps2Emu: String?,
        toAppHome: Boolean,
    ): Result<Unit> {
        mountWithOptionsCalls++
        lastMountArgs = mountUrl to autoPlay
        return Result.success(Unit)
    }
    override suspend fun play(): Result<Unit> {
        playCalls++
        return Result.success(Unit)
    }
    override suspend fun launchTitleOrSearch(query: String): Result<Unit> {
        lastLaunchQuery = query
        return Result.success(Unit)
    }
    override suspend fun refreshGames(reloadXmb: Boolean): Result<Unit> {
        refreshGamesCalls++
        refreshGamesGate?.await()
        return Result.success(Unit)
    }
    override suspend fun getGames(forceRefresh: Boolean): Result<List<GameItem>> {
        getGamesCalls++
        gamesResponder?.let { return it(forceRefresh) }
        if (forceRefresh) {
            getGamesForceRefreshCalls++
            gamesAfterRefresh?.let { _cachedGames.value = it }
        }
        return Result.success(_cachedGames.value)
    }
    override suspend fun getXmbGames(forceRefresh: Boolean): Result<List<GameItem>> {
        if (forceRefresh) getXmbForceRefreshCalls++
        return Result.success(_cachedXmbGames.value)
    }
    override suspend fun launchXmbGame(titleId: String): Result<Unit> {
        launchXmbCalls++
        return Result.success(Unit)
    }
    override suspend fun restart() = Result.success(Unit)
    override suspend fun shutdown() = Result.success(Unit)
    override suspend fun reloadXmb() = Result.success(Unit)
    override suspend fun enableAdmin(profile: Ps3Profile) = Result.success(Unit)
    override suspend fun disableAdmin(): Result<Unit> {
        disableAdminCalls++
        return Result.success(Unit)
    }
    override suspend fun toggleFullLiteEdition(): Result<Unit> {
        toggleEditionCalls++
        return Result.success(Unit)
    }
    override suspend fun getPluginSettings(): Result<WebmanPluginSettings> {
        getPluginSettingsCalls++
        return pluginSettingsResponder()
    }
    override suspend fun updatePluginSetting(offset: Int, value: Int) = Result.success(WebmanPluginSettings())
    override suspend fun getDeviceName(profile: Ps3Profile): String? = null
    override suspend fun listPackages(source: PackageSource) =
        Result.success(packagesBySource[source]?.toList().orEmpty())
    override suspend fun installPackage(path: String, deleteAfter: Boolean, conditional: Boolean) = Result.success("ok")
    override suspend fun installPackageVerified(path: String, deleteAfter: Boolean, conditional: Boolean) =
        installVerifiedResponder(path, deleteAfter, conditional)
    override suspend fun installPackageFromUrl(url: String): Result<String> {
        installPackageFromUrlCalls++
        return Result.success("ok")
    }
    override suspend fun installPackagesInDirectory(dirPath: String, deleteAfter: Boolean) = Result.success("ok")
    override suspend fun downloadRemoteFile(url: String, targetDir: String?) = Result.success("ok")
    override suspend fun deletePackage(path: String) = Result.success(Unit)
    override suspend fun deletePackageVerified(path: String) = deleteVerifiedResponder(path)
    override suspend fun listStorageRoots() = Result.success(emptyList<StorageRoot>())
    override suspend fun listDirectory(path: String) = Result.success(emptyList<FileEntry>())
    override suspend fun createDirectory(parentPath: String, name: String) = Result.success(Unit)
    override suspend fun createDefaultIsoFolders() = Result.success(Unit)
    override suspend fun ripDiscToHdd(dstDir: String) = Result.success(Unit)
    override suspend fun readTextFile(path: String) = Result.success("")
    override suspend fun saveTextFile(path: String, content: String) = Result.success(Unit)
    override suspend fun searchFilesRecursive(dirPath: String, query: String) = Result.success(emptyList<FileEntry>())
    override suspend fun loadSprxFile(path: String) = Result.success("Plugin carregado")
    override suspend fun renameEntry(srcPath: String, newName: String) = Result.success(Unit)
    override suspend fun deleteEntry(path: String) = Result.success(Unit)
    override suspend fun chmodEntry(path: String, octalMode: String?) = Result.success(Unit)
    override suspend fun getFolderSize(path: String) = Result.success("0 B")
    override suspend fun copyEntry(srcPath: String, dstPath: String, overwrite: Boolean) = Result.success(Unit)
    override suspend fun moveEntry(srcPath: String, dstPath: String) = Result.success(Unit)
    override suspend fun zipFolder(srcDir: String, dstZipPath: String?) = Result.success("/out.zip")
    override suspend fun unzipEntry(zipPath: String, dstDir: String?) = Result.success("Extraído")
    override suspend fun calculateMd5(path: String) = Result.success("MD5: 0000")
    override suspend fun viewParamSfo(path: String) = Result.success("TITLE: Game")
    override suspend fun abortFileCopy() = Result.success(Unit)
    override suspend fun ensureFtpRunning(profile: Ps3Profile?) = Result.success(true)
    override suspend fun sendVpad(buttonsRaw: String): Result<Unit> {
        lastVpadSent = buttonsRaw
        return Result.success(Unit)
    }
    override suspend fun sendCombo(buttonsRaw: String) = Result.success(Unit)
    override suspend fun getFpsCounterEnabled(): Result<Boolean?> {
        getFpsCalls++
        return Result.success(false)
    }
    override suspend fun toggleFpsCounter() = Result.success(Unit)
    override suspend fun openVshMenu() = Result.success(Unit)
    override suspend fun openSlaunch(): Result<Unit> {
        openSlaunchCalls++
        return Result.success(Unit)
    }
    override suspend fun showInfoPopupOnTv() = Result.success(Unit)
    override suspend fun setPersistentInfoPopup(enabled: Boolean) = Result.success(Unit)
    override suspend fun showWebmanVersionOnTv() = Result.success(Unit)
    override suspend fun sendCustomTvMessage(message: String, icon: Int?, sound: Int?, bottomBar: Boolean): Result<Unit> {
        lastTvMessage = message
        return Result.success(Unit)
    }
    override suspend fun showOverlayMessage(text: String) = Result.success(Unit)
    override suspend fun hideOverlayMessage() = Result.success(Unit)
    override suspend fun openConsoleBrowser(url: String, useWebkit: Boolean) = Result.success(Unit)
    override suspend fun runXmbShortcut(endpoint: String) = Result.success(Unit)
    override suspend fun getSysBgmEnabled() = Result.success(true)
    override suspend fun setSysBgm(enable: Boolean?) = Result.success(enable ?: true)
    override suspend fun captureXmbScreenshot(fast: Boolean) = Result.success(ByteArray(64))
    override suspend fun enableIngameScreenshot() = Result.success(Unit)
    override suspend fun toggleVideoRecording() = Result.success("Gravação de vídeo iniciada no console.")
    override suspend fun toggleVideoRecordingWithPreset(presetQuery: String?) =
        Result.success("Gravação configurada ($presetQuery).")
    override suspend fun exitRunningGame() = Result.success(Unit)
    override suspend fun reloadRunningGame() = Result.success(Unit)
    override suspend fun setRsxPaused(paused: Boolean) = Result.success(Unit)
    override suspend fun getRsxClocks() = Result.success(RsxClockState(500, 650, 650, true))
    override suspend fun setRsxClocks(coreMhz: Int?, vramMhz: Int?, vram2Mhz: Int?) =
        Result.success(RsxClockState(coreMhz ?: 500, vramMhz ?: 650, vram2Mhz ?: (vramMhz ?: 650), true))
    override suspend fun getThermalChart() =
        Result.success(listOf(ThermalChartPoint("12:00", 60, 62, 35)))
    override suspend fun getDevBlindEnabled() = Result.success(false)
    override suspend fun setDevBlind(enabled: Boolean) = Result.success(Unit)
    override suspend fun restartWithMode(mode: WebmanEndpoints.RestartMode) = Result.success(Unit)
    override suspend fun shutdownConsole(powerOff: Boolean) = Result.success(Unit)
    override suspend fun fixClock(): Result<Unit> {
        fixClockCalls++
        return Result.success(Unit)
    }
    override suspend fun getConsoleDiagnostics(): Result<ConsoleDiagnostics> {
        getDiagnosticsCalls++
        return Result.success(ConsoleDiagnostics("2.70", "BD OK", "2026-12-08 00:00:00"))
    }
    override suspend fun lookupErrorCode(code: String) = Result.success("Sem erro")
    override suspend fun clearHistory() = Result.success(Unit)
    override suspend fun clearWmtmpCache() = Result.success(Unit)
    override suspend fun resetWebmanConfig() = Result.success(Unit)
    override suspend fun rebuildDatabase() = Result.success(Unit)
    override suspend fun enterRecoveryMode() = Result.success(Unit)
    override suspend fun getNoBdEnabled() = Result.success(false)
    override suspend fun toggleNoBdPatch() = Result.success("ok")
    override suspend fun listNetworkSources() = Result.success(emptyList<StorageRoot>())
    override suspend fun mountNetworkSource(netPath: String) = Result.success(Unit)
    override suspend fun getNetworkServicesStatus() = Result.success(emptyList<NetworkServiceStatus>())
    override suspend fun setNetworkService(serviceId: String, start: Boolean) = Result.success(start)
    override suspend fun resetNetworkService(serviceId: String) = Result.success(true)
    override suspend fun setBlockServers(block: Boolean) = Result.success(Unit)
    override suspend fun setSyscallsDisabled(disable: Boolean) = Result.success(Unit)
    override suspend fun remapPath(src: String, dst: String) = Result.success(Unit)
    override suspend fun unmapPath(src: String) = Result.success(Unit)
    override suspend fun unmapUsb000All() = Result.success(Unit)
    override suspend fun getExtgdEnabled() = Result.success(false)
    override suspend fun toggleExtgd(enable: Boolean?) = Result.success(Unit)
    override suspend fun fixMountedGame(path: String) = Result.success("ok")
    override suspend fun scanPrepNtfs(): Result<String> {
        scanPrepNtfsCalls++
        return Result.success("NTFS OK")
    }
    override suspend fun setUnlockHdd(enable: Boolean) = Result.success("ok")
    override suspend fun getUpdatesCatalog() = Result.success(emptyList<CatalogNode>())
    override suspend fun checkPackageAvailability(url: String) = availabilityResponder(url)
    override suspend fun unloadWebman() = Result.success(Unit)
    override suspend fun uninstallWebman() = Result.success(Unit)
    override suspend fun triggerBuzzer(soundId: Int) = Result.success(Unit)
    override suspend fun setLed(color: Int, mode: Int) = Result.success(Unit)
    override suspend fun mapFolderMapi(src: String, dst: String) = Result.success(Unit)
    override suspend fun unmapFolderMapi(src: String) = Result.success(Unit)
    override suspend fun getRunningProcesses() = Result.success(emptyList<Ps3ProcessInfo>())
    override suspend fun getVshPlugins() = Result.success(
        listOf(VshPluginSlot(1, "webftp_server", "/dev_hdd0/plugins/webftp_server.sprx", true)),
    )
    override suspend fun loadVshPlugin(slot: Int, prxPath: String) = Result.success(emptyList<VshPluginSlot>())
    override suspend fun unloadVshPlugin(slot: Int) = Result.success(emptyList<VshPluginSlot>())
    override suspend fun saveVshPluginsBootFile(slotType: Int) = Result.success("boot_plugins salvo")
    override suspend fun getSyscallsState() = Result.success(
        SyscallsState(listOf(SyscallEntry(6, "LV2 Peek", true)), syscall8Mode = 0, cobraDisableSupported = true),
    )
    override suspend fun applySyscalls(disabledCodes: List<Int>, enableAll: Boolean, disableAll: Boolean) = Result.success(
        SyscallsState(
            listOf(SyscallEntry(6, "LV2 Peek", enableAll || (!disableAll && 6 !in disabledCodes))),
            syscall8Mode = if (disableAll) 3 else 0,
            cobraDisableSupported = true,
        ),
    )
    override suspend fun setSyscall8Mode(mode: Int) = Result.success(
        SyscallsState(listOf(SyscallEntry(6, "LV2 Peek", true)), syscall8Mode = mode, cobraDisableSupported = true),
    )
    override suspend fun getIdpsPsid() = Result.success("000000010082000B" to "0000000000000000")
    override suspend fun setIdpsPsid(idps1: String?, idps2: String?, psid1: String?, psid2: String?) = Result.success(
        ((idps1 ?: "00000001") + (idps2 ?: "0082000B")) to ((psid1 ?: "00000000") + (psid2 ?: "00000000")),
    )
    override suspend fun getProcessModules(pidHex: String) = Result.success(
        listOf(ProcessModuleInfo(1, "0x01", "vsh_module.sprx", "/dev_hdd0/vsh_module.sprx", false)),
    )
    override suspend fun loadProcessModule(pidHex: String, slot: Int, prxPath: String) = Result.success(
        listOf(ProcessModuleInfo(slot, "0x0$slot", prxPath.substringAfterLast('/'), prxPath, false)),
    )
    override suspend fun unloadProcessModule(pidHex: String, moduleSlotHex: String, sysFlag: Int) =
        Result.success(emptyList<ProcessModuleInfo>())
    override suspend fun getArtemisState() = Result.success(ArtemisState(running = true, attached = false))
    override suspend fun artemisAttach() = Result.success(ArtemisState(running = true, attached = true))
    override suspend fun artemisDetach() = Result.success(ArtemisState(running = true, attached = false))
    override suspend fun artemisSaveCodes(path: String, code: String) =
        Result.success(ArtemisState(running = true, attached = false, codelistPath = path, codelistText = code))
    override suspend fun getFullSetupForm(): Result<SetupFormState> {
        getFullSetupFormCalls++
        return fullSetupFormResponder()
    }
    override suspend fun saveFullSetupForm(original: SetupFormState, updated: SetupFormState) =
        Result.success(updated to SetupSaveImpact.IMMEDIATE)
    override suspend fun saveIgnoreList(content: String) = Result.success(Unit)
    override suspend fun saveCustomCombo(command: String) = Result.success(Unit)
}
