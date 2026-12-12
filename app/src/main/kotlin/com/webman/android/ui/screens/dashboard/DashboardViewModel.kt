package com.webman.android.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.network.WebmanException
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.DashboardBlockConfig
import com.webman.android.model.FanMode
import com.webman.android.model.GameItem
import com.webman.android.model.LastMountedGame
import com.webman.android.model.Ps3Profile
import com.webman.android.model.SystemStatus
import com.webman.android.model.connectionKey
import com.webman.android.model.defaultDashboardBlocks
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DashboardUiState(
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val lastStatus: SystemStatus? = null,
    val lastStatusCapturedAtMs: Long? = null,
    val isRefreshing: Boolean = false,
    val isReconnecting: Boolean = false,
    val isFanUpdating: Boolean = false,
    val isActionRunning: Boolean = false,
    val isRefreshingGames: Boolean = false,
    val experimentalCarouselEnabled: Boolean = false,
    val carouselGames: List<GameItem> = emptyList(),
    val isLoadingCarouselGames: Boolean = false,
    val selectedCarouselGameId: String? = null,
    val dashboardBlocks: List<DashboardBlockConfig> = defaultDashboardBlocks(),
    val lastMountedGame: LastMountedGame? = null,
    // HOME_APPS — XMB apps integration
    val xmbGames: List<GameItem> = emptyList(),
    val webmanGamesCount: Int = 0,
    val isLoadingHomeApps: Boolean = false,
    val homeAppsError: String? = null,
) {
    val displayedStatus: SystemStatus?
        get() = (connectionState as? ConnectionState.Online)?.status ?: lastStatus

    val isOnline: Boolean
        get() = connectionState is ConnectionState.Online

    val selectedCarouselGame: GameItem?
        get() = carouselGames.firstOrNull { it.id == selectedCarouselGameId } ?: carouselGames.firstOrNull()

    val lastReadFormattedTime: String?
        get() = lastStatusCapturedAtMs?.let { ts ->
            val formatter = if (AppLocale.isEnglish()) LAST_READ_TIME_FORMATTER_EN else LAST_READ_TIME_FORMATTER_PT
            Instant.ofEpochMilli(ts)
                .atZone(ZoneId.systemDefault())
                .format(formatter)
        }
}

private val LAST_READ_TIME_FORMATTER_PT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH'h'mm", Locale.forLanguageTag("pt-BR"))
private val LAST_READ_TIME_FORMATTER_EN: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.US)

