package com.webman.android.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import com.webman.android.model.LastMountedGame
import com.webman.android.model.LibraryFolderGroup
import com.webman.android.model.LibraryOrganization
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.LibraryTab
import com.webman.android.model.Ps3Profile
import com.webman.android.model.SystemMetrics
import com.webman.android.model.SystemStatus
import com.webman.android.model.WebmanEdition
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isReconnecting: Boolean = false,
    val allGames: List<GameItem> = emptyList(),
    val filteredGames: List<GameItem> = emptyList(),
    val folderGroups: List<LibraryFolderGroup> = emptyList(),
    val categoryCounts: Map<GamePlatform, Int> = emptyMap(),
    val searchQuery: String = "",
    val selectedTab: LibraryTab = LibraryTab.ALL,
    val selectedPlatform: GamePlatform = GamePlatform.ALL,
    val organization: LibraryOrganization = LibraryOrganization.FULL_LIST,
    val isGridView: Boolean = true,
    val isLoading: Boolean = false,
    val isLoadingXmbGames: Boolean = false,
    val isRefreshingPs3Games: Boolean = false,
    val errorMessage: String? = null,
    val selectedGame: GameItem? = null,
    val isActionRunning: Boolean = false,
    val activeContentProfile: Int = 0,
    val inspectionTitle: String? = null,
    val inspectionResult: String? = null,
    val inspectionSfoPath: String? = null,
    val bdInfoTitle: String? = null,
    val bdInfoResult: String? = null,
    // Meus Jogos folder state
    val isInMyGamesFolder: Boolean = false,
    val myGamesFolderGames: List<GameItem> = emptyList(),
    val rootXmbGames: List<GameItem> = emptyList(),
    // Update selected game
    val isUpdatingSelectedGame: Boolean = false,
) {
    val isLiteEdition: Boolean
        get() = (connectionState as? ConnectionState.Online)?.status?.webmanEdition == WebmanEdition.LITE
    val visiblePlatforms: List<GamePlatform>
        get() {
            val scopeList = when (selectedTab) {
                LibraryTab.ALL -> GamePlatform.entries.filter { it != GamePlatform.ALL }
                LibraryTab.GAMES -> GamePlatform.entries.filter { it.isGameCategory }
                LibraryTab.MOVIES -> GamePlatform.entries.filter { it.isMovieCategory }
            }
            return if (allGames.isEmpty()) {
                listOf(GamePlatform.ALL) + scopeList
            } else {
                listOf(GamePlatform.ALL) + scopeList.filter { (categoryCounts[it] ?: 0) > 0 }
            }
        }

    val tabCounts: Map<LibraryTab, Int>
        get() = mapOf(
            LibraryTab.ALL to allGames.size,
            LibraryTab.GAMES to allGames.count { it.platform.isGameCategory },
            LibraryTab.MOVIES to allGames.count { it.platform.isMovieCategory },
        )
}

