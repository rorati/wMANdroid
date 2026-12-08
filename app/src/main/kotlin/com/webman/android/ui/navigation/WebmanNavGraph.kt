package com.webman.android.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.webman.android.MainActivity
import com.webman.android.R
import com.webman.android.di.AppContainer
import com.webman.android.model.AppPreferences
import com.webman.android.model.Ps3Profile
import com.webman.android.service.ConsoleMonitorService
import com.webman.android.ui.components.ConsoleSwitcherSheet
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.WmandroidOpeningSplash
import com.webman.android.ui.components.TopSnackbarHost
import com.webman.android.ui.screens.connect.ConnectScreen
import com.webman.android.ui.screens.connect.ConnectViewModel
import com.webman.android.ui.screens.dashboard.DashboardScreen
import com.webman.android.ui.screens.dashboard.DashboardViewModel
import com.webman.android.ui.screens.device.DeviceScreen
import com.webman.android.ui.screens.device.DeviceViewModel
import com.webman.android.ui.screens.device.OverclockScreen
import com.webman.android.ui.screens.device.ThermalChartScreen
import com.webman.android.ui.screens.files.FilesScreen
import com.webman.android.ui.screens.files.FilesViewModel
import com.webman.android.ui.screens.files.TextEditorScreen
import com.webman.android.ui.screens.files.TransfersScreen
import com.webman.android.ui.screens.functions.DisplayControlScreen
import com.webman.android.ui.screens.functions.FunctionsScreen
import com.webman.android.ui.screens.functions.FunctionsViewModel
import com.webman.android.ui.screens.functions.NetworkContentScreen
import com.webman.android.ui.screens.functions.Ps3MapiScreen
import com.webman.android.ui.screens.functions.UpdatesCatalogScreen
import com.webman.android.ui.screens.functions.VpadScreen
import com.webman.android.ui.screens.functions.WebmanHelpScreen
import com.webman.android.ui.screens.library.LibraryScreen
import com.webman.android.ui.screens.library.LibraryViewModel
import com.webman.android.ui.screens.onboarding.OnboardingScreen
import com.webman.android.ui.screens.packages.PackageManagerScreen
import com.webman.android.ui.screens.packages.PackageManagerViewModel
import com.webman.android.ui.screens.settings.AboutScreen
import com.webman.android.ui.screens.settings.AppSettingsScreen
import com.webman.android.ui.screens.settings.AppSettingsViewModel
import com.webman.android.ui.screens.settings.CustomizeDashboardScreen
import com.webman.android.ui.screens.settings.WebmanSettingsScreen
import com.webman.android.ui.screens.settings.WebmanSettingsViewModel
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Cinco abas principais na ordem exata da barra inferior. */
enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports),
    FUNCTIONS("functions", R.string.nav_functions, Icons.Rounded.Apps, Icons.Outlined.Apps),
    FILES("files", R.string.nav_files, Icons.Rounded.Folder, Icons.Outlined.Folder),
    WEBMAN("webman", R.string.nav_webman, Icons.Rounded.Tune, Icons.Outlined.Tune),
}

private const val ROUTE_DEVICE_DETAILS = "device/details"
private const val ROUTE_DEVICE_OVERCLOCK = "device/overclock"
private const val ROUTE_DEVICE_THERMAL_CHART = "device/thermal_chart"
private const val ROUTE_PACKAGES = "packages"
private const val ROUTE_FUNCTIONS_VPAD = "functions/vpad"
private const val ROUTE_FUNCTIONS_DISPLAY = "functions/display"
private const val ROUTE_FUNCTIONS_NETWORK = "functions/network"
private const val ROUTE_FUNCTIONS_UPDATES = "functions/updates"
private const val ROUTE_FUNCTIONS_HELP = "functions/help"
private const val ROUTE_FUNCTIONS_PS3MAPI = "functions/ps3mapi"
private const val ROUTE_FILES_TRANSFERS = "files/transfers"
private const val ROUTE_FILES_TEXT_EDITOR = "files/text_editor"
private const val ROUTE_APP_SETTINGS = "settings/app"
private const val ROUTE_CUSTOMIZE_DASHBOARD = "settings/customize_dashboard"
private const val ROUTE_ABOUT = "settings/about"