class DashboardViewModel(
    private val repository: WebmanRepository,
    private val consolePreferences: ConsolePreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(activeProfile = repository.activeProfile.value),
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var refreshJob: Job? = null
    private var carouselJob: Job? = null
    private var fanJob: Job? = null
    private var actionJob: Job? = null
    private var refreshGamesJob: Job? = null
    private var homeAppsJob: Job? = null
    private var carouselLookupAttemptedKey: String? = null
    private var latestLastMountedByConsole: Map<String, LastMountedGame> = emptyMap()

    init {
        viewModelScope.launch {
            consolePreferences.preferences.collect { prefs ->
                latestLastMountedByConsole = prefs.lastMountedGames
                val activeId = _uiState.value.activeProfile?.id ?: prefs.activeConsoleId
                _uiState.update {
                    it.copy(
                        experimentalCarouselEnabled = prefs.experimentalCarouselEnabled,
                        dashboardBlocks = prefs.dashboardBlocks,
                        lastMountedGame = activeId?.let { id -> prefs.lastMountedGames[id] },
                    )
                }
                if (prefs.experimentalCarouselEnabled) {
                    loadCarouselGamesIfNeeded()
                }
            }
        }

        viewModelScope.launch {
            repository.cachedGames.collect { games ->
                _uiState.update { state ->
                    val preservedId = state.selectedCarouselGameId?.takeIf { id ->
                        games.any { it.id == id }
                    } ?: games.firstOrNull()?.id
                    state.copy(
                        carouselGames = games,
                        selectedCarouselGameId = preservedId,
                        webmanGamesCount = games.size,
                        xmbGames = deduplicateXmbGames(state.xmbGames, games),
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.cachedXmbGames.collect { games ->
                val webmanGames = repository.cachedGames.value
                _uiState.update { it.copy(xmbGames = deduplicateXmbGames(games, webmanGames)) }
            }
        }

        viewModelScope.launch {
            var previousKey: String? = null
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val switchedConsole = previousKey != null && previousKey != newKey
                val changedConsole = previousKey != newKey
                previousKey = newKey
                if (changedConsole) {
                    refreshJob?.cancel()
                    carouselJob?.cancel()
                    fanJob?.cancel()
                    actionJob?.cancel()
                    refreshGamesJob?.cancel()
                    homeAppsJob?.cancel()
                    carouselLookupAttemptedKey = null
                }
                _uiState.update { current ->
                    current.copy(
                        activeProfile = profile,
                        lastStatus = if (changedConsole) null else current.lastStatus,
                        lastStatusCapturedAtMs = if (changedConsole) null else current.lastStatusCapturedAtMs,
                        selectedCarouselGameId = if (changedConsole) null else current.selectedCarouselGameId,
                        isRefreshing = if (changedConsole) false else current.isRefreshing,
                        isReconnecting = if (changedConsole) false else current.isReconnecting,
                        isFanUpdating = if (changedConsole) false else current.isFanUpdating,
                        isActionRunning = if (changedConsole) false else current.isActionRunning,
                        isRefreshingGames = if (changedConsole) false else current.isRefreshingGames,
                        isLoadingCarouselGames = if (changedConsole) false else current.isLoadingCarouselGames,
                        carouselGames = if (switchedConsole || profile == null) emptyList() else current.carouselGames,
                        webmanGamesCount = if (switchedConsole || profile == null) 0 else current.webmanGamesCount,
                        xmbGames = if (switchedConsole || profile == null) emptyList() else current.xmbGames,
                        isLoadingHomeApps = if (changedConsole) false else current.isLoadingHomeApps,
                        homeAppsError = if (changedConsole) null else current.homeAppsError,
                        lastMountedGame = profile?.id?.let { latestLastMountedByConsole[it] },
                        connectionState = when {
                            profile == null -> ConnectionState.Disconnected
                            changedConsole -> ConnectionState.Connecting
                            else -> current.connectionState
                        },
                    )
                }
                if (profile != null && changedConsole) {
                    refresh(silent = false)
                    if (_uiState.value.experimentalCarouselEnabled) {
                        loadCarouselGamesIfNeeded()
                    }
                    loadHomeApps()
                }
            }
        }

        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { conn ->
                val active = _uiState.value.activeProfile
                when (conn) {
                    is ConnectionState.Online -> {
                        val vmWasOffline = _uiState.value.connectionState !is ConnectionState.Online
                        val ts = conn.status.capturedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        if (active != null) {
                            recordOnlineMountedGame(active.id, conn.status, ts)
                        }
                        _uiState.update {
                            it.copy(
                                connectionState = conn,
                                lastStatus = conn.status,
                                lastStatusCapturedAtMs = ts,
                                isReconnecting = false,
                                isRefreshing = false,
                            )
                        }
                        if (!wasOnline) {
                            if (_uiState.value.experimentalCarouselEnabled) {
                                loadCarouselGamesIfNeeded()
                            }
                            if (active != null && vmWasOffline && conn.status.hddTotalBytes == null && conn.status.totalRamKb == null) {
                                refresh(silent = false)
                            }
                            loadHomeApps()
                        }
                    }

                    is ConnectionState.Offline -> {
                        if (active != null) {
                            _uiState.update { current ->
                                current.copy(
                                    connectionState = conn,
                                    isRefreshing = false,
                                    isReconnecting = false,
                                    xmbGames = if (current.lastStatus == null) emptyList() else current.xmbGames,
                                    carouselGames = if (current.lastStatus == null) emptyList() else current.carouselGames,
                                    webmanGamesCount = if (current.lastStatus == null) 0 else current.webmanGamesCount,
                                )
                            }
                        }
                    }

                    ConnectionState.Disconnected -> {
                        if (active == null) {
                            _uiState.update {
                                it.copy(
                                    connectionState = ConnectionState.Disconnected,
                                    isRefreshing = false,
                                    isReconnecting = false,
                                    xmbGames = emptyList(),
                                    carouselGames = emptyList(),
                                    webmanGamesCount = 0,
                                )
                            }
                        }
                    }

                    ConnectionState.Connecting -> Unit
                }
                wasOnline = conn is ConnectionState.Online
            }
        }
    }

    /** Atualiza exclusivamente status/telemetria do console. */
    fun refresh(silent: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: run {
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    isRefreshing = false,
                    isReconnecting = false,
                )
            }
            return
        }
        if (silent && refreshJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { state ->
                    if (state.activeProfile?.connectionKey() != expectedKey) return@update state
                    val shouldShowConnecting = state.connectionState !is ConnectionState.Online
                    state.copy(
                        isRefreshing = true,
                        connectionState = if (shouldShowConnecting) {
                            ConnectionState.Connecting
                        } else {
                            state.connectionState
                        },
                        isReconnecting = if (shouldShowConnecting) {
                            state.isReconnecting ||
                                state.connectionState is ConnectionState.Offline ||
                                state.lastStatus != null
                        } else {
                            false
                        },
                    )
                }
            }

            try {
                repository.getStatus(profile, includeMetrics = !silent)
                    .onSuccess { status ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        val ts = status.capturedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        recordOnlineMountedGame(profile.id, status, ts)
                        _uiState.update {
                            if (it.activeProfile?.connectionKey() != expectedKey) return@update it
                            it.copy(
                                connectionState = ConnectionState.Online(status),
                                lastStatus = status,
                                lastStatusCapturedAtMs = ts,
                                isRefreshing = false,
                                isReconnecting = false,
                            )
                        }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        if ((error is WebmanException.Busy && _uiState.value.connectionState is ConnectionState.Online) ||
                            (silent && repository.connectionState.value is ConnectionState.Online)
                        ) {
                            _uiState.update {
                                if (it.activeProfile?.connectionKey() != expectedKey) return@update it
                                it.copy(
                                    isRefreshing = false,
                                    isReconnecting = false,
                                )
                            }
                            return@onFailure
                        }
                        _uiState.update {
                            if (it.activeProfile?.connectionKey() != expectedKey) return@update it
                            it.copy(
                                connectionState = ConnectionState.Offline(friendlyError(error)),
                                isRefreshing = false,
                                isReconnecting = false,
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun selectCarouselGame(gameId: String) {
        _uiState.update { state ->
            if (state.selectedCarouselGameId == gameId) state
            else state.copy(selectedCarouselGameId = gameId)
        }
    }

    fun mountCarouselGame(game: GameItem, autoPlay: Boolean) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isActionRunning) return
        val successMsg = if (autoPlay) {
            AppLocale.tr("Montando e iniciando ${game.title}...", "Mounting and launching ${game.title}...")
        } else {
            AppLocale.tr("${game.title} montado no console", "${game.title} mounted on console")
        }
        runQuickAction(
            command = {
                repository.mount(game.mountUrl, autoPlay).onSuccess {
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
            },
            successMessage = successMsg,
            refreshAfter = true,
        )
    }

    fun launchXmbApp(game: GameItem) {
        if (_uiState.value.isActionRunning) return
        val targetId = game.titleId.ifBlank { game.path.trimEnd('/').substringAfterLast('/') }.trim()
        if (targetId.isEmpty()) return
        runQuickAction(
            command = { repository.launchXmbGame(targetId) },
            successMessage = AppLocale.tr(
                "Iniciando ${game.title} no console...",
                "Launching ${game.title} on console...",
            ),
            refreshAfter = true,
        )
    }

    fun mountLastGameAgain() {
        val profile = _uiState.value.activeProfile ?: return
        val last = _uiState.value.lastMountedGame ?: return
        if (_uiState.value.isActionRunning) return
        runQuickAction(
            command = {
                repository.mount(last.mountUrl, autoPlay = false).onSuccess {
                    consolePreferences.recordLastMountedGame(
                        consoleId = profile.id,
                        game = last.copy(timestampMs = System.currentTimeMillis()),
                    )
                }
            },
            successMessage = AppLocale.tr("${last.title} montado novamente", "${last.title} mounted again"),
            refreshAfter = true,
        )
    }

    fun ejectMountedOrDisc() {
        val mounted = _uiState.value.displayedStatus?.mountedGame
        val command: suspend () -> Result<Unit> = if (mounted != null && !mounted.path.equals("/dev_bdvd", ignoreCase = true)) {
            { repository.unmount() }
        } else {
            { repository.eject() }
        }
        runQuickAction(
            command = command,
            successMessage = AppLocale.tr("Mídia ejetada do console", "Media ejected from console"),
            refreshAfter = true,
        )
    }

    fun insertDisc() {
        runQuickAction(
            command = { repository.insert() },
            successMessage = AppLocale.tr("Comando Inserir disco enviado ao console", "Insert disc command sent to console"),
            refreshAfter = true,
        )
    }

    fun abortCopyTask() {
        if (_uiState.value.isActionRunning) return
        runQuickAction(
            command = { repository.abortFileCopy() },
            successMessage = AppLocale.tr("Solicitação para abortar cópia enviada ao console.", "Abort copy request sent to console."),
            refreshAfter = true,
        )
    }

    fun exitRunningGame() {
        if (_uiState.value.isActionRunning) return
        runQuickAction(
            command = { repository.exitRunningGame() },
            successMessage = AppLocale.tr("Comando para sair do jogo enviado.", "Exit game command sent."),
            refreshAfter = true,
        )
    }

    fun reloadRunningGame() {
        if (_uiState.value.isActionRunning) return
        runQuickAction(
            command = { repository.reloadRunningGame() },
            successMessage = AppLocale.tr("Recarregando jogo em execução...", "Reloading running game..."),
            refreshAfter = true,
        )
    }

    fun refreshGames(reloadXmb: Boolean) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRefreshingGames || refreshGamesJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        refreshGamesJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingGames = true) }
            try {
                repository.refreshGames(reloadXmb)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        val label = if (reloadXmb) {
                            AppLocale.tr("Lista de jogos e menu XMB atualizados", "Game list and XMB refreshed")
                        } else {
                            AppLocale.tr("Lista de jogos atualizada no console", "Game list refreshed on console")
                        }
                        _snackbarMessages.tryEmit(label)
                        refresh(silent = true)
                        loadHomeApps(forceRefresh = true)
                        viewModelScope.launch {
                            runCatching { repository.getGames(forceRefresh = true) }
                        }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(friendlyError(error))
                    }
            } finally {
                _uiState.update { it.copy(isRefreshingGames = false) }
            }
        }
    }

    fun loadHomeApps(forceRefresh: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: return
        if (!forceRefresh && (_uiState.value.isLoadingHomeApps || homeAppsJob?.isActive == true)) return
        if (forceRefresh) homeAppsJob?.cancel()
        val expectedKey = profile.connectionKey()
        homeAppsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHomeApps = true, homeAppsError = null) }
            try {
                repository.getXmbGames(forceRefresh = forceRefresh)
                    .onSuccess { games ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        val webmanGames = repository.cachedGames.value
                        _uiState.update {
                            it.copy(
                                isLoadingHomeApps = false,
                                xmbGames = deduplicateXmbGames(games, webmanGames),
                            )
                        }
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update {
                            it.copy(
                                isLoadingHomeApps = false,
                                homeAppsError = friendlyError(error),
                                xmbGames = if (it.lastStatus == null) emptyList() else it.xmbGames,
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun loadCarouselGamesIfNeeded() {
        val state = _uiState.value
        val profile = state.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        if (!state.experimentalCarouselEnabled || state.carouselGames.isNotEmpty() || state.isLoadingCarouselGames) {
            return
        }
        if (carouselLookupAttemptedKey == expectedKey) return
        carouselLookupAttemptedKey = expectedKey

        carouselJob?.cancel()
        carouselJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCarouselGames = true) }
            try {
                repository.getGames(forceRefresh = false)
                    .onSuccess { games ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { current ->
                            val selectedId = current.selectedCarouselGameId?.takeIf { id ->
                                games.any { it.id == id }
                            } ?: games.firstOrNull()?.id
                            current.copy(
                                carouselGames = games,
                                selectedCarouselGameId = selectedId,
                                isLoadingCarouselGames = false,
                            )
                        }
                    }
                    .onFailure {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            carouselLookupAttemptedKey = null
                        }
                        _uiState.update { it.copy(isLoadingCarouselGames = false) }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun setFanMode(mode: FanMode) {
        val label = when (mode) {
            FanMode.SYSCON -> "SYSCON"
            FanMode.DYNAMIC -> AppLocale.tr("Dinâmico", "Dynamic")
            FanMode.AUTO2 -> "Auto #2"
            FanMode.MANUAL -> "Manual"
            FanMode.PS2 -> AppLocale.tr("Modo Clássico", "Classic Mode")
        }
        runFanCommand(
            command = { repository.setFanMode(mode) },
            successMessage = { AppLocale.tr("Modo da ventoinha alterado para $label", "Fan mode changed to $label") },
        )
    }

    fun setManualFan(percent: Int) {
        val clamped = percent.coerceIn(20, 95)
        runFanCommand(
            command = { repository.setManualFan(clamped) },
            successMessage = { status ->
                val actual = status.manualFanPercent ?: status.fanSpeedPercent ?: clamped
                AppLocale.tr("Ventoinha definida para $actual%", "Fan speed set to $actual%")
            },
        )
    }

    fun setDynamicMaxTemp(tempC: Int) {
        val clamped = tempC.coerceIn(40, 85)
        runFanCommand(
            command = { repository.setDynamicMaxTemp(clamped) },
            successMessage = { status ->
                val actual = status.dynamicMaxTempC ?: clamped
                AppLocale.tr("Temperatura alvo definida para ${actual}°C", "Target temperature set to ${actual}°C")
            },
        )
    }

    fun stepFan(up: Boolean) {
        runFanCommand(
            command = { repository.stepFan(up) },
            successMessage = { status ->
                when (status.fanMode) {
                    FanMode.MANUAL -> {
                        val pct = status.manualFanPercent ?: status.fanSpeedPercent
                        if (pct != null) {
                            AppLocale.tr("Ventoinha ajustada para $pct%", "Fan adjusted to $pct%")
                        } else {
                            AppLocale.tr("Ventoinha ajustada", "Fan adjusted")
                        }
                    }
                    FanMode.DYNAMIC -> {
                        val target = status.dynamicMaxTempC
                        if (target != null) {
                            AppLocale.tr("Temperatura alvo: ${target}°C", "Target temperature: ${target}°C")
                        } else {
                            AppLocale.tr("Temperatura alvo ajustada", "Target temperature adjusted")
                        }
                    }
                    else -> AppLocale.tr("Ventoinha ajustada", "Fan adjusted")
                }
            },
        )
    }

    fun unmount() = ejectMountedOrDisc()

    fun play() {
        runQuickAction(
            command = { repository.play() },
            successMessage = AppLocale.tr("Iniciando jogo no console...", "Launching game on console..."),
            refreshAfter = true,
        )
    }

    fun restart() {
        runQuickAction(
            command = { repository.restart() },
            successMessage = AppLocale.tr("Reiniciando o console...", "Restarting console..."),
            refreshAfter = false,
        )
    }

    fun shutdown() {
        runQuickAction(
            command = { repository.shutdown() },
            successMessage = AppLocale.tr("Desligando o console...", "Shutting down console..."),
            refreshAfter = false,
        )
    }

    private fun recordOnlineMountedGame(consoleId: String, status: SystemStatus, timestampMs: Long) {
        val mounted = status.mountedGame ?: return
        if (mounted.path.isBlank() || mounted.path.equals("/dev_bdvd", ignoreCase = true)) return
        val mountUrl = "/mount.ps3${if (mounted.path.startsWith("/")) mounted.path else "/${mounted.path}"}"
        viewModelScope.launch {
            consolePreferences.recordLastMountedGame(
                consoleId = consoleId,
                game = LastMountedGame(
                    title = mounted.title.ifBlank { mounted.path.substringAfterLast('/') },
                    titleId = mounted.titleId,
                    mountUrl = mountUrl,
                    path = mounted.path,
                    iconPath = mounted.iconPath,
                    timestampMs = timestampMs,
                ),
            )
        }
    }

    private fun runFanCommand(
        command: suspend () -> Result<SystemStatus>,
        successMessage: (SystemStatus) -> String,
    ) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isFanUpdating || fanJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        fanJob = viewModelScope.launch {
            _uiState.update { it.copy(isFanUpdating = true) }
            try {
                command()
                    .onSuccess { status ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        val ts = status.capturedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                        _uiState.update {
                            if (it.activeProfile?.connectionKey() != expectedKey) return@update it
                            it.copy(
                                connectionState = ConnectionState.Online(status),
                                lastStatus = status,
                                lastStatusCapturedAtMs = ts,
                                isFanUpdating = false,
                                isReconnecting = false,
                            )
                        }
                        _snackbarMessages.tryEmit(successMessage(status))
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isFanUpdating = false) }
                        _snackbarMessages.tryEmit(friendlyError(error))
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun runQuickAction(
        command: suspend () -> Result<Unit>,
        successMessage: String,
        refreshAfter: Boolean,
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
                        _uiState.update { it.copy(isActionRunning = false) }
                        _snackbarMessages.tryEmit(successMessage)
                        if (refreshAfter) refresh(silent = true)
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isActionRunning = false) }
                        _snackbarMessages.tryEmit(friendlyError(error))
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun deduplicateXmbGames(xmbGames: List<GameItem>, webmanGames: List<GameItem>): List<GameItem> {
        if (xmbGames.isEmpty() || webmanGames.isEmpty()) return xmbGames
        val webmanPaths = webmanGames.mapNotNullTo(HashSet()) { it.path.trim().trimEnd('/').lowercase().takeIf(String::isNotEmpty) }
        val webmanTitleIds = webmanGames.mapNotNullTo(HashSet()) { it.titleId.trim().uppercase().takeIf(String::isNotEmpty) }
        return xmbGames.filter { xmb ->
            val pathKey = xmb.path.trim().trimEnd('/').lowercase()
            val titleIdKey = xmb.titleId.trim().uppercase()
            val dupPath = pathKey.isNotEmpty() && pathKey in webmanPaths
            val dupTitle = titleIdKey.isNotEmpty() && titleIdKey in webmanTitleIds
            !dupPath && !dupTitle
        }
    }

    private fun friendlyError(error: Throwable): String {
        if (error is WebmanException) {
            error.message?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val raw = error.message.orEmpty()
        return when {
            raw.contains("ADMIN DISABLED", ignoreCase = true) || raw.contains("400") ->
                AppLocale.tr(
                    "Ação bloqueada: ative o modo Admin ou informe a senha do webMAN MOD nas configurações do console.",
                    "Action blocked: enable Admin mode or set the webMAN MOD password in console settings.",
                )
            error is SocketTimeoutException ->
                AppLocale.tr(
                    "O console demorou para responder. Verifique se está ligado na mesma rede Wi-Fi.",
                    "The console took too long to respond. Make sure it is powered on and on the same Wi-Fi network.",
                )
            error is IOException ->
                AppLocale.tr(
                    "Não foi possível comunicar com o console. Confira a conexão Wi-Fi.",
                    "Unable to reach the console. Check the Wi-Fi connection.",
                )
            raw.isNotBlank() -> raw
            else -> AppLocale.tr("Não foi possível concluir a ação no console.", "Could not complete action on the console.")
        }
    }

    companion object {
        fun Factory(
            repository: WebmanRepository,
            consolePreferences: ConsolePreferences,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DashboardViewModel(repository, consolePreferences) as T
                }
            }
    }
}
