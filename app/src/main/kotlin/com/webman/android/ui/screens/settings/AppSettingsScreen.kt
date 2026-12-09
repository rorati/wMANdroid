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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.TopAppBar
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val latestVersion = when (val current = status) {
        is AppUpdateStatus.UpToDate -> current.latestVersion
        is AppUpdateStatus.NoCompatibleApk -> current.latestVersion
        else -> release?.latestVersion
    }
    val checkEnabled = when (status) {
        AppUpdateStatus.Checking, is AppUpdateStatus.Downloading, is AppUpdateStatus.Verifying -> false
        else -> true
    }
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, AppLocale.resolveLocale())

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Text(
                AppLocale.tr("Atualizações do aplicativo", "App updates"),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(AppLocale.tr("Versão atual: ${BuildConfig.VERSION_NAME}", "Current version: ${BuildConfig.VERSION_NAME}"))
            latestVersion?.let {
                Text(AppLocale.tr("Versão mais recente: $it", "Latest version: $it"))
            }
            release?.let { info ->
                val publishedDate = info.publishedAt?.let { publishedAt ->
                    runCatching { dateFormat.format(Date.from(Instant.parse(publishedAt))) }.getOrNull()
                }
                publishedDate?.let { Text(AppLocale.tr("Publicada em $it", "Published on $it")) }
                val notes = info.releaseNotes
                if (notes.isNotBlank()) {
                    val safeNotes = remember(notes, AppLocale.currentLanguage) {
                        SetupFormParser.sanitizeServerText(notes, localized = true)
                    }
                    Text(AppLocale.tr("Notas da atualização", "Release notes"), style = MaterialTheme.typography.titleSmall)
                    Text(safeNotes, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .toggleable(
                        value = autoCheckEnabled,
                        role = Role.Switch,
                        onValueChange = viewModel::setAutoCheckAppUpdates,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Text(
                    AppLocale.tr("Verificar atualizações automaticamente", "Check for updates automatically"),
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = autoCheckEnabled, onCheckedChange = null)
            }
            OutlinedButton(
                onClick = viewModel::checkForUpdatesNow,
                enabled = checkEnabled,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(AppLocale.tr("Verificar atualizações", "Check for updates"))
            }

            when (val current = status) {
                AppUpdateStatus.Idle -> Unit
                AppUpdateStatus.Checking -> {
                    Text(AppLocale.tr("Verificando atualizações…", "Checking for updates…"))
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is AppUpdateStatus.UpToDate -> {
                    Text(AppLocale.tr("O aplicativo está atualizado.", "The app is up to date."))
                    val checkedAt = dateFormat.format(Date(current.checkedAtMs))
                    Text(AppLocale.tr("Última verificação em $checkedAt", "Last checked on $checkedAt"))
                }
                is AppUpdateStatus.UpdateAvailable -> {
                    FilledTonalButton(onClick = viewModel::downloadAvailableUpdate, shapes = ButtonDefaults.shapes()) {
                        Text(AppLocale.tr("Baixar atualização", "Download update"))
                    }
                }
                is AppUpdateStatus.Downloading -> {
                    val progress = current.progress
                        .takeIf { current.totalBytes > 0 && it.isFinite() }
                        ?.coerceIn(0f, 1f)
                    val bytesDownloaded = SystemMetrics.formatStorageBytes(current.bytesDownloaded)
                    Text(
                        if (progress == null) AppLocale.tr("$bytesDownloaded baixados", "$bytesDownloaded downloaded")
                        else AppLocale.tr("Baixando… ${(progress * 100).roundToInt()}%", "Downloading… ${(progress * 100).roundToInt()}%"),
                    )
                    if (progress == null) {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedButton(onClick = viewModel::cancelUpdateDownload, shapes = ButtonDefaults.shapes()) {
                        Text(AppLocale.tr("Cancelar", "Cancel"))
                    }
                }
                is AppUpdateStatus.Verifying -> {
                    Text(AppLocale.tr("Verificando a integridade do APK…", "Verifying APK integrity…"))
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    val installable = current.sha256Verified != false
                    Text(
                        when (current.sha256Verified) {
                            true -> AppLocale.tr("SHA-256 verificado.", "SHA-256 verified.")
                            false -> AppLocale.tr("O SHA-256 do APK não confere.", "The APK SHA-256 does not match.")
                            null -> AppLocale.tr("A versão publicada não fornece um SHA-256 para comparação.", "The release does not provide a SHA-256 checksum for comparison.")
                        },
                    )
                    if (installable && canInstallUpdates) {
                        Button(
                            onClick = {
                                if (!viewModel.launchUpdateInstaller()) {
                                    viewModel.refreshInstallPermission()
                                    scope.launch {
                                        snackbar.showSnackbar(AppLocale.tr("Não foi possível abrir o instalador.", "Could not open the installer."))
                                    }
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(AppLocale.tr("Instalar atualização", "Install update"))
                        }
                    } else if (installable) {
                        Text(
                            AppLocale.tr(
                                "Nas configurações do Android, habilite “Instalar apps desconhecidos” para o wMANdroid. Depois, volte para instalar a atualização.",
                                "In Android settings, allow wMANdroid to install unknown apps. Then return to install the update.",
                            ),
                        )
                        OutlinedButton(
                            onClick = {
                                if (!viewModel.openUnknownSourcesSettings()) {
                                    scope.launch {
                                        snackbar.showSnackbar(AppLocale.tr("Não foi possível abrir as configurações do Android.", "Could not open Android settings."))
                                    }
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(AppLocale.tr("Abrir configurações", "Open settings"))
                        }
                    }
                }
                is AppUpdateStatus.NoCompatibleApk -> {
                    Text(AppLocale.tr("A versão publicada não tem um APK compatível.", "The release has no compatible APK."))
                    OutlinedButton(
                        onClick = {
                            if (runCatching { uriHandler.openUri(current.releasePageUrl) }.isFailure) {
                                scope.launch {
                                    snackbar.showSnackbar(AppLocale.tr("Não foi possível abrir a página da versão.", "Could not open the release page."))
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(AppLocale.tr("Ver versão no GitHub", "View release on GitHub"))
                    }
                }
                is AppUpdateStatus.Error -> {
                    Text(
                        if (current.isOffline) {
                            AppLocale.tr("Sem conexão com o GitHub. Verifique sua conexão e tente novamente.", "Could not reach GitHub. Check your connection and try again.")
                        } else {
                            current.message
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
