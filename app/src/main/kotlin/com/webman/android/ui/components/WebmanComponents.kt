package com.webman.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.webman.android.R
import com.webman.android.model.ConnectionState
import com.webman.android.model.Ps3Profile
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.ExpressiveIconContainer
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.rememberReducedMotion
import kotlin.math.roundToInt

/**
 * Cores e rótulos semânticos para exibir o estado de conexão com o console.
 */
data class ConnectionStatusVisual(
    val dotColor: Color,
    val badgeContainerColor: Color,
    val badgeContentColor: Color,
    val label: String,
    val accessibilityStatus: String,
)

/**
 * Indicador de carregamento com o símbolo do wMANdroid, usando componentes Material 3 Expressive.
 * - `contained = true` usa `ContainedLoadingIndicator` (fundo preenchido).
 * - `contained = false` usa `LoadingIndicator` (apenas o spinner).
 * O símbolo do wMANdroid é renderizado dentro do indicador, respeitando `rememberReducedMotion()`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WmandroidLogoLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    contained: Boolean = true,
) {
    val reducedMotion = rememberReducedMotion()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val logoRes = if (isDark) R.drawable.wmandroid_symbol_dark else R.drawable.wmandroid_symbol_light
    val contentColor = if (contained) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val logoScale = if (reducedMotion) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "logoPulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "logoPulseScale",
        )
        animated
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (contained) {
            ContainedLoadingIndicator(modifier = Modifier.fillMaxSize())
        } else {
            LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                color = contentColor,
            )
        }
        androidx.compose.foundation.Image(
            painter = painterResource(id = logoRes),
            contentDescription = null,
            modifier = Modifier
                .size(size * 0.42f)
                .graphicsLayer {
                    scaleX = logoScale
                    scaleY = logoScale
                },
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(contentColor),
        )
    }
}

/**
 * Splash de abertura do wMANdroid exibido uma única vez por lançamento a frio do app.
 * - Duração ~750ms (normal) ou ~180ms (reducedMotion).
 * - Mostra o logotipo completo wMANdroid (dark/light por luminância) + badge sutil da marca.
 * - Suporta tap-to-skip limpo; nunca bloqueia navegação após conclusão.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WmandroidOpeningSplash(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val logoRes = if (isDark) R.drawable.wmandroid_logo_dark else R.drawable.wmandroid_logo_light
    val symbolRes = if (isDark) R.drawable.wmandroid_symbol_dark else R.drawable.wmandroid_symbol_light

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(60))
        } else {
            fadeIn(tween(durationMillis = 220, easing = WebmanMotion.EmphasizedDecelerate)) +
                scaleIn(
                    initialScale = 0.92f,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                )
        },
        exit = if (reducedMotion) {
            fadeOut(tween(60))
        } else {
            fadeOut(tween(durationMillis = 180, easing = WebmanMotion.EmphasizedAccelerate)) +
                scaleOut(
                    targetScale = 1.04f,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                )
        },
        label = "wmandroidOpeningSplash",
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onFinished)
                    .semantics {
                        contentDescription = AppLocale.tr("Apresentação inicial do wMANdroid", "wMANdroid opening splash")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.lg),
                ) {
                    // Logotipo principal
                    androidx.compose.foundation.Image(
                        painter = painterResource(id = logoRes),
                        contentDescription = null,
                        modifier = Modifier.size(180.dp),
                    )

                    // Badge sutil da marca
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = MdSpacing.lg),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = symbolRes),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                            )
                            Text(
                                text = AppLocale.tr("Cliente Android para webMAN MOD", "Android client for webMAN MOD"),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        LaunchedEffect(visible) {
            if (visible) {
                val duration = if (reducedMotion) 180L else 750L
                delay(duration)
                onFinished()
            }
        }
    }
}

@Composable
fun rememberConnectionStatusVisual(
    connectionState: ConnectionState,
    hasProfile: Boolean = true,
    isReconnecting: Boolean = false,
): ConnectionStatusVisual {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when {
        hasProfile && connectionState is ConnectionState.Online -> ConnectionStatusVisual(
            dotColor = if (isDark) Color(0xFF22C55E) else Color(0xFF16A34A),
            badgeContainerColor = if (isDark) Color(0xFF14532D) else Color(0xFFDCFCE7),
            badgeContentColor = if (isDark) Color(0xFF86EFAC) else Color(0xFF14532D),
            label = AppLocale.tr("Conectado", "Connected"),
            accessibilityStatus = AppLocale.tr("conectado", "connected"),
        )
        hasProfile && connectionState is ConnectionState.Connecting -> ConnectionStatusVisual(
            dotColor = if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C),
            badgeContainerColor = if (isDark) Color(0xFF7C2D12) else Color(0xFFFFEDD5),
            badgeContentColor = if (isDark) Color(0xFFFDBA74) else Color(0xFF9A3412),
            label = AppLocale.tr(if (isReconnecting) "Reconectando..." else "Conectando...", if (isReconnecting) "Reconnecting..." else "Connecting..."),
            accessibilityStatus = AppLocale.tr(if (isReconnecting) "reconectando" else "conectando", if (isReconnecting) "reconnecting" else "connecting"),
        )
        else -> ConnectionStatusVisual(
            dotColor = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626),
            badgeContainerColor = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFEE2E2),
            badgeContentColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
            label = AppLocale.tr("Desconectado", "Disconnected"),
            accessibilityStatus = AppLocale.tr("desconectado", "disconnected"),
        )
    }
}

/**
 * Chip clicável para a TopAppBar exibindo o console ativo e o status de conexão.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleSelectorChip(
    profile: Ps3Profile?,
    connectionState: ConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isReconnecting: Boolean = false,
) {
    val labelText = profile?.name?.ifBlank { profile.host } ?: AppLocale.tr("Conectar console", "Connect console")
    val statusVisual = rememberConnectionStatusVisual(
        connectionState = connectionState,
        hasProfile = profile != null,
        isReconnecting = isReconnecting,
    )
    val reducedMotion = rememberReducedMotion()
    val animatedDotColor by animateColorAsState(
        targetValue = statusVisual.dotColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "selectorDotColor",
    )
    val isConnectingOrReconnecting = profile != null &&
        (connectionState is ConnectionState.Connecting || isReconnecting)
    val dotAlpha = if (isConnectingOrReconnecting && !reducedMotion) {
        val pulseTransition = rememberInfiniteTransition(label = "selectorPulse")
        val pulsedAlpha by pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "selectorDotAlpha",
        )
        pulsedAlpha
    } else {
        1f
    }

    val statusDescription = if (profile == null) {
        AppLocale.tr("Nenhum console conectado. Toque para configurar.", "No console connected. Tap to configure.")
    } else {
        AppLocale.tr(
            "Console $labelText ${statusVisual.accessibilityStatus}. Toque para trocar ou gerenciar.",
            "Console $labelText ${statusVisual.accessibilityStatus}. Tap to switch or manage."
        )
    }

    AssistChip(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = MdSpacing.minTouchTarget)
            .widthIn(max = 172.dp)
            .semantics { contentDescription = statusDescription },
        shape = CircleShape,
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(animatedDotColor.copy(alpha = dotAlpha)),
            )
        },
        label = {
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingIcon = {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurface,
            trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

/**
 * Folha modal Material 3 Expressive para alternar, editar, remover ou adicionar consoles salvos.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConsoleSwitcherSheet(
    consoles: List<Ps3Profile>,
    activeConsoleId: String?,
    onSelect: (Ps3Profile) -> Unit,
    onAddNew: () -> Unit,
    onEdit: (Ps3Profile) -> Unit,
    onDelete: (Ps3Profile) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var consolePendingDeletion by remember { mutableStateOf<Ps3Profile?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = MdSpacing.md)
                .padding(bottom = MdSpacing.lg),
        ) {
            Text(
                text = AppLocale.tr("Gerenciar consoles", "Manage consoles"),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(MdSpacing.xs))
            Text(
                text = AppLocale.tr(
                    "Toque em um console para conectar ou adicione um novo endereço IP.",
                    "Tap a console to connect or add a new IP address."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(MdSpacing.md))

            if (consoles.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = AppLocale.tr("Nenhum console salvo ainda.", "No consoles saved yet."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(MdSpacing.md),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    items(consoles, key = { it.id }) { console ->
                        val isActive = console.id == activeConsoleId
                        val containerColor = if (isActive) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                        val contentColor = if (isActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = containerColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    onSelect(console)
                                    onDismiss()
                                },
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(
                                    containerColor = containerColor,
                                    headlineColor = contentColor,
                                    supportingColor = if (isActive) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                ),
                                leadingContent = {
                                    Icon(
                                        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Router,
                                        contentDescription = if (isActive) AppLocale.tr("Console ativo", "Active console") else AppLocale.tr("Console salvo", "Saved console"),
                                        tint = if (isActive) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = console.name.ifBlank { console.host },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                supportingContent = {
                                    val endpoint = if (console.port == Ps3Profile.DEFAULT_PORT) {
                                        console.host
                                    } else {
                                        "${console.host}:${console.port}"
                                    }
                                    val suffix = if (console.adminPassword.isNotBlank()) " • Admin" else ""
                                    Text(
                                        text = "$endpoint$suffix",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onEdit(console) },
                                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = AppLocale.tr("Editar ${console.name}", "Edit ${console.name}"),
                                                tint = contentColor,
                                            )
                                        }
                                        IconButton(
                                            onClick = { consolePendingDeletion = console },
                                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = AppLocale.tr("Remover ${console.name}", "Remove ${console.name}"),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MdSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(MdSpacing.md))

            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onAddNew()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(MdSpacing.sm))
                Text(text = AppLocale.tr("Adicionar outro console", "Add another console"))
            }
        }
    }

    consolePendingDeletion?.let { target ->
        ConfirmActionDialog(
            title = AppLocale.tr("Remover console?", "Remove console?"),
            message = AppLocale.tr(
                "O console \"${target.name.ifBlank { target.host }}\" será removido da lista salva neste celular.",
                "The console \"${target.name.ifBlank { target.host }}\" will be removed from the saved list on this device."
            ),
            confirmLabel = AppLocale.tr("Remover", "Remove"),
            isDestructive = true,
            onConfirm = {
                onDelete(target)
                consolePendingDeletion = null
            },
            onDismiss = { consolePendingDeletion = null },
        )
    }
}

/**
 * Diálogo Material 3 Expressive reutilizável com superfície `extraLarge`, transição suave,
 * container orgânico de ícone, conteúdo rolável opcional e botões em cápsula médios.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun WebmanExpressiveDialog(
    title: String,
    message: String = "",
    confirmLabel: String? = null,
    dismissLabel: String = AppLocale.tr("Cancelar", "Cancel"),
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    confirmEnabled: Boolean = true,
    confirmCountdownSeconds: Int = 0,
    dismissVisible: Boolean = true,
    onConfirm: () -> Unit = {},
    onDismiss: () -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val reducedMotion = rememberReducedMotion()
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var remainingSeconds by remember(confirmCountdownSeconds) {
        mutableIntStateOf(confirmCountdownSeconds.coerceAtLeast(0))
    }

    LaunchedEffect(confirmCountdownSeconds) {
        var left = confirmCountdownSeconds.coerceAtLeast(0)
        remainingSeconds = left
        while (left > 0) {
            delay(1_000L)
            left--
            remainingSeconds = left
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (reducedMotion) {
                fadeIn(tween(80))
            } else {
                fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = spatialSpec)
            },
            exit = if (reducedMotion) {
                fadeOut(tween(80))
            } else {
                fadeOut(tween(120)) + scaleOut(targetScale = 0.95f)
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        if (icon != null) {
                            ExpressiveIconContainer(
                                icon = icon,
                                contentDescription = null,
                                containerColor = if (isDestructive) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (isDestructive) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            if (message.isNotBlank()) {
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (content != null) {
                                content()
                            }
                        }

                        if (dismissVisible || confirmLabel != null) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm, Alignment.End),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                if (dismissVisible) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) {
                                        Text(text = dismissLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (confirmLabel != null) {
                                    val effectiveConfirmLabel = if (remainingSeconds > 0) {
                                        "$confirmLabel (${remainingSeconds}s)"
                                    } else {
                                        confirmLabel
                                    }
                                    Button(
                                        onClick = onConfirm,
                                        enabled = confirmEnabled && remainingSeconds == 0,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                        colors = if (isDestructive) {
                                            ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            )
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                    ) {
                                        Text(text = effectiveConfirmLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Diálogo de confirmação Material 3 Expressive para ações críticas (Desligar, Reiniciar, Remover).
 */
@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    confirmCountdownSeconds: Int = 0,
    icon: ImageVector? = Icons.Rounded.Warning,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    WebmanExpressiveDialog(
        title = title,
        message = message,
        confirmLabel = confirmLabel,
        dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
        icon = icon,
        isDestructive = isDestructive,
        confirmCountdownSeconds = confirmCountdownSeconds,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * Engrenagem discreta no canto superior do app para abrir diretamente as Configurações do app.
 */
@Composable
fun AppSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(MdSpacing.minTouchTarget),
    ) {
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = AppLocale.tr("Configurações do app", "App settings"),
        )
    }
}

/**
 * Banner tonal discreto para avisar que o console está offline sem travar a navegação.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OfflineBanner(
    reason: String,
    onRetry: () -> Unit,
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
                .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = AppLocale.tr("Console offline", "Console offline"),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppLocale.tr("Console offline", "Console offline"),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = reason.ifBlank { AppLocale.tr("Verifique se o console está ligado na mesma rede Wi-Fi.", "Check if the console is on and connected to the same Wi-Fi network.") },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onRetry,
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text(
                    text = AppLocale.tr("Reconectar", "Reconnect"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