private sealed interface ConnectTarget {
    data object New : ConnectTarget
    data class Edit(val profile: Ps3Profile) : ConnectTarget
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun WebmanNavGraph(
    container: AppContainer,
    activity: Activity,
    requestedSection: String? = null,
    onConsumeRequestedSection: () -> Unit = {},
) {
    val windowSizeClass = calculateWindowSizeClass(activity)
    val useRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val context = LocalContext.current

    val prefsFlow = remember(container) {
        container.consolePreferences.preferences.map<AppPreferences, AppPreferences?> { it }
    }
    val prefs by prefsFlow.collectAsStateWithLifecycle(initialValue = null)
    val current = prefs ?: run {
        LoadingRoot()
        return
    }

    var appliedStartupConsole by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(current.startupConsoleId, current.consoles.size) {
        if (!appliedStartupConsole) {
            appliedStartupConsole = true
            val startupId = current.startupConsoleId
            if (!startupId.isNullOrBlank() &&
                current.consoles.any { it.id == startupId } &&
                startupId != current.activeConsoleId
            ) {
                container.consolePreferences.setActiveConsole(startupId)
            }
        }
    }

    val activeConsole = current.activeConsole

    LaunchedEffect(
        current.backgroundNotificationEnabled,
        current.overheatNotificationEnabled,
        activeConsole?.id,
        current.onboardingCompleted,
    ) {
        ConsoleMonitorService.sync(
            context = context,
            shouldRun = (current.backgroundNotificationEnabled || current.overheatNotificationEnabled) &&
                activeConsole != null &&
                (current.onboardingCompleted || current.consoles.isNotEmpty()),
        )
    }

    var connectTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var lastConnectTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    if (connectTargetKey != null) {
        lastConnectTargetKey = connectTargetKey
    }
    fun resolveConnectTarget(key: String?): ConnectTarget? = when {
        key == "NEW" -> ConnectTarget.New
        key?.startsWith("EDIT:") == true -> {
            val id = key.removePrefix("EDIT:")
            current.consoles.firstOrNull { it.id == id }?.let { ConnectTarget.Edit(it) }
        }
        else -> null
    }
    val isConnectOpen = resolveConnectTarget(connectTargetKey) != null
    val lastConnectTarget = resolveConnectTarget(lastConnectTargetKey)
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var showOnboardingReplay by rememberSaveable { mutableStateOf(false) }
    var scrollToTemperaturesToken by remember { mutableIntStateOf(0) }
    var connectSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    val showOnboarding = showOnboardingReplay || (current.consoles.isEmpty() && !current.onboardingCompleted)

    // Cold-launch splash flag (once per process)
    var showSplash by rememberSaveable { mutableStateOf(!container.hasPlayedOpeningAnimation) }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = showOnboarding,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    } else {
                        (fadeIn(tween(260, easing = WebmanMotion.EmphasizedDecelerate)) +
                            scaleIn(initialScale = 0.98f, animationSpec = tween(260, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                            fadeOut(tween(180, easing = WebmanMotion.EmphasizedAccelerate))
                    }
                },
                label = "onboardingTransition",
            ) { isOnboarding ->
                if (isOnboarding) {
                    OnboardingScreen(
                        hasSavedConsole = current.consoles.isNotEmpty(),
                        onAddConsole = { connectTargetKey = "NEW" },
                        onFinish = {
                            scope.launch {
                                container.consolePreferences.setOnboardingCompleted(true)
                            }
                            showOnboardingReplay = false
                        },
                    )
                } else {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route
                    val showTopLevelNav = currentRoute == null || TopDestination.entries.any { it.route == currentRoute }

                    LaunchedEffect(requestedSection) {
                        if (requestedSection == MainActivity.SECTION_TEMPERATURES) {
                            navController.navigateToTab(TopDestination.HOME)
                            scrollToTemperaturesToken++
                            onConsumeRequestedSection()
                        }
                    }

                    val openSwitcher: () -> Unit = { showSwitcher = true }
                    val openAppSettings: () -> Unit = {
                        navController.navigate(ROUTE_APP_SETTINGS) { launchSingleTop = true }
                    }
                    // My Games card opens Library; avoid invalid dashboardVm reference here
                    val editActiveConsole: () -> Unit = {
                        activeConsole?.let { connectTargetKey = "EDIT:${it.id}" }
                    }

                    if (useRail) {
                        Row(Modifier.fillMaxSize()) {
                            if (showTopLevelNav) {
                                WebmanRail(navController)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                                    .consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                WebmanNavHost(
                                    navController = navController,
                                    container = container,
                                    scrollToTemperaturesToken = scrollToTemperaturesToken,
                                    connectSessionNonce = connectSessionNonce,
                                    onOpenSwitcher = openSwitcher,
                                    onOpenAppSettings = openAppSettings,
                                    onEditActiveConsole = editActiveConsole,
                                    onReplayOnboarding = {
                                        navController.popBackStack(TopDestination.HOME.route, inclusive = false)
                                        showOnboardingReplay = true
                                    },
                                    modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                                )
                            }
                        }
                    } else {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (showTopLevelNav) {
                                    WebmanBottomBar(navController)
                                }
                            },
                        ) { padding: PaddingValues ->
                            WebmanNavHost(
                                navController = navController,
                                container = container,
                                scrollToTemperaturesToken = scrollToTemperaturesToken,
                                connectSessionNonce = connectSessionNonce,
                                onOpenSwitcher = openSwitcher,
                                onOpenAppSettings = openAppSettings,
                                onEditActiveConsole = editActiveConsole,
                                onReplayOnboarding = {
                                    navController.popBackStack(TopDestination.HOME.route, inclusive = false)
                                    showOnboardingReplay = true
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                                    .consumeWindowInsets(padding),
                            )
                        }
                    }
                }
            }

