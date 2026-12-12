package com.webman.android.ui.screens.device

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.network.WebmanException
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.ExtendedSystemInfo
import com.webman.android.model.Ps3Profile
import com.webman.android.model.RsxClockState
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.XRegistrySummary
import com.webman.android.model.connectionKey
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

data class DeviceUiState(
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isRefreshing: Boolean = false,
    val isReconnecting: Boolean = false,
    val diagnostics: ConsoleDiagnostics? = null,
    val isLoadingDiagnostics: Boolean = false,
    val isRunningAction: Boolean = false,
    val rsxClockState: RsxClockState? = null,
    val isLoadingClocks: Boolean = false,
    val thermalChartPoints: List<ThermalChartPoint> = emptyList(),
    val isLoadingThermalChart: Boolean = false,
    val extendedInfo: ExtendedSystemInfo? = null,
    val isLoadingExtendedInfo: Boolean = false,
    val extendedInfoError: String? = null,
    val xRegistrySummary: XRegistrySummary? = null,
    val isLoadingXRegistry: Boolean = false,
    val xRegistryError: String? = null,
)

class DeviceViewModel(
    private val repository: WebmanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeviceUiState())
    val uiState: StateFlow<DeviceUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var refreshJob: Job? = null
    private var diagnosticsJob: Job? = null
    private var clocksJob: Job? = null
    private var thermalChartJob: Job? = null
    private var extendedInfoJob: Job? = null
    private var xRegistryJob: Job? = null
    private var actionJob: Job? = null
    private var hasRequestedInitialLoad = false

    init {
        viewModelScope.launch {
            var previousKey: String? = null
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val keyChanged = previousKey != newKey
                previousKey = newKey
                if (keyChanged) {
                    hasRequestedInitialLoad = false
                    refreshJob?.cancel()
                    diagnosticsJob?.cancel()
                    clocksJob?.cancel()
                    thermalChartJob?.cancel()
                    extendedInfoJob?.cancel()
                    xRegistryJob?.cancel()
                    actionJob?.cancel()
                }
                _uiState.update {
                    it.copy(
                        activeProfile = profile,
                        diagnostics = if (keyChanged) null else it.diagnostics,
                        rsxClockState = if (keyChanged) null else it.rsxClockState,
                        thermalChartPoints = if (keyChanged) emptyList() else it.thermalChartPoints,
                        extendedInfo = if (keyChanged) null else it.extendedInfo,
                        extendedInfoError = if (keyChanged) null else it.extendedInfoError,
                        xRegistrySummary = if (keyChanged) null else it.xRegistrySummary,
                        xRegistryError = if (keyChanged) null else it.xRegistryError,
                        isRefreshing = if (keyChanged) false else it.isRefreshing,
                        isReconnecting = if (keyChanged) false else it.isReconnecting,
                        isLoadingDiagnostics = if (keyChanged) false else it.isLoadingDiagnostics,
                        isLoadingClocks = if (keyChanged) false else it.isLoadingClocks,
                        isLoadingThermalChart = if (keyChanged) false else it.isLoadingThermalChart,
                        isLoadingExtendedInfo = if (keyChanged) false else it.isLoadingExtendedInfo,
                        isLoadingXRegistry = if (keyChanged) false else it.isLoadingXRegistry,
                        isRunningAction = if (keyChanged) false else it.isRunningAction,
                    )
                }
                if (profile == null) {
                    hasRequestedInitialLoad = false
                    _uiState.update {
                        it.copy(
                            connectionState = ConnectionState.Disconnected,
                            isRefreshing = false,
                            isReconnecting = false,
                            diagnostics = null,
                            rsxClockState = null,
                            thermalChartPoints = emptyList(),
                            extendedInfo = null,
                            extendedInfoError = null,
                            xRegistrySummary = null,
                            xRegistryError = null,
                        )
                    }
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
                        _uiState.update {
                            it.copy(
                                connectionState = conn,
                                isRefreshing = false,
                                isReconnecting = false,
                            )
                        }
                        if (!wasOnline && hasRequestedInitialLoad) {
                            loadDiagnostics()
                            if (vmWasOffline && conn.status.hddTotalBytes == null && conn.status.runtimeBreakdown == null) {
                                refreshStatus()
                            }
                        }
                    }

                    is ConnectionState.Offline -> {
                        if (active != null) {
                            _uiState.update {
                                it.copy(
                                    connectionState = conn,
                                    isRefreshing = false,
                                    isReconnecting = false,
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

    fun ensureLoaded() {
        val state = _uiState.value
        if (state.activeProfile == null || hasRequestedInitialLoad || state.isRefreshing) return
        hasRequestedInitialLoad = true
        refreshStatus()
    }

    /**
     * Atualiza exclusivamente informações de status do console.
     * Nunca dispara varredura ou reconstrução de jogos.
     */
    fun refreshStatus() {
        val profile = _uiState.value.activeProfile
        if (profile == null) {
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    isRefreshing = false,
                    isReconnecting = false,
                )
            }
            return
        }
        hasRequestedInitialLoad = true
        val expectedKey = profile.connectionKey()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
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
                        state.isReconnecting || state.connectionState is ConnectionState.Offline
                    } else {
                        false
                    },
                )
            }

            try {
                repository.getStatus(profile, includeMetrics = true)
                    .onSuccess { status ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            if (it.activeProfile?.connectionKey() != expectedKey) return@update it
                            it.copy(
                                connectionState = ConnectionState.Online(status),
                                isRefreshing = false,
                                isReconnecting = false,
                            )
                        }
                        loadDiagnostics()
                    }
                    .onFailure { error ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        if (error is WebmanException.Busy && _uiState.value.connectionState is ConnectionState.Online) {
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
                                connectionState = ConnectionState.Offline(
                                    error.message?.takeIf { msg -> msg.isNotBlank() }
                                        ?: AppLocale.tr(
                                            "Console offline ou inacessível",
                                            "Console offline or unreachable",
                                        ),
                                ),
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

    fun loadDiagnostics() {
        val profile = _uiState.value.activeProfile ?: return
        if (diagnosticsJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        diagnosticsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDiagnostics = true) }
            try {
                repository.getConsoleDiagnostics()
                    .onSuccess { diag ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { it.copy(diagnostics = diag, isLoadingDiagnostics = false) }
                    }
                    .onFailure {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isLoadingDiagnostics = false) }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadExtendedSystemInfo() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isLoadingExtendedInfo || extendedInfoJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        extendedInfoJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExtendedInfo = true, extendedInfoError = null) }
            try {
                repository.getExtendedSystemInfo()
                    .onSuccess { info ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                extendedInfo = info,
                                isLoadingExtendedInfo = false,
                                extendedInfoError = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update {
                            it.copy(
                                isLoadingExtendedInfo = false,
                                extendedInfoError = err.message?.takeIf { msg -> msg.isNotBlank() }
                                    ?: AppLocale.tr(
                                        "Não foi possível obter os detalhes estendidos do sistema.",
                                        "Could not retrieve extended system details.",
                                    ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadXRegistrySummary() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isLoadingXRegistry || xRegistryJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        xRegistryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingXRegistry = true, xRegistryError = null) }
            try {
                repository.getXRegistrySummary()
                    .onSuccess { summary ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                xRegistrySummary = summary,
                                isLoadingXRegistry = false,
                                xRegistryError = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update {
                            it.copy(
                                isLoadingXRegistry = false,
                                xRegistryError = err.message?.takeIf { msg -> msg.isNotBlank() }
                                    ?: AppLocale.tr(
                                        "Não foi possível ler o arquivo xRegistry do console.",
                                        "Could not read the console's xRegistry file.",
                                    ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun fixClock() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRunningAction || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningAction = true) }
            try {
                repository.fixClock()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _snackbarMessages.tryEmit(
                            AppLocale.tr("Relógio do console sincronizado.", "Console clock synchronized."),
                        )
                        loadDiagnostics()
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            err.message ?: AppLocale.tr(
                                "Não foi possível sincronizar o relógio.",
                                "Could not synchronize clock.",
                            ),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isRunningAction = false) }
                }
            }
        }
    }

    fun loadRsxClocks() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isLoadingClocks || clocksJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        clocksJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingClocks = true) }
            try {
                repository.getRsxClocks()
                    .onSuccess { clockState ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { it.copy(rsxClockState = clockState, isLoadingClocks = false) }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isLoadingClocks = false) }
                        _snackbarMessages.tryEmit(
                            err.message ?: AppLocale.tr(
                                "Não foi possível consultar frequências RSX.",
                                "Could not query RSX frequencies.",
                            ),
                        )
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun applyRsxClocks(coreMhz: Int, vramMhz: Int, vram2Mhz: Int? = null) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRunningAction || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningAction = true) }
            try {
                repository.setRsxClocks(coreMhz = coreMhz, vramMhz = vramMhz, vram2Mhz = vram2Mhz)
                    .onSuccess { clockState ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { it.copy(rsxClockState = clockState, isRunningAction = false) }
                        _snackbarMessages.tryEmit(
                            AppLocale.tr("Frequências RSX atualizadas.", "RSX frequencies updated."),
                        )
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isRunningAction = false) }
                        _snackbarMessages.tryEmit(
                            err.message ?: AppLocale.tr(
                                "Não foi possível aplicar frequências RSX.",
                                "Could not apply RSX frequencies.",
                            ),
                        )
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadThermalChart() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isLoadingThermalChart || thermalChartJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        thermalChartJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingThermalChart = true) }
            try {
                repository.getThermalChart()
                    .onSuccess { points ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update { it.copy(thermalChartPoints = points, isLoadingThermalChart = false) }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update { it.copy(isLoadingThermalChart = false) }
                        _snackbarMessages.tryEmit(
                            err.message ?: AppLocale.tr(
                                "Não foi possível carregar o histórico térmico.",
                                "Could not load thermal history.",
                            ),
                        )
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun disableAdminMode() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isRunningAction || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningAction = true) }
            try {
                repository.disableAdmin()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _snackbarMessages.tryEmit(
                            AppLocale.tr(
                                "Modo Admin bloqueado na sessão atual.",
                                "Admin mode locked for current session.",
                            ),
                        )
                        refreshStatus()
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _snackbarMessages.tryEmit(
                            err.message ?: AppLocale.tr(
                                "Não foi possível bloquear o modo Admin.",
                                "Could not lock Admin mode.",
                            ),
                        )
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isRunningAction = false) }
                }
            }
        }
    }

    class Factory(
        private val repository: WebmanRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DeviceViewModel::class.java)) {
                return DeviceViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
