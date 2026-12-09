package com.webman.android.ui.screens.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.BuildConfig
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.data.update.AppUpdateStatus
import com.webman.android.model.AppLanguage
import com.webman.android.model.ConnectionState
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.SystemMetrics
import com.webman.android.model.ThemeMode
import com.webman.android.service.NotificationHelper
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedOptionLabel
import com.webman.android.ui.theme.ExpressiveIconContainer
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.Instant
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSettingsScreen(
    viewModel: AppSettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenCustomizeDashboard: () -> Unit,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var hasNotifPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showStartupConsoleDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshCoverCacheSize()
        viewModel.refreshInstallPermission()
        hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
    }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setDefaultDownloadTreeUri(uri.toString())
            scope.launch {
                snackbarHostState.showSnackbar(
                    AppLocale.tr("Pasta padrão de downloads atualizada.", "Default download folder updated."),
                )
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = AppLocale.tr("Voltar", "Back"),
                        )
                    }
                },
                title = {
                    Text(
                        AppLocale.tr("Configurações do app", "App settings"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val reducedMotion = rememberReducedMotion()
            val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
            val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()

            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                // 1. Consoles e conexão (uso mais frequente)
                item(key = "consoles_section") {
                    val startupName = uiState.consoles.firstOrNull { it.id == uiState.startupConsoleId }
                        ?.let { it.name.ifBlank { it.host } }
                        ?: AppLocale.tr("Último console ativo", "Last active console")
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec).animateContentSize(animationSpec = sizeSpec)),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(AppLocale.tr("Consoles e conexão", "Consoles & connection"), style = MaterialTheme.typography.titleMedium)
                            }
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(AppLocale.tr("Gerenciar consoles", "Manage consoles")) },
                                supportingContent = {
                                    Text(
                                        AppLocale.tr(
                                            "Adicione, edite ou teste a conexão (${uiState.consoles.size} salvos)",
                                            "Add, edit, or test connection (${uiState.consoles.size} saved)",
                                        ),
                                    )
                                },
                                trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onOpenConsoleSwitcher),
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(AppLocale.tr("Console ao abrir o app", "Console on app launch")) },
                                supportingContent = {
                                    Text("${AppLocale.tr("Selecionado", "Selected")}: $startupName")
                                },
                                trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { showStartupConsoleDialog = true },
                            )
                        }
                    }
                }

                // 2. Tela inicial e Biblioteca
                item(key = "home_library_section") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec).animateContentSize(animationSpec = sizeSpec)),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(AppLocale.tr("Tela inicial e Biblioteca", "Home & Library"), style = MaterialTheme.typography.titleMedium)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .toggleable(
                                        value = uiState.showHomePowerButtons,
                                        role = Role.Switch,
                                        onValueChange = viewModel::setShowHomePowerButtons,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                    Text(
                                        AppLocale.tr("Botões de energia na barra superior", "Top bar power buttons"),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = AppLocale.tr(
                                            "Mostra atalhos de reiniciar e desligar no topo da Tela inicial (sempre protegidos por confirmação). Eles continuam disponíveis em Ações rápidas e Funções.",
                                            "Shows restart and shut down shortcuts at the top of Home (always confirmation-protected). They stay available in Quick Actions and Functions.",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.showHomePowerButtons,
                                    onCheckedChange = null,
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = { Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                headlineContent = { Text(AppLocale.tr("Personalizar painel", "Customize dashboard")) },
                                supportingContent = {
                                    Text(
                                        AppLocale.tr(
                                            "Reordene, oculte blocos da Tela inicial e ative o carrossel experimental",
                                            "Reorder or hide Home screen blocks and enable experimental carousel",
                                        ),
                                    )
                                },
                                trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onOpenCustomizeDashboard),
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                    Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(AppLocale.tr("Organização da Biblioteca", "Library layout"), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (uiState.libraryOrganization == LibraryOrganization.BY_FOLDER) {
                                                AppLocale.tr("Ativa: Por pastas", "Active: By folder")
                                            } else {
                                                AppLocale.tr("Ativa: Lista completa", "Active: Full list")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                    listOf(
                                        LibraryOrganization.FULL_LIST to AppLocale.tr("Lista completa", "Full list"),
                                        LibraryOrganization.BY_FOLDER to AppLocale.tr("Por pastas", "By folder"),
                                    ).forEach { (option, label) ->
                                        TonalToggleButton(
                                            checked = uiState.libraryOrganization == option,
                                            onCheckedChange = { checked -> if (checked) viewModel.setLibraryOrganization(option) },
                                            shapes = ToggleButtonDefaults.shapes(),
                                            modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                        ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    }
                                }
                                Text(
                                    text = AppLocale.tr(
                                        "Define se os itens aparecem agrupados pelas pastas do console ou em uma lista única.",
                                        "Choose whether items are grouped by console folders or shown in one list.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // 3. Aparência e idioma
                item(key = "appearance") {
                    val modeLabel = themeModeLabel(uiState.themeMode)
                    val languageLabel = uiState.appLanguage.localizedOptionLabel()
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec).animateContentSize(animationSpec = sizeSpec)),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { showLanguageDialog = true }
                                    .padding(vertical = MdSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(AppLocale.tr("Idioma do aplicativo", "App language"), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = languageLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { showThemeModeDialog = true }
                                    .padding(vertical = MdSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(AppLocale.tr("Tema da interface", "Interface theme"), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${AppLocale.tr("Modo ativo", "Active mode")}: $modeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            }
                            if (supportsDynamicColor) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = MdSpacing.minTouchTarget)
                                        .clip(MaterialTheme.shapes.small)
                                        .toggleable(
                                            value = uiState.dynamicColor,
                                            role = Role.Switch,
                                            onValueChange = viewModel::setDynamicColor,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                        Text(AppLocale.tr("Cores dinâmicas (Material You)", "Dynamic colors (Material You)"), style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            text = AppLocale.tr("Adapta as cores do app ao papel de parede do sistema.", "Adapts app colors to the system wallpaper."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = uiState.dynamicColor,
                                        onCheckedChange = null,
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Notificações
                item(key = "notifications_section") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec).animateContentSize(animationSpec = sizeSpec)),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(AppLocale.tr("Notificações", "Notifications"), style = MaterialTheme.typography.titleMedium)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .toggleable(
                                        value = uiState.backgroundNotificationEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            viewModel.setBackgroundNotificationEnabled(enabled)
                                            if (enabled) requestNotificationPermissionIfNeeded()
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                    Text(AppLocale.tr("Conexão em segundo plano", "Background connection"), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = AppLocale.tr("Exibe na barra de notificações o console ativo e o estado da conexão.", "Shows active console and connection state in the notification shade."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.backgroundNotificationEnabled,
                                    onCheckedChange = null,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .toggleable(
                                        value = uiState.overheatNotificationEnabled,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            viewModel.setOverheatNotificationEnabled(enabled)
                                            if (enabled) requestNotificationPermissionIfNeeded()
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                    Text(AppLocale.tr("Alerta de superaquecimento no Android", "Overheat alert on Android"), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = AppLocale.tr(
                                            "Desligado por padrão. Quando ativado, monitora temperaturas de CPU/RSX e limites do webMAN MOD em segundo plano com intervalo mínimo para evitar avisos repetidos (requer permissão de notificação no Android).",
                                            "Off by default. When enabled, monitors CPU/RSX temperatures and webMAN MOD thermal limits in the background with a cooldown to prevent repeated alerts (requires Android notification permission).",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.overheatNotificationEnabled,
                                    onCheckedChange = null,
                                )
                            }
                            // Live thermal/overheat monitoring status
                            if (uiState.overheatNotificationEnabled) {
                                val onlineStatus = (uiState.connectionState as? ConnectionState.Online)?.status
                                val dotColor = when {
                                    uiState.isOverheatActive -> MaterialTheme.colorScheme.error
                                    onlineStatus == null -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                val statusLine = when {
                                    onlineStatus == null -> AppLocale.tr(
                                        "Console inacessível — aguardando conexão para consultar temperaturas",
                                        "Console unreachable — waiting for connection to query temperatures",
                                    )
                                    uiState.isOverheatActive -> {
                                        val temps = buildString {
                                            onlineStatus.cpuTempC?.let { append("CPU ${it}°C") }
                                            onlineStatus.rsxTempC?.let {
                                                if (isNotEmpty()) append(" • ")
                                                append("RSX ${it}°C")
                                            }
                                        }.ifBlank { "" }
                                        val suffix = if (temps.isNotEmpty()) " ($temps)" else ""
                                        AppLocale.tr(
                                            "Ativo — superaquecimento detectado$suffix",
                                            "Active — overheat detected$suffix",
                                        )
                                    }
                                    else -> {
                                        val temps = listOfNotNull(
                                            onlineStatus.cpuTempC?.let { "CPU ${it}°C" },
                                            onlineStatus.rsxTempC?.let { "RSX ${it}°C" },
                                            onlineStatus.dynamicMaxTempC?.let {
                                                AppLocale.tr("Meta ${it}°C", "Target ${it}°C")
                                            },
                                        ).joinToString(" • ")
                                        if (temps.isNotEmpty()) {
                                            AppLocale.tr(
                                                "Monitorando: $temps",
                                                "Monitoring: $temps",
                                            )
                                        } else {
                                            AppLocale.tr(
                                                "Inativo — temperaturas normais",
                                                "Inactive — normal temperatures",
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = MdSpacing.sm, vertical = MdSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = AppLocale.tr("Status do monitoramento térmico", "Thermal monitoring status"),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                text = statusLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (onlineStatus == null || uiState.isOverheatActive) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .clip(MaterialTheme.shapes.small)
                                    .toggleable(
                                        value = uiState.notifyConsoleOnConnect,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            viewModel.setNotifyConsoleOnConnect(enabled)
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                    Text(AppLocale.tr("Notificar na TV ao conectar", "Notify on TV when connecting"), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = AppLocale.tr("Envia um aviso na tela do console via webMAN MOD sempre que o wMANdroid se conectar com sucesso.", "Sends a notice on the console screen via webMAN MOD whenever wMANdroid connects successfully."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.notifyConsoleOnConnect,
                                    onCheckedChange = null,
                                )
                            }
                            if (!hasNotifPermission) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                        Text(
                                            text = AppLocale.tr("Permissão de notificações desativada no Android. Ative para receber avisos na barra de status.", "Notification permission is disabled on Android. Enable to receive alerts in the status bar."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Button(
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    NotificationHelper.openAppNotificationSettings(context)
                                                }
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            ),
                                        ) {
                                            Text(AppLocale.tr("Permitir notificações no Android", "Allow notifications on Android"))
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { NotificationHelper.openAppNotificationSettings(context) },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(AppLocale.tr("Gerenciar canais de notificação no Android", "Manage notification channels on Android"))
                                }
                            }
                        }
                    }
                }

                // 6. Transferências e armazenamento
                item(key = "storage_transfers") {
                    val folderDisplay = uiState.defaultDownloadTreeUri?.let { raw ->
                        val segment = runCatching { Uri.parse(raw).lastPathSegment }.getOrNull() ?: raw
                        if (segment.startsWith("primary:", ignoreCase = true)) {
                            AppLocale.tr("Armazenamento interno/", "Internal storage/") + segment.substringAfter(':')
                        } else {
                            segment
                        }
                    } ?: AppLocale.tr("Perguntar ao baixar", "Ask when downloading")

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec).animateContentSize(animationSpec = sizeSpec)),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(AppLocale.tr("Transferências e armazenamento", "Transfers & storage"), style = MaterialTheme.typography.titleMedium)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                Text(AppLocale.tr("Pasta padrão de downloads", "Default download folder"), style = MaterialTheme.typography.titleSmall)
                                Text(folderDisplay, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                    FilledTonalButton(onClick = { folderPicker.launch(null) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
                                        Text(AppLocale.tr(if (uiState.defaultDownloadTreeUri == null) "Escolher pasta" else "Alterar pasta", if (uiState.defaultDownloadTreeUri == null) "Choose folder" else "Change folder"))
                                    }
                                    if (uiState.defaultDownloadTreeUri != null) {
                                        OutlinedButton(
                                            onClick = { viewModel.setDefaultDownloadTreeUri(null) },
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Text(AppLocale.tr("Limpar", "Clear"))
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                Text(AppLocale.tr("Cache de capas do wMANdroid", "wMANdroid cover cache"), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${AppLocale.tr("Espaço ocupado localmente", "Local space used")}: ${SystemMetrics.formatStorageBytes(uiState.coverCacheSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearCoverCache()
                                        scope.launch { snackbarHostState.showSnackbar(AppLocale.tr("Cache local de capas limpo.", "Local cover cache cleared.")) }
                                    },
                                    enabled = uiState.coverCacheSizeBytes > 0L,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(AppLocale.tr("Limpar cache de capas", "Clear cover cache"))
                                }
                            }
                        }
                    }
                }

                // 7. Sobre o wMANdroid
                if (viewModel.appUpdatesEnabled) {
                    item(key = "app_updates") {
                        AppUpdatesCard(viewModel, uiState.autoCheckAppUpdates, uiState.canInstallUpdates)
                    }
                }

                item(key = "about_wmandroid") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    ClickableSettingCard(
                        icon = Icons.Rounded.Info,
                        title = AppLocale.tr("Sobre o wMANdroid", "About wMANdroid"),
                        subtitle = AppLocale.tr("Versão do app, marca e opção para rever apresentação inicial", "App version, branding, and option to replay the initial presentation"),
                        onClick = onOpenAbout,
                        modifier = itemMod,
                    )
                }
            }
        }
    }

    if (showThemeModeDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Aparência", "Appearance"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Palette,
            onDismiss = { showThemeModeDialog = false },
        ) {
            listOf(
                ThemeMode.SYSTEM to AppLocale.tr("Padrão do sistema", "System default"),
                ThemeMode.LIGHT to AppLocale.tr("Claro", "Light"),
                ThemeMode.DARK to AppLocale.tr("Escuro", "Dark"),
            ).forEach { (mode, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = uiState.themeMode == mode,
                            role = Role.RadioButton,
                            onClick = {
                                viewModel.setThemeMode(mode)
                                showThemeModeDialog = false
                            },
                        )
                        .padding(horizontal = MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    RadioButton(selected = uiState.themeMode == mode, onClick = null)
                    Text(label)
                }
            }
        }
    }

    if (showLanguageDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Idioma", "Language"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Language,
            onDismiss = { showLanguageDialog = false },
        ) {
            listOf(
                AppLanguage.SYSTEM,
                AppLanguage.PT_BR,
                AppLanguage.EN_US,
            ).forEach { lang ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = uiState.appLanguage == lang,
                            role = Role.RadioButton,
                            onClick = {
                                AppLocale.currentLanguage = lang
                                AppLocale.writePersistedLanguage(context, lang)
                                viewModel.setAppLanguage(lang)
                                showLanguageDialog = false
                                (context as? Activity)?.recreate()
                            },
                        )
                        .padding(horizontal = MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    RadioButton(selected = uiState.appLanguage == lang, onClick = null)
                    Text(lang.localizedOptionLabel())
                }
            }
        }
    }

    if (showStartupConsoleDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Console ao abrir o app", "Console on app launch"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Router,
            onDismiss = { showStartupConsoleDialog = false },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .clip(MaterialTheme.shapes.small)
                    .selectable(
                        selected = uiState.startupConsoleId == null,
                        role = Role.RadioButton,
                        onClick = {
                            viewModel.setStartupConsoleId(null)
                            showStartupConsoleDialog = false
                        },
                    )
                    .padding(horizontal = MdSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                RadioButton(selected = uiState.startupConsoleId == null, onClick = null)
                Text(AppLocale.tr("Último console ativo", "Last active console"))
            }
            uiState.consoles.forEach { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = uiState.startupConsoleId == c.id,
                            role = Role.RadioButton,
                            onClick = {
                                viewModel.setStartupConsoleId(c.id)
                                showStartupConsoleDialog = false
                            },
                        )
                        .padding(horizontal = MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    RadioButton(selected = uiState.startupConsoleId == c.id, onClick = null)
                    Text("${c.name.ifBlank { c.host }} (${c.host})")
                }
            }
        }
    }
}

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> AppLocale.tr("Padrão do sistema", "System default")
    ThemeMode.LIGHT -> AppLocale.tr("Claro", "Light")
    ThemeMode.DARK -> AppLocale.tr("Escuro", "Dark")
}

@Composable
private fun ClickableSettingCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
        )
    }
}

private data class FormattedNoteLine(
    val text: String,
    val isHeading: Boolean,
    val isBullet: Boolean,
)

private fun parseReleaseNotesLines(raw: String): List<FormattedNoteLine> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<FormattedNoteLine>()
    for (rawLine in raw.lineSequence()) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) continue
        if (trimmed.all { it == '-' || it == '=' || it == '*' } && trimmed.length >= 3) continue
        val isHeading = trimmed.startsWith('#')
        val withoutHeading = if (isHeading) {
            trimmed.dropWhile { it == '#' }.trimStart()
        } else {
            trimmed
        }
        val isBullet = !isHeading && (
            withoutHeading.startsWith("- ") ||
                withoutHeading.startsWith("* ") ||
                withoutHeading.startsWith("• ")
            )
        val withoutBullet = if (isBullet) {
            withoutHeading.drop(2).trimStart()
        } else {
            withoutHeading
        }
        val cleanText = withoutBullet
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()
        if (cleanText.isNotEmpty()) {
            result += FormattedNoteLine(
                text = cleanText,
                isHeading = isHeading,
                isBullet = isBullet,
            )
        }
    }
    return result
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun AppUpdatesCard(
    viewModel: AppSettingsViewModel,
    autoCheckEnabled: Boolean,
    canInstallUpdates: Boolean,
) {
    val status by viewModel.appUpdateStatus.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val release = when (val current = status) {
        is AppUpdateStatus.UpdateAvailable -> current
        is AppUpdateStatus.Downloading -> current.info
        is AppUpdateStatus.Verifying -> current.info
        is AppUpdateStatus.ReadyToInstall -> current.info
        else -> null
    }
    val checkEnabled = when (status) {
        AppUpdateStatus.Checking, is AppUpdateStatus.Downloading, is AppUpdateStatus.Verifying -> false
        else -> true
    }
    val isActivelyDownloadingOrVerifying = status is AppUpdateStatus.Downloading || status is AppUpdateStatus.Verifying
    val dateFormat = remember(AppLocale.currentLanguage) {
        DateFormat.getDateInstance(DateFormat.MEDIUM, AppLocale.resolveLocale())
    }

    val statusPill: Triple<String, Color, Color>? = when (val current = status) {
        AppUpdateStatus.Idle -> null
        AppUpdateStatus.Checking -> Triple(
            AppLocale.tr("Verificando", "Checking"),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        is AppUpdateStatus.UpToDate -> Triple(
            AppLocale.tr("Atualizado", "Up to date"),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        is AppUpdateStatus.UpdateAvailable -> Triple(
            "v${current.latestVersion}",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        is AppUpdateStatus.Downloading -> {
            val pct = current.progress
                .takeIf { current.totalBytes > 0 && it.isFinite() }
                ?.coerceIn(0f, 1f)
                ?.let { "${(it * 100).roundToInt()}%" }
                ?: AppLocale.tr("Baixando", "Downloading")
            Triple(
                pct,
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        is AppUpdateStatus.Verifying -> Triple(
            AppLocale.tr("Verificando", "Verifying"),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        is AppUpdateStatus.ReadyToInstall -> if (current.sha256Verified == false) {
            Triple(
                AppLocale.tr("Erro", "Error"),
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
            )
        } else {
            Triple(
                AppLocale.tr("Pronto", "Ready"),
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        is AppUpdateStatus.NoCompatibleApk -> Triple(
            "GitHub",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        is AppUpdateStatus.Error -> Triple(
            if (current.isOffline) AppLocale.tr("Offline", "Offline") else AppLocale.tr("Erro", "Error"),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            // Cabeçalho Material 3 Expressive com ícone orgânico e pílula de estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                ExpressiveIconContainer(
                    icon = Icons.Rounded.SystemUpdate,
                    shape = MaterialShapes.Clover4Leaf.toShape(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = AppLocale.tr("Atualizações do aplicativo", "App updates"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = AppLocale.tr(
                            "Versão instalada: v${BuildConfig.VERSION_NAME}",
                            "Installed version: v${BuildConfig.VERSION_NAME}",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                statusPill?.let { (pillText, containerColor, contentColor) ->
                    Surface(
                        shape = CircleShape,
                        color = containerColor,
                        contentColor = contentColor,
                    ) {
                        Text(
                            text = pillText,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                        )
                    }
                }
            }

            // Metadados e notas da nova versão (quando disponível)
            release?.let { info ->
                val publishedDate = remember(info.publishedAt, AppLocale.currentLanguage) {
                    info.publishedAt?.let { rawDate ->
                        runCatching { dateFormat.format(Date.from(Instant.parse(rawDate))) }.getOrNull()
                    }
                }
                val formattedSize = remember(info.apkSizeBytes) {
                    info.apkSizeBytes.takeIf { it > 0L }?.let { SystemMetrics.formatStorageBytes(it) }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} → v${info.latestVersion}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                        )
                    }
                    publishedDate?.let { date ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = AppLocale.tr("Publicada em $date", "Published $date"),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                            )
                        }
                    }
                    formattedSize?.let { sizeText ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                            )
                        }
                    }
                }

                val rawNotes = info.releaseNotes
                if (rawNotes.isNotBlank()) {
                    val noteLines = remember(rawNotes, AppLocale.currentLanguage) {
                        val sanitized = SetupFormParser.sanitizeServerText(rawNotes, localized = true)
                        parseReleaseNotesLines(sanitized)
                    }
                    if (noteLines.isNotEmpty()) {
                        var notesExpanded by remember(info.latestVersion) { mutableStateOf(false) }
                        val visibleLines = if (notesExpanded || noteLines.size <= 6) noteLines else noteLines.take(6)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(MdSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = AppLocale.tr("Notas da versão", "Release notes"),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                visibleLines.forEachIndexed { index, line ->
                                    if (line.isHeading) {
                                        Text(
                                            text = line.text,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(top = if (index > 0) 4.dp else 0.dp),
                                        )
                                    } else if (line.isBullet) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                        ) {
                                            Text(
                                                text = "•",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = line.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = line.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (noteLines.size > 6) {
                                    TextButton(
                                        onClick = { notesExpanded = !notesExpanded },
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.align(Alignment.End),
                                    ) {
                                        Text(
                                            text = if (notesExpanded) {
                                                AppLocale.tr("Mostrar menos", "Show less")
                                            } else {
                                                AppLocale.tr("Ver notas completas", "Show full notes")
                                            },
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = if (notesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bloco tonal com estado e ações da atualização
            when (val current = status) {
                AppUpdateStatus.Idle -> Unit

                AppUpdateStatus.Checking -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "Consultando lançamentos oficiais no GitHub…",
                                    "Checking official GitHub releases…",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                is AppUpdateStatus.UpToDate -> {
                    val checkedAt = dateFormat.format(Date(current.checkedAtMs))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = AppLocale.tr("O aplicativo está atualizado.", "The app is up to date."),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = AppLocale.tr("Última verificação em $checkedAt", "Last checked on $checkedAt"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is AppUpdateStatus.UpdateAvailable -> {
                    Button(
                        onClick = viewModel::downloadAvailableUpdate,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(
                            text = AppLocale.tr(
                                "Baixar atualização v${current.latestVersion}",
                                "Download update v${current.latestVersion}",
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                is AppUpdateStatus.Downloading -> {
                    val progress = current.progress
                        .takeIf { current.totalBytes > 0 && it.isFinite() }
                        ?.coerceIn(0f, 1f)
                    val bytesDownloaded = SystemMetrics.formatStorageBytes(current.bytesDownloaded)
                    val totalSize = current.totalBytes.takeIf { it > 0L }?.let { SystemMetrics.formatStorageBytes(it) }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (progress == null) {
                                        AppLocale.tr("Baixando atualização…", "Downloading update…")
                                    } else {
                                        AppLocale.tr(
                                            "Baixando… ${(progress * 100).roundToInt()}%",
                                            "Downloading… ${(progress * 100).roundToInt()}%",
                                        )
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = if (totalSize != null) "$bytesDownloaded / $totalSize" else bytesDownloaded,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (progress == null) {
                                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                            } else {
                                LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            }
                            OutlinedButton(
                                onClick = viewModel::cancelUpdateDownload,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Cancelar download", "Cancel download"))
                            }
                        }
                    }
                }

                is AppUpdateStatus.Verifying -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "Verificando a integridade do arquivo baixado…",
                                    "Verifying downloaded file integrity…",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                is AppUpdateStatus.ReadyToInstall -> {
                    val installable = current.sha256Verified != false
                    val statusBannerColor = when (current.sha256Verified) {
                        true -> MaterialTheme.colorScheme.primaryContainer
                        false -> MaterialTheme.colorScheme.errorContainer
                        null -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val statusBannerContent = when (current.sha256Verified) {
                        true -> MaterialTheme.colorScheme.onPrimaryContainer
                        false -> MaterialTheme.colorScheme.onErrorContainer
                        null -> MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = statusBannerColor,
                        contentColor = statusBannerContent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Icon(
                                imageVector = when (current.sha256Verified) {
                                    true -> Icons.Rounded.VerifiedUser
                                    false -> Icons.Rounded.ErrorOutline
                                    null -> Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                            )
                            Text(
                                text = when (current.sha256Verified) {
                                    true -> AppLocale.tr(
                                        "Arquivo verificado e pronto para instalar.",
                                        "File verified and ready to install.",
                                    )
                                    false -> AppLocale.tr(
                                        "A verificação de integridade falhou. Baixe a atualização novamente.",
                                        "File integrity check failed. Download the update again.",
                                    )
                                    null -> AppLocale.tr(
                                        "Download concluído e pronto para instalar.",
                                        "Download complete and ready to install.",
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (installable && canInstallUpdates) {
                        Button(
                            onClick = {
                                if (!viewModel.launchUpdateInstaller()) {
                                    viewModel.refreshInstallPermission()
                                    scope.launch {
                                        snackbar.showSnackbar(
                                            AppLocale.tr(
                                                "Não foi possível abrir o instalador.",
                                                "Could not open the installer.",
                                            ),
                                        )
                                    }
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Instalar atualização", "Install update"))
                        }
                    } else if (installable) {
                        Text(
                            text = AppLocale.tr(
                                "Nas configurações do Android, habilite “Instalar apps desconhecidos” para o wMANdroid. Depois, volte para instalar a atualização.",
                                "In Android settings, allow wMANdroid to install unknown apps. Then return to install the update.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(
                            onClick = {
                                if (!viewModel.openUnknownSourcesSettings()) {
                                    scope.launch {
                                        snackbar.showSnackbar(
                                            AppLocale.tr(
                                                "Não foi possível abrir as configurações do Android.",
                                                "Could not open Android settings.",
                                            ),
                                        )
                                    }
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(
                                text = AppLocale.tr(
                                    "Abrir configurações de permissão",
                                    "Open install permission settings",
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                is AppUpdateStatus.NoCompatibleApk -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "A versão publicada (v${current.latestVersion}) não possui um APK compatível anexado.",
                                    "The published release (v${current.latestVersion}) does not have a compatible APK attached.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    if (runCatching { uriHandler.openUri(current.releasePageUrl) }.isFailure) {
                                        scope.launch {
                                            snackbar.showSnackbar(
                                                AppLocale.tr(
                                                    "Não foi possível abrir a página da versão.",
                                                    "Could not open the release page.",
                                                ),
                                            )
                                        }
                                    }
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Ver versão no GitHub", "View release on GitHub"))
                            }
                        }
                    }
                }

                is AppUpdateStatus.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Icon(
                                imageVector = if (current.isOffline) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                            )
                            Text(
                                text = if (current.isOffline) {
                                    AppLocale.tr(
                                        "Sem conexão com o GitHub. Verifique sua internet e tente novamente.",
                                        "Could not reach GitHub. Check your internet connection and try again.",
                                    )
                                } else {
                                    current.message
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Botão principal de verificação (secundário quando já há botão primário de baixar/instalar)
            if (!isActivelyDownloadingOrVerifying) {
                val hasPrimaryReleaseButton = status is AppUpdateStatus.UpdateAvailable ||
                    (status is AppUpdateStatus.ReadyToInstall && (status as AppUpdateStatus.ReadyToInstall).sha256Verified != false)
                val checkLabel = when {
                    status == AppUpdateStatus.Checking -> AppLocale.tr("Verificando atualizações…", "Checking for updates…")
                    hasPrimaryReleaseButton -> AppLocale.tr("Verificar novamente", "Check again")
                    else -> AppLocale.tr("Verificar atualizações", "Check for updates")
                }
                val buttonContent: @Composable () -> Unit = {
                    if (status == AppUpdateStatus.Checking) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                    }
                    Text(
                        text = checkLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasPrimaryReleaseButton) {
                    OutlinedButton(
                        onClick = viewModel::checkForUpdatesNow,
                        enabled = checkEnabled,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget),
                    ) { buttonContent() }
                } else {
                    FilledTonalButton(
                        onClick = viewModel::checkForUpdatesNow,
                        enabled = checkEnabled,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget),
                    ) { buttonContent() }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Preferência de verificação automática
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .clip(MaterialTheme.shapes.small)
                    .toggleable(
                        value = autoCheckEnabled,
                        role = Role.Switch,
                        onValueChange = viewModel::setAutoCheckAppUpdates,
                    )
                    .padding(vertical = MdSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = AppLocale.tr("Verificação automática", "Automatic checks"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = AppLocale.tr(
                            "Verifica novas versões discretamente ao abrir o aplicativo.",
                            "Quietly checks for new releases when opening the app.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = autoCheckEnabled, onCheckedChange = null)
            }
        }
    }
}
