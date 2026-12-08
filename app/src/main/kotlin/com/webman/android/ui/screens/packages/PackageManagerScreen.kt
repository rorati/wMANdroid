package com.webman.android.ui.screens.packages

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.model.ConnectionState
import com.webman.android.model.PackageFileItem
import com.webman.android.model.PackageOperationResult
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.PackageSource
import com.webman.android.model.SystemMetrics
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.OfflineBanner
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.i18n.localizedSubtitle
import com.webman.android.ui.i18n.localizedTitle
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PackageManagerScreen(
    viewModel: PackageManagerViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current

    val profileKey = uiState.activeProfile?.connectionKey()
    var pendingInstall by remember(profileKey) { mutableStateOf<PackageFileItem?>(null) }
    var installOptionMode by remember(profileKey, pendingInstall?.path) { mutableIntStateOf(0) }
    var pendingDelete by remember(profileKey) { mutableStateOf<PackageFileItem?>(null) }
    var showBatchInstallDialog by remember(profileKey) { mutableStateOf(false) }
    var batchDeleteAfterInstall by remember(profileKey) { mutableStateOf(false) }
    var showDownloadUrlDialog by remember(profileKey) { mutableStateOf(false) }
    var remoteDownloadUrl by remember(profileKey) { mutableStateOf("") }
    var remoteDownloadTarget by remember(profileKey) { mutableStateOf(WebmanEndpoints.HDD_PACKAGES_DIR) }

    val pkgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.startLocalWebInstall(context, uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler {
        viewModel.navigateUp(onNavigateBack)
    }

    val title = when (uiState.step) {
        PackageStep.ROOT -> AppLocale.tr("Gerenciador de pacotes", "Package manager")
        PackageStep.NETWORK_CONTENT -> AppLocale.tr("Conteúdo da rede", "Network content")
        PackageStep.INSTALL_SOURCE_PICKER -> AppLocale.tr("Instalar arquivos de pacote", "Install package files")
        PackageStep.INSTALL_LIST -> uiState.selectedSource?.localizedTitle() ?: AppLocale.tr("Instalar pacotes", "Install packages")
        PackageStep.LOCAL_SERVER_HOSTING -> AppLocale.tr("Servidor web local", "Local web server")
        PackageStep.DELETE_SOURCE_PICKER -> AppLocale.tr("Excluir arquivos de pacote", "Delete package files")
        PackageStep.DELETE_LIST -> uiState.selectedSource?.localizedTitle() ?: AppLocale.tr("Excluir pacotes", "Delete packages")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateUp(onNavigateBack) },
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = AppLocale.tr("Voltar", "Back"),
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (uiState.step == PackageStep.NETWORK_CONTENT ||
                        uiState.step == PackageStep.INSTALL_LIST ||
                        uiState.step == PackageStep.DELETE_LIST
                    ) {
                        IconButton(
                            onClick = viewModel::reloadCurrentList,
                            enabled = !uiState.isLoading,
                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar lista", "Refresh list"))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val reducedMotion = rememberReducedMotion()
            val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

            AnimatedContent(
                targetState = uiState.step,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    } else if (targetState.depth() >= initialState.depth()) {
                        (slideInHorizontally(
                            animationSpec = tween(280, easing = WebmanMotion.EmphasizedDecelerate),
                            initialOffsetX = { it / 6 },
                        ) + fadeIn(tween(220, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(200, easing = WebmanMotion.EmphasizedAccelerate),
                                targetOffsetX = { -it / 10 },
                            ) + fadeOut(tween(150, easing = WebmanMotion.EmphasizedAccelerate)))
                    } else {
                        (slideInHorizontally(
                            animationSpec = tween(280, easing = WebmanMotion.EmphasizedDecelerate),
                            initialOffsetX = { -it / 10 },
                        ) + fadeIn(tween(220, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(200, easing = WebmanMotion.EmphasizedAccelerate),
                                targetOffsetX = { it / 6 },
                            ) + fadeOut(tween(150, easing = WebmanMotion.EmphasizedAccelerate)))
                    }
                },
                label = "packageStepTransition",
                modifier = Modifier
                    .widthIn(max = MdSpacing.maxContentWidth)
                    .fillMaxSize(),
            ) { currentStep ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    val conn = uiState.connectionState
                    if (conn is ConnectionState.Offline) {
                        item(key = "pkg_offline") {
                            OfflineBanner(
                                reason = conn.reason,
                                onRetry = viewModel::reloadCurrentList,
                                modifier = stepItemModifier(reducedMotion, placementSpec),
                            )
                        }
                    }

                    uiState.operationResult?.let { result ->
                        item(key = "pkg_operation_result") {
                            PackageOperationCard(
                                result = result,
                                modifier = stepItemModifier(reducedMotion, placementSpec),
                            )
                        }
                    }

                    uiState.statusNote?.let { note ->
                        item(key = "status_note") {
                            InfoNoteCard(
                                title = AppLocale.tr("Acompanhamento", "Status"),
                                message = note,
                                isError = false,
                                modifier = stepItemModifier(reducedMotion, placementSpec),
                            )
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        item(key = "error_note") {
                            InfoNoteCard(
                                title = AppLocale.tr("Não foi possível concluir", "Could not finish"),
                                message = err,
                                isError = true,
                                modifier = stepItemModifier(reducedMotion, placementSpec),
                            )
                        }
                    }

                    when (currentStep) {
                        PackageStep.ROOT -> {
                            item(key = "root_network") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.CloudDownload,
                                    title = AppLocale.tr("Conteúdo da rede", "Network content"),
                                    subtitle = AppLocale.tr("Itens em fila ou já baixados pela rede do console", "Items queued or already downloaded on the console"),
                                    enabled = uiState.isOnline,
                                    onClick = viewModel::openNetworkContent,
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "root_install") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.InstallMobile,
                                    title = AppLocale.tr("Instalar arquivos de pacote", "Install package files"),
                                    subtitle = AppLocale.tr("Escolha a origem dos arquivos .pkg e como instalá-los", "Choose where to install .pkg files from and how to install them"),
                                    onClick = viewModel::openInstallSources,
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "root_delete") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.DeleteOutline,
                                    title = AppLocale.tr("Excluir arquivos de pacote", "Delete package files"),
                                    subtitle = AppLocale.tr("Remova arquivos .pkg já instalados para liberar espaço", "Remove package files to free up storage"),
                                    onClick = viewModel::openDeleteSources,
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "root_download_url") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Download,
                                    title = AppLocale.tr("Baixar arquivo por URL no console", "Download file by URL on console"),
                                    subtitle = AppLocale.tr("Envia um link HTTP/HTTPS (até 240 caracteres) para download direto no console", "Send an HTTP or HTTPS link (up to 240 characters) for the console to download directly"),
                                    enabled = uiState.isOnline && !uiState.isBusy,
                                    onClick = { showDownloadUrlDialog = true },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                        }

                        PackageStep.INSTALL_SOURCE_PICKER -> {
                            item(key = "src_sys") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Storage,
                                    title = PackageSource.SYSTEM_STORAGE.localizedTitle(),
                                    subtitle = PackageSource.SYSTEM_STORAGE.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectInstallSource(PackageSource.SYSTEM_STORAGE) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "src_pkgs") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Folder,
                                    title = PackageSource.PACKAGES_FOLDER.localizedTitle(),
                                    subtitle = PackageSource.PACKAGES_FOLDER.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectInstallSource(PackageSource.PACKAGES_FOLDER) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "src_std") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Usb,
                                    title = PackageSource.STANDARD_FOLDER.localizedTitle(),
                                    subtitle = PackageSource.STANDARD_FOLDER.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectInstallSource(PackageSource.STANDARD_FOLDER) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "src_lan") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Lan,
                                    title = PackageSource.LAN_SERVER.localizedTitle(),
                                    subtitle = PackageSource.LAN_SERVER.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectInstallSource(PackageSource.LAN_SERVER) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "src_themes") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Palette,
                                    title = PackageSource.THEMES.localizedTitle(),
                                    subtitle = PackageSource.THEMES.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectInstallSource(PackageSource.THEMES) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "src_local") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Language,
                                    title = PackageSource.LOCAL_WEB_SERVER.localizedTitle(),
                                    subtitle = if (uiState.localServerAvailable) {
                                        PackageSource.LOCAL_WEB_SERVER.localizedSubtitle()
                                    } else {
                                        AppLocale.tr("Indisponível: conecte o celular ao mesmo Wi-Fi local do console", "Unavailable. Connect your phone to the same Wi-Fi network as the console.")
                                    },
                                    enabled = uiState.isOnline && uiState.localServerAvailable,
                                    onClick = { pkgPickerLauncher.launch(arrayOf("*/*")) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                        }

                        PackageStep.DELETE_SOURCE_PICKER -> {
                            item(key = "del_sys") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Storage,
                                    title = PackageSource.SYSTEM_STORAGE.localizedTitle(),
                                    subtitle = PackageSource.SYSTEM_STORAGE.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectDeleteSource(PackageSource.SYSTEM_STORAGE) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "del_pkgs") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Folder,
                                    title = PackageSource.PACKAGES_FOLDER.localizedTitle(),
                                    subtitle = PackageSource.PACKAGES_FOLDER.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectDeleteSource(PackageSource.PACKAGES_FOLDER) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                            item(key = "del_std") {
                                PackageMenuCard(
                                    icon = Icons.Rounded.Usb,
                                    title = PackageSource.STANDARD_FOLDER.localizedTitle(),
                                    subtitle = PackageSource.STANDARD_FOLDER.localizedSubtitle(),
                                    enabled = uiState.isOnline,
                                    onClick = { viewModel.selectDeleteSource(PackageSource.STANDARD_FOLDER) },
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                )
                            }
                        }

                        PackageStep.LOCAL_SERVER_HOSTING -> {
                            item(key = "local_hosting_card") {
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    modifier = stepItemModifier(reducedMotion, placementSpec),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(MdSpacing.md),
                                        verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                                    ) {
                                        Text(
                                            text = uiState.localServerFileName?.let(SetupFormParser::sanitizeServerText) ?: AppLocale.tr("Pacote selecionado", "Selected package"),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = AppLocale.tr("Endereço local: ${uiState.localServerUrl.orEmpty()}", "Local address: ${uiState.localServerUrl.orEmpty()}"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (uiState.localTotalBytes > 0) {
                                            val progress = (uiState.localBytesServed.toFloat() / uiState.localTotalBytes.toFloat())
                                                .coerceIn(0f, 1f)
                                            LinearWavyProgressIndicator(
                                                progress = { progress },
                                                amplitude = if (reducedMotion) { { 0f } } else WavyProgressIndicatorDefaults.indicatorAmplitude,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            Text(
                                                text = AppLocale.tr("Enviado: ${SystemMetrics.formatStorageBytes(uiState.localBytesServed)} / ${SystemMetrics.formatStorageBytes(uiState.localTotalBytes)}", "Sent: ${SystemMetrics.formatStorageBytes(uiState.localBytesServed)} / ${SystemMetrics.formatStorageBytes(uiState.localTotalBytes)}"),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                        Text(
                                            text = AppLocale.tr("Requisito: console no menu principal (XMB) e na mesma rede Wi-Fi.", "Keep the console in its main menu (XMB) and on the same Wi-Fi network."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                            OutlinedButton(
                                                onClick = { viewModel.navigateUp(onNavigateBack) },
                                                shapes = ButtonDefaults.shapes(),
                                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                            ) {
                                                Text(AppLocale.tr("Encerrar", "Stop"))
                                            }
                                            Button(
                                                onClick = viewModel::sendLocalServerInstallCommand,
                                                enabled = uiState.isOnline && !uiState.isBusy,
                                                shapes = ButtonDefaults.shapes(),
                                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                            ) {
                                                Text(AppLocale.tr("Instalar agora", "Install now"))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PackageStep.NETWORK_CONTENT,
                        PackageStep.INSTALL_LIST,
                        PackageStep.DELETE_LIST -> {
                            if (currentStep == PackageStep.NETWORK_CONTENT) {
                                item(key = "tv_hint") {
                                    InfoNoteCard(
                                        title = AppLocale.tr("Itens em Conteúdo da rede", "Network content items"),
                                        message = AppLocale.tr("Pacotes pendentes ou com fila do sistema podem exigir confirmação pela TV na bolha correspondente no menu principal (XMB).", "For pending or queued packages, you may need to select the package on TV from the main menu (XMB)."),
                                        isError = false,
                                        modifier = stepItemModifier(reducedMotion, placementSpec),
                                    )
                                }
                            }
                            if (uiState.isLoading) {
                                item(key = "loading_pkgs") {
                                    Box(
                                        modifier = stepItemModifier(reducedMotion, placementSpec).fillMaxWidth().padding(MdSpacing.lg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        WmandroidLogoLoadingIndicator(contained = true)
                                    }
                                }
                            } else if (uiState.items.isEmpty()) {
                                val isThemesTab = uiState.selectedSource == PackageSource.THEMES
                                item(key = "empty_pkgs") {
                                    InfoNoteCard(
                                        title = if (isThemesTab) AppLocale.tr("Nenhum tema .p3t encontrado", "No .p3t theme found") else AppLocale.tr("Nenhum arquivo .pkg encontrado", "No .pkg files found"),
                                        message = if (isThemesTab) {
                                            AppLocale.tr("Esta origem está vazia ou não possui temas disponíveis no momento.", "This source has no themes available right now.")
                                        } else {
                                            AppLocale.tr("Esta origem está vazia ou não possui pacotes disponíveis no momento.", "This source has no packages available right now.")
                                        },
                                        isError = false,
                                        modifier = stepItemModifier(reducedMotion, placementSpec),
                                    )
                                }
                            } else {
                                if (currentStep == PackageStep.INSTALL_LIST &&
                                    uiState.selectedSource != PackageSource.THEMES
                                ) {
                                    item(key = "install_all_batch") {
                                        FilledTonalButton(
                                            onClick = {
                                                batchDeleteAfterInstall = false
                                                showBatchInstallDialog = true
                                            },
                                            enabled = uiState.isOnline && !uiState.isBusy,
                                            shapes = ButtonDefaults.shapes(),
                                            modifier = stepItemModifier(reducedMotion, placementSpec)
                                                .fillMaxWidth()
                                                .heightIn(min = MdSpacing.minTouchTarget),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(MdSpacing.sm))
                                            Text(AppLocale.tr("Instalar todos da pasta", "Install all from folder"))
                                        }
                                    }
                                }
                                items(uiState.items, key = { it.path }) { pkg ->
                                    val isDeleteMode = currentStep == PackageStep.DELETE_LIST
                                    val isTheme = pkg.name.endsWith(".p3t", ignoreCase = true)
                                    PackageItemCard(
                                        item = pkg,
                                        actionLabel = when {
                                            isDeleteMode -> AppLocale.tr("Excluir", "Delete")
                                            isTheme -> AppLocale.tr("Instalar tema", "Install theme")
                                            else -> AppLocale.tr("Instalar", "Install")
                                        },
                                        isDestructive = isDeleteMode,
                                        enabled = uiState.isOnline && !uiState.isBusy,
                                        onAction = {
                                            if (isDeleteMode) {
                                                pendingDelete = pkg
                                            } else {
                                                installOptionMode = 0
                                                pendingInstall = pkg
                                            }
                                        },
                                        modifier = stepItemModifier(reducedMotion, placementSpec),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingInstall?.let { pkg ->
        val fileName = SetupFormParser.sanitizeServerText(pkg.name)
        val origin = SetupFormParser.sanitizeServerText(pkg.originLabel)
        val isTheme = pkg.name.endsWith(".p3t", ignoreCase = true)
        if (isTheme) {
            WebmanExpressiveDialog(
                title = AppLocale.tr("Instalar tema?", "Install theme?"),
                icon = Icons.Rounded.Palette,
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                message = AppLocale.tr("Arquivo: $fileName\nOrigem: $origin\n\nAplica ou registra o tema selecionado no console.", "File: $fileName\nSource: $origin\n\nApplies or registers the selected theme on the console."),
                confirmLabel = AppLocale.tr("Instalar", "Install"),
                onConfirm = {
                    pendingInstall = null
                    viewModel.installConsolePackage(pkg)
                },
                onDismiss = { pendingInstall = null },
            )
        } else {
            val allowDeleteAfter = !pkg.path.startsWith("/net", ignoreCase = true)
            val effectiveMode = if (!allowDeleteAfter && installOptionMode == 2) 0 else installOptionMode
            WebmanExpressiveDialog(
                title = AppLocale.tr("Instalar pacote?", "Install package?"),
                message = AppLocale.tr("Arquivo: $fileName\nOrigem: $origin", "File: $fileName\nSource: $origin"),
                confirmLabel = AppLocale.tr("Instalar", "Install"),
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                icon = Icons.Rounded.InstallMobile,
                isDestructive = effectiveMode == 2,
                onConfirm = {
                    pendingInstall = null
                    viewModel.installConsolePackage(
                        item = pkg,
                        deleteAfter = effectiveMode == 2,
                        conditional = effectiveMode == 1,
                    )
                },
                onDismiss = { pendingInstall = null },
            ) {
                listOf(
                    Triple(0, AppLocale.tr("Preservar instalador (.pkg)", "Keep package file (.pkg)"), true),
                    Triple(1, AppLocale.tr("Instalar apenas se o conteúdo ainda não estiver instalado", "Install only if the content is missing"), true),
                    Triple(2, AppLocale.tr("Excluir instalador após instalar", "Delete package file after installation"), allowDeleteAfter),
                ).forEach { (mode, label, optEnabled) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget)
                            .selectable(
                                selected = effectiveMode == mode,
                                enabled = optEnabled,
                                role = Role.RadioButton,
                                onClick = { installOptionMode = mode },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = effectiveMode == mode, enabled = optEnabled, onClick = null)
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (optEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showBatchInstallDialog) {
        val allowBatchDelete = uiState.items.isNotEmpty() &&
            uiState.items.all { it.path.substringBeforeLast('/', "").trimEnd('/') == WebmanEndpoints.HDD_PACKAGES_DIR }
        val effectiveBatchDelete = allowBatchDelete && batchDeleteAfterInstall
        WebmanExpressiveDialog(
            title = AppLocale.tr("Instalar todos da pasta?", "Install all from folder?"),
            message = AppLocale.tr("Enfileira a instalação de todos os pacotes encontrados nas pastas desta origem.", "Queues installation for all package files in this source’s folders."),
            confirmLabel = AppLocale.tr("Iniciar instalação", "Start installation"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.AutoMirrored.Rounded.PlaylistAddCheck,
            isDestructive = effectiveBatchDelete,
            onConfirm = {
                showBatchInstallDialog = false
                viewModel.installAllInCurrentSource(effectiveBatchDelete)
            },
            onDismiss = { showBatchInstallDialog = false },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .toggleable(
                        value = effectiveBatchDelete,
                        enabled = allowBatchDelete,
                        role = Role.Switch,
                        onValueChange = { batchDeleteAfterInstall = it },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                    Text(
                        text = if (effectiveBatchDelete) AppLocale.tr("Excluir .pkg após instalar", "Delete .pkg files after installation") else AppLocale.tr("Preservar arquivos .pkg", "Keep .pkg files"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = when {
                            !allowBatchDelete -> AppLocale.tr("A exclusão automática em lote só está disponível para a pasta de pacotes do armazenamento interno.", "Automatic batch deletion is available for the packages folder on internal storage.")
                            effectiveBatchDelete -> AppLocale.tr("Remove os instaladores do console ao concluir cada pacote.", "Deletes each package file after its installation finishes.")
                            else -> AppLocale.tr("Mantém os arquivos originais no armazenamento após a instalação.", "Keeps the original files in storage after installation.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = effectiveBatchDelete, enabled = allowBatchDelete, onCheckedChange = null)
            }
        }
    }

    if (showDownloadUrlDialog) {
        val urlLength = remoteDownloadUrl.trim().length
        val urlTooLong = urlLength > 240
        WebmanExpressiveDialog(
            title = AppLocale.tr("Baixar arquivo por URL no console", "Download file by URL on console"),
            message = AppLocale.tr("O próprio console fará o download direto para o armazenamento selecionado (limite de 240 caracteres).", "The console downloads the file to the selected location. The URL can be up to 240 characters long."),
            confirmLabel = AppLocale.tr("Baixar no console", "Download on console"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Download,
            confirmEnabled = uiState.isOnline && urlLength in 1..240 && !uiState.isBusy,
            onConfirm = {
                showDownloadUrlDialog = false
                viewModel.downloadRemoteUrl(remoteDownloadUrl, remoteDownloadTarget)
            },
            onDismiss = { showDownloadUrlDialog = false },
        ) {
            OutlinedTextField(
                value = remoteDownloadUrl,
                onValueChange = { remoteDownloadUrl = it },
                label = { Text(AppLocale.tr("URL HTTP/HTTPS", "HTTP/HTTPS URL")) },
                placeholder = { Text(AppLocale.tr("https://servidor/arquivo.pkg", "https://server/package.pkg")) },
                supportingText = {
                    Text(
                        text = if (urlTooLong) {
                            AppLocale.tr("$urlLength/240 caracteres (acima do limite permitido)", "$urlLength/240 characters (over limit)")
                        } else {
                            AppLocale.tr("$urlLength/240 caracteres", "$urlLength/240 characters")
                        },
                        color = if (urlTooLong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                isError = urlTooLong,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = AppLocale.tr("Destino no console", "Location on console"),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                FilterChip(
                    selected = remoteDownloadTarget == "/dev_hdd0/packages",
                    onClick = { remoteDownloadTarget = "/dev_hdd0/packages" },
                    label = { Text(AppLocale.tr("Pacotes internos", "Internal packages")) },
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                )
                FilterChip(
                    selected = remoteDownloadTarget == "/dev_hdd0",
                    onClick = { remoteDownloadTarget = "/dev_hdd0" },
                    label = { Text(AppLocale.tr("Raiz interna", "Internal storage root")) },
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                )
                FilterChip(
                    selected = remoteDownloadTarget == "",
                    onClick = { remoteDownloadTarget = "" },
                    label = { Text(AppLocale.tr("Padrão do servidor", "Server default")) },
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                )
            }
            OutlinedTextField(
                value = remoteDownloadTarget,
                onValueChange = { remoteDownloadTarget = it },
                label = { Text(AppLocale.tr("Caminho de destino (opcional)", "Destination path (optional)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingDelete?.let { pkg ->
        val fileName = SetupFormParser.sanitizeServerText(pkg.name)
        val origin = SetupFormParser.sanitizeServerText(pkg.originLabel)
        WebmanExpressiveDialog(
            title = AppLocale.tr("Excluir arquivo de pacote?", "Delete package file?"),
            icon = Icons.Rounded.DeleteOutline,
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            message = AppLocale.tr("Arquivo: $fileName\nOrigem: $origin\n\nEsta ação remove permanentemente o instalador (.pkg) do armazenamento do console.", "File: $fileName\nSource: $origin\n\nThis permanently removes the package file (.pkg) from the console’s storage."),
            confirmLabel = AppLocale.tr("Excluir", "Delete"),
            isDestructive = true,
            onConfirm = {
                pendingDelete = null
                viewModel.deletePackage(pkg)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private fun LazyItemScope.stepItemModifier(
    reducedMotion: Boolean,
    placementSpec: FiniteAnimationSpec<IntOffset>,
): Modifier = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)

private fun PackageStep.depth(): Int = when (this) {
    PackageStep.ROOT -> 0
    PackageStep.INSTALL_SOURCE_PICKER,
    PackageStep.DELETE_SOURCE_PICKER,
    PackageStep.NETWORK_CONTENT -> 1
    PackageStep.INSTALL_LIST,
    PackageStep.DELETE_LIST,
    PackageStep.LOCAL_SERVER_HOSTING -> 2
}

@Composable
private fun PackageMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, enabled = enabled)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            trailingContent = {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PackageItemCard(
    item: PackageFileItem,
    actionLabel: String,
    isDestructive: Boolean,
    enabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(
                    text = SetupFormParser.sanitizeServerText(item.name),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    append(SetupFormParser.sanitizeServerText(item.originLabel))
                    item.sizeText?.let { append(" • $it") }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onAction,
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                colors = if (isDestructive) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun InfoNoteCard(
    title: String,
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PackageOperationCard(result: PackageOperationResult, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (badgeColor, badgeTextColor) = when (result.status) {
        PackageOperationStatus.IN_PROGRESS -> colors.primaryContainer to colors.onPrimaryContainer
        PackageOperationStatus.COMPLETED -> colors.secondaryContainer to colors.onSecondaryContainer
        PackageOperationStatus.UNCONFIRMED -> colors.tertiaryContainer to colors.onTertiaryContainer
        PackageOperationStatus.FAILED -> colors.errorContainer to colors.onErrorContainer
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Surface(shape = MaterialTheme.shapes.small, color = badgeColor, contentColor = badgeTextColor) {
                Text(
                    text = result.status.localizedLabel(),
                    modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(result.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}
