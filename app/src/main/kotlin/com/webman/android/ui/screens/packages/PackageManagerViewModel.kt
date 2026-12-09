package com.webman.android.ui.screens.packages

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.network.LocalPkgHttpServer
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.PackageFileItem
import com.webman.android.model.PackageOperationResult
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.PackageSource
import com.webman.android.model.Ps3Profile
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PackageStep {
    ROOT,
    NETWORK_CONTENT,
    INSTALL_SOURCE_PICKER,
    INSTALL_LIST,
    LOCAL_SERVER_HOSTING,
    DELETE_SOURCE_PICKER,
    DELETE_LIST,
}

data class PackageManagerUiState(
    val step: PackageStep = PackageStep.ROOT,
    val selectedSource: PackageSource? = null,
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val items: List<PackageFileItem> = emptyList(),
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusNote: String? = null,
    val operationResult: PackageOperationResult? = null,
    val localServerUrl: String? = null,
    val localServerFileName: String? = null,
    val localBytesServed: Long = 0L,
    val localTotalBytes: Long = -1L,
    val localServerAvailable: Boolean = true,
) {
    val isOnline: Boolean get() = connectionState is ConnectionState.Online
}

class PackageManagerViewModel(
    private val repository: WebmanRepository,
    private val localPkgHttpServer: LocalPkgHttpServer,
    private val packageOperationActiveFlow: MutableStateFlow<Boolean>? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PackageManagerUiState(
            activeProfile = repository.activeProfile.value,
            connectionState = repository.connectionState.value,
            localServerAvailable = false,
        ),
    )
    val uiState: StateFlow<PackageManagerUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var activeLocalSession: LocalPkgHttpServer.HostedPkgSession? = null
    private var availabilityJob: Job? = null
    private var loadJob: Job? = null
    private var actionJob: Job? = null

    init {
        packageOperationActiveFlow?.let { activeFlow ->
            viewModelScope.launch {
                uiState.collect { state ->
                    activeFlow.value = state.isBusy || activeLocalSession != null ||
                        state.operationResult?.status == PackageOperationStatus.IN_PROGRESS
                }
            }
        }
        refreshLocalServerAvailability()
        viewModelScope.launch {
            var lastKey: String? = repository.activeProfile.value?.connectionKey()
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val changed = lastKey != newKey
                lastKey = newKey
                if (changed) {
                    loadJob?.cancel(); loadJob = null
                    actionJob?.cancel(); actionJob = null
                    availabilityJob?.cancel(); availabilityJob = null
                    stopLocalServerSession()
                    _uiState.update {
                        it.copy(
                            activeProfile = profile,
                            step = PackageStep.ROOT,
                            selectedSource = null,
                            items = emptyList(),
                            isLoading = false,
                            isBusy = false,
                            errorMessage = null,
                            statusNote = null,
                            operationResult = null,
                        )
                    }
                } else {
                    _uiState.update { it.copy(activeProfile = profile) }
                }
                refreshLocalServerAvailability(profile?.host)
            }
        }
        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
                val nowOnline = state is ConnectionState.Online
                if (!wasOnline && nowOnline) {
                    val curStep = _uiState.value.step
                    if (curStep == PackageStep.NETWORK_CONTENT ||
                        curStep == PackageStep.INSTALL_LIST ||
                        curStep == PackageStep.DELETE_LIST
                    ) {
                        reloadCurrentList()
                    }
                }
                wasOnline = nowOnline
            }
        }
    }

    private fun refreshLocalServerAvailability(targetHost: String? = _uiState.value.activeProfile?.host) {
        availabilityJob?.cancel()
        availabilityJob = viewModelScope.launch {
            val available = localPkgHttpServer.findLocalLanIpv4(targetHost) != null
            _uiState.update { it.copy(localServerAvailable = available) }
        }
    }

    fun navigateUp(onExitScreen: () -> Unit) {
        stopLocalServerSession()
        val next = when (_uiState.value.step) {
            PackageStep.ROOT -> {
                onExitScreen()
                return
            }
            PackageStep.NETWORK_CONTENT,
            PackageStep.INSTALL_SOURCE_PICKER,
            PackageStep.DELETE_SOURCE_PICKER -> PackageStep.ROOT
            PackageStep.INSTALL_LIST,
            PackageStep.LOCAL_SERVER_HOSTING -> PackageStep.INSTALL_SOURCE_PICKER
            PackageStep.DELETE_LIST -> PackageStep.DELETE_SOURCE_PICKER
        }
        _uiState.update {
            it.copy(
                step = next,
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
        refreshLocalServerAvailability()
    }

    fun openNetworkContent() {
        _uiState.update {
            it.copy(
                step = PackageStep.NETWORK_CONTENT,
                selectedSource = PackageSource.NETWORK_CONTENT,
                items = emptyList(),
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
        loadSource(PackageSource.NETWORK_CONTENT)
    }

    fun openInstallSources() {
        _uiState.update {
            it.copy(
                step = PackageStep.INSTALL_SOURCE_PICKER,
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
        refreshLocalServerAvailability()
    }

    fun openDeleteSources() {
        _uiState.update {
            it.copy(
                step = PackageStep.DELETE_SOURCE_PICKER,
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
    }

    fun selectInstallSource(source: PackageSource) {
        if (source == PackageSource.LOCAL_WEB_SERVER) return
        _uiState.update {
            it.copy(
                step = PackageStep.INSTALL_LIST,
                selectedSource = source,
                items = emptyList(),
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
        loadSource(source)
    }

    fun selectDeleteSource(source: PackageSource) {
        _uiState.update {
            it.copy(
                step = PackageStep.DELETE_LIST,
                selectedSource = source,
                items = emptyList(),
                errorMessage = null,
                statusNote = null,
                operationResult = null,
            )
        }
        loadSource(source)
    }

    fun reloadCurrentList() {
        val state = _uiState.value
        if (state.step == PackageStep.NETWORK_CONTENT ||
            state.step == PackageStep.INSTALL_LIST || state.step == PackageStep.DELETE_LIST
        ) {
            state.selectedSource?.let(::loadSource)
        }
    }

    fun installConsolePackage(
        item: PackageFileItem,
        deleteAfter: Boolean = false,
        conditional: Boolean = false,
    ) {
        if (_uiState.value.isBusy) return
        val status = (_uiState.value.connectionState as? ConnectionState.Online)?.status
        if (status != null && !status.isXmb) {
            _uiState.update {
                it.copy(operationResult = PackageOperationResult(
                    PackageOperationStatus.FAILED,
                    AppLocale.tr(
                        "Retorne ao menu principal (XMB) do console antes de instalar pacotes .pkg.",
                        "Return to the console’s main menu (XMB) before installing package files.",
                    ),
                ))
            }
            return
        }
        val isTheme = item.name.endsWith(".p3t", ignoreCase = true)
        val effectiveDeleteAfter = !isTheme && deleteAfter && !item.path.startsWith("/net", ignoreCase = true)
        val effectiveConditional = !isTheme && !effectiveDeleteAfter && conditional
        runPackageOperation {
            repository.installPackageVerified(item.path, effectiveDeleteAfter, effectiveConditional)
        }
    }

    fun startLocalWebInstall(context: Context, uri: Uri) {
        if (_uiState.value.isBusy) return
        stopLocalServerSession()
        val appCtx = context.applicationContext
        val profile = _uiState.value.activeProfile
        val expectedKey = profile?.connectionKey()
        val targetHost = profile?.host
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            try {
                val lanIp = localPkgHttpServer.findLocalLanIpv4(targetHost)
                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                if (lanIp == null) {
                    _uiState.update {
                        it.copy(
                            localServerAvailable = false,
                            errorMessage = AppLocale.tr("Servidor web local indisponível: conecte o celular à mesma rede Wi-Fi local do console.", "Local web server unavailable. Connect your phone to the same Wi-Fi network as the console."),
                        )
                    }
                    return@launch
                }
                val (fileName, fileSize) = withContext(Dispatchers.IO) { queryFileMeta(appCtx, uri) }
                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
                if (!fileName.endsWith(".pkg", ignoreCase = true)) {
                    _snackbarMessages.tryEmit(AppLocale.tr("Selecione um arquivo com extensão .pkg.", "Select a file with the .pkg extension."))
                    return@launch
                }
                val session = localPkgHttpServer.startSession(
                    scope = viewModelScope,
                    pkgUri = uri,
                    fileName = fileName,
                    totalBytes = fileSize,
                    targetHost = targetHost,
                    onProgress = { served, total ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(localBytesServed = served, localTotalBytes = total)
                            }
                        }
                    },
                    onComplete = {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    statusNote = AppLocale.tr("Pacote entregue pelo servidor web local ao console. A instalação continuará na TV (XMB).", "Package delivered to the console. Installation continues on TV (XMB)."),
                                )
                            }
                        }
                    },
                    onError = { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    errorMessage = err,
                                )
                            }
                        }
                    },
                )
                if (_uiState.value.activeProfile?.connectionKey() != expectedKey) {
                    session?.close?.invoke()
                    return@launch
                }
                if (session == null) {
                    _snackbarMessages.tryEmit(AppLocale.tr("Não foi possível iniciar o servidor web local nesta rede.", "Could not start the local web server on this network."))
                    return@launch
                }
                activeLocalSession = session
                _uiState.update {
                    it.copy(
                        step = PackageStep.LOCAL_SERVER_HOSTING,
                        selectedSource = PackageSource.LOCAL_WEB_SERVER,
                        localServerAvailable = true,
                        localServerUrl = session.url,
                        localServerFileName = session.fileName,
                        localBytesServed = 0L,
                        localTotalBytes = session.totalBytes,
                        errorMessage = null,
                        statusNote = AppLocale.tr("Servidor local pronto. Confirme o envio do comando para o console baixar e instalar.", "Local server ready. Confirm to have the console download and install the package."),
                    )
                }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun sendLocalServerInstallCommand() {
        val state = _uiState.value
        if (state.isBusy) return
        val url = state.localServerUrl ?: return
        val status = (state.connectionState as? ConnectionState.Online)?.status
        if (status != null && !status.isXmb) {
            _snackbarMessages.tryEmit(AppLocale.tr("O console precisa estar no menu principal (XMB) para instalar via Servidor web local.", "The console must be in its main menu (XMB) to install through the local web server."))
            return
        }
        val expectedKey = state.activeProfile?.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                repository.installPackageFromUrl(url)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    statusNote = AppLocale.tr("Comando enviado ao console! Mantenha o celular na mesma rede Wi-Fi até finalizar o envio abaixo.", "Command sent to the console. Keep your phone on the same Wi-Fi network until the transfer finishes."),
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    errorMessage = err.message ?: AppLocale.tr("Erro ao enviar URL ao console.", "Could not send the URL to the console."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun stopLocalServerSession() {
        activeLocalSession?.close?.invoke()
        activeLocalSession = null
        _uiState.update {
            it.copy(
                localServerUrl = null,
                localServerFileName = null,
                localBytesServed = 0L,
                localTotalBytes = -1L,
            )
        }
    }

    fun deletePackage(item: PackageFileItem) {
        runPackageOperation { repository.deletePackageVerified(item.path) }
    }

    private fun runPackageOperation(operation: suspend () -> PackageOperationResult) {
        val state = _uiState.value
        if (state.isBusy) return
        val expectedKey = state.activeProfile?.connectionKey()
        _uiState.update {
            it.copy(isBusy = true, errorMessage = null, statusNote = null, operationResult = null)
        }
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            val result = try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PackageOperationResult(
                    PackageOperationStatus.UNCONFIRMED,
                    AppLocale.tr(
                        "Não foi possível confirmar a operação. Verifique o estado no console.",
                        "Could not confirm the operation. Check its status on the console.",
                    ),
                )
            }
            val current = _uiState.value
            if (current.activeProfile?.connectionKey() != expectedKey) return@launch
            val showResult = current.step == state.step && current.selectedSource == state.selectedSource
            _uiState.update { it.copy(isBusy = false, operationResult = result.takeIf { showResult }) }
            reloadCurrentList()
        }
    }

    fun installAllInCurrentSource(deleteAfter: Boolean) {
        val state = _uiState.value
        if (state.isBusy || state.items.isEmpty()) return
        val dirs = state.items
            .mapNotNull { item -> item.path.substringBeforeLast('/', "").takeIf { it.startsWith("/") } }
            .distinct()
        if (dirs.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Nenhuma pasta válida encontrada para instalação em lote.", "No valid folder was found for batch installation."))
            return
        }
        val effectiveDelete = deleteAfter && dirs.all { it.trimEnd('/') == WebmanEndpoints.HDD_PACKAGES_DIR }
        val expectedKey = state.activeProfile?.connectionKey()
        runPackageOperation {
            var hadError = false
            for (dir in dirs) {
                if (repository.activeProfile.value?.connectionKey() != expectedKey) {
                    throw CancellationException()
                }
                repository.installPackagesInDirectory(dir, effectiveDelete)
                    .onFailure { hadError = true }
            }
            if (hadError) {
                PackageOperationResult(
                    PackageOperationStatus.UNCONFIRMED,
                    AppLocale.tr(
                        "Não foi possível confirmar a instalação de todos os pacotes. Acompanhe o progresso na TV (XMB).",
                        "Could not confirm installation for every package. Follow the progress on TV (XMB).",
                    ),
                )
            } else {
                PackageOperationResult(
                    PackageOperationStatus.IN_PROGRESS,
                    AppLocale.tr(
                        "Instalação em lote enviada ao console. Acompanhe o progresso na TV (XMB).",
                        "Batch install command sent to the console. Follow the progress on TV (XMB).",
                    ),
                )
            }
        }
    }

    fun downloadRemoteUrl(url: String, targetDir: String?) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Informe uma URL válida para baixar no console.", "Enter a valid URL for the console to download."))
            return
        }
        if (!(cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true))
        ) {
            _snackbarMessages.tryEmit(AppLocale.tr("O console aceita apenas URLs http:// ou https:// no download remoto.", "The console only accepts http:// or https:// URLs for remote downloads."))
            return
        }
        if (cleanUrl.length > 240) {
            _snackbarMessages.tryEmit(AppLocale.tr("A URL excede o limite de 240 caracteres do servidor do console.", "The URL exceeds the console server’s 240-character limit."))
            return
        }
        if (_uiState.value.isBusy) return
        val expectedKey = _uiState.value.activeProfile?.connectionKey()
        val cleanTarget = targetDir?.trim()?.ifBlank { null }
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusNote = null, operationResult = null) }
            try {
                repository.downloadRemoteFile(cleanUrl, cleanTarget)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            val summary = AppLocale.tr("Download remoto iniciado no console.", "Remote download started on the console.")
                            _uiState.update { it.copy(isBusy = false, statusNote = summary) }
                            _snackbarMessages.tryEmit(summary)
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            val msg = err.message ?: AppLocale.tr("Não foi possível iniciar o download remoto.", "Could not start the remote download.")
                            _uiState.update { it.copy(isBusy = false, errorMessage = msg) }
                            _snackbarMessages.tryEmit(msg)
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun loadSource(source: PackageSource) {
        val expectedKey = _uiState.value.activeProfile?.connectionKey()
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repository.listPackages(source)
                    .onSuccess { list ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    items = list,
                                    isLoading = false,
                                    errorMessage = null,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    items = emptyList(),
                                    isLoading = false,
                                    errorMessage = err.message ?: AppLocale.tr("Origem indisponível neste console.", "This source is unavailable on the console."),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    private fun queryFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: AppLocale.tr("pacote.pkg", "package.pkg")
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) cursor.getString(nIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
                    }
                }
        }
        return name to size
    }

    override fun onCleared() {
        stopLocalServerSession()
        packageOperationActiveFlow?.value = false
        super.onCleared()
    }

    class Factory(
        private val repository: WebmanRepository,
        private val localPkgHttpServer: LocalPkgHttpServer,
        private val packageOperationActiveFlow: MutableStateFlow<Boolean>? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PackageManagerViewModel(repository, localPkgHttpServer, packageOperationActiveFlow) as T
        }
    }
}
