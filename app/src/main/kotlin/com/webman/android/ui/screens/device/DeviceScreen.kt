package com.webman.android.ui.screens.device

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.ExtendedSystemInfo
import com.webman.android.model.Ps3Profile
import com.webman.android.model.SystemMetrics
import com.webman.android.model.SystemStatus
import com.webman.android.model.XRegistrySummary
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.components.rememberConnectionStatusVisual
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.security.BiometricAuthHelper
import com.webman.android.ui.security.HideSensitiveOnBackgroundEffect
import com.webman.android.ui.security.SecureScreenFlagEffect
import com.webman.android.ui.theme.ExpressiveIconContainer
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeviceScreen(
    viewModel: DeviceViewModel,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenOverclock: () -> Unit = {},
    onOpenThermalChart: () -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    var showLockAdminDialog by remember { mutableStateOf(false) }

    val profileKey = uiState.activeProfile?.connectionKey()
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(profileKey) {
        showLockAdminDialog = false
        viewModel.ensureLoaded()
    }

    if (showLockAdminDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Bloquear modo Admin?", "Lock Admin mode?"),
            message = AppLocale.tr(
                "Desativa o acesso administrativo da sessão atual do webMAN MOD até uma nova liberação pelo app ou menu do console.",
                "Disables administrative access for the current webMAN MOD session until re-enabled from the app or console menu.",
            ),
            confirmLabel = AppLocale.tr("Bloquear", "Lock"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Lock,
            onConfirm = {
                showLockAdminDialog = false
                viewModel.disableAdminMode()
            },
            onDismiss = { showLockAdminDialog = false },
        )
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = AppLocale.tr("Voltar", "Back"),
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = AppLocale.tr("Dispositivo", "Device"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        onClick = viewModel::refreshStatus,
                        enabled = uiState.activeProfile != null && !uiState.isRefreshing,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        if (uiState.isRefreshing) {
                            LoadingIndicator(
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = AppLocale.tr(
                                    "Atualizar informações do dispositivo",
                                    "Refresh device info",
                                ),
                            )
                        }
                    }
                    AppSettingsButton(
                        onClick = onOpenAppSettings,
                    )
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refreshStatus,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val status = (uiState.connectionState as? ConnectionState.Online)?.status
                val reducedMotion = rememberReducedMotion()
                val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = MdSpacing.maxContentWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                ) {
                    item(key = "active_console") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        ActiveConsoleCard(
                            profile = uiState.activeProfile,
                            connectionState = uiState.connectionState,
                            isReconnecting = uiState.isReconnecting,
                            modifier = itemMod,
                        )
                    }

                    item(key = "system_info") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        SystemInfoCard(status = status, modifier = itemMod)
                    }

                    item(key = "runtime_info") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        RuntimeCard(status = status, modifier = itemMod)
                    }

                    item(key = "diagnostics_clock") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        DiagnosticsCard(
                            diagnostics = uiState.diagnostics,
                            isLoading = uiState.isLoadingDiagnostics,
                            isOnline = uiState.connectionState is ConnectionState.Online,
                            isRunningAction = uiState.isRunningAction,
                            onSyncClock = viewModel::fixClock,
                            modifier = itemMod,
                        )
                    }

                    item(key = "performance_and_security") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        PerformanceAndSecurityCard(
                            status = status,
                            isOnline = uiState.connectionState is ConnectionState.Online,
                            isRunningAction = uiState.isRunningAction,
                            onOpenOverclock = onOpenOverclock,
                            onOpenThermalChart = onOpenThermalChart,
                            onRequestLockAdmin = { showLockAdminDialog = true },
                            modifier = itemMod,
                        )
                    }

                    item(key = "extended_hardware_info") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        ExtendedHardwareInfoCard(
                            info = uiState.extendedInfo,
                            isLoading = uiState.isLoadingExtendedInfo,
                            error = uiState.extendedInfoError,
                            isOnline = uiState.connectionState is ConnectionState.Online,
                            onLoad = viewModel::loadExtendedSystemInfo,
                            modifier = itemMod,
                        )
                    }

                    item(key = "xregistry_readonly") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        XRegistrySummaryCard(
                            summary = uiState.xRegistrySummary,
                            isLoading = uiState.isLoadingXRegistry,
                            error = uiState.xRegistryError,
                            isOnline = uiState.connectionState is ConnectionState.Online,
                            onLoad = viewModel::loadXRegistrySummary,
                            modifier = itemMod,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PerformanceAndSecurityCard(
    status: SystemStatus?,
    isOnline: Boolean,
    isRunningAction: Boolean,
    onOpenOverclock: () -> Unit,
    onOpenThermalChart: () -> Unit,
    onRequestLockAdmin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Text(
                text = AppLocale.tr("Desempenho e segurança", "Performance & security"),
                style = MaterialTheme.typography.titleMedium,
            )
            if (status?.rsxCoreClockMhz != null || status?.rsxVramClockMhz != null) {
                val coreLabel = status.rsxCoreClockMhz?.let { "$it MHz" } ?: "—"
                val vramLabel = status.rsxVramClockMhz?.let { "$it MHz" } ?: "—"
                Text(
                    text = AppLocale.tr(
                        "Clocks atuais: GPU $coreLabel • VRAM $vramLabel",
                        "Current clocks: GPU $coreLabel • VRAM $vramLabel",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                FilledTonalButton(
                    onClick = onOpenOverclock,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(
                        text = AppLocale.tr("Overclock RSX", "RSX Overclock"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = onOpenThermalChart,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(
                        text = AppLocale.tr("Gráfico térmico", "Thermal chart"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OutlinedButton(
                onClick = onRequestLockAdmin,
                enabled = isOnline && !isRunningAction,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Bloquear modo Admin", "Lock Admin mode"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveConsoleCard(
    profile: Ps3Profile?,
    connectionState: ConnectionState,
    isReconnecting: Boolean,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    ExpressiveIconContainer(
                        icon = Icons.Rounded.Memory,
                        shape = MaterialShapes.Cookie6Sided.toShape(),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Column {
                        Text(
                            text = profile?.name?.ifBlank { profile.host }
                                ?: AppLocale.tr("Nenhum console ativo", "No active console"),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (profile != null) {
                                "${profile.host}:${profile.port}"
                            } else {
                                AppLocale.tr("Adicione ou selecione um console", "Add or select a console")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(MdSpacing.sm))
                ConnectionStatusBadge(
                    connectionState = connectionState,
                    hasProfile = profile != null,
                    isReconnecting = isReconnecting,
                )
            }

            if (connectionState is ConnectionState.Offline) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = connectionState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectionStatusBadge(
    connectionState: ConnectionState,
    hasProfile: Boolean,
    isReconnecting: Boolean,
) {
    val visual = rememberConnectionStatusVisual(
        connectionState = connectionState,
        hasProfile = hasProfile,
        isReconnecting = isReconnecting,
    )
    val badgeContainer by animateColorAsState(
        targetValue = visual.badgeContainerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "statusBadgeContainer",
    )
    val badgeContent by animateColorAsState(
        targetValue = visual.badgeContentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "statusBadgeContent",
    )
    val dotColor by animateColorAsState(
        targetValue = visual.dotColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "statusDotColor",
    )

    Surface(
        shape = CircleShape,
        color = badgeContainer,
        contentColor = badgeContent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SystemInfoCard(
    status: SystemStatus?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val editionValue = if (status == null) {
        "—"
    } else {
        SystemMetrics.editionLabel(status.webmanEdition)
    }

    val items = listOf(
        AppLocale.tr("Firmware / CFW / HEN", "Firmware / CFW / HEN") to (status?.firmware?.takeIf { it.isNotBlank() } ?: "—"),
        AppLocale.tr("Versão do webMAN MOD", "webMAN MOD version") to (status?.webmanVersion?.takeIf { it.isNotBlank() } ?: "—"),
        AppLocale.tr("Edição do webMAN MOD", "webMAN MOD edition") to editionValue,
        AppLocale.tr("Modo de acesso", "Access mode") to when {
            status == null -> "—"
            status.isAdmin -> "Admin"
            else -> AppLocale.tr("Usuário", "User")
        },
        AppLocale.tr("Estado do console", "Console state") to when {
            status == null -> "—"
            status.isXmb -> AppLocale.tr("Menu principal (XMB)", "Main menu (XMB)")
            else -> AppLocale.tr("Em jogo", "In game")
        },
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(vertical = MdSpacing.sm)) {
            Row(
                modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AppLocale.tr("Sistema", "System"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            items.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                DeviceKeyValueRow(
                    label = label,
                    value = value,
                    horizontalPadding = MdSpacing.md,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RuntimeCard(
    status: SystemStatus?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val breakdown = status?.runtimeBreakdown
    val uptimeCompact = remember(status?.uptime) {
        SystemMetrics.formatDurationCompact(status?.uptime) ?: "—"
    }
    val playTimeCompact = remember(status?.playTime) {
        SystemMetrics.formatDurationCompact(status?.playTime)
    }
    val totalUsageCompact = remember(breakdown?.totalDuration, status?.totalRuntime) {
        SystemMetrics.formatDurationCompact(breakdown?.totalDuration)
            ?: status?.totalRuntime?.takeIf { it.isNotBlank() }
            ?: "—"
    }
    val historyParts = remember(breakdown) {
        buildList {
            breakdown?.powerOnCount?.let {
                add(AppLocale.tr("Ligado ${SystemMetrics.formatCountPtBr(it)}x", "Power on ${SystemMetrics.formatCountPtBr(it)}x"))
            }
            breakdown?.powerOffCount?.let {
                add(AppLocale.tr("Deslig. ${SystemMetrics.formatCountPtBr(it)}x", "Power off ${SystemMetrics.formatCountPtBr(it)}x"))
            }
            breakdown?.unexpectedShutdownCount?.let {
                add(AppLocale.tr("Inesp. ${SystemMetrics.formatCountPtBr(it)}", "Unexp. ${SystemMetrics.formatCountPtBr(it)}"))
            }
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Runtime",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackTiles = maxWidth < 300.dp || fontScale >= 1.35f
                val uptimeTile: @Composable (Modifier) -> Unit = { tileModifier ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = tileModifier,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = AppLocale.tr("Tempo ligado", "Uptime"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = uptimeCompact,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (playTimeCompact != null) {
                                Text(
                                    text = AppLocale.tr("Em jogo: $playTimeCompact", "In game: $playTimeCompact"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                val totalUsageTile: @Composable (Modifier) -> Unit = { tileModifier ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = tileModifier,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = AppLocale.tr("Total de uso", "Total usage"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = totalUsageCompact,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (stackTiles) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        uptimeTile(Modifier.fillMaxWidth())
                        totalUsageTile(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        uptimeTile(Modifier.weight(1f))
                        totalUsageTile(Modifier.weight(1f))
                    }
                }
            }

            if (historyParts.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = historyParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiagnosticsCard(
    diagnostics: ConsoleDiagnostics?,
    isLoading: Boolean,
    isOnline: Boolean,
    isRunningAction: Boolean,
    onSyncClock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AppLocale.tr("Diagnóstico e relógio", "Diagnostics & clock"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (isLoading && diagnostics == null) {
                LoadingIndicator(modifier = Modifier.size(22.dp))
            } else {
                DeviceKeyValueRow(
                    label = AppLocale.tr("Versão mínima de fábrica", "Minimum factory version"),
                    value = diagnostics?.minFirmwareVersion ?: "—",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DeviceKeyValueRow(
                    label = AppLocale.tr("Drive óptico", "Optical drive"),
                    value = diagnostics?.bdDriveInfo ?: "—",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DeviceKeyValueRow(
                    label = AppLocale.tr("Relógio do console", "Console clock"),
                    value = diagnostics?.clockInfo ?: "—",
                )
            }

            FilledTonalButton(
                onClick = onSyncClock,
                enabled = isOnline && !isRunningAction,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Sincronizar relógio", "Sync clock"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtendedHardwareInfoCard(
    info: ExtendedSystemInfo?,
    isLoading: Boolean,
    error: String?,
    isOnline: Boolean,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    var macUnlocked by remember { mutableStateOf(false) }
    var showNoScreenLockDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(isOnline) {
        if (!isOnline) macUnlocked = false
    }
    SecureScreenFlagEffect(enabled = macUnlocked)
    HideSensitiveOnBackgroundEffect { macUnlocked = false }

    if (showNoScreenLockDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Bloqueio de tela necessário", "Screen lock required"),
            message = AppLocale.tr(
                "Configure um PIN, senha, padrão ou biometria nas configurações do Android antes de visualizar os endereços MAC.",
                "Set up a PIN, password, pattern, or biometrics in Android settings before viewing MAC addresses.",
            ),
            confirmLabel = AppLocale.tr("Abrir segurança", "Open security"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Lock,
            onConfirm = {
                showNoScreenLockDialog = false
                BiometricAuthHelper.openSecuritySettings(context)
            },
            onDismiss = { showNoScreenLockDialog = false },
        )
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AppLocale.tr("Diagnóstico avançado de hardware", "Advanced hardware diagnostics"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (error != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }

            if (isLoading && info == null) {
                LoadingIndicator(modifier = Modifier.size(22.dp))
            } else if (info == null) {
                Text(
                    text = AppLocale.tr(
                        "Consulte sob demanda detalhes internos do núcleo webMAN, firmware, memória flash, rede e usuário ativo.",
                        "Query on-demand internal details of the webMAN core, firmware, flash memory, network, and active user.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val rows = listOfNotNull(
                    info.coreVersion?.let { AppLocale.tr("Versão do núcleo", "Core version") to it },
                    info.serverVersion?.let { AppLocale.tr("Compilação do servidor", "Server build") to it },
                    info.fwVersion?.let { fw ->
                        val suffix = info.fwType?.let { " ($it)" }.orEmpty()
                        AppLocale.tr("Versão do sistema", "System version") to "$fw$suffix"
                    },
                    info.flashType?.let { AppLocale.tr("Memória flash", "Flash memory") to it },
                    info.cobraVersion?.let { AppLocale.tr("Núcleo Cobra", "Cobra core") to it },
                    info.activeUserHome?.let { AppLocale.tr("Pasta de usuário ativa", "Active user folder") to it },
                )
                val macRows = listOfNotNull(
                    info.lanMac?.let { AppLocale.tr("MAC Ethernet", "Ethernet MAC") to it },
                    info.wlanMac?.let { AppLocale.tr("MAC Wi-Fi", "Wi-Fi MAC") to it },
                )

                if (rows.isEmpty() && macRows.isEmpty()) {
                    Text(
                        text = AppLocale.tr(
                            "Nenhum dado adicional retornado por esta versão do servidor.",
                            "No additional data returned by this server version.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    rows.forEachIndexed { index, (label, value) ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DeviceKeyValueRow(label = label, value = value)
                    }

                    if (macRows.isNotEmpty()) {
                        if (rows.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        if (macUnlocked) {
                            macRows.forEachIndexed { index, (label, value) ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DeviceKeyValueRow(
                                    label = label,
                                    value = value,
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                BiometricAuthHelper.copySensitiveToClipboard(
                                                    context = context,
                                                    label = label,
                                                    value = value,
                                                )
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        AppLocale.tr(
                                                            "$label copiado com proteção.",
                                                            "$label copied with protection.",
                                                        ),
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = AppLocale.tr("Copiar $label", "Copy $label"),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                            }
                            OutlinedButton(
                                onClick = { macUnlocked = false },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm)
                                    .heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Ocultar endereços MAC", "Hide MAC addresses"))
                            }
                        } else {
                            macRows.forEachIndexed { index, (label, _) ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DeviceKeyValueRow(
                                    label = label,
                                    value = AppLocale.tr(
                                        "Protegido por autenticação biométrica",
                                        "Protected by biometric authentication",
                                    ),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        title = AppLocale.tr("Autenticar para ver endereços MAC", "Authenticate to view MAC addresses"),
                                        subtitle = AppLocale.tr(
                                            "Use sua biometria ou credenciais do dispositivo para desbloquear.",
                                            "Use your biometrics or device credentials to unlock.",
                                        ),
                                        onSuccess = { macUnlocked = true },
                                        onNoScreenLock = { showNoScreenLockDialog = true },
                                        onError = { message ->
                                            scope.launch { snackbarHostState.showSnackbar(message) }
                                        },
                                    )
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm)
                                    .heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Desbloquear endereços MAC", "Unlock MAC addresses"))
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    macUnlocked = false
                    onLoad()
                },
                enabled = isOnline && !isLoading,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(
                    if (info == null) {
                        AppLocale.tr("Consultar diagnóstico avançado", "Query advanced diagnostics")
                    } else {
                        AppLocale.tr("Atualizar diagnóstico avançado", "Refresh advanced diagnostics")
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun XRegistrySummaryCard(
    summary: XRegistrySummary?,
    isLoading: Boolean,
    error: String?,
    isOnline: Boolean,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AppLocale.tr("xRegistry (Somente Leitura)", "xRegistry (Read-only)"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = AppLocale.tr(
                        "Modo somente leitura: o app apenas inspeciona chaves de sistema do xRegistry, sem alterar arquivos internos.",
                        "Read-only mode: the app only inspects xRegistry system keys without modifying internal files.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(MdSpacing.sm),
                )
            }

            if (error != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }

            if (isLoading && summary == null) {
                LoadingIndicator(modifier = Modifier.size(22.dp))
            } else if (summary != null) {
                val enterLabel = when (summary.enterButtonCross) {
                    true -> AppLocale.tr("Botão X confirma", "Cross button confirms")
                    false -> AppLocale.tr("Botão Círculo confirma", "Circle button confirms")
                    null -> "—"
                }
                val items = listOf(
                    AppLocale.tr("Apelido do perfil", "Profile nickname") to (summary.nickname ?: "—"),
                    AppLocale.tr("Código de idioma", "Language code") to (summary.languageCode?.toString() ?: "—"),
                    AppLocale.tr("Botão de confirmação", "Confirm button") to enterLabel,
                    AppLocale.tr("Sistema de vídeo", "Video system") to (summary.tvSystem?.toString() ?: "—"),
                    AppLocale.tr("Saída de áudio", "Audio output") to (summary.audioOutput?.toString() ?: "—"),
                    AppLocale.tr("Interface de rede", "Network interface") to (summary.netInterface?.toString() ?: "—"),
                )
                items.forEachIndexed { index, (label, value) ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DeviceKeyValueRow(label = label, value = value)
                }
            }

            OutlinedButton(
                onClick = onLoad,
                enabled = isOnline && !isLoading,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(
                    if (summary == null) {
                        AppLocale.tr("Ler xRegistry", "Read xRegistry")
                    } else {
                        AppLocale.tr("Atualizar leitura", "Refresh reading")
                    },
                )
            }
        }
    }
}

@Composable
private fun DeviceKeyValueRow(
    label: String,
    value: String,
    horizontalPadding: Dp = 0.dp,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    val displayValue = if (value.contains('\n')) {
        value.trim()
    } else {
        value.trim().split(' ', '\t').filter { it.isNotEmpty() }.joinToString(" ")
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = MdSpacing.sm),
    ) {
        val availableWidth = maxWidth
        val stackVertically = displayValue.contains('\n') ||
            availableWidth < 260.dp ||
            fontScale >= 1.45f ||
            (displayValue.length > 42 && trailingContent == null)
        if (stackVertically) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = displayValue,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (trailingContent != null) {
                        trailingContent()
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier.widthIn(max = availableWidth * 0.62f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    Text(
                        text = displayValue,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (trailingContent != null) Modifier.weight(1f, fill = false) else Modifier,
                    )
                    if (trailingContent != null) {
                        trailingContent()
                    }
                }
            }
        }
    }
}
