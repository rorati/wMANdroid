package com.webman.android.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.webman.android.model.ConnectionState
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.LibraryTab
import com.webman.android.model.Ps3Profile
import com.webman.android.model.SystemMetrics
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.ConsoleSelectorChip
import com.webman.android.ui.components.GameCoverImage
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.components.displayLabel
import com.webman.android.ui.components.placeholderIcon
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedDescription
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    isActiveTab: Boolean = true,
    onOpenMyGames: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    var showFilterSheet by remember { mutableStateOf(false) }
    var showRefreshSheet by remember { mutableStateOf(false) }
    var showLaunchByIdDialog by remember { mutableStateOf(false) }
    var launchQueryText by remember { mutableStateOf("") }
    var showPatchSfoDialog by remember { mutableStateOf(false) }
    var sfoKey by remember { mutableStateOf("TITLE") }
    var sfoOperator by remember { mutableStateOf("=") }
    var sfoValue by remember { mutableStateOf("") }
    var showUpdateGameDialog by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val backHandlerEnabled = uiState.isInMyGamesFolder && uiState.selectedGame == null && isActiveTab

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handler for My Games folder
    BackHandler(enabled = backHandlerEnabled) {
        viewModel.exitMyGamesFolder()
    }

    // Lazy loading: trigger loadGames only when this tab is active and library is empty
    LaunchedEffect(uiState.activeProfile?.connectionKey(), isActiveTab) {
        if (isActiveTab && uiState.activeProfile != null && uiState.allGames.isEmpty() && !uiState.isLoading) {
            viewModel.ensureLoaded()
        }
    }

    val hasActiveFilters = uiState.searchQuery.isNotBlank() ||
        uiState.selectedTab != LibraryTab.ALL ||
        uiState.selectedPlatform != GamePlatform.ALL
    val showingOnlyRoot = !uiState.isInMyGamesFolder && !hasActiveFilters
    val showMyGamesCard = showingOnlyRoot && uiState.myGamesFolderGames.isNotEmpty()
    val displayedGames = if (uiState.isInMyGamesFolder || hasActiveFilters) {
        uiState.filteredGames
    } else {
        uiState.rootXmbGames
    }
    val displayedGroups = if (uiState.isInMyGamesFolder || hasActiveFilters) {
        uiState.folderGroups
    } else {
        SystemMetrics.groupGamesByFolder(uiState.rootXmbGames)
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (uiState.isInMyGamesFolder) {
                        IconButton(
                            onClick = { viewModel.exitMyGamesFolder() },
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
                    Column {
                        Text(
                            text = if (uiState.isInMyGamesFolder) {
                                AppLocale.tr("Meus Jogos", "My Games")
                            } else {
                                AppLocale.tr("Biblioteca", "Library")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (uiState.activeProfile != null) {
                            val totalScopeCount = if (uiState.isInMyGamesFolder) {
                                uiState.myGamesFolderGames.size
                            } else {
                                uiState.allGames.size
                            }
                            val shownCount = if (uiState.isInMyGamesFolder || hasActiveFilters) {
                                uiState.filteredGames.size
                            } else {
                                totalScopeCount
                            }
                            val countLabel = if (shownCount == totalScopeCount) {
                                AppLocale.tr("$totalScopeCount itens", "$totalScopeCount items")
                            } else {
                                AppLocale.tr("$shownCount de $totalScopeCount itens", "$shownCount of $totalScopeCount items")
                            }
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    ConsoleSelectorChip(
                        profile = uiState.activeProfile,
                        connectionState = uiState.connectionState,
                        isReconnecting = uiState.isReconnecting,
                        onClick = onOpenConsoleSwitcher,
                    )
                    AppSettingsButton(onClick = onOpenAppSettings)
                },
            )
        },
    ) { innerPadding ->
        val isConsoleOffline = uiState.connectionState is ConnectionState.Offline

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 1. Pesquisa compacta e botão Filtros alinhados
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MdSpacing.md)
                    .padding(top = MdSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = MdSpacing.md, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (uiState.searchQuery.isEmpty()) {
                                Text(
                                    text = AppLocale.tr("Buscar jogo, ID ou pasta", "Search game, ID or folder"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = uiState.searchQuery,
                                onValueChange = viewModel::onSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.onSearchQueryChange("") },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = AppLocale.tr("Limpar busca", "Clear search"),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                val filterActive = uiState.selectedPlatform != GamePlatform.ALL
                FilledTonalButton(
                    onClick = { showFilterSheet = true },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = if (filterActive) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(
                        text = if (filterActive) uiState.selectedPlatform.displayLabel() else AppLocale.tr("Filtros", "Filters"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 2. Barra de ações rápidas (Atualizar, Modos/Perfis, Executar por ID, Grade/Lista)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = viewModel::refreshGamesOnPs3,
                    enabled = uiState.activeProfile != null && !isConsoleOffline && !uiState.isRefreshingPs3Games,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    if (uiState.isRefreshingPs3Games) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Atualizando...", "Refreshing..."), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Atualizar lista", "Refresh list"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                FilledTonalIconButton(
                    onClick = { showRefreshSheet = true },
                    enabled = uiState.activeProfile != null && !isConsoleOffline && !uiState.isRefreshingPs3Games,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = AppLocale.tr("Perfis e atualização avançada", "Profiles and advanced refresh"),
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        launchQueryText = uiState.searchQuery
                        showLaunchByIdDialog = true
                    },
                    enabled = uiState.connectionState is ConnectionState.Online,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(
                        Icons.Rounded.TravelExplore,
                        contentDescription = AppLocale.tr("Executar por ID ou atalho rápido", "Launch by ID or shortcut"),
                    )
                }
                FilledTonalIconButton(
                    onClick = viewModel::toggleViewMode,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    AnimatedContent(
                        targetState = uiState.isGridView,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "libraryViewModeIcon",
                    ) { isGrid ->
                        Icon(
                            imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = if (isGrid) {
                                AppLocale.tr("Alternar para lista", "Switch to list")
                            } else {
                                AppLocale.tr("Alternar para grade", "Switch to grid")
                            },
                        )
                    }
                }
            }

            // 3. Três abas: Todos, Jogos e Outros
            val tabs = listOf(
                LibraryTab.ALL to AppLocale.tr("Todos", "All"),
                LibraryTab.GAMES to AppLocale.tr("Jogos", "Games"),
                LibraryTab.MOVIES to AppLocale.tr("Outros", "Other"),
            )
            PrimaryTabRow(
                selectedTabIndex = tabs.indexOfFirst { it.first == uiState.selectedTab }.coerceAtLeast(0),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                tabs.forEach { (tab, label) ->
                    val count = uiState.tabCounts[tab]
                    val title = if (count != null && uiState.allGames.isNotEmpty()) "$label ($count)" else label
                    Tab(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.onTabSelected(tab) },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }

            val viewModeKey = when {
                uiState.activeProfile == null -> "no_console"
                uiState.isLoading && uiState.allGames.isEmpty() -> "loading"
                uiState.errorMessage != null && uiState.allGames.isEmpty() -> "error"
                uiState.isInMyGamesFolder && uiState.myGamesFolderGames.isEmpty() -> "empty"
                !uiState.isInMyGamesFolder && uiState.allGames.isEmpty() -> "empty"
                (hasActiveFilters || uiState.isInMyGamesFolder) && uiState.filteredGames.isEmpty() -> "empty_filter"
                uiState.organization == LibraryOrganization.BY_FOLDER && uiState.isGridView -> "folder_grid"
                uiState.organization == LibraryOrganization.BY_FOLDER -> "folder_list"
                uiState.isGridView -> "flat_grid"
                else -> "flat_list"
            }

            AnimatedContent(
                targetState = viewModeKey,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    } else {
                        (fadeIn(tween(220, easing = WebmanMotion.EmphasizedDecelerate)) +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(260, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                            fadeOut(tween(140, easing = WebmanMotion.EmphasizedAccelerate))
                    }
                },
                label = "libraryContentMode",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { mode ->
                when (mode) {
                    "no_console" -> {
                        EmptyStateBox(
                            title = AppLocale.tr("Nenhum console ativo", "No active console"),
                            description = AppLocale.tr(
                                "Selecione ou adicione um console para navegar pelos seus jogos.",
                                "Select or add a console to browse your games.",
                            ),
                            actionLabel = AppLocale.tr("Gerenciar consoles", "Manage consoles"),
                            onAction = onOpenConsoleSwitcher,
                        )
                    }

                    "loading" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                            ) {
                                WmandroidLogoLoadingIndicator()
                                Text(
                                    text = AppLocale.tr("Carregando jogos do console...", "Loading console games..."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    "error" -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(MdSpacing.md),
                            contentAlignment = Alignment.Center,
                        ) {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(MdSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                                ) {
                                    Text(
                                        AppLocale.tr("Não foi possível carregar a biblioteca", "Could not load library"),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(uiState.errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                        Button(
                                            onClick = { viewModel.loadGames(forceRefresh = true) },
                                            shapes = ButtonDefaults.shapes(),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            ),
                                            modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                        ) { Text(AppLocale.tr("Tentar novamente", "Try again")) }
                                        if (!isConsoleOffline) {
                                            OutlinedButton(
                                                onClick = viewModel::refreshGamesOnPs3,
                                                enabled = !uiState.isRefreshingPs3Games,
                                                shapes = ButtonDefaults.shapes(),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                                ),
                                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                            ) { Text(AppLocale.tr("Atualizar no console", "Refresh on console")) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "empty" -> {
                        EmptyStateBox(
                            title = AppLocale.tr("Nenhum jogo encontrado", "No games found"),
                            description = AppLocale.tr(
                                "A lista de jogos do console está vazia. Toque acima para atualizar a lista no webMAN MOD.",
                                "The console game list is empty. Tap above to refresh the list on webMAN MOD.",
                            ),
                            actionLabel = AppLocale.tr("Atualizar lista de jogos", "Refresh game list"),
                            actionEnabled = !isConsoleOffline && !uiState.isRefreshingPs3Games,
                            onAction = viewModel::refreshGamesOnPs3,
                        )
                    }

                    "empty_filter" -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(MdSpacing.lg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            ) {
                                Text(
                                    AppLocale.tr("Nenhum resultado encontrado", "No results found"),
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = AppLocale.tr(
                                        "Nenhum título corresponde à busca ou aos filtros ativos.",
                                        "No titles match your search or active filters.",
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(
                                    onClick = viewModel::clearFilters,
                                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Limpar filtros", "Clear filters")) }
                            }
                        }
                    }

                    "folder_grid" -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(150.dp),
                            contentPadding = PaddingValues(MdSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showMyGamesCard) {
                                item(
                                    key = "my_games_folder_card",
                                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                ) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    MyGamesFolderCard(
                                        count = uiState.myGamesFolderGames.size,
                                        onClick = { viewModel.enterMyGamesFolder() },
                                        modifier = itemMod,
                                    )
                                }
                                if (displayedGroups.isEmpty()) {
                                    item(
                                        key = "only_my_games_note",
                                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                    ) {
                                        Text(
                                            text = AppLocale.tr(
                                                "Nenhum aplicativo adicional instalado no XMB fora de Meus Jogos.",
                                                "No additional XMB installed apps outside My Games.",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = MdSpacing.xs),
                                        )
                                    }
                                }
                            }
                            displayedGroups.forEach { group ->
                                item(
                                    key = "folder:${group.folderKey}",
                                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                ) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    FolderSectionHeader(title = group.displayTitle, count = group.games.size, modifier = itemMod)
                                }
                                items(items = group.games, key = { "${group.folderKey}:${it.id}" }) { game ->
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    GameGridCard(
                                        game = game,
                                        activeProfile = uiState.activeProfile,
                                        onClick = { viewModel.selectGame(game) },
                                        modifier = itemMod,
                                    )
                                }
                            }
                        }
                    }

                    "folder_list" -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = MdSpacing.md),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showMyGamesCard) {
                                item(key = "my_games_folder_card") {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    MyGamesFolderCard(
                                        count = uiState.myGamesFolderGames.size,
                                        onClick = { viewModel.enterMyGamesFolder() },
                                        modifier = itemMod.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                                    )
                                }
                                if (displayedGroups.isEmpty()) {
                                    item(key = "only_my_games_note") {
                                        Text(
                                            text = AppLocale.tr(
                                                "Nenhum aplicativo adicional instalado no XMB fora de Meus Jogos.",
                                                "No additional XMB installed apps outside My Games.",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                                        )
                                    }
                                }
                            }
                            displayedGroups.forEach { group ->
                                item(key = "folder:${group.folderKey}") {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    FolderSectionHeader(
                                        title = group.displayTitle,
                                        count = group.games.size,
                                        modifier = itemMod.padding(horizontal = MdSpacing.md),
                                    )
                                }
                                items(items = group.games, key = { "${group.folderKey}:${it.id}" }) { game ->
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    GameListRow(
                                        game = game,
                                        activeProfile = uiState.activeProfile,
                                        onClick = { viewModel.selectGame(game) },
                                        modifier = itemMod,
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }

                    "flat_grid" -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(150.dp),
                            contentPadding = PaddingValues(MdSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showMyGamesCard) {
                                item(
                                    key = "my_games_folder_card",
                                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                ) {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    MyGamesFolderCard(
                                        count = uiState.myGamesFolderGames.size,
                                        onClick = { viewModel.enterMyGamesFolder() },
                                        modifier = itemMod,
                                    )
                                }
                                if (displayedGames.isEmpty()) {
                                    item(
                                        key = "only_my_games_note",
                                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                    ) {
                                        Text(
                                            text = AppLocale.tr(
                                                "Nenhum aplicativo adicional instalado no XMB fora de Meus Jogos.",
                                                "No additional XMB installed apps outside My Games.",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = MdSpacing.xs),
                                        )
                                    }
                                }
                            }
                            items(items = displayedGames, key = { it.id }) { game ->
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                GameGridCard(
                                    game = game,
                                    activeProfile = uiState.activeProfile,
                                    onClick = { viewModel.selectGame(game) },
                                    modifier = itemMod,
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = MdSpacing.md),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showMyGamesCard) {
                                item(key = "my_games_folder_card") {
                                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                    MyGamesFolderCard(
                                        count = uiState.myGamesFolderGames.size,
                                        onClick = { viewModel.enterMyGamesFolder() },
                                        modifier = itemMod.padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                                    )
                                }
                                if (displayedGames.isEmpty()) {
                                    item(key = "only_my_games_note") {
                                        Text(
                                            text = AppLocale.tr(
                                                "Nenhum aplicativo adicional instalado no XMB fora de Meus Jogos.",
                                                "No additional XMB installed apps outside My Games.",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                                        )
                                    }
                                }
                            }
                            items(items = displayedGames, key = { it.id }) { game ->
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                GameListRow(
                                    game = game,
                                    activeProfile = uiState.activeProfile,
                                    onClick = { viewModel.selectGame(game) },
                                    modifier = itemMod,
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = MdSpacing.lg)
                    .padding(bottom = MdSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AppLocale.tr("Filtros por plataforma", "Platform filters"), style = MaterialTheme.typography.titleLarge)
                    if (uiState.selectedPlatform != GamePlatform.ALL) {
                        TextButton(onClick = {
                            viewModel.onPlatformSelected(GamePlatform.ALL)
                            showFilterSheet = false
                        }) { Text(AppLocale.tr("Limpar", "Clear")) }
                    }
                }
                Text(
                    text = AppLocale.tr(
                        "Plataformas e categorias reconhecidas pelo webMAN MOD:",
                        "Platforms and categories recognized by webMAN MOD:",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    uiState.visiblePlatforms.forEach { platform ->
                        val count = uiState.categoryCounts[platform]
                        val label = if (count != null && uiState.allGames.isNotEmpty()) {
                            "${platform.displayLabel()} ($count)"
                        } else {
                            platform.displayLabel()
                        }
                        FilterChip(
                            selected = uiState.selectedPlatform == platform,
                            onClick = {
                                viewModel.onPlatformSelected(platform)
                                showFilterSheet = false
                            },
                            leadingIcon = {
                                Icon(platform.placeholderIcon(), contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
    }

    if (showRefreshSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRefreshSheet = false },
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = MdSpacing.lg)
                    .padding(bottom = MdSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                Text(AppLocale.tr("Perfis e atualização avançada", "Profiles & advanced refresh"), style = MaterialTheme.typography.titleLarge)
                Text(AppLocale.tr("Perfis de conteúdo (0 a 5)", "Content profiles (0 to 5)"), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    (0..5).forEach { profileIndex ->
                        val label = when (profileIndex) {
                            0 -> AppLocale.tr("Padrão (0)", "Default (0)")
                            5 -> AppLocale.tr("Todos (*)", "All (*)")
                            else -> AppLocale.tr("Perfil $profileIndex", "Profile $profileIndex")
                        }
                        FilterChip(
                            selected = uiState.activeContentProfile == profileIndex,
                            enabled = !uiState.isRefreshingPs3Games,
                            onClick = {
                                showRefreshSheet = false
                                viewModel.switchContentProfile(profileIndex)
                            },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                        )
                    }
                }
                HorizontalDivider()
                Text(AppLocale.tr("Modos de varredura e capas", "Scan & cover modes"), style = MaterialTheme.typography.titleSmall)
                LibraryRefreshMode.entries.forEach { mode ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(enabled = !uiState.isRefreshingPs3Games) {
                                showRefreshSheet = false
                                viewModel.refreshWithMode(mode)
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(MdSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(mode.localizedLabel(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = mode.localizedDescription(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedGame = uiState.selectedGame
    if (selectedGame != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectGame(null) },
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            GameDetailsSheetContent(
                game = selectedGame,
                activeProfile = uiState.activeProfile,
                isActionRunning = uiState.isActionRunning,
                isLiteEdition = uiState.isLiteEdition,
                isUpdatingSelectedGame = uiState.isUpdatingSelectedGame,
                reducedMotion = reducedMotion,
                onMount = { viewModel.mountGame(selectedGame, autoPlay = false) },
                onMountAndPlay = { viewModel.mountGame(selectedGame, autoPlay = true) },
                onMountWithOptions = { autoPlay, offline, emu, appHome ->
                    viewModel.mountWithOptions(
                        game = selectedGame,
                        autoPlay = autoPlay,
                        offline = offline,
                        ps2Emu = emu,
                        toAppHome = appHome,
                    )
                },
                onFixGame = { viewModel.fixGame(selectedGame) },
                onInspectParamSfo = { viewModel.inspectParamSfo(selectedGame) },
                onInspectBdInfo = { viewModel.inspectBdInfo(selectedGame) },
                onPs2DiscSwap = { viewModel.mountPs2DiscSwap(selectedGame) },
                onLaunchXmbGame = { viewModel.launchXmbGame(selectedGame) },
                onUnmount = viewModel::unmountGame,
                onUpdateGame = { showUpdateGameDialog = true },
            )
        }
    }

    if (showLaunchByIdDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Executar por ID, nome ou atalho", "Launch by ID, title, or shortcut"),
            message = AppLocale.tr(
                "Escolha um aplicativo rápido ou informe o código do título (ex.: BLUS30443) ou parte do nome para localizar e iniciar.",
                "Pick a quick app or enter a title ID (e.g. BLUS30443) or part of its name to locate and launch.",
            ),
            confirmLabel = AppLocale.tr("Executar", "Launch"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.TravelExplore,
            confirmEnabled = launchQueryText.isNotBlank() && !uiState.isActionRunning,
            onConfirm = {
                val query = launchQueryText
                showLaunchByIdDialog = false
                viewModel.launchByTitleOrSearch(query)
            },
            onDismiss = { showLaunchByIdDialog = false },
        ) {
            Text(AppLocale.tr("Atalhos rápidos", "Quick shortcuts"), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                listOf(
                    "Movian" to "movian",
                    AppLocale.tr("Reprodução Remota", "Remote Play") to "remoteplay",
                    "RetroArch" to "retro",
                    "multiMAN" to "multiman",
                    "Rebug Toolbox" to "rebug",
                ).forEach { (label, alias) ->
                    SuggestionChip(
                        onClick = {
                            showLaunchByIdDialog = false
                            viewModel.launchByTitleOrSearch(alias)
                        },
                        enabled = !uiState.isActionRunning,
                        label = { Text(label) },
                    )
                }
            }
            OutlinedTextField(
                value = launchQueryText,
                onValueChange = { launchQueryText = it },
                placeholder = { Text(AppLocale.tr("Ex.: BLUS30443 ou nome do jogo", "E.g. BLUS30443 or game title")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    uiState.inspectionResult?.let { sfoText ->
        WebmanExpressiveDialog(
            title = uiState.inspectionTitle?.let { "PARAM.SFO — $it" }
                ?: AppLocale.tr("Inspeção de PARAM.SFO", "PARAM.SFO Inspection"),
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissLabel = if (uiState.inspectionSfoPath != null) {
                AppLocale.tr("Editar / Patch", "Edit / Patch")
            } else {
                AppLocale.tr("Fechar", "Close")
            },
            dismissVisible = uiState.inspectionSfoPath != null,
            icon = Icons.Rounded.Info,
            onConfirm = viewModel::dismissInspection,
            onDismiss = {
                if (uiState.inspectionSfoPath != null) {
                    sfoKey = "TITLE"
                    sfoOperator = "="
                    sfoValue = ""
                    showPatchSfoDialog = true
                } else {
                    viewModel.dismissInspection()
                }
            },
        ) {
            Text(
                text = sfoText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showPatchSfoDialog && uiState.inspectionSfoPath != null) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Editar campo do PARAM.SFO", "Edit PARAM.SFO field"),
            message = AppLocale.tr(
                "Altera um valor diretamente no PARAM.SFO selecionado. Use com cautela.",
                "Directly modifies a value inside the selected PARAM.SFO. Use with caution.",
            ),
            confirmLabel = AppLocale.tr("Aplicar patch", "Apply patch"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Edit,
            isDestructive = true,
            confirmEnabled = sfoKey.isNotBlank() && sfoValue.isNotBlank() && !uiState.isActionRunning,
            onConfirm = {
                showPatchSfoDialog = false
                viewModel.patchInspectedParamSfo(sfoKey, sfoOperator, sfoValue)
            },
            onDismiss = { showPatchSfoDialog = false },
        ) {
            Text(AppLocale.tr("Chave", "Key"), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                listOf(
                    AppLocale.tr("Título", "Title") to "TITLE",
                    AppLocale.tr("Categoria", "Category") to "CATEGORY",
                    AppLocale.tr("Versão do app", "App version") to "APP_VER",
                    AppLocale.tr("Versão mínima do sistema", "Minimum system version") to "PS3_SYSTEM_VER",
                ).forEach { (label, keyVal) ->
                    FilterChip(
                        selected = sfoKey.equals(keyVal, ignoreCase = true),
                        onClick = { sfoKey = keyVal },
                        label = { Text(label) },
                    )
                }
            }
            OutlinedTextField(
                value = sfoKey,
                onValueChange = { sfoKey = it },
                label = { Text(AppLocale.tr("Nome da chave", "Key name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(AppLocale.tr("Operador", "Operator"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf("=", "+", "-").forEach { op ->
                    FilterChip(
                        selected = sfoOperator == op,
                        onClick = { sfoOperator = op },
                        label = { Text(op) },
                    )
                }
            }
            OutlinedTextField(
                value = sfoValue,
                onValueChange = { sfoValue = it },
                label = { Text(AppLocale.tr("Novo valor", "New value")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    uiState.bdInfoResult?.let { bdText ->
        WebmanExpressiveDialog(
            title = uiState.bdInfoTitle?.let {
                AppLocale.tr("Informações do Disco — $it", "Disc Info — $it")
            } ?: AppLocale.tr("Informações do Disco", "Disc Info"),
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissVisible = false,
            icon = Icons.Rounded.DiscFull,
            onConfirm = viewModel::dismissBdInfo,
            onDismiss = viewModel::dismissBdInfo,
        ) {
            Text(
                text = bdText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showUpdateGameDialog) {
        val game = uiState.selectedGame
        WebmanExpressiveDialog(
            title = AppLocale.tr("Atualizar jogo", "Update game"),
            message = AppLocale.tr(
                "O webMAN MOD não baixa patches ou atualizações oficiais de jogos.\n\nEsta ação reescaneará o catálogo no console, atualizará os metadados encontrados para \"${game?.title ?: ""}\" e recarregará a capa no wMANdroid.",
                "webMAN MOD does not download official game patches or updates.\n\nThis action will rescan the catalog on the console, update metadata found for \"${game?.title ?: ""}\", and reload the cover in wMANdroid.",
            ),
            confirmLabel = AppLocale.tr("Atualizar", "Update"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Refresh,
            confirmEnabled = !uiState.isUpdatingSelectedGame,
            onConfirm = {
                showUpdateGameDialog = false
                viewModel.updateSelectedGame()
            },
            onDismiss = { showUpdateGameDialog = false },
        )
    }
}

@Composable
private fun FolderSectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = MdSpacing.sm, bottom = MdSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GameGridCard(
    game: GameItem,
    activeProfile: Ps3Profile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource),
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).padding(MdSpacing.xs),
            ) {
                GameCoverImage(
                    iconPath = game.iconPath,
                    title = game.title,
                    activeProfile = activeProfile,
                    shape = MaterialTheme.shapes.small,
                    platform = game.platform,
                    showPlaceholderLabel = true,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.align(Alignment.TopStart).padding(MdSpacing.xs),
                ) {
                    Text(
                        text = game.platform.displayLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = MdSpacing.sm).padding(bottom = MdSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                Text(game.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                if (game.titleId.isNotBlank()) {
                    Text(game.titleId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun GameListRow(
    game: GameItem,
    activeProfile: Ps3Profile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MdSpacing.minTouchTarget)
            .expressivePressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        leadingContent = {
            GameCoverImage(
                iconPath = game.iconPath,
                title = game.title,
                activeProfile = activeProfile,
                shape = MaterialTheme.shapes.small,
                platform = game.platform,
                placeholderIconSize = 24.dp,
                modifier = Modifier.size(64.dp),
            )
        },
        headlineContent = { Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val safePath = remember(game.path) { SystemMetrics.formatSafeDisplayPath(game.path) }
            val subtitle = buildString {
                append(game.platform.displayLabel())
                if (game.titleId.isNotBlank()) append(" • ${game.titleId}")
                if (safePath.isNotBlank()) append(" • $safePath")
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GameDetailsSheetContent(
    game: GameItem,
    activeProfile: Ps3Profile?,
    isActionRunning: Boolean,
    isLiteEdition: Boolean,
    isUpdatingSelectedGame: Boolean = false,
    reducedMotion: Boolean = false,
    onMount: () -> Unit,
    onMountAndPlay: () -> Unit,
    onMountWithOptions: (autoPlay: Boolean, offline: Boolean, ps2Emu: String?, toAppHome: Boolean) -> Unit,
    onFixGame: () -> Unit,
    onInspectParamSfo: () -> Unit,
    onInspectBdInfo: () -> Unit,
    onPs2DiscSwap: () -> Unit,
    onLaunchXmbGame: () -> Unit = {},
    onUnmount: () -> Unit,
    onUpdateGame: () -> Unit = {},
) {
    val isXmbGame = game.isXmbInstalled || game.platform == GamePlatform.XMB
    var showAdvancedOptions by remember(game.id) { mutableStateOf(false) }
    var offlineMode by remember(game.id) { mutableStateOf(false) }
    var toAppHome by remember(game.id) { mutableStateOf(false) }
    var selectedEmu by remember(game.id) { mutableStateOf<String?>(null) }
    val supportsEmuChoice = game.platform == GamePlatform.PS2 || game.platform == GamePlatform.PS1
    val emuPrefix = if (game.platform == GamePlatform.PS1) "ps1" else "ps2"
    val context = LocalContext.current
    val pic1Url = remember(activeProfile, game.iconPath, game.path, game.isXmbInstalled) {
        val lowerIcon = game.iconPath.lowercase()
        val trimmed = game.path.trim().trimEnd('/')
        val ext = trimmed.substringAfterLast('.', "").lowercase()
        val rawPic1 = when {
            lowerIcon.endsWith("/icon0.png") -> game.iconPath.dropLast("ICON0.PNG".length) + "PIC1.PNG"
            game.isXmbInstalled || trimmed.startsWith("/dev_hdd0/game/", ignoreCase = true) -> "$trimmed/PIC1.PNG"
            trimmed.startsWith("/") && ext.isEmpty() -> "$trimmed/PS3_GAME/PIC1.PNG"
            else -> null
        }
        rawPic1?.let { activeProfile?.resolveUrl(it) }.orEmpty()
    }
    val safePathDisplay = remember(game.path) { SystemMetrics.formatSafeDisplayPath(game.path) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = MdSpacing.lg)
            .padding(bottom = MdSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large),
        ) {
            if (pic1Url.isNotBlank()) {
                val request = remember(pic1Url, context) {
                    ImageRequest.Builder(context)
                        .data(pic1Url)
                        .diskCacheKey(pic1Url)
                        .memoryCacheKey(pic1Url)
                        .crossfade(true)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.24f),
                    loading = {},
                    error = {},
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MdSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameCoverImage(
                    iconPath = game.iconPath,
                    title = game.title,
                    activeProfile = activeProfile,
                    shape = MaterialTheme.shapes.medium,
                    platform = game.platform,
                    showPlaceholderLabel = true,
                    modifier = Modifier.size(92.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                        Text(game.platform.displayLabel(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs))
                    }
                    Text(game.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (game.titleId.isNotBlank()) {
                        Text(game.titleId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (safePathDisplay.isNotBlank()) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Text(safePathDisplay, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(MdSpacing.sm))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            if (isXmbGame) {
                Button(
                    onClick = onLaunchXmbGame,
                    enabled = !isActionRunning,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    if (isActionRunning) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                    }
                    Text(AppLocale.tr("Iniciar jogo (XMB)", "Launch game (XMB)"))
                }
                OutlinedButton(
                    onClick = onInspectParamSfo,
                    enabled = !isActionRunning,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Inspecionar PARAM.SFO", "Inspect PARAM.SFO"))
                }
            } else {
                Button(onClick = onMount, enabled = !isActionRunning, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget)) {
                    if (isActionRunning) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                    }
                    Text(AppLocale.tr("Montar Jogo", "Mount Game"))
                }
                FilledTonalButton(onClick = onMountAndPlay, enabled = !isActionRunning, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.sm))
                    Text(AppLocale.tr("Montar e Jogar", "Mount & Play"))
                }
                OutlinedButton(onClick = onUnmount, enabled = !isActionRunning, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget)) {
                    Text(AppLocale.tr("Desmontar", "Unmount"))
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clickable { showAdvancedOptions = !showAdvancedOptions },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AppLocale.tr("Opções avançadas e manutenção", "Advanced options & maintenance"),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Icon(
                        imageVector = if (showAdvancedOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(
                    visible = showAdvancedOptions,
                    enter = if (reducedMotion) fadeIn(tween(80)) else expandVertically() + fadeIn(tween(180)),
                    exit = if (reducedMotion) fadeOut(tween(80)) else shrinkVertically() + fadeOut(tween(140)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget)
                            .toggleable(
                                value = offlineMode,
                                role = Role.Switch,
                                onValueChange = { offlineMode = it },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                            Text(AppLocale.tr("Modo offline", "Offline mode"), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                AppLocale.tr(
                                    "Desabilita rede durante a montagem deste jogo.",
                                    "Disables network while mounting this game.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = offlineMode, onCheckedChange = null)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget)
                            .toggleable(
                                value = toAppHome,
                                role = Role.Switch,
                                onValueChange = { toAppHome = it },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                            Text(
                                AppLocale.tr("Montar no atalho rápido (app_home)", "Mount to quick launch (app_home)"),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                AppLocale.tr(
                                    "Redireciona também o atalho de início rápido do XMB.",
                                    "Also redirects the XMB quick-launch shortcut.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = toAppHome, onCheckedChange = null)
                    }

                    if (supportsEmuChoice) {
                        Text(AppLocale.tr("Emulador clássico", "Classic emulator"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            FilterChip(
                                selected = selectedEmu == null,
                                onClick = { selectedEmu = null },
                                label = { Text(AppLocale.tr("Padrão", "Default")) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                            FilterChip(
                                selected = selectedEmu == "${emuPrefix}_emu.self",
                                onClick = { selectedEmu = "${emuPrefix}_emu.self" },
                                label = { Text(AppLocale.tr("Emulador padrão", "Standard emulator")) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                            FilterChip(
                                selected = selectedEmu == "${emuPrefix}_netemu.self",
                                onClick = { selectedEmu = "${emuPrefix}_netemu.self" },
                                label = { Text(AppLocale.tr("Emulador Net", "Net emulator")) },
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { onMountWithOptions(false, offlineMode, selectedEmu, toAppHome) },
                        enabled = !isActionRunning,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Text(AppLocale.tr("Montar com opções", "Mount with options"))
                    }

                    Button(
                        onClick = { onMountWithOptions(true, offlineMode, selectedEmu, toAppHome) },
                        enabled = !isActionRunning,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                        Text(AppLocale.tr("Montar e iniciar com opções", "Mount & launch with options"))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        OutlinedButton(
                            onClick = onFixGame,
                            enabled = !isActionRunning && !isLiteEdition,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(
                                text = if (isLiteEdition) AppLocale.tr("Corrigir (Full)", "Fix (Full)") else AppLocale.tr("Corrigir", "Fix"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onInspectParamSfo,
                            enabled = !isActionRunning,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text("PARAM.SFO", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = onInspectBdInfo,
                        enabled = !isActionRunning && game.path.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Informações do Disco", "Disc Info"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (game.platform == GamePlatform.PS2 && game.path.isNotBlank()) {
                        FilledTonalButton(
                            onClick = onPs2DiscSwap,
                            enabled = !isActionRunning,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.DiscFull, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Trocar Disco (Clássico 2)", "Swap Disc (Classic 2)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    }
                }
            }
            FilledTonalButton(
                onClick = onUpdateGame,
                enabled = !isActionRunning && !isUpdatingSelectedGame,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                if (isUpdatingSelectedGame) {
                    LoadingIndicator(modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.sm))
                    Text(AppLocale.tr("Atualizando...", "Updating..."))
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Atualizar jogo", "Update game"))
                }
            }
        }
    }
}

@Composable
private fun MyGamesFolderCard(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource),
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
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppLocale.tr("Meus Jogos", "My Games"),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = AppLocale.tr(
                        "$count títulos na Biblioteca",
                        "$count titles in Library",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun EmptyStateBox(
    title: String,
    description: String,
    actionLabel: String,
    actionEnabled: Boolean = true,
    onAction: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().padding(MdSpacing.lg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(MdSpacing.xs))
            FilledTonalButton(onClick = onAction, enabled = actionEnabled, modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget)) {
                Text(actionLabel)
            }
        }
    }
}
