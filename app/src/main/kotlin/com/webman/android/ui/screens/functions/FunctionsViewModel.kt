package com.webman.android.ui.screens.functions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ArtemisState
import com.webman.android.model.CatalogNode
import com.webman.android.model.CatalogNodeType
import com.webman.android.model.ConnectionState
import com.webman.android.model.FolderMappingEntry
import com.webman.android.model.KernelPluginsState
import com.webman.android.model.KlicState
import com.webman.android.model.MemoryHexResult
import com.webman.android.model.NetworkServiceStatus
import com.webman.android.model.PackageAvailability
import com.webman.android.model.ProcessModuleInfo
import com.webman.android.model.Ps3ProcessInfo
import com.webman.android.model.Ps3Profile
import com.webman.android.model.StorageRoot
import com.webman.android.model.SyscallsState
import com.webman.android.model.SystemStatus
import com.webman.android.model.VideoRecPreset
import com.webman.android.model.VisualResourceType
import com.webman.android.model.VshPluginSlot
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScreenCapturePreview(
    val bytes: ByteArray,
    val capturedAtMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ScreenCapturePreview) return false
        return capturedAtMs == other.capturedAtMs && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + capturedAtMs.hashCode()
}

data class FunctionsUiState(
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isBusy: Boolean = false,
    val fpsEnabled: Boolean? = null,
    val devBlindEnabled: Boolean? = null,
    val extgdEnabled: Boolean? = null,
    val serverBlockApplied: Boolean? = null,
    val syscallsDisabled: Boolean? = null,
    // Controle de exibição
    val persistentTvInfoEnabled: Boolean = false,
    val isCapturingScreenshot: Boolean = false,
    val screenshotPreview: ScreenCapturePreview? = null,
    val screenshotError: String? = null,
    val videoRecordingStatus: String? = null,
    // Conteúdo na rede & serviços
    val networkSources: List<StorageRoot> = emptyList(),
    val isLoadingNetwork: Boolean = false,
    val networkServices: List<NetworkServiceStatus> = emptyList(),
    val isLoadingNetworkServices: Boolean = false,
    val networkServicesError: String? = null,
    val consoleNetworkEnabled: Boolean? = null,
    // Armazenamento extra
    val unlockHddStatus: String? = null,
    // Catálogo dinâmico (wm_apps.xml)
    val catalogRoots: List<CatalogNode> = emptyList(),
    val isLoadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val catalogLoadedForConsoleId: String? = null,
    val pkgAvailability: Map<String, PackageAvailability> = emptyMap(),
    // Diagnóstico & consulta de erro
    val errorLookupResult: String? = null,
    val isLookingUpError: Boolean = false,
    // PS3MAPI
    val processes: List<Ps3ProcessInfo> = emptyList(),
    val isLoadingProcesses: Boolean = false,
    val processesError: String? = null,
    val sessionMappings: List<FolderMappingEntry> = emptyList(),
    val vshPlugins: List<VshPluginSlot> = emptyList(),
    val isLoadingVshPlugins: Boolean = false,
    val vshPluginsError: String? = null,
    // VPAD Pro & Exibição estendida
    val vpadHoldMode: Boolean = false,
    val xmbLivePreviewEnabled: Boolean = false,
    val isSavingFullScreenshot: Boolean = false,
    val fullScreenshotStatus: String? = null,
    val fullScreenshotError: String? = null,
    val sysBgmEnabled: Boolean? = null,
    val isLoadingSysBgm: Boolean = false,
    // Ajuda hospedada no console (/help.html)
    val isCheckingWebmanHelp: Boolean = false,
    val webmanHelpUnavailableReason: String? = null,
    // PS3MAPI estendido
    val syscallsState: SyscallsState? = null,
    val isLoadingSyscalls: Boolean = false,
    val syscallsError: String? = null,
    val idpsPsid: Pair<String, String>? = null,
    val isLoadingIdpsPsid: Boolean = false,
    val idpsError: String? = null,
    val processModules: List<ProcessModuleInfo> = emptyList(),
    val selectedProcessPid: String? = null,
    val isLoadingProcessModules: Boolean = false,
    val artemisState: ArtemisState? = null,
    val artemisLog: String? = null,
    val isLoadingArtemis: Boolean = false,
    val artemisError: String? = null,
    val kernelPlugins: KernelPluginsState? = null,
    val isLoadingKernelPlugins: Boolean = false,
    val kernelPluginsError: String? = null,
    val memoryHexResult: MemoryHexResult? = null,
    val isLoadingMemory: Boolean = false,
    val memoryError: String? = null,
    val klicState: KlicState? = null,
    val klicLog: String? = null,
    val isLoadingKlic: Boolean = false,
    val klicError: String? = null,
) {
    val status: SystemStatus? get() = (connectionState as? ConnectionState.Online)?.status
    val isOnline: Boolean get() = connectionState is ConnectionState.Online
    val edition: WebmanEdition get() = status?.webmanEdition ?: WebmanEdition.UNKNOWN
    val isLite: Boolean get() = edition == WebmanEdition.LITE
}