            // Overlay de adição/edição sobre o fluxo atual
            AnimatedVisibility(
                visible = isConnectOpen,
                enter = if (reducedMotion) {
                    fadeIn(tween(80))
                } else {
                    slideInVertically(
                        animationSpec = tween(320, easing = WebmanMotion.EmphasizedDecelerate),
                        initialOffsetY = { it / 6 },
                    ) + fadeIn(tween(240, easing = WebmanMotion.EmphasizedDecelerate))
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(80))
                } else {
                    slideOutVertically(
                        animationSpec = tween(220, easing = WebmanMotion.EmphasizedAccelerate),
                        targetOffsetY = { it / 8 },
                    ) + fadeOut(tween(180, easing = WebmanMotion.EmphasizedAccelerate))
                },
            ) {
                lastConnectTarget?.let { target ->
                    val editing = (target as? ConnectTarget.Edit)?.profile
                    val connectVm: ConnectViewModel = viewModel(
                        key = "connect-" + (editing?.id ?: "new"),
                        factory = ConnectViewModel.Factory(
                            repository = container.webmanRepository,
                            consolePreferences = container.consolePreferences,
                            editingProfile = editing,
                        ),
                    )
                    BackHandler(enabled = isConnectOpen) { connectTargetKey = null }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        ConnectScreen(
                            viewModel = connectVm,
                            onConnected = {
                                connectTargetKey = null
                                connectSessionNonce++
                            },
                            onCancel = { connectTargetKey = null },
                        )
                    }
                }
            }

            // Splash de abertura (uma vez por cold launch)
            WmandroidOpeningSplash(
                visible = showSplash,
                onFinished = {
                    container.hasPlayedOpeningAnimation = true
                    showSplash = false
                },
            )

            // Snackbar global sempre no topo acima de tudo (inclusive top bar, overlays e onboarding)
            TopSnackbarHost(hostState = snackbarHostState)
        }
    }

    if (showSwitcher) {
        ConsoleSwitcherSheet(
            consoles = current.consoles,
            activeConsoleId = activeConsole?.id,
            onSelect = { profile ->
                scope.launch { container.consolePreferences.setActiveConsole(profile.id) }
                connectSessionNonce++
                showSwitcher = false
            },
            onAddNew = {
                showSwitcher = false
                connectTargetKey = "NEW"
            },
            onEdit = { profile ->
                showSwitcher = false
                connectTargetKey = "EDIT:${profile.id}"
            },
            onDelete = { profile ->
                scope.launch { container.consolePreferences.removeConsole(profile.id) }
            },
            onDismiss = { showSwitcher = false },
        )
    }
}

