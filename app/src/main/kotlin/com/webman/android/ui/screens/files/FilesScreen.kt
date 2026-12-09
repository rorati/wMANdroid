package com.webman.android.ui.screens.files

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.ConnectionState
import com.webman.android.model.FileEntry
import com.webman.android.model.FileSortOption
import com.webman.android.model.StorageRoot
import com.webman.android.model.StorageRootType
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.ConfirmActionDialog
import com.webman.android.ui.components.ConsoleSelectorChip
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.OfflineBanner
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilesScreen(
    viewModel: FilesViewModel,
    onOpenTransfers: () -> Unit,
    onOpenTextEditor: () -> Unit = {},
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    isActiveTab: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current

    val profileKey = uiState.activeProfile?.connectionKey()
    var showFolderMenu by remember(profileKey) { mutableStateOf(false) }
    var showSortDialog by remember(profileKey) { mutableStateOf(false) }
    var showNewFolderDialog by remember(profileKey) { mutableStateOf(false) }
    var newFolderName by remember(profileKey) { mutableStateOf("") }
    var showRipDiscConfirm by remember(profileKey) { mutableStateOf(false) }

    var pendingRename by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var renameText by remember(profileKey) { mutableStateOf("") }
    var pendingDelete by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var pendingRmdir by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var pendingChmod by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var chmodOctalDraft by remember(profileKey) { mutableStateOf("0777") }
    var pendingZip by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var zipDestPath by remember(profileKey) { mutableStateOf("") }
    var pendingUnzip by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var unzipDestDraft by remember(profileKey) { mutableStateOf("") }
    var pendingCopyToUsb by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var pendingOverwriteConflict by remember(profileKey) { mutableStateOf<String?>(null) }
    var pendingSwapTarget by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var pendingParamSfoPatch by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var sfoKeyDraft by remember(profileKey) { mutableStateOf("TITLE") }
    var sfoOpDraft by remember(profileKey) { mutableStateOf("=") }
    var sfoValDraft by remember(profileKey) { mutableStateOf("") }
    var hexFindDraft by remember(profileKey) { mutableStateOf("") }
    var pendingDownloadTarget by remember(profileKey) { mutableStateOf<FileEntry?>(null) }
    var pendingUploadUri by remember(profileKey) { mutableStateOf<Uri?>(null) }

    val folderTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        val entry = pendingDownloadTarget
        pendingDownloadTarget = null
        if (treeUri != null && entry != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.startDownload(entry, treeUri, rememberDefault = uiState.defaultDownloadTreeUri == null)
        }
    }

    val uploadFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { fileUri ->
        if (fileUri != null) {
            pendingUploadUri = fileUri
        }
    }

    LaunchedEffect(profileKey, isActiveTab) {
        if (isActiveTab) viewModel.ensureLoaded()
    }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = uiState.isInDirectory && isActiveTab) {
        viewModel.navigateUp()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (uiState.isInDirectory) {
                        IconButton(onClick = { viewModel.navigateUp() }, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = AppLocale.tr("Voltar", "Back"),
                            )
                        }
                    }
                },
                title = {
                    Column {
                        Text(AppLocale.tr("Arquivos", "Files"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        uiState.currentPath?.let { path ->
                            Text(
                                text = path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTransfers, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        BadgedBox(
                            badge = {
                                if (uiState.activeTransferCount > 0) {
                                    Badge { Text("${uiState.activeTransferCount}") }
                                }
                            },
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = AppLocale.tr("Histórico de transferências", "Transfer history"),
                            )
                        }
                    }
                    if (!uiState.isInDirectory) {
                        ConsoleSelectorChip(
                            profile = uiState.activeProfile,
                            connectionState = uiState.connectionState,
                            onClick = onOpenConsoleSwitcher,
                        )
                    } else {
                        Box {
                            IconButton(onClick = { showFolderMenu = true }, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = AppLocale.tr("Ações da pasta", "Folder actions"),
                                )
                            }
                            DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Nova pasta", "New folder")) },
                                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                    enabled = uiState.isOnline && uiState.isCurrentWritable && !uiState.isLite,
                                    onClick = {
                                        showFolderMenu = false
                                        newFolderName = ""
                                        showNewFolderDialog = true
                                    },
                                )
                                uiState.clipboard?.let { clip ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                AppLocale.tr(
                                                    "Colar (${clip.entry.name})",
                                                    "Paste (${clip.entry.name})",
                                                ),
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null) },
                                        enabled = uiState.isOnline && uiState.isCurrentWritable && !uiState.isLite,
                                        onClick = {
                                            showFolderMenu = false
                                            if (viewModel.hasConflictInCurrentDir(clip.entry.name)) {
                                                pendingOverwriteConflict = clip.entry.name
                                            } else {
                                                viewModel.pasteClipboard(overwrite = false)
                                            }
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (uiState.isCurrentWritable) {
                                                AppLocale.tr("Enviar arquivo", "Upload file")
                                            } else {
                                                AppLocale.tr("Enviar arquivo (somente leitura)", "Upload file (read-only)")
                                            },
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                    enabled = uiState.isOnline && uiState.isCurrentWritable,
                                    onClick = {
                                        showFolderMenu = false
                                        uploadFilePicker.launch(arrayOf("*/*"))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Criar pastas padrão", "Create default folders")) },
                                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                    enabled = uiState.isOnline && !uiState.isLite,
                                    onClick = {
                                        showFolderMenu = false
                                        viewModel.createDefaultIsoFolders()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Ripar unidade de disco", "Rip optical disc")) },
                                    leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                                    enabled = uiState.isOnline && !uiState.isLite,
                                    onClick = {
                                        showFolderMenu = false
                                        showRipDiscConfirm = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Atualizar pasta", "Refresh folder")) },
                                    onClick = {
                                        showFolderMenu = false
                                        viewModel.refreshCurrent()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Abortar cópia no console", "Abort console copy")) },
                                    enabled = uiState.isOnline && !uiState.isLite,
                                    onClick = {
                                        showFolderMenu = false
                                        viewModel.abortFileCopy()
                                    },
                                )
                            }
                        }
                    }
                    AppSettingsButton(onClick = onOpenAppSettings)
                },
            )
        },
    ) { innerPadding ->
        if (showRipDiscConfirm) {
            WebmanExpressiveDialog(
                title = AppLocale.tr("Ripar disco óptico?", "Rip optical disc?"),
                message = AppLocale.tr(
                    "Copia o conteúdo do disco inserido na unidade óptica para a pasta padrão de backups no armazenamento interno do console.",
                    "Copies the contents of the disc in the optical drive to the default backups folder on internal storage.",
                ),
                confirmLabel = AppLocale.tr("Iniciar cópia", "Start copy"),
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                icon = Icons.Rounded.Album,
                onConfirm = {
                    showRipDiscConfirm = false
                    viewModel.ripDiscToHdd()
                },
                onDismiss = { showRipDiscConfirm = false },
            )
        }
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            val reducedMotion = rememberReducedMotion()
            val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

            Column(modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize()) {
                AnimatedVisibility(
                    visible = uiState.isInDirectory,
                    enter = if (reducedMotion) fadeIn(tween(80)) else expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(tween(200)),
                    exit = if (reducedMotion) fadeOut(tween(80)) else shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(tween(150)),
                ) {
                    Column {
                        // Busca e ordenação na pasta aberta
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = viewModel::onSearchQueryChange,
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text(
                                        text = when (uiState.searchMode) {
                                            FileSearchMode.LOCAL -> AppLocale.tr("Filtrar nesta pasta", "Filter this folder")
                                            FileSearchMode.SERVER_DIR -> AppLocale.tr("Buscar na pasta (servidor)", "Search folder (server)")
                                            FileSearchMode.RECURSIVE -> AppLocale.tr("Buscar em subpastas", "Search subfolders")
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (uiState.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = AppLocale.tr("Limpar", "Clear"))
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (uiState.isServerSearch) {
                                            viewModel.runDirectorySearch()
                                        }
                                    },
                                ),
                                singleLine = true,
                                shape = CircleShape,
                            )
                            FilledTonalButton(
                                onClick = { showSortDialog = true },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(uiState.sortOption.localizedLabel(), maxLines = 1)
                            }
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MdSpacing.md)
                                .padding(bottom = MdSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            FilterChip(
                                selected = uiState.searchMode == FileSearchMode.LOCAL,
                                onClick = { viewModel.setSearchMode(FileSearchMode.LOCAL) },
                                label = { Text(FileSearchMode.LOCAL.localizedLabel()) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                            FilterChip(
                                selected = uiState.searchMode == FileSearchMode.SERVER_DIR,
                                onClick = { viewModel.setSearchMode(FileSearchMode.SERVER_DIR) },
                                enabled = uiState.isOnline,
                                label = { Text(FileSearchMode.SERVER_DIR.localizedLabel()) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                            FilterChip(
                                selected = uiState.searchMode == FileSearchMode.RECURSIVE,
                                onClick = { viewModel.setSearchMode(FileSearchMode.RECURSIVE) },
                                enabled = uiState.isOnline && !uiState.isLite,
                                label = { Text(FileSearchMode.RECURSIVE.localizedLabel()) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                            if (uiState.isServerSearch) {
                                FilledTonalButton(
                                    onClick = viewModel::runDirectorySearch,
                                    enabled = uiState.isOnline && uiState.searchQuery.isNotBlank() && !uiState.isSearchingRecursive,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Buscar", "Search"))
                                }
                            }
                        }

                        if (uiState.isSearchingRecursive) {
                            LinearWavyProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                            )
                        }

                        if (!uiState.isCurrentWritable) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                            ) {
                                Text(
                                    text = AppLocale.tr(
                                        "Esta origem é somente leitura: ações de gravação e envio de arquivos ficam desativadas.",
                                        "This storage root is read-only: write and upload actions are disabled.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(MdSpacing.sm),
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = Pair(uiState.currentPath, uiState.isLoading),
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                        } else {
                            fadeIn(tween(220, easing = WebmanMotion.EmphasizedDecelerate)) togetherWith
                                fadeOut(tween(140, easing = WebmanMotion.EmphasizedAccelerate))
                        }
                    },
                    label = "filesDirectoryContent",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { (pathKey, loadingKey) ->
                    val inDir = pathKey != null
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        val conn = uiState.connectionState
                        if (conn is ConnectionState.Offline) {
                            item(key = "offline_files") {
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                OfflineBanner(reason = conn.reason, onRetry = viewModel::reconnect, modifier = itemMod)
                            }
                        }

                        if (uiState.errorMessage != null) {
                            item(key = "files_error") {
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ),
                                    modifier = itemMod,
                                ) {
                                    Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                        Text(uiState.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
                                        Button(
                                            onClick = viewModel::refreshCurrent,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.onErrorContainer,
                                                contentColor = MaterialTheme.colorScheme.errorContainer,
                                            ),
                                            shapes = ButtonDefaults.shapes(),
                                            modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                        ) { Text(AppLocale.tr("Tentar novamente", "Try again")) }
                                    }
                                }
                            }
                        }

                        if (loadingKey) {
                            item(key = "loading_files") {
                                Box(modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg), contentAlignment = Alignment.Center) {
                                    WmandroidLogoLoadingIndicator()
                                }
                            }
                        } else if (!inDir) {
                            if (uiState.roots.isEmpty()) {
                                item(key = "no_roots") {
                                    Text(
                                        text = AppLocale.tr(
                                            "Nenhuma origem de armazenamento disponível no momento.",
                                            "No storage roots available at the moment.",
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                items(uiState.roots, key = { it.path }) { root ->
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    StorageRootCard(
                                        root = root,
                                        isOnline = uiState.isOnline,
                                        isLite = uiState.isLite,
                                        onClick = { viewModel.openDirectory(root.path) },
                                        onFakeEject = { viewModel.usbFakeEject(root) },
                                        onFakeInsert = { viewModel.usbFakeInsert(root) },
                                        modifier = itemMod,
                                    )
                                }
                            }
                        } else {
                            if (uiState.filteredEntries.isEmpty()) {
                                item(key = "empty_dir") {
                                    Text(
                                        text = if (uiState.searchQuery.isNotBlank()) {
                                            AppLocale.tr("Nenhum item encontrado para a busca.", "No items found for this search.")
                                        } else {
                                            AppLocale.tr("Pasta vazia.", "Empty folder.")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                items(uiState.filteredEntries, key = { it.path }) { entry ->
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    FileEntryRowCard(
                                        entry = entry,
                                        isOnline = uiState.isOnline,
                                        isLite = uiState.isLite,
                                        canWrite = uiState.isCurrentWritable,
                                        hasClipboard = uiState.clipboard != null,
                                        canSwapWithClipboard = uiState.clipboard != null && uiState.clipboard?.entry?.path != entry.path,
                                        hasUsb = uiState.usbRoots.isNotEmpty(),
                                        onOpen = {
                                            if (entry.isDirectory) {
                                                viewModel.openDirectory(entry.path)
                                            } else {
                                                val defaultUri = uiState.defaultDownloadTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                                if (defaultUri != null) {
                                                    viewModel.startDownload(entry, defaultUri)
                                                } else {
                                                    pendingDownloadTarget = entry
                                                    folderTreePicker.launch(null)
                                                }
                                            }
                                        },
                                        onMount = { viewModel.mountEntry(entry) },
                                        onRename = {
                                            renameText = entry.name
                                            pendingRename = entry
                                        },
                                        onDelete = { pendingDelete = entry },
                                        onRemoveEmptyDir = { pendingRmdir = entry },
                                        onChmod = {
                                            chmodOctalDraft = "0777"
                                            pendingChmod = entry
                                        },
                                        onFolderSize = { viewModel.calculateFolderSize(entry) },
                                        onCut = { viewModel.setClipboard(entry, ClipboardMode.MOVE) },
                                        onCopy = { viewModel.setClipboard(entry, ClipboardMode.COPY) },
                                        onPasteIntoCurrent = {
                                            val clip = uiState.clipboard ?: return@FileEntryRowCard
                                            if (viewModel.hasConflictInCurrentDir(clip.entry.name)) {
                                                pendingOverwriteConflict = clip.entry.name
                                            } else {
                                                viewModel.pasteClipboard(overwrite = false)
                                            }
                                        },
                                        onSwapWithClipboard = { pendingSwapTarget = entry },
                                        onZip = {
                                            zipDestPath = ""
                                            pendingZip = entry
                                        },
                                        onUnzip = {
                                            unzipDestDraft = ""
                                            pendingUnzip = entry
                                        },
                                        onMd5 = { viewModel.calculateMd5(entry) },
                                        onInspectHex = {
                                            hexFindDraft = ""
                                            viewModel.inspectHex(entry.path)
                                        },
                                        onViewParamSfo = { viewModel.viewParamSfo(entry) },
                                        onPatchParamSfo = {
                                            sfoKeyDraft = "TITLE"
                                            sfoOpDraft = "="
                                            sfoValDraft = ""
                                            pendingParamSfoPatch = entry
                                        },
                                        onEditText = {
                                            viewModel.openTextFile(entry.path)
                                            onOpenTextEditor()
                                        },
                                        onRunScript = { viewModel.requestScriptPreview(entry) },
                                        onLoadSprx = { viewModel.loadSprxFile(entry) },
                                        onInstallPkgOrTheme = { viewModel.installPackageOrTheme(entry) },
                                        onFixCompatibility = { viewModel.fixMountedOrDirGame(entry) },
                                        onCopyToUsb = { pendingCopyToUsb = entry },
                                        onDownload = {
                                            val defaultUri = uiState.defaultDownloadTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                            if (defaultUri != null) {
                                                viewModel.startDownload(entry, defaultUri)
                                            } else {
                                                pendingDownloadTarget = entry
                                                folderTreePicker.launch(null)
                                            }
                                        },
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

    if (showSortDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Ordenar por", "Sort by"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.AutoMirrored.Rounded.Sort,
            onDismiss = { showSortDialog = false },
        ) {
            FileSortOption.entries.forEach { opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = uiState.sortOption == opt,
                            role = Role.RadioButton,
                            onClick = {
                                viewModel.setSortOption(opt)
                                showSortDialog = false
                            },
                        )
                        .padding(horizontal = MdSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    RadioButton(selected = uiState.sortOption == opt, onClick = null)
                    Text(opt.localizedLabel())
                }
            }
        }
    }

    if (showNewFolderDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Nova pasta", "New folder"),
            confirmLabel = AppLocale.tr("Criar", "Create"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.CreateNewFolder,
            confirmEnabled = newFolderName.isNotBlank(),
            onConfirm = {
                showNewFolderDialog = false
                viewModel.createFolder(newFolderName)
            },
            onDismiss = { showNewFolderDialog = false },
        ) {
            OutlinedTextField(
                value = newFolderName,
                onValueChange = { newFolderName = it },
                label = { Text(AppLocale.tr("Nome da pasta", "Folder name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingRename?.let { target ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Renomear item", "Rename item"),
            confirmLabel = AppLocale.tr("Renomear", "Rename"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            confirmEnabled = renameText.isNotBlank(),
            onConfirm = {
                pendingRename = null
                viewModel.renameEntry(target, renameText)
            },
            onDismiss = { pendingRename = null },
        ) {
            OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it },
                label = { Text(AppLocale.tr("Novo nome", "New name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingDelete?.let { target ->
        ConfirmActionDialog(
            title = AppLocale.tr("Excluir item?", "Delete item?"),
            message = AppLocale.tr(
                "Nome: ${target.name}\nLocalização: ${target.path}\n\nEsta ação remove permanentemente o item do console.",
                "Name: ${target.name}\nLocation: ${target.path}\n\nThis permanently removes the item from the console.",
            ),
            confirmLabel = AppLocale.tr("Excluir", "Delete"),
            isDestructive = true,
            onConfirm = {
                pendingDelete = null
                viewModel.deleteEntry(target)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    pendingRmdir?.let { target ->
        ConfirmActionDialog(
            title = AppLocale.tr("Remover pasta vazia?", "Remove empty folder?"),
            message = AppLocale.tr(
                "Pasta: ${target.path}\n\nRemove somente se o diretório estiver vazio no armazenamento do console.",
                "Folder: ${target.path}\n\nRemoves only if the directory is empty on console storage.",
            ),
            confirmLabel = AppLocale.tr("Remover", "Remove"),
            isDestructive = true,
            onConfirm = {
                pendingRmdir = null
                viewModel.removeEmptyDir(target)
            },
            onDismiss = { pendingRmdir = null },
        )
    }

    pendingChmod?.let { target ->
        val cleanOctal = chmodOctalDraft.trim()
        val octalValid = cleanOctal.isEmpty() || (cleanOctal.length in 3..4 && cleanOctal.all { it in '0'..'7' })
        WebmanExpressiveDialog(
            title = AppLocale.tr("Alterar permissões", "Change permissions"),
            message = AppLocale.tr(
                "Aplicar permissões octais em ${target.path}. O padrão 0777 libera leitura/gravação completa.",
                "Apply octal permissions to ${target.path}. Default 0777 grants full read/write access.",
            ),
            confirmLabel = AppLocale.tr("Aplicar", "Apply"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            confirmEnabled = octalValid && uiState.isOnline && !uiState.isBusy,
            onConfirm = {
                pendingChmod = null
                viewModel.chmodEntryWithMode(target, cleanOctal.ifBlank { null })
            },
            onDismiss = { pendingChmod = null },
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                listOf("0777", "0755", "0666", "0644").forEach { mode ->
                    FilterChip(
                        selected = chmodOctalDraft.trim() == mode,
                        onClick = { chmodOctalDraft = mode },
                        label = { Text(mode) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            OutlinedTextField(
                value = chmodOctalDraft,
                onValueChange = { if (it.length <= 4) chmodOctalDraft = it },
                label = { Text(AppLocale.tr("Modo octal (3–4 dígitos, 0–7)", "Octal mode (3–4 digits, 0–7)")) },
                isError = !octalValid,
                supportingText = if (!octalValid) {
                    { Text(AppLocale.tr("Informe de 3 a 4 dígitos octais (0–7).", "Enter 3 to 4 octal digits (0–7).")) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (uiState.isCalculatingFolderSize || uiState.folderSizeSummary != null) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Tamanho da pasta", "Folder size"),
            dismissLabel = if (uiState.isCalculatingFolderSize) {
                AppLocale.tr("Cancelar", "Cancel")
            } else {
                AppLocale.tr("Fechar", "Close")
            },
            dismissVisible = true,
            onDismiss = viewModel::dismissFolderSize,
        ) {
            Text(uiState.folderSizeTargetName.orEmpty(), style = MaterialTheme.typography.titleSmall)
            if (uiState.isCalculatingFolderSize) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    LoadingIndicator(modifier = Modifier.size(22.dp))
                    Text(AppLocale.tr("Calculando tamanho no console...", "Calculating size on console..."))
                }
            } else {
                Text(uiState.folderSizeSummary.orEmpty())
            }
        }
    }

    pendingZip?.let { dir ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Compactar pasta em ZIP", "Zip folder"),
            message = AppLocale.tr(
                "Requer edição Full com Cobra e menu principal (XMB). Se desejar salvar em outro diretório, informe a pasta de destino:",
                "Requires Full edition with Cobra and main menu (XMB). To save in another directory, enter the destination folder:",
            ),
            confirmLabel = AppLocale.tr("Compactar", "Zip"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            onConfirm = {
                pendingZip = null
                viewModel.zipFolder(dir, zipDestPath)
            },
            onDismiss = { pendingZip = null },
        ) {
            OutlinedTextField(
                value = zipDestPath,
                onValueChange = { zipDestPath = it },
                label = {
                    Text(
                        AppLocale.tr(
                            "Pasta de destino (opcional — vazio = mesma pasta)",
                            "Destination folder (optional — empty = same folder)",
                        ),
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingUnzip?.let { archive ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Descompactar ${archive.name}", "Unzip ${archive.name}"),
            message = AppLocale.tr(
                "Extrai o conteúdo do arquivo ZIP no console. Deixe vazio para extrair na pasta atual:",
                "Extracts the ZIP archive contents on the console. Leave empty to extract in the current folder:",
            ),
            confirmLabel = AppLocale.tr("Extrair", "Extract"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            onConfirm = {
                pendingUnzip = null
                viewModel.unzipEntry(archive, unzipDestDraft)
            },
            onDismiss = { pendingUnzip = null },
        ) {
            OutlinedTextField(
                value = unzipDestDraft,
                onValueChange = { unzipDestDraft = it },
                label = { Text(AppLocale.tr("Pasta de destino (opcional)", "Destination folder (optional)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingCopyToUsb?.let { item ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Copiar para USB", "Copy to USB"),
            message = AppLocale.tr(
                "Escolha o dispositivo USB de destino para ${item.name}:",
                "Choose the destination USB drive for ${item.name}:",
            ),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            onDismiss = { pendingCopyToUsb = null },
        ) {
            uiState.usbRoots.forEach { usb ->
                FilledTonalButton(
                    onClick = {
                        pendingCopyToUsb = null
                        viewModel.copyToUsb(item, usb)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Text("${usb.label} (${usb.path})")
                }
            }
        }
    }

    pendingOverwriteConflict?.let { fileName ->
        val isMove = uiState.clipboard?.mode == ClipboardMode.MOVE
        ConfirmActionDialog(
            title = AppLocale.tr("Conflito de nome no destino", "Destination name conflict"),
            message = if (isMove) {
                AppLocale.tr(
                    "Já existe um item chamado \"$fileName\" em ${uiState.currentPath}.\nAo mover, o console pode recusar substituir itens existentes.",
                    "An item named \"$fileName\" already exists in ${uiState.currentPath}.\nWhen moving, the console may refuse to overwrite existing items.",
                )
            } else {
                AppLocale.tr(
                    "Já existe um item chamado \"$fileName\" em ${uiState.currentPath}.\nDeseja copiar e substituir o item existente?",
                    "An item named \"$fileName\" already exists in ${uiState.currentPath}.\nDo you want to copy and overwrite the existing item?",
                )
            },
            confirmLabel = if (isMove) {
                AppLocale.tr("Tentar mover", "Try moving")
            } else {
                AppLocale.tr("Copiar e substituir", "Copy and overwrite")
            },
            isDestructive = true,
            onConfirm = {
                pendingOverwriteConflict = null
                viewModel.pasteClipboard(overwrite = !isMove)
            },
            onDismiss = { pendingOverwriteConflict = null },
        )
    }

    pendingSwapTarget?.let { target ->
        val clipName = uiState.clipboard?.entry?.name.orEmpty()
        ConfirmActionDialog(
            title = AppLocale.tr("Trocar arquivos entre si?", "Swap files?"),
            message = AppLocale.tr(
                "Troca os caminhos entre \"$clipName\" (área de transferência) e \"${target.name}\" diretamente no armazenamento do console.",
                "Swaps paths between \"$clipName\" (clipboard) and \"${target.name}\" directly on console storage.",
            ),
            confirmLabel = AppLocale.tr("Trocar", "Swap"),
            onConfirm = {
                pendingSwapTarget = null
                viewModel.swapWithClipboard(target)
            },
            onDismiss = { pendingSwapTarget = null },
        )
    }

    pendingParamSfoPatch?.let { entry ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Editar / Patch PARAM.SFO", "Edit / Patch PARAM.SFO"),
            message = AppLocale.tr(
                "Altera um campo em ${entry.name} (o servidor cria backup .bak antes de gravar).",
                "Modifies a field in ${entry.name} (server creates a .bak backup before writing).",
            ),
            confirmLabel = AppLocale.tr("Aplicar patch", "Apply patch"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Edit,
            confirmEnabled = sfoKeyDraft.isNotBlank() && sfoValDraft.isNotBlank() && uiState.isOnline && !uiState.isBusy,
            onConfirm = {
                pendingParamSfoPatch = null
                viewModel.patchParamSfo(entry.path, sfoKeyDraft, sfoOpDraft, sfoValDraft)
            },
            onDismiss = { pendingParamSfoPatch = null },
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf("TITLE", "APP_VER", "CATEGORY", "ATTRIBUTE").forEach { k ->
                    FilterChip(
                        selected = sfoKeyDraft == k,
                        onClick = { sfoKeyDraft = k },
                        label = { Text(k) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            OutlinedTextField(
                value = sfoKeyDraft,
                onValueChange = { sfoKeyDraft = it },
                label = { Text(AppLocale.tr("Chave PARAM.SFO", "PARAM.SFO key")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf(
                    "=" to AppLocale.tr("Definir (=)", "Set (=)"),
                    "+" to AppLocale.tr("Somar (+)", "Add (+)"),
                    "-" to AppLocale.tr("Remover (-)", "Remove (-)"),
                ).forEach { (op, label) ->
                    FilterChip(
                        selected = sfoOpDraft == op,
                        onClick = { sfoOpDraft = op },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            OutlinedTextField(
                value = sfoValDraft,
                onValueChange = { sfoValDraft = it },
                label = { Text(AppLocale.tr("Novo valor", "New value")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (uiState.hexViewResult != null || uiState.isLoadingHex || uiState.hexError != null) {
        val hexRes = uiState.hexViewResult
        WebmanExpressiveDialog(
            title = AppLocale.tr("Visualizador Hexadecimal", "Hex Viewer"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Memory,
            onDismiss = viewModel::dismissHexView,
        ) {
            hexRes?.let { res ->
                Text(
                    text = "${res.path} • Offset ${res.offsetHex}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (uiState.isLoadingHex) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                    Text(AppLocale.tr("Lendo bytes no console...", "Reading bytes on console..."))
                }
            }
            uiState.hexError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            hexRes?.let { res ->
                OutlinedTextField(
                    value = hexFindDraft,
                    onValueChange = { hexFindDraft = it },
                    label = { Text(AppLocale.tr("Buscar texto ou hex", "Search text or hex")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                    OutlinedButton(
                        onClick = {
                            res.prevOffsetHex?.let { prev ->
                                viewModel.inspectHex(res.path, prev, hexFindDraft)
                            }
                        },
                        enabled = res.prevOffsetHex != null && !uiState.isLoadingHex && uiState.isOnline,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Anterior", "Previous")) }
                    FilledTonalButton(
                        onClick = { viewModel.inspectHex(res.path, res.offsetHex, hexFindDraft) },
                        enabled = hexFindDraft.isNotBlank() && !uiState.isLoadingHex && uiState.isOnline,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Buscar", "Search")) }
                    OutlinedButton(
                        onClick = {
                            res.nextOffsetHex?.let { next ->
                                viewModel.inspectHex(res.path, next, hexFindDraft)
                            }
                        },
                        enabled = res.nextOffsetHex != null && !uiState.isLoadingHex && uiState.isOnline,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Próximo", "Next")) }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = res.dumpText.ifBlank { AppLocale.tr("(sem dados retornados)", "(no data returned)") },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }
        }
    }

    uiState.scriptPreviewPath?.let { scriptPath ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Executar script no console?", "Run script on console?"),
            message = AppLocale.tr(
                "Revise os comandos antes de executar $scriptPath:",
                "Review the commands before running $scriptPath:",
            ),
            confirmLabel = AppLocale.tr("Executar script", "Run script"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.PlayArrow,
            isDestructive = true,
            confirmEnabled = !uiState.isLoadingScriptPreview && uiState.isOnline && !uiState.isBusy,
            onConfirm = viewModel::confirmRunScript,
            onDismiss = viewModel::dismissScriptPreview,
        ) {
            if (uiState.isLoadingScriptPreview) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                    Text(AppLocale.tr("Carregando conteúdo do script...", "Loading script contents..."))
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.scriptPreviewContent.orEmpty().ifBlank { AppLocale.tr("(script vazio)", "(empty script)") },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }
        }
    }

    pendingUploadUri?.let { uri ->
        ConfirmActionDialog(
            title = AppLocale.tr("Enviar arquivo para o console?", "Upload file to console?"),
            message = AppLocale.tr(
                "Destino no console: ${uiState.currentPath}\n\nO envio será feito via FTP (1 transferência ativa por vez).",
                "Console destination: ${uiState.currentPath}\n\nUpload will use FTP (1 active transfer at a time).",
            ),
            confirmLabel = AppLocale.tr("Enviar", "Upload"),
            onConfirm = {
                pendingUploadUri = null
                viewModel.startUpload(uri)
            },
            onDismiss = { pendingUploadUri = null },
        )
    }

    val inspectionTitle = uiState.inspectionTitle
    val inspectionResult = uiState.inspectionResult
    if (inspectionTitle != null && inspectionResult != null) {
        WebmanExpressiveDialog(
            title = inspectionTitle,
            message = inspectionResult,
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissLabel = AppLocale.tr("Voltar", "Back"),
            icon = Icons.Rounded.Description,
            onConfirm = viewModel::dismissInspection,
            onDismiss = viewModel::dismissInspection,
        )
    }
}

@Composable
private fun StorageRootCard(
    root: StorageRoot,
    isOnline: Boolean,
    isLite: Boolean,
    onClick: () -> Unit,
    onFakeEject: () -> Unit,
    onFakeInsert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var usbMenuExpanded by remember { mutableStateOf(false) }
    val icon = when (root.type) {
        StorageRootType.INTERNAL -> Icons.Rounded.Storage
        StorageRootType.USB -> Icons.Rounded.Usb
        StorageRootType.NETWORK -> Icons.Rounded.Lan
        StorageRootType.DISC -> Icons.Rounded.Album
        StorageRootType.SYSTEM -> Icons.Rounded.Folder
    }
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, enabled = isOnline)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = isOnline,
                onClick = onClick,
            ),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(root.label, style = MaterialTheme.typography.titleMedium) },
            supportingContent = {
                val sub = listOfNotNull(
                    root.path,
                    root.freeText,
                    if (!root.isWritable) AppLocale.tr("Somente leitura", "Read-only") else null,
                ).joinToString(" • ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            trailingContent = if (root.type == StorageRootType.USB) {
                {
                    Box {
                        IconButton(
                            onClick = { usbMenuExpanded = true },
                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = AppLocale.tr("Ações de ${root.label}", "Actions for ${root.label}"),
                            )
                        }
                        DropdownMenu(expanded = usbMenuExpanded, onDismissRequest = { usbMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Simular ejeção USB", "Simulate USB eject")) },
                                leadingIcon = { Icon(Icons.Rounded.Eject, contentDescription = null) },
                                enabled = isOnline && !isLite,
                                onClick = { usbMenuExpanded = false; onFakeEject() },
                            )
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Simular inserção USB", "Simulate USB insert")) },
                                leadingIcon = { Icon(Icons.Rounded.Usb, contentDescription = null) },
                                enabled = isOnline && !isLite,
                                onClick = { usbMenuExpanded = false; onFakeInsert() },
                            )
                        }
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun FileEntryRowCard(
    entry: FileEntry,
    isOnline: Boolean,
    isLite: Boolean,
    canWrite: Boolean,
    hasClipboard: Boolean,
    canSwapWithClipboard: Boolean,
    hasUsb: Boolean,
    onOpen: () -> Unit,
    onMount: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveEmptyDir: () -> Unit,
    onChmod: () -> Unit,
    onFolderSize: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onPasteIntoCurrent: () -> Unit,
    onSwapWithClipboard: () -> Unit,
    onZip: () -> Unit,
    onUnzip: () -> Unit,
    onMd5: () -> Unit,
    onInspectHex: () -> Unit,
    onViewParamSfo: () -> Unit,
    onPatchParamSfo: () -> Unit,
    onEditText: () -> Unit,
    onRunScript: () -> Unit,
    onLoadSprx: () -> Unit,
    onInstallPkgOrTheme: () -> Unit,
    onFixCompatibility: () -> Unit,
    onCopyToUsb: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, enabled = isOnline)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = isOnline,
                onClick = onOpen,
            ),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
                Icon(
                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                    contentDescription = null,
                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            headlineContent = {
                Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            supportingContent = {
                val info = buildList {
                    add(
                        if (entry.isDirectory) AppLocale.tr("Pasta", "Folder")
                        else AppLocale.tr("Arquivo", "File"),
                    )
                    entry.sizeText?.let { add(it) }
                    entry.modifiedDate?.let { add(it) }
                }.joinToString(" • ")
                Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            },
            trailingContent = {
                Box {
                    IconButton(onClick = { expanded = true }, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = AppLocale.tr("Ações de ${entry.name}", "Actions for ${entry.name}"),
                        )
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text(AppLocale.tr("Abrir", "Open")) }, enabled = isOnline, onClick = { expanded = false; onOpen() })
                        if (entry.isMountable) {
                            DropdownMenuItem(text = { Text(AppLocale.tr("Montar", "Mount")) }, enabled = isOnline, onClick = { expanded = false; onMount() })
                        }
                        if (!entry.isDirectory) {
                            DropdownMenuItem(text = { Text(AppLocale.tr("Baixar", "Download")) }, enabled = isOnline, onClick = { expanded = false; onDownload() })
                            if (isEditableTextFile(entry.name)) {
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Editar texto", "Edit text")) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    enabled = isOnline && !isLite,
                                    onClick = { expanded = false; onEditText() },
                                )
                            }
                            if (entry.name.endsWith(".bat", ignoreCase = true) || entry.name.endsWith(".txt", ignoreCase = true)) {
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Executar script", "Run script")) },
                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                    enabled = isOnline && !isLite,
                                    onClick = { expanded = false; onRunScript() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Visualizar Hex", "Hex view")) },
                                leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null) },
                                enabled = isOnline && !isLite,
                                onClick = { expanded = false; onInspectHex() },
                            )
                            if (entry.name.endsWith(".sprx", ignoreCase = true)) {
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Carregar plugin", "Load plugin")) },
                                    leadingIcon = { Icon(Icons.Rounded.Extension, contentDescription = null) },
                                    enabled = isOnline && !isLite,
                                    onClick = { expanded = false; onLoadSprx() },
                                )
                            }
                            if (entry.name.endsWith(".pkg", ignoreCase = true) || entry.name.endsWith(".p3t", ignoreCase = true)) {
                                val installLabel = if (entry.name.endsWith(".p3t", ignoreCase = true)) {
                                    AppLocale.tr("Instalar tema", "Install theme")
                                } else {
                                    AppLocale.tr("Instalar pacote", "Install package")
                                }
                                DropdownMenuItem(
                                    text = { Text(installLabel) },
                                    leadingIcon = { Icon(Icons.Rounded.InstallMobile, contentDescription = null) },
                                    enabled = isOnline,
                                    onClick = { expanded = false; onInstallPkgOrTheme() },
                                )
                            }
                            if (entry.name.endsWith(".zip", ignoreCase = true)) {
                                DropdownMenuItem(text = { Text(AppLocale.tr("Descompactar ZIP", "Unzip")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onUnzip() })
                            }
                            if (entry.name.equals("PARAM.SFO", ignoreCase = true)) {
                                DropdownMenuItem(text = { Text(AppLocale.tr("Inspecionar PARAM.SFO", "Inspect PARAM.SFO")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onViewParamSfo() })
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Editar / Patch PARAM.SFO", "Edit / Patch PARAM.SFO")) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    enabled = isOnline && !isLite && canWrite,
                                    onClick = { expanded = false; onPatchParamSfo() },
                                )
                                DropdownMenuItem(
                                    text = { Text(AppLocale.tr("Corrigir compatibilidade", "Fix compatibility")) },
                                    leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                                    enabled = isOnline && !isLite,
                                    onClick = { expanded = false; onFixCompatibility() },
                                )
                            }
                            DropdownMenuItem(text = { Text(AppLocale.tr("Calcular MD5", "Calculate MD5")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onMd5() })
                        }
                        if (entry.isDirectory) {
                            DropdownMenuItem(text = { Text(AppLocale.tr("Tamanho da pasta", "Folder size")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onFolderSize() })
                            DropdownMenuItem(text = { Text(AppLocale.tr("Compactar pasta em ZIP", "Zip folder")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onZip() })
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Corrigir compatibilidade", "Fix compatibility")) },
                                leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                                enabled = isOnline && !isLite,
                                onClick = { expanded = false; onFixCompatibility() },
                            )
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Remover pasta vazia", "Remove empty folder")) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                enabled = isOnline && !isLite && canWrite,
                                onClick = { expanded = false; onRemoveEmptyDir() },
                            )
                        }
                        if (hasUsb) {
                            DropdownMenuItem(text = { Text(AppLocale.tr("Copiar para USB", "Copy to USB")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onCopyToUsb() })
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(AppLocale.tr("Copiar", "Copy")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onCopy() })
                        DropdownMenuItem(text = { Text(AppLocale.tr("Recortar / Mover", "Cut / Move")) }, enabled = isOnline && !isLite && canWrite, onClick = { expanded = false; onCut() })
                        if (hasClipboard && canWrite) {
                            DropdownMenuItem(text = { Text(AppLocale.tr("Colar aqui", "Paste here")) }, enabled = isOnline && !isLite, onClick = { expanded = false; onPasteIntoCurrent() })
                        }
                        if (canSwapWithClipboard && canWrite) {
                            DropdownMenuItem(
                                text = { Text(AppLocale.tr("Trocar com transferência", "Swap with clipboard")) },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                enabled = isOnline && !isLite,
                                onClick = { expanded = false; onSwapWithClipboard() },
                            )
                        }
                        DropdownMenuItem(text = { Text(AppLocale.tr("Renomear", "Rename")) }, enabled = isOnline && !isLite && canWrite, onClick = { expanded = false; onRename() })
                        DropdownMenuItem(text = { Text(AppLocale.tr("Alterar permissões", "Change permissions")) }, enabled = isOnline && !isLite && canWrite, onClick = { expanded = false; onChmod() })
                        DropdownMenuItem(text = { Text(AppLocale.tr("Excluir", "Delete")) }, enabled = isOnline && !isLite && canWrite, onClick = { expanded = false; onDelete() })
                    }
                }
            },
        )
    }
}

private fun isEditableTextFile(name: String): Boolean {
    val lower = name.lowercase()
    return lower.endsWith(".txt") ||
        lower.endsWith(".cfg") ||
        lower.endsWith(".ini") ||
        lower.endsWith(".bat") ||
        lower.endsWith(".ncl") ||
        lower.endsWith(".log") ||
        lower.endsWith(".xml") ||
        lower.endsWith(".css") ||
        lower.endsWith(".js") ||
        lower.endsWith(".json") ||
        lower.endsWith(".yaml") ||
        lower.endsWith(".yml") ||
        lower.endsWith(".md")
}