class LibraryViewModel(
    private val repository: WebmanRepository,
    private val consolePreferences: ConsolePreferences,
    private val onEvictCover: (String) -> Unit = {},
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var loadJob: Job? = null
    private var xmbJob: Job? = null
    private var refreshJob: Job? = null
    private var actionJob: Job? = null
    private var regularGames: List<GameItem> = emptyList()
    private var xmbGames: List<GameItem> = emptyList()
    private var latestRepoConnectionState: ConnectionState = repository.connectionState.value

    init {
        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { repoState ->
                latestRepoConnectionState = repoState
                _uiState.update { it.withRecomputedConnection(repoState) }
                val nowOnline = repoState is ConnectionState.Online
                if (!wasOnline && nowOnline && _uiState.value.activeProfile != null) {
                    loadGames(forceRefresh = false)
                }
                wasOnline = nowOnline
            }
        }

        viewModelScope.launch {
            consolePreferences.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        organization = prefs.libraryOrganization,
                        isGridView = prefs.libraryGridView,
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.cachedGames.drop(1).collect { games ->
                if (_uiState.value.activeProfile != null && (games.isNotEmpty() || regularGames.isNotEmpty())) {
                    regularGames = games
                    applyMergedGames()
                }
            }
        }

        viewModelScope.launch {
            repository.cachedXmbGames.drop(1).collect { games ->
                if (_uiState.value.activeProfile != null && (games.isNotEmpty() || xmbGames.isNotEmpty())) {
                    xmbGames = games
                    applyMergedGames()
                }
            }
        }

        viewModelScope.launch {
            var previousKey: String? = null
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val changed = previousKey != newKey
                previousKey = newKey
                if (changed) {
                    loadJob?.cancel()
                    xmbJob?.cancel()
                    refreshJob?.cancel()
                    actionJob?.cancel()
                    regularGames = emptyList()
                    xmbGames = emptyList()
                    _uiState.update {
                        it.copy(
                            activeProfile = profile,
                            searchQuery = "",
                            selectedTab = LibraryTab.ALL,
                            selectedPlatform = GamePlatform.ALL,
                            allGames = emptyList(),
                            filteredGames = emptyList(),
                            folderGroups = emptyList(),
                            categoryCounts = emptyMap(),
                            isLoading = false,
                            isLoadingXmbGames = false,
                            isRefreshingPs3Games = false,
                            isActionRunning = false,
                            errorMessage = null,
                            selectedGame = null,
                            activeContentProfile = 0,
                            inspectionTitle = null,
                            inspectionResult = null,
                            inspectionSfoPath = null,
                            bdInfoTitle = null,
                            bdInfoResult = null,
                            isInMyGamesFolder = false,
                            myGamesFolderGames = emptyList(),
                            rootXmbGames = emptyList(),
                            isUpdatingSelectedGame = false,
                        ).withRecomputedConnection()
                    }
                } else {
                    _uiState.update { it.copy(activeProfile = profile).withRecomputedConnection() }
                }
                if (profile != null && changed) {
                    // Reset on profile change only - loading will be triggered by LaunchedEffect
                }
            }
        }
    }

    fun ensureLoaded() {
        val profile = _uiState.value.activeProfile
        if (profile != null && _uiState.value.allGames.isEmpty() && !_uiState.value.isLoading) {
            loadGames(forceRefresh = false)
        }
    }

    fun loadGames(forceRefresh: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: return
        if (!forceRefresh && loadJob?.isActive == true) return
        if (forceRefresh && loadJob?.isActive == true) loadJob?.cancel()
        val expectedKey = profile.connectionKey()

        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                if (state.activeProfile?.connectionKey() != expectedKey) return@update state
                state.copy(
                    isLoading = state.allGames.isEmpty(),
                    errorMessage = null,
                ).withRecomputedConnection()
            }

            try {
                repository.getGames(forceRefresh = forceRefresh)
                    .onSuccess { games ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        regularGames = games
                        if (games.isEmpty() && xmbGames.isEmpty()) {
                            fetchXmbGamesInternal(expectedKey, forceRefresh)
                            applyMergedGames()
                        } else {
                            applyMergedGames()
                            launchXmbGames(expectedKey, forceRefresh)
                        }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { state ->
                            if (state.activeProfile?.connectionKey() != expectedKey) return@update state
                            state.copy(
                                isLoading = false,
                                errorMessage = error.message?.takeIf { it.isNotBlank() }
                                    ?: AppLocale.tr(
                                        "Não foi possível carregar os jogos do console.",
                                        "Could not load games from console.",
                                    ),
                            ).withRecomputedConnection()
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun refreshGamesOnPs3() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRefreshingPs3Games || refreshJob?.isActive == true) return
        val expectedKey = profile.connectionKey()

        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isRefreshingPs3Games = true, errorMessage = null).withRecomputedConnection()
            }
            try {
                repository.refreshGames(reloadXmb = true)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        xmbGames = emptyList()
                        repository.getGames(forceRefresh = true)
                            .onSuccess { games ->
                                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                                regularGames = games
                                applyMergedGames()
                                launchXmbGames(expectedKey, forceRefresh = true)
                                _snackbarMessages.tryEmit(
                                    AppLocale.tr(
                                        "Lista de jogos atualizada no console",
                                        "Game list refreshed on console",
                                    ),
                                )
                            }
                            .onFailure { error ->
                                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                                val msg = error.message?.takeIf { it.isNotBlank() }
                                    ?: AppLocale.tr(
                                        "A varredura terminou, mas não foi possível recarregar o catálogo.",
                                        "Scan finished, but the catalog could not be reloaded.",
                                    )
                                _uiState.update { state ->
                                    state.copy(
                                        isLoading = false,
                                        errorMessage = if (state.allGames.isEmpty()) msg else state.errorMessage,
                                    ).withRecomputedConnection()
                                }
                                _snackbarMessages.tryEmit(msg)
                            }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            error.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Falha ao atualizar jogos no console", "Failed to refresh games on console"),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isRefreshingPs3Games = false).withRecomputedConnection() }
                }
            }
        }
    }

    fun refreshWithMode(mode: LibraryRefreshMode) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRefreshingPs3Games || refreshJob?.isActive == true) return
        val expectedKey = profile.connectionKey()

        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isRefreshingPs3Games = true, errorMessage = null).withRecomputedConnection()
            }
            try {
                repository.refreshWithMode(mode)
                    .onSuccess { serverMsg ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        val modeName = mode.localizedLabel()
                        _snackbarMessages.tryEmit(
                            serverMsg.ifBlank { AppLocale.tr("$modeName concluído.", "$modeName finished.") },
                        )
                        xmbGames = emptyList()
                        repository.getGames(forceRefresh = true)
                            .onSuccess { games ->
                                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                                    regularGames = games
                                    applyMergedGames()
                                    launchXmbGames(expectedKey, forceRefresh = true)
                                }
                            }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        val modeName = mode.localizedLabel()
                        _snackbarMessages.tryEmit(
                            error.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Falha ao executar $modeName.", "Failed to run $modeName."),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isRefreshingPs3Games = false).withRecomputedConnection() }
                }
            }
        }
    }

    fun switchContentProfile(profileIndex: Int) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRefreshingPs3Games || refreshJob?.isActive == true) return
        val clamped = profileIndex.coerceIn(0, 5)
        val expectedKey = profile.connectionKey()

        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingPs3Games = true) }
            try {
                repository.switchContentProfile(clamped)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { it.copy(activeContentProfile = clamped) }
                        _snackbarMessages.tryEmit(
                            msg.ifBlank { AppLocale.tr("Perfil de conteúdo $clamped ativado.", "Content profile $clamped activated.") },
                        )
                        xmbGames = emptyList()
                        repository.getGames(forceRefresh = true)
                            .onSuccess { games ->
                                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                                    regularGames = games
                                    applyMergedGames()
                                    launchXmbGames(expectedKey, forceRefresh = true)
                                }
                            }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            err.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Não foi possível trocar o perfil.", "Could not switch content profile."),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isRefreshingPs3Games = false) }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            val sourceGames = if (state.isInMyGamesFolder) state.myGamesFolderGames else state.allGames
            val filtered = filterGames(sourceGames, query, state.selectedTab, state.selectedPlatform)
            state.copy(
                searchQuery = query,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
            )
        }
    }

    fun onTabSelected(tab: LibraryTab) {
        _uiState.update { state ->
            val validPlatform = when (tab) {
                LibraryTab.ALL -> state.selectedPlatform
                LibraryTab.GAMES -> if (state.selectedPlatform.isGameCategory) state.selectedPlatform else GamePlatform.ALL
                LibraryTab.MOVIES -> if (state.selectedPlatform.isMovieCategory) state.selectedPlatform else GamePlatform.ALL
            }
            val sourceGames = if (state.isInMyGamesFolder) state.myGamesFolderGames else state.allGames
            val filtered = filterGames(sourceGames, state.searchQuery, tab, validPlatform)
            state.copy(
                selectedTab = tab,
                selectedPlatform = validPlatform,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
            )
        }
    }

    fun onPlatformSelected(platform: GamePlatform) {
        _uiState.update { state ->
            val adjustedTab = when {
                platform == GamePlatform.ALL -> state.selectedTab
                platform.isGameCategory && state.selectedTab == LibraryTab.MOVIES -> LibraryTab.ALL
                platform.isMovieCategory && state.selectedTab == LibraryTab.GAMES -> LibraryTab.ALL
                else -> state.selectedTab
            }
            val sourceGames = if (state.isInMyGamesFolder) state.myGamesFolderGames else state.allGames
            val filtered = filterGames(sourceGames, state.searchQuery, adjustedTab, platform)
            state.copy(
                selectedTab = adjustedTab,
                selectedPlatform = platform,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
            )
        }
    }

    fun setOrganization(organization: LibraryOrganization) {
        _uiState.update { it.copy(organization = organization) }
        viewModelScope.launch { consolePreferences.setLibraryOrganization(organization) }
    }

    fun clearFilters() {
        _uiState.update { state ->
            val sourceGames = if (state.isInMyGamesFolder) state.myGamesFolderGames else state.allGames
            val filtered = filterGames(sourceGames, "", LibraryTab.ALL, GamePlatform.ALL)
            state.copy(
                searchQuery = "",
                selectedTab = LibraryTab.ALL,
                selectedPlatform = GamePlatform.ALL,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
            )
        }
    }

    fun toggleViewMode() {
        val next = !_uiState.value.isGridView
        _uiState.update { it.copy(isGridView = next) }
        viewModelScope.launch { consolePreferences.setLibraryGridView(next) }
    }

    fun selectGame(game: GameItem?) {
        _uiState.update { it.copy(selectedGame = game) }
    }

    fun enterMyGamesFolder() {
        _uiState.update { state ->
            val myGames = state.myGamesFolderGames
            val filtered = filterGames(myGames, state.searchQuery, state.selectedTab, state.selectedPlatform)
            state.copy(
                isInMyGamesFolder = true,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
                categoryCounts = buildCategoryCounts(myGames),
            )
        }
        if (_uiState.value.activeProfile != null && _uiState.value.allGames.isEmpty() && !_uiState.value.isLoading) {
            loadGames(forceRefresh = false)
        }
    }

    fun exitMyGamesFolder() {
        _uiState.update { state ->
            val filtered = filterGames(state.allGames, state.searchQuery, state.selectedTab, state.selectedPlatform)
            state.copy(
                isInMyGamesFolder = false,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
                categoryCounts = buildCategoryCounts(state.allGames),
            )
        }
    }

    fun updateSelectedGame() {
        val game = _uiState.value.selectedGame ?: return
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isUpdatingSelectedGame || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()

        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingSelectedGame = true) }
            try {
                // Evict cover cache for this game
                val coverUrl = profile.resolveUrl(game.iconPath).orEmpty()
                if (coverUrl.isNotBlank()) {
                    onEvictCover(coverUrl)
                }
                // Refresh games on console (XMB_ONLY to rescan catalog)
                repository.refreshGames(reloadXmb = true)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        // Reload regular games and xmb games
                        repository.getGames(forceRefresh = true)
                            .onSuccess { games ->
                                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                                regularGames = games
                                fetchXmbGamesInternal(expectedKey, forceRefresh = true)
                                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                                applyMergedGames()
                                _uiState.update { state ->
                                    if (!isSameCatalogEntry(state.selectedGame, game)) return@update state
                                    val updatedGame = state.allGames.firstOrNull { isSameCatalogEntry(it, game) }
                                        ?: return@update state
                                    state.copy(selectedGame = updatedGame)
                                }
                                _snackbarMessages.tryEmit(
                                    AppLocale.tr(
                                        "Catálogo reescaneado e ${game.title} atualizado.",
                                        "Catalog rescanned and ${game.title} updated.",
                                    ),
                                )
                            }
                            .onFailure { error ->
                                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                                _snackbarMessages.tryEmit(
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: AppLocale.tr("Falha ao recarregar catálogo após atualização.", "Failed to reload catalog after update."),
                                )
                            }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            error.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Falha ao reescanear catálogo no console.", "Failed to rescan catalog on console."),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isUpdatingSelectedGame = false) }
                }
            }
        }
    }

    private fun isSameCatalogEntry(candidate: GameItem?, target: GameItem): Boolean {
        if (candidate == null) return false
        if (candidate.id == target.id) return true
        return target.path.isNotBlank() && candidate.path == target.path
    }

    fun mountGame(game: GameItem, autoPlay: Boolean) {
        val profile = _uiState.value.activeProfile
        runAction(
            command = {
                repository.mount(game.mountUrl, autoPlay).onSuccess {
                    if (profile != null) {
                        consolePreferences.recordLastMountedGame(
                            consoleId = profile.id,
                            game = LastMountedGame(
                                title = game.title,
                                titleId = game.titleId,
                                mountUrl = game.mountUrl,
                                path = game.path,
                                iconPath = game.iconPath,
                                timestampMs = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            },
            successMessage = if (autoPlay) {
                AppLocale.tr("Montando e iniciando ${game.title}", "Mounting and launching ${game.title}")
            } else {
                AppLocale.tr("${game.title} montado", "${game.title} mounted")
            },
            errorFallback = AppLocale.tr("Erro ao montar ${game.title}", "Failed to mount ${game.title}"),
            clearSelectionOnSuccess = true,
        )
    }

    fun unmountGame() {
        runAction(
            command = { repository.unmount() },
            successMessage = AppLocale.tr("Jogo desmontado", "Game unmounted"),
            errorFallback = AppLocale.tr("Erro ao desmontar jogo", "Failed to unmount game"),
            clearSelectionOnSuccess = true,
        )
    }

    fun mountWithOptions(
        game: GameItem,
        autoPlay: Boolean,
        offline: Boolean,
        ps2Emu: String?,
        toAppHome: Boolean,
    ) {
        val profile = _uiState.value.activeProfile
        runAction(
            command = {
                repository.mountWithOptions(
                    mountUrl = game.mountUrl,
                    autoPlay = autoPlay,
                    offline = offline,
                    ps2Emu = ps2Emu,
                    toAppHome = toAppHome,
                ).onSuccess {
                    if (profile != null) {
                        consolePreferences.recordLastMountedGame(
                            consoleId = profile.id,
                            game = LastMountedGame(
                                title = game.title,
                                titleId = game.titleId,
                                mountUrl = game.mountUrl,
                                path = game.path,
                                iconPath = game.iconPath,
                                timestampMs = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            },
            successMessage = if (autoPlay) {
                AppLocale.tr("Montando e iniciando ${game.title}", "Mounting and launching ${game.title}")
            } else {
                AppLocale.tr("${game.title} montado com opções", "${game.title} mounted with options")
            },
            errorFallback = AppLocale.tr("Erro ao montar ${game.title}", "Failed to mount ${game.title}"),
            clearSelectionOnSuccess = true,
        )
    }

    fun fixGame(game: GameItem) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isLiteEdition) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "A correção automática de jogos requer a edição Full do webMAN MOD.",
                    "Automatic game fixing requires webMAN MOD Full edition.",
                ),
            )
            return
        }
        if (_uiState.value.isActionRunning || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        val targetPath = game.path.trim().ifBlank { "/dev_bdvd" }
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                repository.fixMountedGame(targetPath)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _snackbarMessages.tryEmit(
                            msg.ifBlank {
                                AppLocale.tr(
                                    "Compatibilidade verificada para ${game.title}.",
                                    "Compatibility checked for ${game.title}.",
                                )
                            },
                        )
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            err.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Não foi possível corrigir ${game.title}.", "Could not fix ${game.title}."),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isActionRunning = false) }
                }
            }
        }
    }

    fun mountPs2DiscSwap(game: GameItem) {
        if (game.path.isBlank()) return
        runAction(
            command = { repository.mountPs2DiscSwap(game.path) },
            successMessage = AppLocale.tr("Troca de disco enviada para ${game.title}", "Disc swap sent for ${game.title}"),
            errorFallback = AppLocale.tr("Não foi possível trocar o disco Clássico 2.", "Could not swap Classic 2 disc."),
            clearSelectionOnSuccess = false,
        )
    }

    fun inspectBdInfo(game: GameItem) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isActionRunning || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        val targetPath = game.path.trim().ifBlank { "/dev_bdvd" }
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                repository.getBdInfoForPath(targetPath)
                    .onSuccess { info ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                bdInfoTitle = game.title,
                                bdInfoResult = info.ifBlank {
                                    AppLocale.tr("Nenhuma informação adicional retornada.", "No additional info returned.")
                                },
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isActionRunning = false) }
                        _snackbarMessages.tryEmit(
                            err.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Não foi possível consultar detalhes do disco.", "Could not inspect disc info."),
                        )
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun dismissBdInfo() {
        _uiState.update { it.copy(bdInfoTitle = null, bdInfoResult = null) }
    }

    fun inspectParamSfo(game: GameItem) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isActionRunning || actionJob?.isActive == true) return
        val trimmedPath = game.path.trim().trimEnd('/')
        val ext = trimmedPath.substringAfterLast('.', "").lowercase()
        val isDiscImage = ext in setOf("iso", "bin", "mdf", "img", "cue")
        val mountedPath = (latestRepoConnectionState as? ConnectionState.Online)?.status?.mountedGame?.path
        val isMountedNow = !mountedPath.isNullOrBlank() && mountedPath.equals(game.path, ignoreCase = true)

        if (isDiscImage && !isMountedNow) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "Para imagens ISO/BIN, monte o jogo primeiro antes de inspecionar o PARAM.SFO.",
                    "For ISO/BIN images, mount the game first before inspecting PARAM.SFO.",
                ),
            )
            return
        }

        val sfoPath = when {
            trimmedPath.endsWith("PARAM.SFO", ignoreCase = true) -> trimmedPath
            isDiscImage -> "/dev_bdvd/PS3_GAME/PARAM.SFO"
            game.isXmbInstalled || trimmedPath.startsWith("/dev_hdd0/game/", ignoreCase = true) ->
                "$trimmedPath/PARAM.SFO"
            trimmedPath.startsWith("/") -> "$trimmedPath/PS3_GAME/PARAM.SFO"
            else -> "/dev_bdvd/PS3_GAME/PARAM.SFO"
        }
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                repository.viewParamSfo(sfoPath)
                    .onSuccess { text ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                isActionRunning = false,
                                inspectionTitle = game.title,
                                inspectionResult = text,
                                inspectionSfoPath = sfoPath,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isActionRunning = false) }
                        _snackbarMessages.tryEmit(
                            err.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Não foi possível ler o PARAM.SFO.", "Could not read PARAM.SFO."),
                        )
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun patchInspectedParamSfo(key: String, operator: String, value: String) {
        val profile = _uiState.value.activeProfile ?: return
        val sfoPath = _uiState.value.inspectionSfoPath ?: return
        if (key.isBlank() || value.isBlank() || _uiState.value.isActionRunning || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                repository.patchParamSfo(sfoPath, key.trim(), operator.trim().ifBlank { "=" }, value.trim())
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _snackbarMessages.tryEmit(
                            msg.ifBlank { AppLocale.tr("PARAM.SFO atualizado com sucesso.", "PARAM.SFO updated successfully.") },
                        )
                        repository.viewParamSfo(sfoPath).onSuccess { updated ->
                            if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                                _uiState.update { it.copy(inspectionResult = updated) }
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            err.message?.takeIf { it.isNotBlank() }
                                ?: AppLocale.tr("Não foi possível aplicar patch ao PARAM.SFO.", "Could not patch PARAM.SFO."),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isActionRunning = false) }
                }
            }
        }
    }

    fun dismissInspection() {
        _uiState.update {
            it.copy(
                inspectionTitle = null,
                inspectionResult = null,
                inspectionSfoPath = null,
            )
        }
    }

    fun launchXmbGame(game: GameItem) {
        val targetId = game.titleId.ifBlank { game.path.trimEnd('/').substringAfterLast('/') }.trim()
        if (targetId.isEmpty()) return
        runAction(
            command = { repository.launchXmbGame(targetId) },
            successMessage = AppLocale.tr("Iniciando ${game.title} na XMB", "Launching ${game.title} on XMB"),
            errorFallback = AppLocale.tr("Não foi possível iniciar ${game.title}", "Could not launch ${game.title}"),
            clearSelectionOnSuccess = true,
        )
    }

    fun launchByTitleOrSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        runAction(
            command = { repository.launchTitleOrSearch(trimmed) },
            successMessage = AppLocale.tr(
                "Solicitação para iniciar \"$trimmed\" enviada.",
                "Request to launch \"$trimmed\" sent.",
            ),
            errorFallback = AppLocale.tr(
                "Não foi possível iniciar \"$trimmed\".",
                "Could not launch \"$trimmed\".",
            ),
        )
    }

    private fun launchXmbGames(expectedKey: String, forceRefresh: Boolean) {
        xmbJob?.cancel()
        xmbJob = viewModelScope.launch {
            fetchXmbGamesInternal(expectedKey, forceRefresh)
        }
    }

    private suspend fun fetchXmbGamesInternal(expectedKey: String, forceRefresh: Boolean) {
        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return
        _uiState.update { it.copy(isLoadingXmbGames = true) }
        try {
            repository.getXmbGames(forceRefresh = forceRefresh)
                .onSuccess { list ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    xmbGames = list
                    applyMergedGames()
                }
        } catch (c: CancellationException) {
            throw c
        } finally {
            if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                _uiState.update { it.copy(isLoadingXmbGames = false) }
            }
        }
    }

    private fun applyMergedGames() {
        val uniqueXmb = filterUniqueXmb(regularGames, xmbGames)
        applyLoadedGames(
            merged = regularGames + uniqueXmb,
            myGamesFolder = regularGames,
            rootXmb = uniqueXmb,
        )
    }

    private fun filterUniqueXmb(regular: List<GameItem>, xmb: List<GameItem>): List<GameItem> {
        if (xmb.isEmpty()) return emptyList()
        if (regular.isEmpty()) return xmb
        val existingIds = regular.mapNotNull { it.titleId.trim().uppercase().takeIf(String::isNotEmpty) }.toSet()
        val existingPaths = regular.mapNotNull { it.path.trim().trimEnd('/').lowercase().takeIf(String::isNotEmpty) }.toSet()
        return xmb.filter { item ->
            val id = item.titleId.trim().uppercase()
            val p = item.path.trim().trimEnd('/').lowercase()
            (id.isEmpty() || id !in existingIds) && (p.isEmpty() || p !in existingPaths)
        }
    }

    private fun applyLoadedGames(
        merged: List<GameItem>,
        myGamesFolder: List<GameItem>,
        rootXmb: List<GameItem>,
    ) {
        _uiState.update { state ->
            val sourceForFilters = if (state.isInMyGamesFolder) myGamesFolder else merged
            val counts = buildCategoryCounts(sourceForFilters)
            val validPlatform = if (state.selectedPlatform == GamePlatform.ALL ||
                sourceForFilters.isEmpty() ||
                (counts[state.selectedPlatform] ?: 0) > 0
            ) {
                state.selectedPlatform
            } else {
                GamePlatform.ALL
            }
            val filtered = filterGames(sourceForFilters, state.searchQuery, state.selectedTab, validPlatform)
            state.copy(
                allGames = merged,
                myGamesFolderGames = myGamesFolder,
                rootXmbGames = rootXmb,
                categoryCounts = counts,
                selectedPlatform = validPlatform,
                filteredGames = filtered,
                folderGroups = SystemMetrics.groupGamesByFolder(filtered),
                isLoading = false,
                errorMessage = null,
            ).withRecomputedConnection()
        }
    }

    private fun LibraryUiState.withRecomputedConnection(
        repoState: ConnectionState = latestRepoConnectionState,
    ): LibraryUiState {
        val nextState = computeConnectionState(
            profile = activeProfile,
            repoState = repoState,
            isLoading = isLoading,
            isRefreshingPs3Games = isRefreshingPs3Games,
            errorMessage = errorMessage,
            hasGames = allGames.isNotEmpty(),
        )
        val nextReconnecting = nextState is ConnectionState.Connecting && (
            isReconnecting ||
                connectionState is ConnectionState.Offline ||
                errorMessage != null ||
                repoState is ConnectionState.Offline
            )
        return copy(connectionState = nextState, isReconnecting = nextReconnecting)
    }

    private fun computeConnectionState(
        profile: Ps3Profile?,
        repoState: ConnectionState,
        isLoading: Boolean,
        isRefreshingPs3Games: Boolean,
        errorMessage: String?,
        hasGames: Boolean,
    ): ConnectionState = when {
        profile == null -> ConnectionState.Disconnected
        isLoading || (isRefreshingPs3Games && (errorMessage != null || repoState is ConnectionState.Offline)) ->
            ConnectionState.Connecting
        errorMessage != null -> ConnectionState.Offline(errorMessage)
        repoState is ConnectionState.Offline ||
            repoState is ConnectionState.Connecting ||
            repoState is ConnectionState.Online -> repoState
        hasGames -> ConnectionState.Online(SystemStatus())
        else -> ConnectionState.Connecting
    }

    private fun runAction(
        command: suspend () -> Result<Unit>,
        successMessage: String,
        errorFallback: String,
        clearSelectionOnSuccess: Boolean = false,
    ) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isActionRunning || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isActionRunning = true) }
            try {
                command()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { state ->
                            state.copy(
                                isActionRunning = false,
                                selectedGame = if (clearSelectionOnSuccess) null else state.selectedGame,
                            )
                        }
                        _snackbarMessages.tryEmit(successMessage)
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isActionRunning = false) }
                        _snackbarMessages.tryEmit(error.message?.takeIf { it.isNotBlank() } ?: errorFallback)
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun buildCategoryCounts(games: List<GameItem>): Map<GamePlatform, Int> {
        val map = LinkedHashMap<GamePlatform, Int>()
        map[GamePlatform.ALL] = games.size
        for (platform in GamePlatform.entries) {
            if (platform == GamePlatform.ALL) continue
            map[platform] = games.count { it.platform == platform }
        }
        return map
    }

    private fun filterGames(
        games: List<GameItem>,
        query: String,
        tab: LibraryTab,
        platform: GamePlatform,
    ): List<GameItem> {
        val trimmedQuery = query.trim()
        return games.filter { game ->
            val matchesTab = when (tab) {
                LibraryTab.ALL -> true
                LibraryTab.GAMES -> game.platform.isGameCategory
                LibraryTab.MOVIES -> game.platform.isMovieCategory
            }
            val matchesPlatform = platform == GamePlatform.ALL || game.platform == platform
            val matchesQuery = trimmedQuery.isEmpty() ||
                game.title.contains(trimmedQuery, ignoreCase = true) ||
                game.titleId.contains(trimmedQuery, ignoreCase = true) ||
                game.path.contains(trimmedQuery, ignoreCase = true)
            matchesTab && matchesPlatform && matchesQuery
        }
    }

    class Factory(
        private val repository: WebmanRepository,
        private val consolePreferences: ConsolePreferences,
        private val onEvictCover: (String) -> Unit = {},
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
                return LibraryViewModel(repository, consolePreferences, onEvictCover) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