class FunctionsViewModel(
    private val repository: WebmanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FunctionsUiState(
            activeProfile = repository.activeProfile.value,
            connectionState = repository.connectionState.value,
        ),
    )
    val uiState: StateFlow<FunctionsUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var refreshJob: Job? = null
    private var actionJob: Job? = null
    private var modulesJob: Job? = null
    private var catalogJob: Job? = null
    private var verifyCatalogPackagesJob: Job? = null
    private var mapiJob: Job? = null
    private var networkJob: Job? = null
    private var memoryJob: Job? = null
    private var klicJob: Job? = null
    private var kernelJob: Job? = null
    private var screenshotJob: Job? = null
    private var sysBgmJob: Job? = null
    private var artemisJob: Job? = null
    private var errorLookupJob: Job? = null
    private var helpCheckJob: Job? = null
    private var hasRequestedInitialLoad = false

    private fun cancelAllJobs() {
        refreshJob?.cancel()
        actionJob?.cancel()
        modulesJob?.cancel()
        catalogJob?.cancel()
        verifyCatalogPackagesJob?.cancel()
        mapiJob?.cancel()
        networkJob?.cancel()
        memoryJob?.cancel()
        klicJob?.cancel()
        kernelJob?.cancel()
        screenshotJob?.cancel()
        sysBgmJob?.cancel()
        artemisJob?.cancel()
        errorLookupJob?.cancel()
        helpCheckJob?.cancel()
    }

    init {
        viewModelScope.launch {
            var lastConnectionKey: String? = null
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val changed = lastConnectionKey != newKey
                lastConnectionKey = newKey
                if (changed) {
                    cancelAllJobs()
                    hasRequestedInitialLoad = false
                    _uiState.value = FunctionsUiState(
                        activeProfile = profile,
                        connectionState = repository.connectionState.value,
                    )
                } else {
                    _uiState.update { it.copy(activeProfile = profile) }
                }
            }
        }
        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
                val nowOnline = conn is ConnectionState.Online
                if (!wasOnline && nowOnline && _uiState.value.activeProfile != null && hasRequestedInitialLoad) {
                    refreshFunctionStates()
                }
                wasOnline = nowOnline
            }
        }
    }

    fun ensureLoaded() {
        _uiState.value.activeProfile ?: return
        if (!hasRequestedInitialLoad) {
            hasRequestedInitialLoad = true
            refreshFunctionStates()
        }
    }

    fun refreshFunctionStates() {
        val profile = _uiState.value.activeProfile ?: return
        if (refreshJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        refreshJob = viewModelScope.launch {
            try {
                repository.getFpsCounterEnabled().onSuccess { fps ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(fpsEnabled = fps) }
                    }
                }
                repository.getDevBlindEnabled().onSuccess { blind ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(devBlindEnabled = blind) }
                    }
                }
                repository.getExtgdEnabled().onSuccess { ext ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(extgdEnabled = ext) }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun reconnect() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            repository.getStatus(includeMetrics = false)
                .onSuccess {
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        refreshFunctionStates()
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível reconectar ao console.", "Could not reconnect to console."))
                    }
                }
        }
    }

    fun sendVpad(command: String) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            repository.sendVpad(command).onFailure { err ->
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível enviar comando VPAD.", "Could not send VPAD command."))
                }
            }
        }
    }

    fun swapEnterButton(mode: String) = runSimpleAction(AppLocale.tr("Alterando botão Confirmar...", "Swapping Confirm button...")) {
        repository.swapEnterButton(mode).map { msg ->
            msg.ifBlank { AppLocale.tr("Preferência do botão Confirmar atualizada.", "Confirm button preference updated.") }
        }
    }

    fun toggleVpadHoldMode() {
        _uiState.update { it.copy(vpadHoldMode = !it.vpadHoldMode) }
    }

    fun setXmbLivePreview(enabled: Boolean) {
        _uiState.update { it.copy(xmbLivePreviewEnabled = enabled) }
        if (enabled && _uiState.value.screenshotPreview == null) {
            captureXmbScreenshot(fast = true)
        }
    }

    fun sendVpadWithPreview(buttonOrCmd: String) {
        val state = _uiState.value
        val profile = state.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        val effectiveCmd = if (state.vpadHoldMode &&
            buttonOrCmd != "off" &&
            buttonOrCmd != "release" &&
            !buttonOrCmd.startsWith("hold") &&
            !buttonOrCmd.startsWith("analog")
        ) {
            "hold$buttonOrCmd"
        } else {
            buttonOrCmd
        }
        viewModelScope.launch {
            val res = repository.sendVpad(effectiveCmd)
            if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
            res.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível enviar comando VPAD.", "Could not send VPAD command."))
            }
            if (res.isSuccess && _uiState.value.xmbLivePreviewEnabled && buttonOrCmd != "off" && !_uiState.value.isCapturingScreenshot) {
                _uiState.update { it.copy(isCapturingScreenshot = true, screenshotError = null) }
                repository.captureXmbScreenshot(fast = true)
                    .onSuccess { bytes ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                isCapturingScreenshot = false,
                                screenshotPreview = ScreenCapturePreview(bytes, System.currentTimeMillis()),
                                screenshotError = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update {
                            it.copy(
                                isCapturingScreenshot = false,
                                screenshotError = err.message ?: AppLocale.tr("Não foi possível atualizar a prévia do XMB.", "Could not update XMB preview."),
                            )
                        }
                    }
            }
        }
    }

    fun toggleFps() = runSimpleAction(AppLocale.tr("Alternando contador de FPS...", "Toggling FPS counter...")) {
        repository.toggleFpsCounter().onSuccess {
            repository.getFpsCounterEnabled().onSuccess { enabled ->
                _uiState.update { it.copy(fpsEnabled = enabled) }
            }
        }.map { AppLocale.tr("Contador de FPS alternado no console", "FPS counter toggled on console") }
    }

    fun openVshMenu() = runSimpleAction(AppLocale.tr("Abrindo menu VSH...", "Opening VSH menu...")) {
        repository.openVshMenu().map { AppLocale.tr("Comando para abrir menu VSH enviado", "Command to open VSH menu sent") }
    }

    // --- Controle de exibição e jogo ---

    fun openSlaunch() = runSimpleAction(AppLocale.tr("Abrindo sLaunch...", "Opening sLaunch...")) {
        repository.openSlaunch().map { AppLocale.tr("Menu sLaunch aberto no console (no XMB).", "sLaunch menu opened on console (in XMB).") }
    }

    fun showInfoPopupOnTv() = runSimpleAction(AppLocale.tr("Exibindo informações na TV...", "Showing info on TV...")) {
        repository.showInfoPopupOnTv().map { AppLocale.tr("Informações do sistema exibidas na TV.", "System info shown on TV.") }
    }

    fun togglePersistentTvInfo() {
        val next = !_uiState.value.persistentTvInfoEnabled
        runSimpleAction(AppLocale.tr("Atualizando aviso persistente...", "Updating persistent notice...")) {
            repository.setPersistentInfoPopup(next).map {
                _uiState.update { it.copy(persistentTvInfoEnabled = next) }
                if (next) {
                    AppLocale.tr("Informações fixas ativadas na TV.", "Persistent info enabled on TV.")
                } else {
                    AppLocale.tr("Informações fixas ocultadas na TV.", "Persistent info hidden on TV.")
                }
            }
        }
    }

    fun showWebmanVersionOnTv() = runSimpleAction(AppLocale.tr("Exibindo versão na TV...", "Showing version on TV...")) {
        repository.showWebmanVersionOnTv().map { AppLocale.tr("Versão do webMAN MOD exibida na TV.", "webMAN MOD version shown on TV.") }
    }

    fun sendCustomTvMessage(
        message: String,
        icon: Int? = null,
        sound: Int? = null,
        bottomBar: Boolean = false,
    ) = runSimpleAction(AppLocale.tr("Enviando mensagem para a TV...", "Sending message to TV...")) {
        repository.sendCustomTvMessage(message, icon = icon, sound = sound, bottomBar = bottomBar)
            .map { AppLocale.tr("Mensagem enviada para a TV.", "Message sent to TV.") }
    }

    fun captureXmbScreenshot(fast: Boolean = true) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isCapturingScreenshot || screenshotJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        screenshotJob = viewModelScope.launch {
            _uiState.update { it.copy(isCapturingScreenshot = true, screenshotError = null) }
            try {
                repository.captureXmbScreenshot(fast = fast)
                    .onSuccess { bytes ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                isCapturingScreenshot = false,
                                screenshotPreview = ScreenCapturePreview(bytes, System.currentTimeMillis()),
                                screenshotError = null,
                            )
                        }
                        _snackbarMessages.tryEmit(AppLocale.tr("Captura de tela do XMB recebida.", "XMB screenshot received."))
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        val msg = err.message ?: AppLocale.tr("Não foi possível capturar a tela do XMB.", "Could not capture XMB screen.")
                        _uiState.update { it.copy(isCapturingScreenshot = false, screenshotError = msg) }
                        _snackbarMessages.tryEmit(msg)
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun beginFullScreenshotCapture() {
        _uiState.update {
            it.copy(
                isSavingFullScreenshot = true,
                fullScreenshotStatus = AppLocale.tr(
                    "Capturando tela completa do XMB...",
                    "Capturing full XMB screen...",
                ),
                fullScreenshotError = null,
            )
        }
    }

    fun updateFullScreenshotProgress(status: String) {
        _uiState.update { it.copy(fullScreenshotStatus = status) }
    }

    fun completeFullScreenshotSave(savedMessage: String) {
        _uiState.update {
            it.copy(
                isSavingFullScreenshot = false,
                fullScreenshotStatus = savedMessage,
                fullScreenshotError = null,
            )
        }
        _snackbarMessages.tryEmit(savedMessage)
    }

    fun failFullScreenshotSave(errorMessage: String) {
        _uiState.update {
            it.copy(
                isSavingFullScreenshot = false,
                fullScreenshotStatus = null,
                fullScreenshotError = errorMessage,
            )
        }
        _snackbarMessages.tryEmit(errorMessage)
    }

    suspend fun captureFullXmbScreenshotBytes(): Result<ByteArray> {
        val state = _uiState.value
        val profile = state.activeProfile
        if (profile == null || !state.isOnline) {
            return Result.failure(
                IllegalStateException(
                    AppLocale.tr(
                        "Console offline. Conecte-se antes de capturar a tela.",
                        "Console offline. Connect before capturing the screen.",
                    ),
                ),
            )
        }
        if (state.isLite) {
            return Result.failure(
                IllegalStateException(
                    AppLocale.tr(
                        "Captura de tela disponível apenas na edição Full do webMAN MOD.",
                        "Screen capture is only available in webMAN MOD Full edition.",
                    ),
                ),
            )
        }
        val expectedKey = profile.connectionKey()
        val result = repository.captureXmbScreenshot(fast = false)
        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) {
            return Result.failure(
                IllegalStateException(
                    AppLocale.tr(
                        "Console alterado durante a captura de tela.",
                        "Console changed during screen capture.",
                    ),
                ),
            )
        }
        return result.fold(
            onSuccess = { bytes ->
                if (!isCompleteBmp(bytes)) {
                    Result.failure(
                        IllegalStateException(
                            AppLocale.tr(
                                "A imagem BMP recebida do console está incompleta ou inválida.",
                                "The BMP image received from the console is incomplete or invalid.",
                            ),
                        ),
                    )
                } else {
                    Result.success(bytes)
                }
            },
            onFailure = { err -> Result.failure(err) },
        )
    }

    private fun isCompleteBmp(bytes: ByteArray): Boolean {
        if (bytes.size < 54) return false
        if (bytes[0] != 0x42.toByte() || bytes[1] != 0x4D.toByte()) return false
        val fileSize = readLeInt32(bytes, 2).toLong() and 0xFFFFFFFFL
        val pixelOffset = readLeInt32(bytes, 10).toLong() and 0xFFFFFFFFL
        val dibHeaderSize = readLeInt32(bytes, 14).toLong() and 0xFFFFFFFFL
        val width = readLeInt32(bytes, 18)
        val height = readLeInt32(bytes, 22)
        if (fileSize < 54L || bytes.size.toLong() < fileSize) return false
        if (pixelOffset < 54L || pixelOffset > fileSize) return false
        if (dibHeaderSize < 40L) return false
        if (width <= 0 || height == 0) return false
        return true
    }

    private fun readLeInt32(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    fun saveScreenshotToDisk(path: String) = runSimpleAction(AppLocale.tr("Salvando captura no console...", "Saving screenshot on console...")) {
        repository.saveScreenshotToDisk(path).map { msg ->
            msg.ifBlank { AppLocale.tr("Captura gravada no armazenamento do console.", "Screenshot saved to console storage.") }
        }
    }

    fun setVisualResource(type: VisualResourceType, action: String) =
        runSimpleAction(AppLocale.tr("Aplicando ${type.localizedLabel()}...", "Applying ${type.localizedLabel()}...")) {
            repository.setVisualResource(type, action).map { msg ->
                msg.ifBlank { AppLocale.tr("${type.localizedLabel()} atualizado no console.", "${type.localizedLabel()} updated on console.") }
            }
        }

    fun sendPersistentPopup(message: String) = runSimpleAction(AppLocale.tr("Enviando aviso fixo...", "Sending persistent notice...")) {
        repository.sendPersistentPopup(message).map { AppLocale.tr("Aviso persistente atualizado na TV.", "Persistent notice updated on TV.") }
    }

    fun openSilkBrowser(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe a URL para abrir no navegador Silk.", "Enter URL to open in Silk browser."))
            return
        }
        runSimpleAction(AppLocale.tr("Abrindo Silk Browser...", "Opening Silk Browser...")) {
            repository.openSilkBrowser(clean).map { AppLocale.tr("Endereço enviado para o Silk Browser.", "Address sent to Silk Browser.") }
        }
    }

    fun playSystemSound(soundName: String) = runSimpleAction(AppLocale.tr("Reproduzindo som...", "Playing sound...")) {
        repository.playSystemSound(soundName).map { AppLocale.tr("Som $soundName acionado no console.", "Sound $soundName triggered on console.") }
    }

    fun enableIngameScreenshot() = runSimpleAction(AppLocale.tr("Habilitando captura em jogo...", "Enabling in-game screenshot...")) {
        repository.enableIngameScreenshot().map { AppLocale.tr("Captura de tela em jogo solicitada.", "In-game screenshot requested.") }
    }

    fun toggleVideoRecording() = runSimpleAction(AppLocale.tr("Alternando gravação de vídeo...", "Toggling video recording...")) {
        repository.toggleVideoRecording().map { statusText ->
            _uiState.update { it.copy(videoRecordingStatus = statusText) }
            statusText
        }
    }

    fun exitRunningGame() = runSimpleAction(AppLocale.tr("Saindo do jogo...", "Exiting game...")) {
        repository.exitRunningGame().map { AppLocale.tr("Saída do jogo atual solicitada.", "Current game exit requested.") }
    }

    fun reloadRunningGame() = runSimpleAction(AppLocale.tr("Recarregando jogo...", "Reloading game...")) {
        repository.reloadRunningGame().map { AppLocale.tr("Recarregamento do jogo atual solicitado.", "Current game reload requested.") }
    }

    fun setRsxPaused(paused: Boolean) = runSimpleAction(AppLocale.tr("Atualizando vídeo...", "Updating video...")) {
        repository.setRsxPaused(paused).map {
            if (paused) {
                AppLocale.tr("Saída de vídeo pausada no console.", "Video output paused on console.")
            } else {
                AppLocale.tr("Saída de vídeo retomada no console.", "Video output resumed on console.")
            }
        }
    }

    fun sendCombo(buttonsRaw: String) = runSimpleAction(AppLocale.tr("Enviando atalho...", "Sending shortcut...")) {
        repository.sendCombo(buttonsRaw).map { AppLocale.tr("Atalho $buttonsRaw enviado.", "Shortcut $buttonsRaw sent.") }
    }

    fun toggleDevBlind(enable: Boolean) = runSimpleAction(AppLocale.tr("Alterando dev_blind...", "Toggling dev_blind...")) {
        repository.setDevBlind(enable).map {
            _uiState.update { it.copy(devBlindEnabled = enable) }
            if (enable) AppLocale.tr("dev_blind ativado para gravação", "dev_blind enabled for writing") else AppLocale.tr("dev_blind desativado", "dev_blind disabled")
        }
    }

    fun loadNetworkSources() {
        val profile = _uiState.value.activeProfile ?: return
        if (networkJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        networkJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNetwork = true) }
            try {
                repository.listNetworkSources()
                    .onSuccess { list ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(networkSources = list, isLoadingNetwork = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(isLoadingNetwork = false) }
                            _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível listar fontes de rede.", "Could not list network sources."))
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadConsoleNetworkEnabled() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            repository.getConsoleNetworkEnabled().onSuccess { enabled ->
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(consoleNetworkEnabled = enabled) }
                }
            }
        }
    }

    fun controlAllNetworkServices(action: String) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, networkServicesError = null) }
            repository.controlAllNetworkServices(action)
                .onSuccess { list ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { it.copy(networkServices = list, isBusy = false) }
                    val label = when (action.lowercase()) {
                        "start" -> AppLocale.tr("Todos os serviços iniciados.", "All services started.")
                        "stop" -> AppLocale.tr("Todos os serviços interrompidos.", "All services stopped.")
                        else -> AppLocale.tr("Todos os serviços reiniciados.", "All services restarted.")
                    }
                    _snackbarMessages.tryEmit(label)
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            networkServicesError = err.message ?: AppLocale.tr("Falha ao controlar serviços de rede.", "Failed to control network services."),
                        )
                    }
                    _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível controlar serviços de rede.", "Could not control network services."))
                }
        }
    }

    fun mountNetworkSource(netPath: String) = runSimpleAction(AppLocale.tr("Montando fonte de rede...", "Mounting network source...")) {
        repository.mountNetworkSource(netPath).map { AppLocale.tr("Conteúdo de $netPath montado no console", "Content from $netPath mounted on console") }
    }

    fun setBlockServers(block: Boolean) = runSimpleAction(AppLocale.tr("Atualizando bloqueio...", "Updating block...")) {
        repository.setBlockServers(block).map {
            _uiState.update { it.copy(serverBlockApplied = block) }
            if (block) {
                AppLocale.tr(
                    "Comando de bloqueio enviado (efetivo em CFW; ignorado pelo servidor em HEN).",
                    "Block command sent (effective on CFW; ignored by server on HEN).",
                )
            } else {
                AppLocale.tr("Comando de restauração dos servidores enviado.", "Restore servers command sent.")
            }
        }
    }

    fun remapUsb000(src: String, dst: String) = runSimpleAction(AppLocale.tr("Aplicando redirecionamento...", "Applying redirection...")) {
        repository.remapPath(src, dst).map { AppLocale.tr("Redirecionado $src → $dst", "Redirected $src → $dst") }
    }

    fun unmapUsb000All() = runSimpleAction(AppLocale.tr("Desfazendo redirecionamentos...", "Undoing redirections...")) {
        repository.unmapUsb000All().map { AppLocale.tr("Redirecionamentos USB000 desfeitos", "USB000 redirections undone") }
    }

    fun unmapPath(src: String) = runSimpleAction(AppLocale.tr("Desfazendo redirecionamento...", "Undoing redirection...")) {
        repository.unmapPath(src).map { AppLocale.tr("Redirecionamento removido para $src", "Redirection removed for $src") }
    }

    fun toggleExtgd() = runSimpleAction(AppLocale.tr("Alternando Game Data...", "Toggling Game Data...")) {
        val next = _uiState.value.extgdEnabled?.let { !it }
        repository.toggleExtgd(next).onSuccess {
            repository.getExtgdEnabled().onSuccess { updated ->
                _uiState.update { it.copy(extgdEnabled = updated) }
            }
        }.map { AppLocale.tr("Local de Game Data alternado", "Game Data location toggled") }
    }

    fun fixMountedGame() = runSimpleAction(AppLocale.tr("Verificando jogo montado...", "Checking mounted game...")) {
        val path = _uiState.value.status?.mountedGame?.path ?: "/dev_bdvd"
        repository.fixMountedGame(path)
    }

    fun refreshGames(reloadXmb: Boolean) = runSimpleAction(AppLocale.tr("Atualizando jogos...", "Refreshing games...")) {
        repository.refreshGames(reloadXmb).map {
            if (reloadXmb) {
                AppLocale.tr("Catálogo atualizado e XMB recarregado", "Catalog refreshed and XMB reloaded")
            } else {
                AppLocale.tr("Catálogo de jogos atualizado", "Games catalog refreshed")
            }
        }
    }

    fun reloadXmb() = runSimpleAction(AppLocale.tr("Recarregando menu XMB...", "Reloading XMB menu...")) {
        repository.reloadXmb().map { AppLocale.tr("Menu do console recarregado", "Console menu reloaded") }
    }

    fun restartConsole() = restartConsole(WebmanEndpoints.RestartMode.DEFAULT)

    fun restartConsole(mode: WebmanEndpoints.RestartMode) = runSimpleAction(AppLocale.tr("Reiniciando console...", "Restarting console...")) {
        repository.restartWithMode(mode).map { AppLocale.tr("Reinicialização solicitada ao console", "Restart requested to console") }
    }

    fun restartWithScan() = runSimpleAction(AppLocale.tr("Reiniciando com varredura...", "Restarting with scan...")) {
        repository.restartWithScan().map { AppLocale.tr("Reinicialização com escaneamento solicitada ao console", "Restart with scan requested to console") }
    }

    fun shutdownConsole() = shutdownConsole(powerOff = false)

    fun shutdownConsole(powerOff: Boolean) = runSimpleAction(AppLocale.tr("Desligando console...", "Shutting down console...")) {
        repository.shutdownConsole(powerOff).map { AppLocale.tr("Desligamento solicitado ao console", "Shutdown requested to console") }
    }

    fun fixClock() = runSimpleAction(AppLocale.tr("Sincronizando relógio...", "Syncing clock...")) {
        repository.fixClock().map { AppLocale.tr("Relógio do console sincronizado.", "Console clock synced.") }
    }

    fun clearHistory() = runSimpleAction(AppLocale.tr("Limpando histórico...", "Clearing history...")) {
        repository.clearHistory().map { AppLocale.tr("Histórico de jogos limpo no console.", "Game history cleared on console.") }
    }

    fun clearWmtmpCache() = runSimpleAction(AppLocale.tr("Limpando cache temporário...", "Clearing temporary cache...")) {
        repository.clearWmtmpCache().map { AppLocale.tr("Cache wmtmp limpo no console.", "wmtmp cache cleared on console.") }
    }

    fun rebuildDatabase() = runSimpleAction(AppLocale.tr("Reconstruindo banco de dados...", "Rebuilding database...")) {
        repository.rebuildDatabase().map { AppLocale.tr("Reconstrução do banco de dados iniciada; o console será reiniciado.", "Database rebuild started; console will restart.") }
    }

    fun enterRecoveryMode() = runSimpleAction(AppLocale.tr("Entrando no Modo Recovery...", "Entering Recovery Mode...")) {
        repository.enterRecoveryMode().map { AppLocale.tr("Modo Recovery agendado; o console será reiniciado.", "Recovery Mode scheduled; console will restart.") }
    }

    fun loadNetworkServices() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNetworkServices = true, networkServicesError = null) }
            repository.getNetworkServicesStatus()
                .onSuccess { list ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(networkServices = list, isLoadingNetworkServices = false) }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update {
                            it.copy(
                                isLoadingNetworkServices = false,
                                networkServicesError = err.message ?: AppLocale.tr("Não foi possível consultar serviços de rede.", "Could not query network services."),
                            )
                        }
                    }
                }
        }
    }

    fun toggleNetworkService(serviceId: String, start: Boolean) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repository.setNetworkService(serviceId, start)
                .onSuccess { actual ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { state ->
                        state.copy(
                            isBusy = false,
                            networkServices = state.networkServices.map {
                                if (it.serviceId == serviceId) it.copy(enabled = actual) else it
                            },
                        )
                    }
                    _snackbarMessages.tryEmit(
                        if (actual) {
                            AppLocale.tr("Serviço $serviceId ativado.", "Service $serviceId enabled.")
                        } else {
                            AppLocale.tr("Serviço $serviceId desativado.", "Service $serviceId disabled.")
                        },
                    )
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isBusy = false) }
                    _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível alterar o serviço $serviceId.", "Could not change service $serviceId."))
                }
        }
    }

    fun resetNetworkService(serviceId: String) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repository.resetNetworkService(serviceId)
                .onSuccess { active ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { state ->
                        state.copy(
                            isBusy = false,
                            networkServices = state.networkServices.map {
                                if (it.serviceId == serviceId) it.copy(enabled = active) else it
                            },
                        )
                    }
                    _snackbarMessages.tryEmit(AppLocale.tr("Serviço $serviceId reiniciado.", "Service $serviceId restarted."))
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isBusy = false) }
                    _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível reiniciar o serviço $serviceId.", "Could not restart service $serviceId."))
                }
        }
    }

    fun setSyscallsDisabled(disable: Boolean) = runSimpleAction(AppLocale.tr("Atualizando syscalls...", "Updating syscalls...")) {
        repository.setSyscallsDisabled(disable).map {
            _uiState.update { it.copy(syscallsDisabled = disable) }
            if (disable) {
                AppLocale.tr("Syscalls desativadas e histórico limpo até o próximo reinício.", "Syscalls disabled and history cleared until next reboot.")
            } else {
                AppLocale.tr("Restauração de syscalls solicitada ao console.", "Syscalls restore requested to console.")
            }
        }
    }

    fun scanPrepNtfs() = runSimpleAction(AppLocale.tr("Escaneando unidades NTFS...", "Scanning NTFS drives...")) {
        repository.scanPrepNtfs()
    }

    fun setUnlockHdd(enable: Boolean) = runSimpleAction(AppLocale.tr("Ajustando reserva de espaço...", "Adjusting space reserve...")) {
        repository.setUnlockHdd(enable).map { msg ->
            _uiState.update { it.copy(unlockHddStatus = msg) }
            msg
        }
    }

    fun setHddUnlockGranular(percent: Int, optimize: Boolean) = runSimpleAction(AppLocale.tr("Ajustando reserva HDD ($percent%)...", "Adjusting HDD reserve ($percent%)...")) {
        repository.setHddUnlockGranular(percent, optimize).map { msg ->
            _uiState.update { it.copy(unlockHddStatus = msg) }
            msg
        }
    }

    fun togglePs2Emu(useNetEmu: Boolean) = runSimpleAction(AppLocale.tr("Alternando emulador Clássico 2...", "Switching Classic 2 emulator...")) {
        repository.togglePs2Emu(useNetEmu).map { msg ->
            msg.ifBlank {
                if (useNetEmu) {
                    AppLocale.tr("Emulador Net selecionado para Clássico 2.", "Net emulator selected for Classic 2.")
                } else {
                    AppLocale.tr("Emulador padrão selecionado para Clássico 2.", "Default emulator selected for Classic 2.")
                }
            }
        }
    }

    fun setClassicPs2Mode(enable: Boolean) = runSimpleAction(AppLocale.tr("Alternando modo Clássico 2...", "Toggling Classic 2 mode...")) {
        repository.setClassicPs2Mode(enable).map { msg ->
            msg.ifBlank { AppLocale.tr("Modo Clássico 2 atualizado.", "Classic 2 mode updated.") }
        }
    }

    fun lookupErrorCode(code: String) {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe um código hexadecimal (ex.: 80010002).", "Enter a hex code (e.g.: 80010002)."))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpError = true, errorLookupResult = null) }
            repository.lookupErrorCode(cleaned)
                .onSuccess { res ->
                    _uiState.update { it.copy(isLookingUpError = false, errorLookupResult = res) }
                }
                .onFailure { err ->
                    val msg = err.message ?: AppLocale.tr("Não foi possível consultar o código $cleaned.", "Could not look up code $cleaned.")
                    _uiState.update { it.copy(isLookingUpError = false, errorLookupResult = msg) }
                }
        }
    }

    fun clearErrorLookup() {
        _uiState.update { it.copy(errorLookupResult = null) }
    }

    // --- Catálogo dinâmico wm_apps.xml ---

    fun loadUpdatesCatalogIfNeeded(force: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: return
        val consoleId = profile.id
        if (!force && _uiState.value.catalogLoadedForConsoleId == consoleId && _uiState.value.catalogError == null) {
            return
        }
        val expectedKey = profile.connectionKey()
        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCatalog = true, catalogError = null) }
            try {
                repository.getUpdatesCatalog()
                    .onSuccess { nodes ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                        _uiState.update {
                            it.copy(
                                catalogRoots = nodes,
                                isLoadingCatalog = false,
                                catalogError = null,
                                catalogLoadedForConsoleId = consoleId,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                        _uiState.update {
                            it.copy(
                                isLoadingCatalog = false,
                                catalogError = err.message ?: AppLocale.tr("Não foi possível carregar wm_apps.xml deste console.", "Could not load wm_apps.xml from this console."),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun verifyVisibleCatalogPackages(nodes: List<CatalogNode>) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        val pending = nodes.filter { node ->
            node.type == CatalogNodeType.PACKAGE &&
                !node.pkgUrl.isNullOrBlank() &&
                _uiState.value.pkgAvailability[node.id].let { status ->
                    status != PackageAvailability.AVAILABLE &&
                        status != PackageAvailability.REMOVED &&
                        status != PackageAvailability.CHECKING
                }
        }
        if (pending.isEmpty()) return
        verifyCatalogPackagesJob?.cancel()
        verifyCatalogPackagesJob = viewModelScope.launch {
            try {
                for (node in pending) {
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) break
                    val url = node.pkgUrl?.takeIf { it.isNotBlank() } ?: continue
                    val currentStatus = _uiState.value.pkgAvailability[node.id]
                    if (currentStatus == PackageAvailability.AVAILABLE ||
                        currentStatus == PackageAvailability.REMOVED ||
                        currentStatus == PackageAvailability.CHECKING
                    ) {
                        continue
                    }
                    _uiState.update {
                        it.copy(pkgAvailability = it.pkgAvailability + (node.id to PackageAvailability.CHECKING))
                    }
                    val result = try {
                        repository.checkPackageAvailability(url)
                    } catch (c: CancellationException) {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey &&
                            _uiState.value.pkgAvailability[node.id] == PackageAvailability.CHECKING
                        ) {
                            _uiState.update {
                                it.copy(pkgAvailability = it.pkgAvailability - node.id)
                            }
                        }
                        throw c
                    }
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) break
                    _uiState.update {
                        it.copy(pkgAvailability = it.pkgAvailability + (node.id to result))
                    }
                }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun verifyCatalogPackage(node: CatalogNode) {
        val url = node.pkgUrl ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(pkgAvailability = it.pkgAvailability + (node.id to PackageAvailability.CHECKING))
            }
            val result = repository.checkPackageAvailability(url)
            _uiState.update {
                it.copy(pkgAvailability = it.pkgAvailability + (node.id to result))
            }
        }
    }

    fun installCatalogPackage(node: CatalogNode) {
        val url = node.pkgUrl ?: return
        if (_uiState.value.pkgAvailability[node.id] == PackageAvailability.REMOVED) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "${node.title} não está mais disponível na origem (HTTP 404/410).",
                    "${node.title} is no longer available at source (HTTP 404/410).",
                ),
            )
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val availability = repository.checkPackageAvailability(url)
            _uiState.update {
                it.copy(pkgAvailability = it.pkgAvailability + (node.id to availability))
            }
            when (availability) {
                PackageAvailability.REMOVED -> {
                    _uiState.update { it.copy(isBusy = false) }
                    _snackbarMessages.tryEmit(
                        AppLocale.tr(
                            "${node.title} não está mais disponível na origem (HTTP 404/410).",
                            "${node.title} is no longer available at source (HTTP 404/410).",
                        ),
                    )
                    return@launch
                }
                PackageAvailability.CHECK_FAILED -> {
                    _uiState.update { it.copy(isBusy = false) }
                    _snackbarMessages.tryEmit(
                        AppLocale.tr(
                            "Não foi possível confirmar a disponibilidade de ${node.title} antes do download.",
                            "Could not confirm availability of ${node.title} before download.",
                        ),
                    )
                    return@launch
                }
                PackageAvailability.AVAILABLE, PackageAvailability.UNKNOWN, PackageAvailability.CHECKING -> Unit
            }

            repository.installPackageFromUrl(url)
                .onSuccess { msg ->
                    _snackbarMessages.tryEmit(
                        AppLocale.tr(
                            "Download/instalação iniciado no console para ${node.title}: $msg",
                            "Download/install started on console for ${node.title}: $msg",
                        ),
                    )
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(
                        err.message ?: AppLocale.tr(
                            "Falha durante o download/instalação de ${node.title}.",
                            "Failed during download/install of ${node.title}.",
                        ),
                    )
                }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    // --- PS3MAPI ---

    fun loadPs3MapiOverviewSequentially() {
        val state = _uiState.value
        val profile = state.activeProfile ?: return
        if (!state.isOnline || state.isLite) return
        if (mapiJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        mapiJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isLoadingProcesses = true,
                        processesError = null,
                        isLoadingVshPlugins = true,
                        vshPluginsError = null,
                        isLoadingSyscalls = true,
                        syscallsError = null,
                        isLoadingIdpsPsid = true,
                        idpsError = null,
                        isLoadingKernelPlugins = true,
                        kernelPluginsError = null,
                    )
                }

                repository.getRunningProcesses()
                    .onSuccess { procs ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(processes = procs, isLoadingProcesses = false, processesError = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingProcesses = false,
                                    processesError = err.message ?: AppLocale.tr("Não foi possível consultar processos em execução.", "Could not query running processes."),
                                )
                            }
                        }
                    }

                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                repository.getVshPlugins()
                    .onSuccess { list ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(vshPlugins = list, isLoadingVshPlugins = false, vshPluginsError = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingVshPlugins = false,
                                    vshPluginsError = err.message ?: AppLocale.tr("Não foi possível listar os plugins VSH.", "Could not list VSH plugins."),
                                )
                            }
                        }
                    }

                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                repository.getSyscallsState()
                    .onSuccess { st ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(syscallsState = st, isLoadingSyscalls = false, syscallsError = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingSyscalls = false,
                                    syscallsError = err.message ?: AppLocale.tr("Não foi possível consultar syscalls.", "Could not query syscalls."),
                                )
                            }
                        }
                    }

                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                repository.getIdpsPsid()
                    .onSuccess { pair ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(idpsPsid = pair, isLoadingIdpsPsid = false, idpsError = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingIdpsPsid = false,
                                    idpsError = err.message ?: AppLocale.tr("Não foi possível consultar IDPS/PSID.", "Could not query IDPS/PSID."),
                                )
                            }
                        }
                    }

                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                repository.getKernelPlugins()
                    .onSuccess { kp ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(kernelPlugins = kp, isLoadingKernelPlugins = false, kernelPluginsError = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingKernelPlugins = false,
                                    kernelPluginsError = err.message ?: AppLocale.tr("Plugins de kernel indisponíveis neste console.", "Kernel plugins unavailable on this console."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun sendBeep(index: Int) = runSimpleAction(AppLocale.tr("Acionando bipe...", "Triggering beep...")) {
        repository.sendBeep(index).map { AppLocale.tr("Bipe #$index reproduzido no console.", "Beep #$index played on console.") }
    }

    fun testBuzzer(soundId: Int) = runSimpleAction("") {
        repository.triggerBuzzer(soundId).map { AppLocale.tr("Som $soundId acionado no console", "Sound $soundId triggered on console") }
    }

    fun setLed(color: Int, mode: Int) = runSimpleAction("") {
        repository.setLed(color, mode).map { AppLocale.tr("LED configurado no console", "LED configured on console") }
    }

    fun mapFolderMapi(src: String, dst: String) = runSimpleAction(AppLocale.tr("Mapeando pasta...", "Mapping folder...")) {
        repository.mapFolderMapi(src, dst).map {
            val entry = FolderMappingEntry(src.trim(), dst.trim())
            _uiState.update {
                it.copy(sessionMappings = (it.sessionMappings.filterNot { m -> m.source == entry.source } + entry))
            }
            AppLocale.tr("Mapeado ${entry.source} → ${entry.destination}", "Mapped ${entry.source} → ${entry.destination}")
        }
    }

    fun unmapFolderMapi(src: String) = runSimpleAction(AppLocale.tr("Desfazendo mapeamento...", "Unmapping folder...")) {
        repository.unmapFolderMapi(src).map {
            _uiState.update { it.copy(sessionMappings = it.sessionMappings.filterNot { m -> m.source == src }) }
            AppLocale.tr("Mapeamento removido para $src", "Mapping removed for $src")
        }
    }

    fun loadRunningProcesses() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProcesses = true, processesError = null) }
            repository.getRunningProcesses()
                .onSuccess { procs ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(processes = procs, isLoadingProcesses = false) }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update {
                            it.copy(
                                isLoadingProcesses = false,
                                processesError = err.message ?: AppLocale.tr("Não foi possível consultar processos em execução.", "Could not query running processes."),
                            )
                        }
                    }
                }
        }
    }

    fun loadVshPlugins() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingVshPlugins = true, vshPluginsError = null) }
            repository.getVshPlugins()
                .onSuccess { list ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(vshPlugins = list, isLoadingVshPlugins = false) }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update {
                            it.copy(
                                isLoadingVshPlugins = false,
                                vshPluginsError = err.message ?: AppLocale.tr("Não foi possível listar os plugins VSH.", "Could not list VSH plugins."),
                            )
                        }
                    }
                }
        }
    }

    fun loadVshPlugin(slot: Int, prxPath: String) {
        val cleaned = prxPath.trim()
        if (cleaned.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o caminho do módulo (.sprx) no console.", "Enter module path (.sprx) on console."))
            return
        }
        runSimpleAction(AppLocale.tr("Carregando plugin no slot $slot...", "Loading plugin into slot $slot...")) {
            repository.loadVshPlugin(slot, cleaned).map { updated ->
                _uiState.update { it.copy(vshPlugins = updated) }
                AppLocale.tr("Plugin carregado no slot $slot.", "Plugin loaded into slot $slot.")
            }
        }
    }

    fun unloadVshPlugin(slot: Int) = runSimpleAction(AppLocale.tr("Descarregando slot $slot...", "Unloading slot $slot...")) {
        repository.unloadVshPlugin(slot).map { updated ->
            _uiState.update { it.copy(vshPlugins = updated) }
            AppLocale.tr("Plugin do slot $slot descarregado.", "Plugin in slot $slot unloaded.")
        }
    }

    fun showOverlayMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe um texto para exibir na sobreposição da TV.", "Enter text to show on TV overlay."))
            return
        }
        runSimpleAction(AppLocale.tr("Exibindo sobreposição...", "Showing overlay...")) {
            repository.showOverlayMessage(clean).map { AppLocale.tr("Sobreposição exibida na TV.", "Overlay shown on TV.") }
        }
    }

    fun hideOverlayMessage() = runSimpleAction(AppLocale.tr("Ocultando sobreposição...", "Hiding overlay...")) {
        repository.hideOverlayMessage().map { AppLocale.tr("Sobreposição removida da TV.", "Overlay removed from TV.") }
    }

    fun openConsoleBrowser(url: String, useWebkit: Boolean) {
        val clean = url.trim()
        if (clean.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe a URL ou endereço para abrir na TV.", "Enter URL or address to open on TV."))
            return
        }
        runSimpleAction(AppLocale.tr("Abrindo navegador na TV...", "Opening browser on TV...")) {
            repository.openConsoleBrowser(clean, useWebkit).map { AppLocale.tr("Página enviada ao navegador do console.", "Page sent to console browser.") }
        }
    }

    fun runXmbShortcut(endpoint: String, label: String) = runSimpleAction(AppLocale.tr("Executando atalho...", "Running shortcut...")) {
        repository.runXmbShortcut(endpoint).map { AppLocale.tr("Atalho $label executado.", "Shortcut $label executed.") }
    }

    fun loadSysBgmStatus() {
        val profile = _uiState.value.activeProfile ?: return
        if (sysBgmJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        sysBgmJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSysBgm = true) }
            try {
                repository.getSysBgmEnabled().onSuccess { enabled ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(sysBgmEnabled = enabled) }
                    }
                }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isLoadingSysBgm = false) }
                }
            }
        }
    }

    fun setSysBgm(enable: Boolean?) = runSimpleAction(AppLocale.tr("Atualizando música em segundo plano...", "Updating background music...")) {
        repository.setSysBgm(enable).map { active ->
            _uiState.update { it.copy(sysBgmEnabled = active) }
            if (active) {
                AppLocale.tr("Música em segundo plano ativada.", "Background music enabled.")
            } else {
                AppLocale.tr("Música em segundo plano desativada.", "Background music disabled.")
            }
        }
    }

    fun toggleVideoRecPreset(preset: VideoRecPreset) = runSimpleAction(
        AppLocale.tr("Aplicando gravação (${preset.localizedLabel()})...", "Applying recording (${preset.localizedLabel()})..."),
    ) {
        repository.toggleVideoRecordingWithPreset(preset.queryParams).map { statusText ->
            _uiState.update { it.copy(videoRecordingStatus = statusText) }
            statusText
        }
    }

    fun toggleVideoRecordingWithQuery(query: String?) = runSimpleAction(AppLocale.tr("Alternando gravação de vídeo...", "Toggling video recording...")) {
        repository.toggleVideoRecordingWithPreset(query).map { statusText ->
            _uiState.update { it.copy(videoRecordingStatus = statusText) }
            statusText
        }
    }

    fun toggleFullLiteEdition() = runSimpleAction(AppLocale.tr("Alternando edição do webMAN MOD...", "Toggling webMAN MOD edition...")) {
        repository.toggleFullLiteEdition().map {
            AppLocale.tr(
                "Edição Full/Lite alternada; recarregando o plugin no console...",
                "Full/Lite edition toggled; reloading plugin on console...",
            )
        }
    }

    fun loadSyscalls() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSyscalls = true, syscallsError = null) }
            repository.getSyscallsState()
                .onSuccess { st ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(syscallsState = st, isLoadingSyscalls = false) }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        val msg = err.message ?: AppLocale.tr("Não foi possível consultar syscalls.", "Could not query syscalls.")
                        _uiState.update { it.copy(isLoadingSyscalls = false, syscallsError = msg) }
                    }
                }
        }
    }

    fun applySyscalls(disabledCodes: List<Int>, enableAll: Boolean = false, disableAll: Boolean = false) =
        runSimpleAction(AppLocale.tr("Aplicando syscalls...", "Applying syscalls...")) {
            repository.applySyscalls(disabledCodes, enableAll = enableAll, disableAll = disableAll).map { st ->
                _uiState.update {
                    it.copy(
                        syscallsState = st,
                        syscallsDisabled = when {
                            disableAll -> true
                            enableAll -> false
                            else -> it.syscallsDisabled
                        },
                    )
                }
                AppLocale.tr("Estado das syscalls atualizado.", "Syscalls state updated.")
            }
        }

    fun setSyscall8Mode(mode: Int) = runSimpleAction(AppLocale.tr("Configurando Syscall 8...", "Configuring Syscall 8...")) {
        repository.setSyscall8Mode(mode).map { st ->
            _uiState.update { it.copy(syscallsState = st) }
            AppLocale.tr("Modo da Syscall 8 atualizado.", "Syscall 8 mode updated.")
        }
    }

    fun loadIdpsPsid() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingIdpsPsid = true, idpsError = null) }
            repository.getIdpsPsid()
                .onSuccess { pair ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(idpsPsid = pair, isLoadingIdpsPsid = false) }
                    }
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        val msg = err.message ?: AppLocale.tr("Não foi possível consultar IDPS/PSID.", "Could not query IDPS/PSID.")
                        _uiState.update { it.copy(isLoadingIdpsPsid = false, idpsError = msg) }
                    }
                }
        }
    }

    fun setIdpsPsid(idps1: String?, idps2: String?, psid1: String?, psid2: String?) =
        runSimpleAction(AppLocale.tr("Atualizando IDPS/PSID...", "Updating IDPS/PSID...")) {
            repository.setIdpsPsid(idps1, idps2, psid1, psid2).map { pair ->
                _uiState.update { it.copy(idpsPsid = pair) }
                AppLocale.tr("Identificadores da sessão atualizados.", "Session identifiers updated.")
            }
        }

    fun backupConsoleId() = runSimpleAction(AppLocale.tr("Fazendo backup dos IDs...", "Backing up IDs...")) {
        repository.backupConsoleId().map { msg ->
            msg.ifBlank { AppLocale.tr("Backup dos identificadores do console salvo.", "Console identifiers backup saved.") }
        }
    }

    fun showIdpsOnTv() = runSimpleAction(AppLocale.tr("Exibindo IDPS na TV...", "Showing IDPS on TV...")) {
        repository.showIdpsOnTv().map { AppLocale.tr("IDPS exibido temporariamente na TV.", "IDPS temporarily shown on TV.") }
    }

    fun saveVshPluginsBootFile(slotType: Int = 0) = runSimpleAction(AppLocale.tr("Salvando arquivo de boot...", "Saving boot file...")) {
        repository.saveVshPluginsBootFile(slotType).map { msg ->
            msg.ifBlank { AppLocale.tr("Lista de plugins salva no armazenamento.", "Plugin list saved to storage.") }
        }
    }

    fun loadKernelPlugins() {
        val profile = _uiState.value.activeProfile ?: return
        if (kernelJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        kernelJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingKernelPlugins = true, kernelPluginsError = null) }
            try {
                repository.getKernelPlugins()
                    .onSuccess { kp ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(kernelPlugins = kp, isLoadingKernelPlugins = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingKernelPlugins = false,
                                    kernelPluginsError = err.message ?: AppLocale.tr("Não foi possível consultar plugins de kernel.", "Could not query kernel plugins."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadKernelPlugin(slot: Int, binPath: String) {
        val cleaned = binPath.trim()
        if (cleaned.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o caminho do payload ou módulo de kernel.", "Enter payload or kernel module path."))
            return
        }
        runSimpleAction(AppLocale.tr("Carregando plugin de kernel...", "Loading kernel plugin...")) {
            repository.loadKernelPlugin(slot, cleaned).map { kp ->
                _uiState.update { it.copy(kernelPlugins = kp) }
                AppLocale.tr("Plugin de kernel carregado no slot $slot.", "Kernel plugin loaded into slot $slot.")
            }
        }
    }

    fun unloadKernelPlugin(slot: Int) = runSimpleAction(AppLocale.tr("Descarregando plugin de kernel...", "Unloading kernel plugin...")) {
        repository.unloadKernelPlugin(slot).map { kp ->
            _uiState.update { it.copy(kernelPlugins = kp) }
            AppLocale.tr("Plugin de kernel do slot $slot descarregado.", "Kernel plugin in slot $slot unloaded.")
        }
    }

    fun saveKernelPluginsBoot(noCobra: Boolean) = runSimpleAction(AppLocale.tr("Salvando plugins de kernel no boot...", "Saving kernel plugins to boot...")) {
        repository.saveKernelPluginsBoot(noCobra).map { msg ->
            msg.ifBlank { AppLocale.tr("Lista de plugins de kernel salva no armazenamento.", "Kernel plugin list saved to storage.") }
        }
    }

    fun inspectMemoryHex(proc: String, addrHex: String, len: Int = 256) {
        val profile = _uiState.value.activeProfile ?: return
        if (proc.isBlank() || addrHex.isBlank()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o processo e o endereço hexadecimal.", "Enter process and hex address."))
            return
        }
        val expectedKey = profile.connectionKey()
        memoryJob?.cancel()
        memoryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMemory = true, memoryError = null) }
            try {
                repository.inspectMemoryHex(proc.trim(), addrHex.trim(), len.coerceIn(16, 2048))
                    .onSuccess { res ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(memoryHexResult = res, isLoadingMemory = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingMemory = false,
                                    memoryError = err.message ?: AppLocale.tr("Não foi possível ler a memória.", "Could not read memory."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun peekLvMemory(level: Int, addrHex: String) {
        val profile = _uiState.value.activeProfile ?: return
        if (addrHex.isBlank()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o endereço hexadecimal para leitura.", "Enter hex address to read."))
            return
        }
        val expectedKey = profile.connectionKey()
        memoryJob?.cancel()
        memoryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMemory = true, memoryError = null) }
            try {
                repository.peekLvMemory(level, addrHex.trim())
                    .onSuccess { res ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(memoryHexResult = res, isLoadingMemory = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingMemory = false,
                                    memoryError = err.message ?: AppLocale.tr("Não foi possível ler o endereço LV$level.", "Could not read LV$level address."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun findLvMemory(level: Int, addrHex: String, pattern: String) {
        val profile = _uiState.value.activeProfile ?: return
        if (addrHex.isBlank() || pattern.isBlank()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o endereço inicial e o padrão a procurar.", "Enter start address and pattern to search."))
            return
        }
        val expectedKey = profile.connectionKey()
        memoryJob?.cancel()
        memoryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMemory = true, memoryError = null) }
            try {
                repository.findLvMemory(level, addrHex.trim(), pattern.trim())
                    .onSuccess { res ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(memoryHexResult = res, isLoadingMemory = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingMemory = false,
                                    memoryError = err.message ?: AppLocale.tr("Não foi possível buscar em LV$level.", "Could not search in LV$level."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun dumpMemory(target: String) = runSimpleAction(AppLocale.tr("Executando dump de memória ($target)...", "Running memory dump ($target)...")) {
        repository.dumpMemory(target).map { msg ->
            msg.ifBlank { AppLocale.tr("Dump de memória ($target) concluído no console.", "Memory dump ($target) completed on console.") }
        }
    }

    fun loadKlicState() {
        val profile = _uiState.value.activeProfile ?: return
        if (klicJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        klicJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingKlic = true, klicError = null) }
            try {
                repository.getKlicState()
                    .onSuccess { st ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(klicState = st, isLoadingKlic = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingKlic = false,
                                    klicError = err.message ?: AppLocale.tr("Não foi possível consultar o logger KLIC.", "Could not query KLIC logger."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun setKlicMode(mode: String) = runSimpleAction(AppLocale.tr("Atualizando logger KLIC...", "Updating KLIC logger...")) {
        repository.setKlicMode(mode).map { st ->
            _uiState.update { it.copy(klicState = st) }
            AppLocale.tr("Modo do logger KLIC atualizado.", "KLIC logger mode updated.")
        }
    }

    fun readKlicLog() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        klicJob?.cancel()
        klicJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingKlic = true, klicError = null) }
            try {
                repository.readKlicLog()
                    .onSuccess { logText ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(klicLog = logText, isLoadingKlic = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingKlic = false,
                                    klicError = err.message ?: AppLocale.tr("Log KLIC indisponível.", "KLIC log unavailable."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun loadProcessModules(pidHex: String) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        modulesJob?.cancel()
        modulesJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedProcessPid = pidHex,
                    processModules = emptyList(),
                    isLoadingProcessModules = true,
                )
            }
            try {
                repository.getProcessModules(pidHex)
                    .onSuccess { mods ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey &&
                            _uiState.value.selectedProcessPid == pidHex
                        ) {
                            _uiState.update { it.copy(processModules = mods, isLoadingProcessModules = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey &&
                            _uiState.value.selectedProcessPid == pidHex
                        ) {
                            _uiState.update { it.copy(isLoadingProcessModules = false) }
                            _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Não foi possível consultar módulos do processo.", "Could not query process modules."))
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun clearSelectedProcessModules() {
        modulesJob?.cancel()
        _uiState.update {
            it.copy(
                selectedProcessPid = null,
                processModules = emptyList(),
                isLoadingProcessModules = false,
            )
        }
    }

    fun loadProcessModule(pidHex: String, slot: Int, prxPath: String) {
        val cleaned = prxPath.trim()
        if (cleaned.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o caminho do módulo .sprx.", "Enter .sprx module path."))
            return
        }
        runSimpleAction(AppLocale.tr("Carregando módulo no processo...", "Loading module into process...")) {
            repository.loadProcessModule(pidHex, slot, cleaned).map { mods ->
                _uiState.update { it.copy(processModules = mods) }
                AppLocale.tr("Módulo carregado no processo.", "Module loaded into process.")
            }
        }
    }

    fun unloadProcessModule(pidHex: String, moduleSlotHex: String, sysFlag: Int = 0) =
        runSimpleAction(AppLocale.tr("Descarregando módulo...", "Unloading module...")) {
            repository.unloadProcessModule(pidHex, moduleSlotHex, sysFlag).map { mods ->
                _uiState.update { it.copy(processModules = mods) }
                AppLocale.tr("Módulo descarregado do processo.", "Module unloaded from process.")
            }
        }

    fun loadArtemis() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        artemisJob?.cancel()
        artemisJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingArtemis = true, artemisError = null) }
            try {
                repository.getArtemisState()
                    .onSuccess { art ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(artemisState = art, isLoadingArtemis = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingArtemis = false,
                                    artemisError = err.message ?: AppLocale.tr("Não foi possível consultar Artemis.", "Could not query Artemis."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun artemisAttach() = runSimpleAction(AppLocale.tr("Anexando Artemis ao processo...", "Attaching Artemis to process...")) {
        repository.artemisAttach().map { art ->
            _uiState.update { it.copy(artemisState = art) }
            AppLocale.tr("Artemis anexado.", "Artemis attached.")
        }
    }

    fun artemisDetach() = runSimpleAction(AppLocale.tr("Desanexando Artemis...", "Detaching Artemis...")) {
        repository.artemisDetach().map { art ->
            _uiState.update { it.copy(artemisState = art) }
            AppLocale.tr("Artemis desanexado.", "Artemis detached.")
        }
    }

    fun artemisSaveCodes(path: String, code: String) = runSimpleAction(AppLocale.tr("Salvando códigos Artemis...", "Saving Artemis codes...")) {
        repository.artemisSaveCodes(path.trim().ifBlank { "/dev_hdd0/tmp/art.txt" }, code).map { art ->
            _uiState.update { it.copy(artemisState = art) }
            AppLocale.tr("Códigos salvos.", "Codes saved.")
        }
    }

    fun loadArtemisSlot(slot: String) = runSimpleAction(AppLocale.tr("Carregando lista Artemis ($slot)...", "Loading Artemis list ($slot)...")) {
        repository.loadArtemisSlot(slot).map { art ->
            _uiState.update { it.copy(artemisState = art) }
            AppLocale.tr("Slot $slot carregado no Artemis.", "Slot $slot loaded in Artemis.")
        }
    }

    fun loadArtemisNcl(nclPath: String) {
        val clean = nclPath.trim()
        if (clean.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe o caminho do arquivo .ncl.", "Enter .ncl file path."))
            return
        }
        runSimpleAction(AppLocale.tr("Carregando códigos .ncl...", "Loading .ncl codes...")) {
            repository.loadArtemisNcl(clean).map { art ->
                _uiState.update { it.copy(artemisState = art) }
                AppLocale.tr("Lista .ncl aplicada no Artemis.", ".ncl list applied in Artemis.")
            }
        }
    }

    fun readArtemisLog() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        artemisJob?.cancel()
        artemisJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingArtemis = true, artemisError = null) }
            try {
                repository.readArtemisLog()
                    .onSuccess { text ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(artemisLog = text, isLoadingArtemis = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingArtemis = false,
                                    artemisError = err.message ?: AppLocale.tr("Log do Artemis indisponível.", "Artemis log unavailable."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    // --- Rodapé ---

    fun unloadWebman() = runSimpleAction(AppLocale.tr("Descarregando webMAN MOD...", "Unloading webMAN MOD...")) {
        repository.unloadWebman().map {
            AppLocale.tr(
                "webMAN MOD descarregado. A conexão será perdida até recarregar o plugin.",
                "webMAN MOD unloaded. Connection will be lost until plugin is reloaded.",
            )
        }
    }

    fun unloadWebmanWithFanMode(mode: Int?) = runSimpleAction(AppLocale.tr("Descarregando webMAN MOD...", "Unloading webMAN MOD...")) {
        repository.unloadWebmanWithFanMode(mode).map {
            AppLocale.tr(
                "webMAN MOD descarregado. A conexão será perdida até recarregar o plugin.",
                "webMAN MOD unloaded. Connection will be lost until plugin is reloaded.",
            )
        }
    }

    fun uninstallWebman() = runSimpleAction(AppLocale.tr("Desinstalando webMAN MOD...", "Uninstalling webMAN MOD...")) {
        repository.uninstallWebman().map {
            AppLocale.tr(
                "Desinstalação iniciada; o console será reiniciado automaticamente.",
                "Uninstall started; console will restart automatically.",
            )
        }
    }

    suspend fun checkWebmanHelpUrl(): Result<String> {
        val state = _uiState.value
        val profile = state.activeProfile
            ?: return Result.failure(
                IllegalStateException(
                    AppLocale.tr(
                        "Nenhum console selecionado. Selecione um console para consultar a ajuda hospedada nele.",
                        "No console selected. Select a console to open its hosted help page.",
                    ),
                ),
            )
        val helpUrl = profile.resolveUrl(WebmanEndpoints.HELP_HTML)
        if (!state.isOnline) {
            return Result.failure(
                IllegalStateException(
                    AppLocale.tr(
                        "O console está offline no momento. Conecte-se para acessar a ajuda do webMAN MOD no navegador ou use o guia local do app.",
                        "The console is currently offline. Connect to access webMAN MOD help in your browser or use the local app guide.",
                    ),
                ),
            )
        }
        return repository.isWebmanHelpAvailable().fold(
            onSuccess = { available ->
                if (available) {
                    Result.success(helpUrl)
                } else {
                    Result.failure(
                        IllegalStateException(
                            AppLocale.tr(
                                "A página de ajuda do webMAN MOD não está disponível neste console. Você pode abrir o guia local do app.",
                                "The webMAN MOD help page is not available on this console. You can open the local app guide instead.",
                            ),
                        ),
                    )
                }
            },
            onFailure = {
                Result.failure(
                    IllegalStateException(
                        AppLocale.tr(
                            "Não foi possível verificar a página de ajuda do webMAN MOD no console.",
                            "Could not verify the webMAN MOD help page on the console.",
                        ),
                    ),
                )
            },
        )
    }

    fun requestOpenWebmanHelp(onOpenUrl: (String) -> Unit) {
        if (_uiState.value.isCheckingWebmanHelp || helpCheckJob?.isActive == true) return
        val expectedKey = _uiState.value.activeProfile?.connectionKey()
        helpCheckJob = viewModelScope.launch {
            _uiState.update { it.copy(isCheckingWebmanHelp = true, webmanHelpUnavailableReason = null) }
            try {
                checkWebmanHelpUrl()
                    .onSuccess { url ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(isCheckingWebmanHelp = false, webmanHelpUnavailableReason = null) }
                            onOpenUrl(url)
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isCheckingWebmanHelp = false,
                                    webmanHelpUnavailableReason = err.message ?: AppLocale.tr(
                                        "A ajuda do webMAN MOD não está disponível neste console.",
                                        "webMAN MOD help is not available on this console.",
                                    ),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isCheckingWebmanHelp = false) }
                }
            }
        }
    }

    fun reportWebmanHelpUnavailable(reason: String) {
        _uiState.update { it.copy(webmanHelpUnavailableReason = reason, isCheckingWebmanHelp = false) }
    }

    fun dismissWebmanHelpDialog() {
        _uiState.update { it.copy(webmanHelpUnavailableReason = null) }
    }

    private fun runSimpleAction(
        busyNotice: String,
        block: suspend () -> Result<String>,
    ) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy || actionJob?.isActive == true) return
        val expectedKey = profile.connectionKey()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey && msg.isNotBlank()) {
                            _snackbarMessages.tryEmit(msg)
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Ação indisponível ou recusada pelo console.", "Action unavailable or refused by console."))
                        }
                    }
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    class Factory(private val repository: WebmanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FunctionsViewModel(repository) as T
    }
}
