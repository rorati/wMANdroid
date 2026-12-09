package com.webman.android.ui.screens.dashboard

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.webman.android.MainActivity
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleBackgroundTask
import com.webman.android.model.DashboardBlockId
import com.webman.android.model.FanMode
import com.webman.android.model.GameItem
import com.webman.android.model.LastMountedGame
import com.webman.android.model.MountedGame
import com.webman.android.model.Ps3Profile
import com.webman.android.model.RemoteOverheatAlert
import com.webman.android.model.SystemMetrics
import com.webman.android.model.SystemStatus
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.ConfirmActionDialog
import com.webman.android.ui.components.ConsoleSelectorChip
import com.webman.android.ui.components.GameCoverImage
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.components.displayLabel
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.rememberConnectionStatusVisual
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.ExpressiveIconContainer
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private const val POLLING_INTERVAL_MS = 5_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    hasAnimatedTitle: Boolean,
    onTitleAnimated: () -> Unit,
    scrollToTemperaturesToken: Int,
    onOpenLibrary: () -> Unit,
    onOpenDeviceDetails: () -> Unit,
    onOpenPackageManager: () -> Unit,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenOverclock: () -> Unit = {},
    onOpenThermalChart: () -> Unit = {},
    onOpenMyGames: () -> Unit = {},
    showHomePowerButtons: Boolean = true,
    pendingPowerAction: String? = null,
    onConsumePendingPowerAction: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    var showRestartDialog by remember { mutableStateOf(false) }
    var showShutdownDialog by remember { mutableStateOf(false) }
    var showRefreshChooser by remember { mutableStateOf(false) }
    var showExitGameDialog by remember { mutableStateOf(false) }
    var showReloadGameDialog by remember { mutableStateOf(false) }
    var selectedXmbApp by remember { mutableStateOf<GameItem?>(null) }
    var lastConsumedScrollToken by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(pendingPowerAction, uiState.connectionState) {
        when {
            pendingPowerAction == MainActivity.POWER_ACTION_SHUTDOWN && uiState.isOnline -> {
                showShutdownDialog = true
                onConsumePendingPowerAction()
            }
            pendingPowerAction == MainActivity.POWER_ACTION_RESTART && uiState.isOnline -> {
                showRestartDialog = true
                onConsumePendingPowerAction()
            }
            (pendingPowerAction == MainActivity.POWER_ACTION_SHUTDOWN ||
                pendingPowerAction == MainActivity.POWER_ACTION_RESTART) &&
                uiState.connectionState is ConnectionState.Offline -> {
                onConsumePendingPowerAction()
                snackbarHostState.showSnackbar(
                    AppLocale.tr(
                        "Console offline para executar esta ação.",
                        "Console offline to perform this action.",
                    ),
                )
            }
        }
    }

    LaunchedEffect(lifecycleOwner, uiState.activeProfile?.id) {
        if (uiState.activeProfile == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(POLLING_INTERVAL_MS)
                viewModel.refresh(silent = true)
            }
        }
    }

    LaunchedEffect(
        scrollToTemperaturesToken,
        uiState.dashboardBlocks,
        uiState.activeProfile,
        uiState.connectionState,
        uiState.displayedStatus,
        uiState.experimentalCarouselEnabled,
        uiState.lastMountedGame,
    ) {
        if (scrollToTemperaturesToken > lastConsumedScrollToken) {
            lastConsumedScrollToken = scrollToTemperaturesToken
            val conn = uiState.connectionState
            val displayed = uiState.displayedStatus
            var headerCount = 0
            if (uiState.activeProfile == null) headerCount++
            if ((conn as? ConnectionState.Online)?.status?.remoteOverheatAlert != null) headerCount++
            if (conn is ConnectionState.Offline) headerCount++
            if (conn is ConnectionState.Connecting && displayed == null) headerCount++
            if (displayed?.activeTask != null) headerCount++

            val emittedBlocks = uiState.dashboardBlocks.filter { block ->
                block.visible && when (block.id) {
                    DashboardBlockId.LAST_GAME -> displayed?.mountedGame == null && uiState.lastMountedGame != null
                    DashboardBlockId.CAROUSEL -> uiState.experimentalCarouselEnabled
                    else -> true
                }
            }
            val tempOffset = emittedBlocks.indexOfFirst { it.id == DashboardBlockId.TEMPERATURES_FAN }
            val targetIndex = if (tempOffset >= 0) headerCount + tempOffset else 0
            listState.animateScrollToItem(targetIndex)
        }
    }

    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    AnimatedWmandroidTitle(
                        alreadyAnimated = hasAnimatedTitle,
                        activeConsoleKey = uiState.activeProfile?.id,
                        onAnimationFinished = onTitleAnimated,
                    )
                },
                actions = {
                    if (showHomePowerButtons) {
                        val topPowerEnabled = uiState.isOnline && !uiState.isActionRunning
                        IconButton(
                            onClick = { showRestartDialog = true },
                            enabled = topPowerEnabled,
                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = AppLocale.tr("Reiniciar console", "Restart console"),
                            )
                        }
                        IconButton(
                            onClick = { showShutdownDialog = true },
                            enabled = topPowerEnabled,
                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = AppLocale.tr("Desligar console", "Shut down console"),
                                tint = if (topPowerEnabled) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                },
                            )
                        }
                    }
                    ConsoleSelectorChip(
                        profile = uiState.activeProfile,
                        connectionState = uiState.connectionState,
                        isReconnecting = uiState.isReconnecting,
                        onClick = onOpenConsoleSwitcher,
                        modifier = Modifier.widthIn(max = 124.dp),
                    )
                    AppSettingsButton(onClick = onOpenAppSettings)
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refresh(silent = false) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val horizontalPadding = if (maxWidth >= 600.dp) {
                    MdSpacing.screenMedium
                } else {
                    MdSpacing.screenCompact
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = MdSpacing.maxContentWidth),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = MdSpacing.sm,
                        bottom = MdSpacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                ) {
                    if (uiState.activeProfile == null) {
                        item(key = "no_console_card") {
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                            NoConsoleDashboardCard(onConnect = onOpenConsoleSwitcher, modifier = itemMod)
                        }
                    }

                    val remoteAlert = (uiState.connectionState as? ConnectionState.Online)?.status?.remoteOverheatAlert
                    if (remoteAlert != null) {
                        item(key = "remote_overheat_banner") {
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                            RemoteOverheatBanner(alert = remoteAlert, modifier = itemMod)
                        }
                    }

                    val conn = uiState.connectionState
                    if (conn is ConnectionState.Offline) {
                        item(key = "offline_reconnect_banner") {
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                            OfflineResumeBanner(
                                reason = conn.reason,
                                lastReadTime = uiState.lastReadFormattedTime,
                                hasPreviousStatus = uiState.displayedStatus != null,
                                isReconnecting = uiState.isRefreshing || uiState.isReconnecting,
                                onReconnect = { viewModel.refresh(silent = false) },
                                modifier = itemMod,
                            )
                        }
                    }

                    if (conn is ConnectionState.Connecting && uiState.displayedStatus == null) {
                        item(key = "connecting") {
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                            ConnectingCard(modifier = itemMod)
                        }
                    }

                    val displayed = uiState.displayedStatus
                    val mountedGame = displayed?.mountedGame
                    val activeTask = displayed?.activeTask

                    if (activeTask != null) {
                        item(key = "active_background_task") {
                            val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                            ActiveBackgroundTaskCard(
                                task = activeTask,
                                actionsEnabled = uiState.isOnline && !uiState.isActionRunning,
                                onAbort = viewModel::abortCopyTask,
                                modifier = itemMod,
                            )
                        }
                    }

                    uiState.dashboardBlocks.filter { it.visible }.forEach { block ->
                        when (block.id) {
                            DashboardBlockId.DEVICE -> {
                                item(key = DashboardBlockId.DEVICE.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    DeviceSummaryRowCard(
                                        profile = uiState.activeProfile,
                                        connectionState = uiState.connectionState,
                                        isReconnecting = uiState.isReconnecting,
                                        onClick = onOpenDeviceDetails,
                                        modifier = itemMod,
                                    )
                                }
                            }

                            DashboardBlockId.MOUNTED_GAME -> {
                                val canInsert = uiState.isOnline && mountedGame == null &&
                                    (displayed?.canInsertDisc == true || displayed?.isXmb == true)
                                item(key = DashboardBlockId.MOUNTED_GAME.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    MountedGameCard(
                                        profile = uiState.activeProfile,
                                        mountedGame = mountedGame,
                                        playTime = displayed?.playTime,
                                        canInsertDisc = canInsert,
                                        actionsEnabled = uiState.isOnline && !uiState.isActionRunning,
                                        onEject = viewModel::ejectMountedOrDisc,
                                        onInsertDisc = viewModel::insertDisc,
                                        onPlay = viewModel::play,
                                        onReloadGame = { showReloadGameDialog = true },
                                        onExitGame = { showExitGameDialog = true },
                                        onOpenLibrary = onOpenLibrary,
                                        modifier = itemMod,
                                    )
                                }
                            }

                            DashboardBlockId.LAST_GAME -> {
                                val lastGame = uiState.lastMountedGame
                                if (mountedGame == null && lastGame != null) {
                                    item(key = DashboardBlockId.LAST_GAME.name) {
                                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                        LastMountedGameCard(
                                            profile = uiState.activeProfile,
                                            lastGame = lastGame,
                                            enabled = uiState.isOnline && !uiState.isActionRunning,
                                            onRemount = viewModel::mountLastGameAgain,
                                            modifier = itemMod,
                                        )
                                    }
                                }
                            }

                            DashboardBlockId.CAROUSEL -> {
                                if (uiState.experimentalCarouselEnabled) {
                                    item(key = DashboardBlockId.CAROUSEL.name) {
                                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                        HomeGamesCarouselCard(
                                            profile = uiState.activeProfile,
                                            games = uiState.carouselGames,
                                            selectedGame = uiState.selectedCarouselGame,
                                            mountedGame = mountedGame,
                                            isLoading = uiState.isLoadingCarouselGames,
                                            actionsEnabled = uiState.isOnline && !uiState.isActionRunning,
                                            showOpenLibraryButton = mountedGame != null,
                                            onSelectGame = viewModel::selectCarouselGame,
                                            onMount = { game -> viewModel.mountCarouselGame(game, autoPlay = false) },
                                            onMountAndPlay = { game -> viewModel.mountCarouselGame(game, autoPlay = true) },
                                            onOpenLibrary = onOpenLibrary,
                                            modifier = itemMod,
                                        )
                                    }
                                }
                            }

                            DashboardBlockId.PACKAGE_MANAGER -> {
                                item(key = DashboardBlockId.PACKAGE_MANAGER.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    PackageManagerEntryCard(
                                        enabled = uiState.activeProfile != null,
                                        onClick = onOpenPackageManager,
                                        modifier = itemMod,
                                    )
                                }
                            }

                            DashboardBlockId.TEMPERATURES_FAN -> {
                                item(key = DashboardBlockId.TEMPERATURES_FAN.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    TemperatureAndFanCard(
                                        status = displayed,
                                        controlsEnabled = uiState.isOnline && !uiState.isFanUpdating,
                                        isUpdating = uiState.isFanUpdating,
                                        onSelectMode = viewModel::setFanMode,
                                        onSetManualFan = viewModel::setManualFan,
                                        onSetDynamicMaxTemp = viewModel::setDynamicMaxTemp,
                                        onStepFan = viewModel::stepFan,
                                        onOpenThermalChart = onOpenThermalChart,
                                        onOpenOverclock = onOpenOverclock,
                                        modifier = itemMod,
                                    )
                                }
                            }

                            DashboardBlockId.STORAGE_MEMORY -> {
                                item(key = DashboardBlockId.STORAGE_MEMORY.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    StorageAndMemoryCard(status = displayed, modifier = itemMod)
                                }
                            }

                            DashboardBlockId.QUICK_ACTIONS -> {
                                item(key = DashboardBlockId.QUICK_ACTIONS.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    QuickActionsCard(
                                        enabled = uiState.isOnline && !uiState.isActionRunning,
                                        isRefreshingGames = uiState.isRefreshingGames,
                                        onRefreshGamesClick = { showRefreshChooser = true },
                                        onRestartClick = { showRestartDialog = true },
                                        onShutdownClick = { showShutdownDialog = true },
                                        modifier = itemMod,
                                    )
                                }
                            }

                            DashboardBlockId.HOME_APPS -> {
                                item(key = DashboardBlockId.HOME_APPS.name) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    HomeAppsCard(
                                        profile = uiState.activeProfile,
                                        xmbGames = uiState.xmbGames,
                                        webmanGamesCount = uiState.webmanGamesCount,
                                        isLoading = uiState.isLoadingHomeApps,
                                        error = uiState.homeAppsError,
                                        isOnline = uiState.isOnline,
                                        actionsEnabled = uiState.isOnline && !uiState.isActionRunning,
                                        onOpenMyGames = onOpenMyGames,
                                        onSelectXmbApp = { selectedXmbApp = it },
                                        onRefresh = { viewModel.loadHomeApps(forceRefresh = true) },
                                        modifier = itemMod,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRefreshChooser) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Atualizar jogos", "Refresh games"),
            message = AppLocale.tr(
                "Escolha como atualizar o catálogo no webMAN MOD:",
                "Choose how to refresh the catalog in webMAN MOD:",
            ),
            confirmLabel = null,
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Refresh,
            onDismiss = { showRefreshChooser = false },
        ) {
            Button(
                onClick = {
                    showRefreshChooser = false
                    viewModel.refreshGames(reloadXmb = true)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(AppLocale.tr("Atualizar jogos e XMB", "Refresh games and XMB"))
            }
            FilledTonalButton(
                onClick = {
                    showRefreshChooser = false
                    viewModel.refreshGames(reloadXmb = false)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(AppLocale.tr("Atualizar somente os jogos", "Refresh games only"))
            }
        }
    }

    if (showExitGameDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Sair do jogo em execução?", "Exit running game?"),
            message = AppLocale.tr(
                "Encerra o jogo ativo no console e retorna ao menu principal. Qualquer progresso não salvo será perdido.",
                "Closes the active game on the console and returns to the main menu. Any unsaved progress will be lost.",
            ),
            confirmLabel = AppLocale.tr("Sair do jogo", "Exit game"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Stop,
            isDestructive = true,
            onConfirm = {
                showExitGameDialog = false
                viewModel.exitRunningGame()
            },
            onDismiss = { showExitGameDialog = false },
        )
    }

    if (showReloadGameDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Recarregar jogo em execução?", "Reload running game?"),
            message = AppLocale.tr(
                "Reinicia imediatamente o título em execução no console. Qualquer progresso não salvo será perdido.",
                "Immediately restarts the title currently running on the console. Any unsaved progress will be lost.",
            ),
            confirmLabel = AppLocale.tr("Recarregar", "Reload"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Refresh,
            onConfirm = {
                showReloadGameDialog = false
                viewModel.reloadRunningGame()
            },
            onDismiss = { showReloadGameDialog = false },
        )
    }

    if (showRestartDialog) {
        ConfirmActionDialog(
            title = AppLocale.tr("Reiniciar console?", "Restart console?"),
            message = AppLocale.tr(
                "O console será reiniciado agora. Certifique-se de salvar seu progresso em qualquer jogo aberto.",
                "The console will restart now. Make sure to save your progress in any open game.",
            ),
            confirmLabel = AppLocale.tr("Reiniciar", "Restart"),
            isDestructive = false,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showRestartDialog = false
                viewModel.restart()
            },
            onDismiss = { showRestartDialog = false },
        )
    }

    if (showShutdownDialog) {
        ConfirmActionDialog(
            title = AppLocale.tr("Desligar console?", "Shut down console?"),
            message = AppLocale.tr(
                "O console será desligado completamente. Para ligá-lo novamente será necessário usar o controle ou o botão físico.",
                "The console will shut down completely. To turn it back on, use the controller or the physical power button.",
            ),
            confirmLabel = AppLocale.tr("Desligar", "Shut down"),
            isDestructive = true,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showShutdownDialog = false
                viewModel.shutdown()
            },
            onDismiss = { showShutdownDialog = false },
        )
    }

    selectedXmbApp?.let { app ->
        WebmanExpressiveDialog(
            title = app.title,
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            onDismiss = { selectedXmbApp = null },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameCoverImage(
                    iconPath = app.iconPath,
                    title = app.title,
                    activeProfile = uiState.activeProfile,
                    shape = MaterialTheme.shapes.medium,
                    platform = app.platform,
                    placeholderIconSize = 36.dp,
                    modifier = Modifier.size(64.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (app.titleId.isNotBlank()) {
                        Text(
                            text = app.titleId,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (app.path.isNotBlank()) {
                        Text(
                            text = app.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val target = app
                    selectedXmbApp = null
                    viewModel.launchXmbApp(target)
                },
                enabled = uiState.isOnline && !uiState.isActionRunning,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Iniciar no console", "Launch on console"))
            }
        }
    }
}

@Composable
private fun AnimatedWmandroidTitle(
    alreadyAnimated: Boolean,
    activeConsoleKey: String?,
    onAnimationFinished: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val shouldAnimateEntrance = !alreadyAnimated && !reducedMotion

    val entranceProgress = remember {
        Animatable(if (shouldAnimateEntrance) 0f else 1f)
    }
    val switchBlurProgress = remember { Animatable(1f) }
    var previousConsoleKey by remember { mutableStateOf(activeConsoleKey) }

    LaunchedEffect(shouldAnimateEntrance) {
        if (shouldAnimateEntrance) {
            delay(150L)
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 900,
                    easing = WebmanMotion.EmphasizedDecelerate,
                ),
            )
            onAnimationFinished()
        } else if (!alreadyAnimated) {
            onAnimationFinished()
        }
    }

    LaunchedEffect(activeConsoleKey, reducedMotion) {
        if (activeConsoleKey != previousConsoleKey) {
            previousConsoleKey = activeConsoleKey
            if (!reducedMotion) {
                switchBlurProgress.snapTo(0f)
                switchBlurProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 450,
                        easing = WebmanMotion.EmphasizedDecelerate,
                    ),
                )
            } else {
                switchBlurProgress.snapTo(1f)
            }
        }
    }

    val p = entranceProgress.value
    val s = switchBlurProgress.value
    val offsetXDp = -32f * (1f - p)
    val blurX = maxOf(18f * (1f - p), 8f * (1f - s))
    val blurY = maxOf(4f * (1f - p), 2f * (1f - s))
    val alphaVal = minOf(0.25f + 0.75f * p, 0.55f + 0.45f * s)
    val scaleVal = minOf(0.94f + 0.06f * p, 0.97f + 0.03f * s)
    val trailFactor = maxOf(1f - p, (1f - s) * 0.5f)

    Box(contentAlignment = Alignment.CenterStart) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && trailFactor > 0.05f) {
            Text(
                text = "wMANdroid",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    translationX = (offsetXDp - 12f * trailFactor).dp.toPx()
                    alpha = 0.22f * trailFactor
                },
            )
            Text(
                text = "wMANdroid",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    translationX = (offsetXDp - 6f * trailFactor).dp.toPx()
                    alpha = 0.12f * trailFactor
                },
            )
        }

        val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurX > 0.1f) {
            Modifier.blur(
                radiusX = blurX.dp,
                radiusY = blurY.dp,
                edgeTreatment = BlurredEdgeTreatment.Unbounded,
            )
        } else {
            Modifier
        }

        Text(
            text = "wMANdroid",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .graphicsLayer {
                    translationX = offsetXDp.dp.toPx()
                    alpha = alphaVal
                    scaleX = scaleVal
                    scaleY = scaleVal
                }
                .then(blurModifier),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceSummaryRowCard(
    profile: Ps3Profile?,
    connectionState: ConnectionState,
    isReconnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val visual = rememberConnectionStatusVisual(
        connectionState = connectionState,
        hasProfile = profile != null,
        isReconnecting = isReconnecting,
    )
    val animatedDotColor by animateColorAsState(
        targetValue = visual.dotColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "deviceDotColor",
    )
    val animatedBadgeContainer by animateColorAsState(
        targetValue = visual.badgeContainerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "deviceBadgeContainer",
    )
    val animatedBadgeContent by animateColorAsState(
        targetValue = visual.badgeContentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "deviceBadgeContent",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec))
            .expressivePressScale(interactionSource)
            .clip(MaterialTheme.shapes.large)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            ExpressiveIconContainer(
                icon = Icons.Rounded.Memory,
                shape = MaterialShapes.Cookie6Sided.toShape(),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                Text(
                    text = AppLocale.tr("Dispositivo", "Device"),
                    style = MaterialTheme.typography.titleMedium,
                )
                val name = profile?.name?.ifBlank { profile.host }
                    ?: AppLocale.tr("Nenhum console selecionado", "No console selected")
                Text(
                    text = AppLocale.tr("$name • Ver mais informações", "$name • View more details"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = animatedBadgeContainer,
                    contentColor = animatedBadgeContent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(animatedDotColor),
                        )
                        Text(
                            text = visual.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = AppLocale.tr("Ver mais informações do dispositivo", "View more device info"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineResumeBanner(
    reason: String,
    lastReadTime: String?,
    hasPreviousStatus: Boolean,
    isReconnecting: Boolean,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(Icons.Rounded.WifiOff, contentDescription = null)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppLocale.tr("Conexão perdida com o console", "Lost connection to console"),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val subtitle = buildString {
                        if (hasPreviousStatus && lastReadTime != null) {
                            append(
                                AppLocale.tr(
                                    "Exibindo valores anteriores • Última leitura às $lastReadTime",
                                    "Showing previous values • Last read at $lastReadTime",
                                ),
                            )
                        } else if (hasPreviousStatus) {
                            append(
                                AppLocale.tr(
                                    "Exibindo últimos valores recebidos do console",
                                    "Showing last values received from console",
                                ),
                            )
                        } else {
                            append(
                                reason.ifBlank {
                                    AppLocale.tr(
                                        "Verifique se o console está ligado na mesma rede Wi-Fi.",
                                        "Check if the console is powered on and on the same Wi-Fi network.",
                                    )
                                },
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            FilledTonalButton(
                onClick = onReconnect,
                enabled = !isReconnecting,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                if (isReconnecting) {
                    LoadingIndicator(modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Reconectando...", "Reconnecting..."))
                } else {
                    Text(AppLocale.tr("Tentar reconectar", "Try reconnecting"))
                }
            }
        }
    }
}

@Composable
private fun RemoteOverheatBanner(
    alert: RemoteOverheatAlert,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                val heading = buildString {
                    append(AppLocale.tr("Alerta de superaquecimento do console", "Console overheat alert"))
                    alert.component?.let { append(" • $it") }
                    alert.tempC?.let { append(" (${it}°C)") }
                }
                Text(heading, style = MaterialTheme.typography.titleSmall)
                Text(alert.message, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoConsoleDashboardCard(
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Text(AppLocale.tr("Nenhum console configurado", "No console configured"), style = MaterialTheme.typography.titleMedium)
            Text(
                text = AppLocale.tr(
                    "Adicione o IP do console com webMAN MOD para acompanhar temperaturas, montar jogos e gerenciar pacotes.",
                    "Add the console IP running webMAN MOD to track temperatures, mount games, and manage packages.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onConnect,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(AppLocale.tr("Conectar console", "Connect console"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectingCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                WmandroidLogoLoadingIndicator(size = 40.dp, contained = true)
                Text(
                    text = AppLocale.tr("Conectando ao console...", "Connecting to console..."),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveBackgroundTaskCard(
    task: ConsoleBackgroundTask,
    actionsEnabled: Boolean,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canAbort = task.kind.contains("COPY", ignoreCase = true) ||
        task.kind.contains("FILE", ignoreCase = true) ||
        task.description.contains("copy", ignoreCase = true) ||
        task.description.contains("copi", ignoreCase = true)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppLocale.tr("Tarefa em segundo plano no console", "Background task on console"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = task.description.ifBlank { task.kind },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (canAbort) {
                OutlinedButton(
                    onClick = onAbort,
                    enabled = actionsEnabled,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Abortar cópia", "Abort copy"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MountedGameCard(
    profile: Ps3Profile?,
    mountedGame: MountedGame?,
    playTime: String?,
    canInsertDisc: Boolean,
    actionsEnabled: Boolean,
    onEject: () -> Unit,
    onInsertDisc: () -> Unit,
    onPlay: () -> Unit,
    onReloadGame: () -> Unit = {},
    onExitGame: () -> Unit = {},
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        AnimatedContent(
            targetState = mountedGame,
            contentKey = { it?.path ?: "empty" },
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                } else {
                    (fadeIn(tween(240, easing = WebmanMotion.EmphasizedDecelerate)) +
                        scaleIn(initialScale = 0.97f, animationSpec = tween(240, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                        fadeOut(tween(150, easing = WebmanMotion.EmphasizedAccelerate))
                }
            },
            label = "mountedGameCardContent",
        ) { currentMounted ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                if (currentMounted != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        val displayTitle = currentMounted.title.ifBlank {
                            currentMounted.path.substringAfterLast("/").ifBlank { AppLocale.tr("Disco montado", "Mounted disc") }
                        }
                        GameCoverImage(
                            iconPath = currentMounted.iconPath,
                            title = displayTitle,
                            activeProfile = profile,
                            shape = MaterialTheme.shapes.small,
                            placeholderIcon = Icons.Rounded.Album,
                            placeholderIconSize = 36.dp,
                            modifier = Modifier.size(92.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (currentMounted.isRunning) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                ) {
                                    Text(
                                        text = if (currentMounted.isRunning) {
                                            AppLocale.tr("Em execução", "Running")
                                        } else {
                                            AppLocale.tr("Montado", "Mounted")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (currentMounted.isRunning) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                                    )
                                }
                                if (currentMounted.titleId.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ) {
                                        Text(
                                            text = currentMounted.titleId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val formattedPlayTime = SystemMetrics.formatDurationPtBr(playTime)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (formattedPlayTime != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (formattedPlayTime != null) {
                                        AppLocale.tr("Jogando há $formattedPlayTime", "Playing for $formattedPlayTime")
                                    } else {
                                        AppLocale.tr("Montado • Pronto para iniciar", "Mounted • Ready to launch")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (formattedPlayTime != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        if (!currentMounted.isRunning) {
                            Button(
                                onClick = onPlay,
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Iniciar", "Launch"))
                            }
                        }
                        FilledTonalButton(
                            onClick = onEject,
                            enabled = actionsEnabled,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.Eject, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Ejetar", "Eject"))
                        }
                    }

                    if (currentMounted.isRunning) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = onReloadGame,
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Recarregar jogo", "Reload game"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onExitGame,
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Sair do jogo", "Exit game"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (canInsertDisc) {
                                    AppLocale.tr("Nenhum disco montado", "No disc mounted")
                                } else {
                                    AppLocale.tr("Nenhum jogo montado", "No game mounted")
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (canInsertDisc) {
                                    AppLocale.tr(
                                        "Nenhum disco ativo no leitor. Insira o disco novamente ou escolha um item na Biblioteca.",
                                        "No active disc in the drive. Insert the disc again or pick an item from Library.",
                                    )
                                } else {
                                    AppLocale.tr(
                                        "Escolha um jogo ou disco na sua Biblioteca para montar no console.",
                                        "Pick a game or disc from your Library to mount on the console.",
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        if (canInsertDisc) {
                            Button(
                                onClick = onInsertDisc,
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.DiscFull, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Inserir disco", "Insert disc"))
                            }
                        }
                        FilledTonalButton(
                            onClick = onOpenLibrary,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Biblioteca", "Library"))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LastMountedGameCard(
    profile: Ps3Profile?,
    lastGame: LastMountedGame,
    enabled: Boolean,
    onRemount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(AppLocale.tr("Voltar ao último jogo", "Back to last game"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                GameCoverImage(
                    iconPath = lastGame.iconPath,
                    title = lastGame.title,
                    activeProfile = profile,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.size(56.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lastGame.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (lastGame.titleId.isNotBlank()) {
                        Text(
                            text = lastGame.titleId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onRemount,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Text(AppLocale.tr("Montar novamente", "Mount again"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PackageManagerEntryCard(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, enabled = enabled)
            .clip(MaterialTheme.shapes.large)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            ExpressiveIconContainer(
                icon = Icons.Rounded.InstallMobile,
                shape = MaterialShapes.Slanted.toShape(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(AppLocale.tr("Gerenciador de pacotes", "Package manager"), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = AppLocale.tr(
                        "Conteúdo da rede, instalar e excluir arquivos .pkg ou enviar por servidor web local",
                        "Network content, install & delete .pkg files, or serve via local web server",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeGamesCarouselCard(
    profile: Ps3Profile?,
    games: List<GameItem>,
    selectedGame: GameItem?,
    mountedGame: MountedGame?,
    isLoading: Boolean,
    actionsEnabled: Boolean,
    showOpenLibraryButton: Boolean = true,
    onSelectGame: (String) -> Unit,
    onMount: (GameItem) -> Unit,
    onMountAndPlay: (GameItem) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    Icon(Icons.Rounded.ViewCarousel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(AppLocale.tr("Explorar biblioteca", "Explore library"), style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = AppLocale.tr("Experimental", "Experimental"),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                    )
                }
            }

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md, vertical = MdSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        LoadingIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            AppLocale.tr("Preparando carrossel da biblioteca...", "Preparing library carousel..."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                games.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Text(
                            text = AppLocale.tr(
                                "Nenhum jogo carregado da Biblioteca ainda. Abra a Biblioteca para carregar ou atualizar seus títulos.",
                                "No games loaded from Library yet. Open Library to load or refresh your titles.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (showOpenLibraryButton) {
                            FilledTonalButton(
                                onClick = onOpenLibrary,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(AppLocale.tr("Abrir Biblioteca", "Open Library"))
                            }
                        }
                    }
                }
                else -> {
                    val selectedIndex = remember(games, selectedGame?.id) {
                        games.indexOfFirst { it.id == selectedGame?.id }.coerceAtLeast(0)
                    }
                    val pagerState = rememberPagerState(initialPage = selectedIndex, pageCount = { games.size })
                    val scope = rememberCoroutineScope()

                    LaunchedEffect(pagerState.currentPage, games) {
                        games.getOrNull(pagerState.currentPage)?.let { onSelectGame(it.id) }
                    }

                    HorizontalPager(
                        state = pagerState,
                        pageSize = PageSize.Fixed(220.dp),
                        contentPadding = PaddingValues(horizontal = MdSpacing.lg),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        val game = games[page]
                        val isHighlighted = page == pagerState.currentPage
                        val isMountedItem = matchesMountedGame(game, mountedGame)
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val itemScale = if (reducedMotion) 1f else 1f - 0.06f * pageOffset
                        val itemAlpha = if (reducedMotion) 1f else 1f - 0.22f * pageOffset

                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (isHighlighted) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                    alpha = itemAlpha
                                }
                                .clip(MaterialTheme.shapes.large)
                                .clickable {
                                    if (page != pagerState.currentPage) {
                                        scope.launch { pagerState.animateScrollToPage(page) }
                                    }
                                },
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(172.dp).padding(MdSpacing.xs)) {
                                GameCoverImage(
                                    iconPath = game.iconPath,
                                    title = game.title,
                                    activeProfile = profile,
                                    shape = MaterialTheme.shapes.medium,
                                    platform = game.platform,
                                    placeholderIconSize = 40.dp,
                                    showPlaceholderLabel = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Row(
                                    modifier = Modifier.align(Alignment.TopStart).padding(MdSpacing.xs),
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                                    ) {
                                        Text(
                                            text = game.platform.displayLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                                        )
                                    }
                                    if (isMountedItem) {
                                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                            Text(
                                                text = if (mountedGame?.isRunning == true) {
                                                    AppLocale.tr("Em execução", "Running")
                                                } else {
                                                    AppLocale.tr("Montado", "Mounted")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val activeItem = games.getOrNull(pagerState.currentPage) ?: selectedGame ?: games.first()
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        AnimatedContent(
                            targetState = activeItem.title,
                            transitionSpec = {
                                fadeIn(tween(if (reducedMotion) 60 else 180)) togetherWith
                                    fadeOut(tween(if (reducedMotion) 60 else 120))
                            },
                            label = "carouselActiveTitle",
                        ) { titleText ->
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { onMount(activeItem) },
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Montar", "Mount")) }
                            Button(
                                onClick = { onMountAndPlay(activeItem) },
                                enabled = actionsEnabled,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Montar e Jogar", "Mount & Play"))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun matchesMountedGame(game: GameItem, mountedGame: MountedGame?): Boolean {
    if (mountedGame == null) return false
    if (game.titleId.isNotBlank() && mountedGame.titleId.isNotBlank() &&
        game.titleId.equals(mountedGame.titleId, ignoreCase = true)
    ) return true
    val gamePath = game.path.trim().trimEnd('/')
    val mountedPath = mountedGame.path.trim().trimEnd('/')
    return gamePath.isNotEmpty() && mountedPath.isNotEmpty() && gamePath.equals(mountedPath, ignoreCase = true)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickActionsCard(
    enabled: Boolean,
    isRefreshingGames: Boolean,
    onRefreshGamesClick: () -> Unit,
    onRestartClick: () -> Unit,
    onShutdownClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                ExpressiveIconContainer(
                    icon = Icons.Rounded.Bolt,
                    shape = MaterialShapes.Clover4Leaf.toShape(),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(AppLocale.tr("Ações rápidas", "Quick actions"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = AppLocale.tr("Catálogo e energia do console", "Catalog and console power"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FilledTonalButton(
                onClick = onRefreshGamesClick,
                enabled = enabled && !isRefreshingGames,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                AnimatedContent(
                    targetState = isRefreshingGames,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "refreshGamesBtnContent",
                ) { refreshing ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (refreshing) {
                            LoadingIndicator(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Atualizando jogos...", "Refreshing games..."))
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Atualizar jogos", "Refresh games"))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = onRestartClick,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Reiniciar", "Restart"))
                }
                FilledTonalButton(
                    onClick = onShutdownClick,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Desligar", "Shut down"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeAppsCard(
    profile: Ps3Profile?,
    xmbGames: List<GameItem>,
    webmanGamesCount: Int,
    isLoading: Boolean,
    error: String?,
    isOnline: Boolean,
    actionsEnabled: Boolean,
    onOpenMyGames: () -> Unit,
    onSelectXmbApp: (GameItem) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    var showAllXmbApps by rememberSaveable(profile?.id) { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    ExpressiveIconContainer(
                        icon = Icons.Rounded.SportsEsports,
                        shape = MaterialShapes.Clover4Leaf.toShape(),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppLocale.tr("Jogos e aplicativos", "Games & apps"),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = AppLocale.tr(
                                "Pasta Meus Jogos e ${xmbGames.size} títulos instalados no XMB",
                                "My Games folder and ${xmbGames.size} XMB installed titles",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isLoading) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = AppLocale.tr("Atualizar jogos e aplicativos", "Refresh games & apps"),
                        )
                    }
                }
            }

            // Pasta Meus Jogos (sempre visível e sincronizada com a Biblioteca)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onOpenMyGames),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = AppLocale.tr("Meus Jogos", "My Games"),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (webmanGamesCount > 0) {
                                AppLocale.tr(
                                    "$webmanGamesCount títulos na Biblioteca",
                                    "$webmanGamesCount titles in Library",
                                )
                            } else {
                                AppLocale.tr(
                                    "Abrir catálogo completo de jogos",
                                    "Open full game library",
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }

            when {
                isLoading && xmbGames.isEmpty() -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        WmandroidLogoLoadingIndicator(size = 32.dp, contained = true)
                        Text(
                            text = AppLocale.tr("Carregando títulos do XMB...", "Loading XMB titles..."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                error != null && xmbGames.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Text(
                            text = AppLocale.tr("Erro ao carregar títulos do XMB", "Failed to load XMB titles"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onRefresh,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Text(AppLocale.tr("Tentar novamente", "Try again"))
                        }
                    }
                }
                !isOnline && xmbGames.isEmpty() && error == null -> {
                    Text(
                        text = AppLocale.tr(
                            "Conecte ao console para consultar aplicativos instalados no XMB e a pasta Meus Jogos.",
                            "Connect to the console to load XMB installed apps and the My Games folder.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                xmbGames.isEmpty() -> {
                    Text(
                        text = AppLocale.tr(
                            "Nenhum título instalado no XMB detectado no momento.",
                            "No XMB installed titles detected right now.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    val visibleGames = if (showAllXmbApps) xmbGames else xmbGames.take(6)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    ) {
                        visibleGames.forEach { game ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClick = { onSelectXmbApp(game) }),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = MdSpacing.minTouchTarget)
                                        .padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                                ) {
                                    GameCoverImage(
                                        iconPath = game.iconPath,
                                        title = game.title,
                                        activeProfile = profile,
                                        shape = MaterialTheme.shapes.small,
                                        platform = game.platform,
                                        placeholderIconSize = 28.dp,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = game.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (game.titleId.isNotBlank()) {
                                            Text(
                                                text = game.titleId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (actionsEnabled) Icons.Rounded.PlayArrow else Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        if (xmbGames.size > 6) {
                            TextButton(
                                onClick = { showAllXmbApps = !showAllXmbApps },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text(
                                    text = if (showAllXmbApps) {
                                        AppLocale.tr("Mostrar menos", "Show less")
                                    } else {
                                        AppLocale.tr("Ver todos (${xmbGames.size})", "Show all (${xmbGames.size})")
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TemperatureAndFanCard(
    status: SystemStatus?,
    controlsEnabled: Boolean,
    isUpdating: Boolean,
    onSelectMode: (FanMode) -> Unit,
    onSetManualFan: (Int) -> Unit,
    onSetDynamicMaxTemp: (Int) -> Unit,
    onStepFan: (Boolean) -> Unit,
    onOpenThermalChart: () -> Unit = {},
    onOpenOverclock: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val fanMode = status?.fanMode
    val fanPercentText = status?.fanSpeedPercent?.let { "$it%" } ?: "--"
    val fanModeLabel = when (fanMode) {
        FanMode.SYSCON -> "SYSCON"
        FanMode.DYNAMIC -> AppLocale.tr("Dinâmico", "Dynamic")
        FanMode.AUTO2 -> "Auto #2"
        FanMode.MANUAL -> "Manual"
        FanMode.PS2 -> AppLocale.tr("Modo Clássico", "Classic Mode")
        null -> "—"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackHeader = maxWidth < 360.dp || fontScale >= 1.15f
                val titleRow: @Composable (Modifier) -> Unit = { titleMod ->
                    Row(
                        modifier = titleMod,
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = AppLocale.tr("Temperatura e ventilação", "Temperature & fan"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val fanPill: @Composable () -> Unit = {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Air,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Fan $fanPercentText • $fanModeLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (stackHeader) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    ) {
                        titleRow(Modifier.fillMaxWidth())
                        fanPill()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        titleRow(Modifier.weight(1f))
                        fanPill()
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                TemperatureMetricTile("CPU (CELL)", status?.cpuTempC, status?.cpuTempF, Modifier.weight(1f))
                TemperatureMetricTile("RSX (GPU)", status?.rsxTempC, status?.rsxTempF, Modifier.weight(1f))
            }

            if (status?.rsxCoreClockMhz != null || status?.rsxVramClockMhz != null) {
                val coreLabel = status.rsxCoreClockMhz?.let { "$it MHz" } ?: "—"
                val vramLabel = status.rsxVramClockMhz?.let { "$it MHz" } ?: "—"
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = AppLocale.tr(
                            "Clocks RSX: GPU $coreLabel • VRAM $vramLabel",
                            "RSX Clocks: GPU $coreLabel • VRAM $vramLabel",
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                    )
                }
            }

            if (status != null && !status.remoteOverheatSupported) {
                val maxTemp = listOfNotNull(status.cpuTempC, status.rsxTempC).maxOrNull()
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (maxTemp != null && maxTemp >= 78) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (maxTemp != null && maxTemp >= 78) {
                            AppLocale.tr(
                                "Alerta remoto de superaquecimento indisponível nesta versão do webMAN MOD. Temperatura elevada detectada nas leituras atuais (${maxTemp}°C).",
                                "Remote overheat alert unavailable on this webMAN MOD build. High temperature detected in current readings (${maxTemp}°C).",
                            )
                        } else {
                            AppLocale.tr(
                                "Alerta remoto de superaquecimento do plugin indisponível por HTTP; o wMANdroid continua exibindo as temperaturas consultadas.",
                                "Plugin remote overheat alert unavailable via HTTP; wMANdroid keeps showing polled temperatures.",
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (maxTemp != null && maxTemp >= 78) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val modeOptions = listOf(
                FanMode.SYSCON to "SYSCON",
                FanMode.DYNAMIC to AppLocale.tr("Dinâmico", "Dynamic"),
                FanMode.MANUAL to "Manual",
            )
            val selectedIndex = when (fanMode) {
                FanMode.SYSCON -> 0
                FanMode.DYNAMIC, FanMode.AUTO2 -> 1
                FanMode.MANUAL -> 2
                else -> -1
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                modeOptions.forEachIndexed { index, (mode, label) ->
                    val connectedShapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        modeOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    TonalToggleButton(
                        checked = selectedIndex == index,
                        onCheckedChange = { checked -> if (checked) onSelectMode(mode) },
                        enabled = controlsEnabled && fanMode != FanMode.PS2,
                        shapes = connectedShapes,
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Text(
                            text = label,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = fanMode,
                transitionSpec = {
                    fadeIn(tween(if (reducedMotion) 60 else 200)) togetherWith
                        fadeOut(tween(if (reducedMotion) 60 else 140))
                },
                label = "fanModePanel",
            ) { currentMode ->
                when (currentMode) {
                    FanMode.MANUAL -> {
                        val serverPercent = (status?.manualFanPercent ?: status?.fanSpeedPercent ?: 35).coerceIn(20, 95)
                        var sliderValue by remember { mutableFloatStateOf(serverPercent.toFloat()) }
                        var isDragging by remember { mutableStateOf(false) }
                        LaunchedEffect(serverPercent) {
                            if (!isDragging) sliderValue = serverPercent.toFloat()
                        }
                        FanAdjustmentRow(
                            label = AppLocale.tr(
                                "Velocidade manual: ${sliderValue.roundToInt()}%",
                                "Manual fan speed: ${sliderValue.roundToInt()}%",
                            ),
                            value = sliderValue,
                            valueRange = 20f..95f,
                            steps = 14,
                            enabled = controlsEnabled,
                            decreaseDescription = AppLocale.tr("Diminuir velocidade da fan", "Decrease fan speed"),
                            increaseDescription = AppLocale.tr("Aumentar velocidade da fan", "Increase fan speed"),
                            onValueChange = {
                                isDragging = true
                                sliderValue = it
                            },
                            onValueChangeFinished = {
                                isDragging = false
                                onSetManualFan(sliderValue.roundToInt())
                            },
                            onDecrease = { onStepFan(false) },
                            onIncrease = { onStepFan(true) },
                        )
                    }
                    FanMode.DYNAMIC, FanMode.AUTO2 -> {
                        val serverMaxTemp = (status?.dynamicMaxTempC ?: 68).coerceIn(40, 85)
                        var sliderValue by remember { mutableFloatStateOf(serverMaxTemp.toFloat()) }
                        var isDragging by remember { mutableStateOf(false) }
                        LaunchedEffect(serverMaxTemp) {
                            if (!isDragging) sliderValue = serverMaxTemp.toFloat()
                        }
                        FanAdjustmentRow(
                            label = AppLocale.tr(
                                "Temperatura máxima alvo: ${sliderValue.roundToInt()}°C",
                                "Target max temperature: ${sliderValue.roundToInt()}°C",
                            ),
                            value = sliderValue,
                            valueRange = 40f..85f,
                            steps = 44,
                            enabled = controlsEnabled,
                            decreaseDescription = AppLocale.tr("Diminuir temperatura alvo", "Decrease target temperature"),
                            increaseDescription = AppLocale.tr("Aumentar temperatura alvo", "Increase target temperature"),
                            onValueChange = {
                                isDragging = true
                                sliderValue = it
                            },
                            onValueChangeFinished = {
                                isDragging = false
                                onSetDynamicMaxTemp(sliderValue.roundToInt())
                            },
                            onDecrease = { onStepFan(false) },
                            onIncrease = { onStepFan(true) },
                        )
                    }
                    FanMode.SYSCON -> Text(
                        text = AppLocale.tr(
                            "O controle automático original do console (SYSCON) está gerenciando a ventoinha.",
                            "The console's stock automatic controller (SYSCON) is managing the fan.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FanMode.PS2 -> Text(
                        text = AppLocale.tr(
                            "Modo Clássico em execução: o controle manual da ventoinha fica bloqueado durante jogos clássicos.",
                            "Classic Mode running: manual fan control is locked during classic games.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    null -> Text(
                        text = if (isUpdating) {
                            AppLocale.tr("Aplicando configuração da ventoinha...", "Applying fan configuration...")
                        } else {
                            AppLocale.tr("Conecte ao console para visualizar e ajustar a ventoinha.", "Connect to the console to view and adjust the fan.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackActions = maxWidth < 330.dp || fontScale >= 1.2f
                val thermalButton: @Composable (Modifier) -> Unit = { btnMod ->
                    FilledTonalButton(
                        onClick = onOpenThermalChart,
                        shapes = ButtonDefaults.shapes(),
                        modifier = btnMod.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(
                            text = AppLocale.tr("Gráfico térmico", "Thermal chart"),
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val ocButton: @Composable (Modifier) -> Unit = { btnMod ->
                    FilledTonalButton(
                        onClick = onOpenOverclock,
                        shapes = ButtonDefaults.shapes(),
                        modifier = btnMod.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(
                            text = AppLocale.tr("Overclock RSX", "RSX Overclock"),
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (stackActions) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        thermalButton(Modifier.fillMaxWidth())
                        ocButton(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        thermalButton(Modifier.weight(1f))
                        ocButton(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun StorageAndMemoryCard(
    status: SystemStatus?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val storage = remember(status) { SystemMetrics.computeStorageUsage(status) }
    val memory = remember(status) { SystemMetrics.computeMemoryUsage(status) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                ExpressiveIconContainer(
                    icon = Icons.Rounded.Storage,
                    shape = MaterialShapes.SoftBurst.toShape(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(AppLocale.tr("Armazenamento e Memória", "Storage & Memory"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = AppLocale.tr("Disco interno, RAM e unidades USB", "Internal storage, RAM, and USB drives"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Sub-bloco: Disco interno (dev_hdd0)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Storage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = AppLocale.tr("Disco interno (dev_hdd0)", "Internal drive (dev_hdd0)"),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (storage.usedPercent != null) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            AnimatedContent(
                                targetState = storage.usedPercent?.let { "$it%" } ?: "—",
                                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                label = "hddPercentBadge",
                            ) { pctText ->
                                Text(
                                    text = pctText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (storage.usedPercent != null) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    if (storage.progressFraction != null && storage.usedBytes != null && storage.totalBytes != null) {
                        val animatedFraction by animateFloatAsState(
                            targetValue = storage.progressFraction,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "hddProgressFraction",
                        )
                        val effectiveFraction = if (reducedMotion) storage.progressFraction else animatedFraction
                        LinearProgressIndicator(
                            progress = { effectiveFraction },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "Usado: ${SystemMetrics.formatStorageBytes(storage.usedBytes)} / ${SystemMetrics.formatStorageBytes(storage.totalBytes)}",
                                    "Used: ${SystemMetrics.formatStorageBytes(storage.usedBytes)} / ${SystemMetrics.formatStorageBytes(storage.totalBytes)}",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            storage.freeBytes?.let { free ->
                                Text(
                                    text = AppLocale.tr(
                                        "Livre: ${SystemMetrics.formatStorageBytes(free)}",
                                        "Free: ${SystemMetrics.formatStorageBytes(free)}",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val availableText = when {
                            storage.freeBytes != null -> AppLocale.tr(
                                "Livre: ${SystemMetrics.formatStorageBytes(storage.freeBytes)}",
                                "Free: ${SystemMetrics.formatStorageBytes(storage.freeBytes)}",
                            )
                            storage.freeFallbackText != null -> AppLocale.tr(
                                "Disponível: ${storage.freeFallbackText}",
                                "Available: ${storage.freeFallbackText}",
                            )
                            else -> AppLocale.tr("Sem leitura de armazenamento no momento.", "No storage reading available.")
                        }
                        Text(
                            text = availableText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Sub-bloco: Memória RAM
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Memory,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = AppLocale.tr("Memória RAM", "System RAM"),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (memory.usedPercent != null) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            AnimatedContent(
                                targetState = memory.usedPercent?.let { "$it%" } ?: "—",
                                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                label = "ramPercentBadge",
                            ) { pctText ->
                                Text(
                                    text = pctText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (memory.usedPercent != null) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    if (memory.progressFraction != null && memory.usedKb != null && memory.totalKb != null) {
                        val animatedFraction by animateFloatAsState(
                            targetValue = memory.progressFraction,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "ramProgressFraction",
                        )
                        val effectiveFraction = if (reducedMotion) memory.progressFraction else animatedFraction
                        LinearProgressIndicator(
                            progress = { effectiveFraction },
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "Usada: ${SystemMetrics.formatMemoryKb(memory.usedKb)} / ${SystemMetrics.formatMemoryKb(memory.totalKb)}",
                                    "Used: ${SystemMetrics.formatMemoryKb(memory.usedKb)} / ${SystemMetrics.formatMemoryKb(memory.totalKb)}",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            memory.freeKb?.let { free ->
                                Text(
                                    text = AppLocale.tr(
                                        "Livre: ${SystemMetrics.formatMemoryKb(free)}",
                                        "Free: ${SystemMetrics.formatMemoryKb(free)}",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val availableText = if (memory.freeKb != null) {
                            AppLocale.tr(
                                "Livre: ${SystemMetrics.formatMemoryKb(memory.freeKb)} (${memory.freeKb} KB)",
                                "Free: ${SystemMetrics.formatMemoryKb(memory.freeKb)} (${memory.freeKb} KB)",
                            )
                        } else {
                            AppLocale.tr("Sem leitura de memória no momento.", "No memory reading available.")
                        }
                        Text(
                            text = availableText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (status != null && status.usbDrives.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Usb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(AppLocale.tr("Unidades USB conectadas", "Connected USB drives"), style = MaterialTheme.typography.titleSmall)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            status.usbDrives.forEach { drive ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                    Text(
                                        text = drive,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TemperatureMetricTile(
    label: String,
    tempC: Int?,
    tempF: Int?,
    modifier: Modifier = Modifier,
) {
    val targetColor: Color = when {
        tempC == null -> MaterialTheme.colorScheme.onSurfaceVariant
        tempC >= 78 -> MaterialTheme.colorScheme.error
        tempC >= 70 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val valueColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "tempMetricColor",
    )
    val statusBadge: String? = when {
        tempC == null -> null
        tempC >= 78 -> AppLocale.tr("Alta", "High")
        tempC >= 70 -> AppLocale.tr("Atenção", "Warm")
        else -> "Normal"
    }

    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tempC?.let { "${it}°C" } ?: "--°C", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
            val footer = buildString {
                if (tempF != null) append("${tempF}°F")
                if (statusBadge != null) {
                    if (isNotEmpty()) append(" • ")
                    append(statusBadge)
                }
            }
            if (footer.isNotEmpty()) {
                Text(footer, style = MaterialTheme.typography.labelSmall, color = valueColor)
            }
        }
    }
}

@Composable
private fun FanAdjustmentRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    decreaseDescription: String,
    increaseDescription: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            FilledTonalIconButton(onClick = onDecrease, enabled = enabled, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                Icon(Icons.Rounded.Remove, contentDescription = decreaseDescription)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = onIncrease, enabled = enabled, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                Icon(Icons.Rounded.Add, contentDescription = increaseDescription)
            }
        }
    }
}