@Composable
private fun WebmanNavHost(
    navController: NavHostController,
    container: AppContainer,
    scrollToTemperaturesToken: Int,
    connectSessionNonce: Int,
    onOpenSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onEditActiveConsole: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // ViewModels compartilhados entre todas as abas para sincronizar reconexão global
    val dashboardVm: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(container.webmanRepository, container.consolePreferences),
    )
    val libraryVm: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(container.webmanRepository, container.consolePreferences),
    )
    val functionsVm: FunctionsViewModel = viewModel(
        factory = FunctionsViewModel.Factory(container.webmanRepository),
    )
    val filesVm: FilesViewModel = viewModel(
        factory = FilesViewModel.Factory(
            repository = container.webmanRepository,
            consolePreferences = container.consolePreferences,
            transferManager = container.transferManager,
        ),
    )
    val webmanSettingsVm: WebmanSettingsViewModel = viewModel(
        factory = WebmanSettingsViewModel.Factory(container.webmanRepository),
    )
    val appSettingsVm: AppSettingsViewModel = viewModel(
        factory = AppSettingsViewModel.Factory(
            consolePreferences = container.consolePreferences,
            repository = container.webmanRepository,
            readCoverCacheSizeBytes = container::coverCacheSizeBytes,
            performClearCoverCache = container::clearCoverCache,
        ),
    )
    val appSettingsUi by appSettingsVm.uiState.collectAsStateWithLifecycle()
    val deviceVm: DeviceViewModel = viewModel(
        factory = DeviceViewModel.Factory(container.webmanRepository),
    )

    var lastHandledSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(connectSessionNonce) {
        if (connectSessionNonce > 0 && connectSessionNonce != lastHandledSessionNonce) {
            lastHandledSessionNonce = connectSessionNonce
            dashboardVm.refresh()
            when (navController.currentBackStackEntry?.destination?.route) {
                TopDestination.LIBRARY.route -> libraryVm.loadGames(forceRefresh = true)
                TopDestination.FUNCTIONS.route -> functionsVm.refreshFunctionStates()
                TopDestination.FILES.route -> filesVm.refreshCurrent()
                TopDestination.WEBMAN.route -> webmanSettingsVm.refresh()
                ROUTE_DEVICE_DETAILS -> deviceVm.refreshStatus()
            }
        }
    }

    val openConsoleFileInEditor: (String) -> Unit = { path ->
        filesVm.openTextFile(path)
        navController.navigate(ROUTE_FILES_TEXT_EDITOR) { launchSingleTop = true }
    }

    val reducedMotion = rememberReducedMotion()
    NavHost(
        navController = navController,
        startDestination = TopDestination.HOME.route,
        modifier = modifier,
        enterTransition = {
            if (initialState.destination.route.isTopLevelRoute() && targetState.destination.route.isTopLevelRoute()) {
                WebmanMotion.tabEnterTransition(reducedMotion)
            } else {
                WebmanMotion.detailEnterTransition(reducedMotion)
            }
        },
        exitTransition = {
            if (initialState.destination.route.isTopLevelRoute() && targetState.destination.route.isTopLevelRoute()) {
                WebmanMotion.tabExitTransition(reducedMotion)
            } else {
                WebmanMotion.detailExitTransition(reducedMotion)
            }
        },
        popEnterTransition = {
            if (initialState.destination.route.isTopLevelRoute() && targetState.destination.route.isTopLevelRoute()) {
                WebmanMotion.tabEnterTransition(reducedMotion)
            } else {
                WebmanMotion.detailPopEnterTransition(reducedMotion)
            }
        },
        popExitTransition = {
            if (initialState.destination.route.isTopLevelRoute() && targetState.destination.route.isTopLevelRoute()) {
                WebmanMotion.tabExitTransition(reducedMotion)
            } else {
                WebmanMotion.detailPopExitTransition(reducedMotion)
            }
        },
    ) {
        composable(TopDestination.HOME.route) {
            DashboardScreen(
                viewModel = dashboardVm,
                hasAnimatedTitle = container.hasAnimatedHomeTitle,
                onTitleAnimated = { container.hasAnimatedHomeTitle = true },
                scrollToTemperaturesToken = scrollToTemperaturesToken,
                onOpenLibrary = { navController.navigateToTab(TopDestination.LIBRARY) },
                onOpenDeviceDetails = { navController.navigate(ROUTE_DEVICE_DETAILS) { launchSingleTop = true } },
                onOpenPackageManager = { navController.navigate(ROUTE_PACKAGES) { launchSingleTop = true } },
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
                onOpenOverclock = { navController.navigate(ROUTE_DEVICE_OVERCLOCK) { launchSingleTop = true } },
                onOpenThermalChart = { navController.navigate(ROUTE_DEVICE_THERMAL_CHART) { launchSingleTop = true } },
                onOpenMyGames = { navController.navigateToTab(TopDestination.LIBRARY) },
                showHomePowerButtons = appSettingsUi.showHomePowerButtons,
            )
        }

        composable(ROUTE_DEVICE_DETAILS) {
            DeviceScreen(
                viewModel = deviceVm,
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
                onOpenOverclock = { navController.navigate(ROUTE_DEVICE_OVERCLOCK) { launchSingleTop = true } },
                onOpenThermalChart = { navController.navigate(ROUTE_DEVICE_THERMAL_CHART) { launchSingleTop = true } },
                onNavigateBack = { navController.safePopBackStack() },
            )
        }

        composable(ROUTE_DEVICE_OVERCLOCK) {
            OverclockScreen(
                viewModel = deviceVm,
                onNavigateBack = { navController.safePopBackStack() },
            )
        }

        composable(ROUTE_DEVICE_THERMAL_CHART) {
            ThermalChartScreen(
                viewModel = deviceVm,
                onNavigateBack = { navController.safePopBackStack() },
            )
        }

        composable(ROUTE_PACKAGES) {
            val vm: PackageManagerViewModel = viewModel(
                factory = PackageManagerViewModel.Factory(container.webmanRepository, container.localPkgHttpServer),
            )
            PackageManagerScreen(
                viewModel = vm,
                onNavigateBack = { navController.safePopBackStack() },
            )
        }

        composable(TopDestination.LIBRARY.route) {
            LibraryScreen(
                viewModel = libraryVm,
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
            )
        }

        composable(TopDestination.FUNCTIONS.route) {
            FunctionsScreen(
                viewModel = functionsVm,
                onOpenVpad = { navController.navigate(ROUTE_FUNCTIONS_VPAD) { launchSingleTop = true } },
                onOpenDisplayControl = { navController.navigate(ROUTE_FUNCTIONS_DISPLAY) { launchSingleTop = true } },
                onOpenNetworkContent = { navController.navigate(ROUTE_FUNCTIONS_NETWORK) { launchSingleTop = true } },
                onOpenUpdates = { navController.navigate(ROUTE_FUNCTIONS_UPDATES) { launchSingleTop = true } },
                onOpenHelp = { navController.navigate(ROUTE_FUNCTIONS_HELP) { launchSingleTop = true } },
                onOpenPs3Mapi = { navController.navigate(ROUTE_FUNCTIONS_PS3MAPI) { launchSingleTop = true } },
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
                onEditConsoleFile = openConsoleFileInEditor,
            )
        }

        composable(ROUTE_FUNCTIONS_VPAD) {
            VpadScreen(viewModel = functionsVm, onNavigateBack = { navController.safePopBackStack() })
        }
        composable(ROUTE_FUNCTIONS_DISPLAY) {
            DisplayControlScreen(viewModel = functionsVm, onNavigateBack = { navController.safePopBackStack() })
        }
        composable(ROUTE_FUNCTIONS_NETWORK) {
            NetworkContentScreen(viewModel = functionsVm, onNavigateBack = { navController.safePopBackStack() })
        }
        composable(ROUTE_FUNCTIONS_UPDATES) {
            UpdatesCatalogScreen(viewModel = functionsVm, onNavigateBack = { navController.safePopBackStack() })
        }
        composable(ROUTE_FUNCTIONS_HELP) {
            WebmanHelpScreen(onNavigateBack = { navController.safePopBackStack() })
        }
        composable(ROUTE_FUNCTIONS_PS3MAPI) {
            Ps3MapiScreen(viewModel = functionsVm, onNavigateBack = { navController.safePopBackStack() })
        }

        composable(TopDestination.FILES.route) {
            FilesScreen(
                viewModel = filesVm,
                onOpenTransfers = { navController.navigate(ROUTE_FILES_TRANSFERS) { launchSingleTop = true } },
                onOpenTextEditor = { navController.navigate(ROUTE_FILES_TEXT_EDITOR) { launchSingleTop = true } },
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
            )
        }

        composable(ROUTE_FILES_TRANSFERS) {
            TransfersScreen(viewModel = filesVm, onNavigateBack = { navController.safePopBackStack() })
        }

        composable(ROUTE_FILES_TEXT_EDITOR) {
            TextEditorScreen(viewModel = filesVm, onNavigateBack = { navController.safePopBackStack() })
        }

        composable(TopDestination.WEBMAN.route) {
            WebmanSettingsScreen(
                viewModel = webmanSettingsVm,
                onEditActiveConsole = onEditActiveConsole,
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAppSettings = onOpenAppSettings,
                onEditConsoleFile = openConsoleFileInEditor,
            )
        }

        composable(ROUTE_APP_SETTINGS) {
            AppSettingsScreen(
                viewModel = appSettingsVm,
                onNavigateBack = { navController.safePopBackStack() },
                onOpenCustomizeDashboard = { navController.navigate(ROUTE_CUSTOMIZE_DASHBOARD) { launchSingleTop = true } },
                onOpenConsoleSwitcher = onOpenSwitcher,
                onOpenAbout = { navController.navigate(ROUTE_ABOUT) { launchSingleTop = true } },
            )
        }

        composable(ROUTE_CUSTOMIZE_DASHBOARD) {
            CustomizeDashboardScreen(
                viewModel = appSettingsVm,
                onNavigateBack = { navController.safePopBackStack() },
            )
        }

        composable(ROUTE_ABOUT) {
            AboutScreen(
                onNavigateBack = { navController.safePopBackStack() },
                onReplayOnboarding = onReplayOnboarding,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WebmanBottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val reducedMotion = rememberReducedMotion()
    NavigationBar {
        TopDestination.entries.forEach { tab ->
            val selected = destination?.hierarchy?.any { it.route == tab.route } == true
            val iconScale by animateFloatAsState(
                targetValue = if (selected && !reducedMotion) 1.08f else 1f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "bottomNavScale",
            )
            NavigationBarItem(
                selected = selected,
                onClick = { navController.navigateToTab(tab) },
                icon = {
                    Box(modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }) {
                        Crossfade(
                            targetState = selected,
                            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
                            label = "bottomNavIcon",
                        ) { isSel ->
                            Icon(if (isSel) tab.selectedIcon else tab.unselectedIcon, contentDescription = null)
                        }
                    }
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WebmanRail(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val reducedMotion = rememberReducedMotion()
    NavigationRail {
        TopDestination.entries.forEach { tab ->
            val selected = destination?.hierarchy?.any { it.route == tab.route } == true
            val iconScale by animateFloatAsState(
                targetValue = if (selected && !reducedMotion) 1.08f else 1f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "railNavScale",
            )
            NavigationRailItem(
                selected = selected,
                onClick = { navController.navigateToTab(tab) },
                icon = {
                    Box(modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }) {
                        Crossfade(
                            targetState = selected,
                            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
                            label = "railNavIcon",
                        ) { isSel ->
                            Icon(if (isSel) tab.selectedIcon else tab.unselectedIcon, contentDescription = null)
                        }
                    }
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

private fun String?.isTopLevelRoute(): Boolean =
    this != null && TopDestination.entries.any { it.route == this }

private fun NavHostController.safePopBackStack() {
    val canPop = previousBackStackEntry != null &&
        currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
    if (canPop) {
        popBackStack()
    }
}

private fun NavHostController.navigateToTab(tab: TopDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingRoot() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(contentAlignment = Alignment.Center) {
            WmandroidLogoLoadingIndicator(size = 64.dp)
        }
    }
}
