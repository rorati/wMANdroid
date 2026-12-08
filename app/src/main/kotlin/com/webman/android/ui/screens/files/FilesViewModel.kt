package com.webman.android.ui.screens.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.parser.FileManagerParser
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.data.transfer.TransferManager
import com.webman.android.model.ConnectionState
import com.webman.android.model.FileEntry
import com.webman.android.model.FileSortOption
import com.webman.android.model.HexViewResult
import com.webman.android.model.Ps3Profile
import com.webman.android.model.StorageRoot
import com.webman.android.model.StorageRootType
import com.webman.android.model.TransferRecord
import com.webman.android.model.TransferStatus
import com.webman.android.model.WebmanEdition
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
import java.util.Locale

enum class ClipboardMode { COPY, MOVE }

enum class FileSearchMode {
    LOCAL,
    SERVER_DIR,
    RECURSIVE,
    ;

    fun localizedLabel(): String = when (this) {
        LOCAL -> AppLocale.tr("Pasta atual", "Current folder")
        SERVER_DIR -> AppLocale.tr("Servidor (pasta)", "Server (folder)")
        RECURSIVE -> AppLocale.tr("Recursiva", "Recursive")
    }
}

data class FileClipboardItem(
    val entry: FileEntry,
    val mode: ClipboardMode,
)

data class FilesUiState(
    val activeProfile: Ps3Profile? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val roots: List<StorageRoot> = emptyList(),
    val currentPath: String? = null,
    val entries: List<FileEntry> = emptyList(),
    val filteredEntries: List<FileEntry> = emptyList(),
    val searchQuery: String = "",
    val sortOption: FileSortOption = FileSortOption.NAME,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val clipboard: FileClipboardItem? = null,
    val folderSizeSummary: String? = null,
    val folderSizeTargetName: String? = null,
    val isCalculatingFolderSize: Boolean = false,
    val defaultDownloadTreeUri: String? = null,
    val transfers: List<TransferRecord> = emptyList(),
    val allConsoles: List<Ps3Profile> = emptyList(),
    val inspectionTitle: String? = null,
    val inspectionResult: String? = null,
    val searchMode: FileSearchMode = FileSearchMode.LOCAL,
    val isSearchingRecursive: Boolean = false,
    val editorPath: String? = null,
    val editorOriginalContent: String = "",
    val editorContent: String = "",
    val editorLoadError: String? = null,
    val isLoadingEditor: Boolean = false,
    val isSavingEditor: Boolean = false,
    val hexViewResult: HexViewResult? = null,
    val isLoadingHex: Boolean = false,
    val hexError: String? = null,
    val scriptPreviewPath: String? = null,
    val scriptPreviewContent: String? = null,
    val isLoadingScriptPreview: Boolean = false,
) {
    val isOnline: Boolean get() = connectionState is ConnectionState.Online
    val isLite: Boolean get() = (connectionState as? ConnectionState.Online)?.status?.webmanEdition == WebmanEdition.LITE
    val isRecursiveSearch: Boolean get() = searchMode == FileSearchMode.RECURSIVE
    val isServerSearch: Boolean get() = searchMode != FileSearchMode.LOCAL
    val editorHasChanges: Boolean get() = editorPath != null && editorLoadError == null && editorContent != editorOriginalContent
    val isInDirectory: Boolean get() = !currentPath.isNullOrBlank()
    val isCurrentWritable: Boolean get() = currentPath != null && FileManagerParser.isWritablePath(currentPath)
    val usbRoots: List<StorageRoot> get() = roots.filter { it.type == StorageRootType.USB }
    val activeTransferCount: Int get() = transfers.count { it.status == TransferStatus.IN_PROGRESS }
}

class FilesViewModel(
    private val repository: WebmanRepository,
    private val consolePreferences: ConsolePreferences,
    private val transferManager: TransferManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FilesUiState(
            activeProfile = repository.activeProfile.value,
            connectionState = repository.connectionState.value,
        ),
    )
    val uiState: StateFlow<FilesUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var loadJob: Job? = null
    private var actionJob: Job? = null
    private var searchJob: Job? = null
    private var editorJob: Job? = null
    private var sizeJob: Job? = null
    private var hexJob: Job? = null
    private var scriptPreviewJob: Job? = null
    private var hasRequestedInitialLoad = false

    init {
        viewModelScope.launch {
            consolePreferences.preferences.collect { prefs ->
                _uiState.update {
                    it.copy(
                        defaultDownloadTreeUri = prefs.defaultDownloadTreeUri,
                        allConsoles = prefs.consoles,
                    )
                }
            }
        }
        viewModelScope.launch {
            transferManager.transfers.collect { list ->
                _uiState.update { it.copy(transfers = list) }
            }
        }
        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
                val nowOnline = conn is ConnectionState.Online
                if (!wasOnline && nowOnline && _uiState.value.activeProfile != null && hasRequestedInitialLoad) {
                    refreshCurrent()
                }
                wasOnline = nowOnline
            }
        }
        viewModelScope.launch {
            var lastKey: String? = null
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val changed = lastKey != newKey
                lastKey = newKey
                if (changed) {
                    hasRequestedInitialLoad = false
                    cancelAllJobs()
                    _uiState.update {
                        it.copy(
                            activeProfile = profile,
                            roots = emptyList(),
                            currentPath = null,
                            entries = emptyList(),
                            filteredEntries = emptyList(),
                            searchQuery = "",
                            isLoading = false,
                            isBusy = false,
                            clipboard = null,
                            errorMessage = null,
                            folderSizeSummary = null,
                            folderSizeTargetName = null,
                            isCalculatingFolderSize = false,
                            inspectionTitle = null,
                            inspectionResult = null,
                            searchMode = FileSearchMode.LOCAL,
                            isSearchingRecursive = false,
                            editorPath = null,
                            editorOriginalContent = "",
                            editorContent = "",
                            editorLoadError = null,
                            isLoadingEditor = false,
                            isSavingEditor = false,
                            hexViewResult = null,
                            isLoadingHex = false,
                            hexError = null,
                            scriptPreviewPath = null,
                            scriptPreviewContent = null,
                            isLoadingScriptPreview = false,
                        )
                    }
                } else {
                    _uiState.update { it.copy(activeProfile = profile) }
                }
            }
        }
    }

    fun ensureLoaded() {
        val state = _uiState.value
        if (state.activeProfile == null || hasRequestedInitialLoad || state.isLoading) return
        hasRequestedInitialLoad = true
        loadRoots()
    }

    private fun cancelAllJobs() {
        loadJob?.cancel(); loadJob = null
        actionJob?.cancel(); actionJob = null
        searchJob?.cancel(); searchJob = null
        editorJob?.cancel(); editorJob = null
        sizeJob?.cancel(); sizeJob = null
        hexJob?.cancel(); hexJob = null
        scriptPreviewJob?.cancel(); scriptPreviewJob = null
    }

    fun loadRoots() {
        val profile = _uiState.value.activeProfile ?: return
        hasRequestedInitialLoad = true
        val expectedKey = profile.connectionKey()
        loadJob?.cancel()
        searchJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    currentPath = null,
                    errorMessage = null,
                    searchQuery = "",
                    searchMode = FileSearchMode.LOCAL,
                    isSearchingRecursive = false,
                )
            }
            try {
                repository.listStorageRoots()
                    .onSuccess { list ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(roots = list, isLoading = false, errorMessage = null) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    roots = emptyList(),
                                    isLoading = false,
                                    errorMessage = err.message ?: AppLocale.tr(
                                        "Não foi possível carregar as origens de armazenamento.",
                                        "Could not load storage roots.",
                                    ),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun openDirectory(path: String) {
        val profile = _uiState.value.activeProfile ?: return
        hasRequestedInitialLoad = true
        val expectedKey = profile.connectionKey()
        loadJob?.cancel()
        searchJob?.cancel()
        loadJob = viewModelScope.launch {
            val cleanPath = path.trimEnd('/').ifEmpty { "/" }
            _uiState.update {
                it.copy(
                    isLoading = true,
                    currentPath = cleanPath,
                    errorMessage = null,
                    searchQuery = "",
                    searchMode = FileSearchMode.LOCAL,
                    isSearchingRecursive = false,
                )
            }
            try {
                repository.listDirectory(cleanPath)
                    .onSuccess { list ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { state ->
                                val sorted = sortAndFilter(list, "", state.sortOption)
                                state.copy(entries = list, filteredEntries = sorted, isLoading = false, errorMessage = null)
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    entries = emptyList(),
                                    filteredEntries = emptyList(),
                                    isLoading = false,
                                    errorMessage = err.message ?: AppLocale.tr(
                                        "Não foi possível abrir $cleanPath.",
                                        "Could not open $cleanPath.",
                                    ),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun refreshCurrent() {
        val current = _uiState.value.currentPath
        if (current.isNullOrBlank()) loadRoots() else openDirectory(current)
    }

    fun reconnect() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            try {
                repository.getStatus(includeMetrics = false)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível reconectar ao console.",
                                    "Could not reconnect to the console.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun navigateUp(): Boolean {
        val current = _uiState.value.currentPath ?: return false
        val clean = current.trimEnd('/')
        val slashCount = clean.count { it == '/' }
        if (slashCount <= 1) {
            loadRoots()
            return true
        }
        val parent = clean.substringBeforeLast('/', "")
        if (parent.isBlank() || parent == "/") {
            loadRoots()
        } else {
            openDirectory(parent)
        }
        return true
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                filteredEntries = if (state.isServerSearch) {
                    state.filteredEntries
                } else {
                    sortAndFilter(state.entries, query, state.sortOption)
                },
            )
        }
    }

    fun setSortOption(option: FileSortOption) {
        _uiState.update { state ->
            state.copy(
                sortOption = option,
                filteredEntries = if (state.isServerSearch) {
                    sortAndFilter(state.filteredEntries, "", option)
                } else {
                    sortAndFilter(state.entries, state.searchQuery, option)
                },
            )
        }
    }

    fun mountEntry(entry: FileEntry) = runMutation(
        AppLocale.tr("Item montado no console: ${entry.name}", "Item mounted on console: ${entry.name}"),
    ) {
        repository.mount(entry.path, autoPlay = false)
    }

    fun createFolder(name: String) {
        val dir = _uiState.value.currentPath ?: return
        runMutationAndReload(AppLocale.tr("Pasta criada: $name", "Folder created: $name")) {
            repository.createDirectory(dir, name)
        }
    }

    fun renameEntry(entry: FileEntry, newName: String) = runMutationAndReload(
        AppLocale.tr("Item renomeado para $newName", "Item renamed to $newName"),
    ) {
        repository.renameEntry(entry.path, newName)
    }

    fun deleteEntry(entry: FileEntry) = runMutationAndReload(
        AppLocale.tr("Removido: ${entry.name}", "Deleted: ${entry.name}"),
    ) {
        repository.deleteEntry(entry.path)
    }

    fun removeEmptyDir(entry: FileEntry) = runMutationAndReload(
        AppLocale.tr("Pasta vazia removida: ${entry.name}", "Empty folder removed: ${entry.name}"),
    ) {
        repository.removeEmptyDir(entry.path)
    }

    fun fixPermissions(entry: FileEntry) = chmodEntryWithMode(entry, null)

    fun chmodEntryWithMode(entry: FileEntry, octalMode: String?) {
        val cleanMode = octalMode?.trim()?.ifBlank { null }
        runMutation(
            AppLocale.tr("Permissões ajustadas em ${entry.name}", "Permissions updated on ${entry.name}"),
        ) {
            repository.chmodEntry(entry.path, cleanMode)
        }
    }

    fun calculateFolderSize(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        sizeJob?.cancel()
        sizeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isCalculatingFolderSize = true, folderSizeTargetName = entry.name, folderSizeSummary = null)
            }
            try {
                repository.getFolderSize(entry.path)
                    .onSuccess { summary ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(isCalculatingFolderSize = false, folderSizeSummary = summary) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isCalculatingFolderSize = false,
                                    folderSizeSummary = err.message ?: AppLocale.tr(
                                        "Não foi possível calcular o tamanho da pasta.",
                                        "Could not calculate folder size.",
                                    ),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun dismissFolderSize() {
        sizeJob?.cancel()
        sizeJob = null
        _uiState.update { it.copy(isCalculatingFolderSize = false, folderSizeSummary = null, folderSizeTargetName = null) }
    }

    fun setClipboard(entry: FileEntry, mode: ClipboardMode) {
        _uiState.update { it.copy(clipboard = FileClipboardItem(entry, mode)) }
        val msg = if (mode == ClipboardMode.COPY) {
            AppLocale.tr(
                "${entry.name} copiado para a área de transferência.",
                "${entry.name} copied to clipboard.",
            )
        } else {
            AppLocale.tr(
                "${entry.name} recortado para a área de transferência.",
                "${entry.name} cut to clipboard.",
            )
        }
        _snackbarMessages.tryEmit(msg)
    }

    fun hasConflictInCurrentDir(fileName: String): Boolean =
        _uiState.value.entries.any { it.name.equals(fileName, ignoreCase = true) }

    fun pasteClipboard(overwrite: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: return
        val clip = _uiState.value.clipboard ?: return
        val destDir = _uiState.value.currentPath ?: return
        val destPath = destDir.trimEnd('/') + "/" + clip.entry.name
        if (destPath == clip.entry.path) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "A pasta de destino é igual à origem.",
                    "Destination folder is the same as source.",
                ),
            )
            return
        }
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val result = when (clip.mode) {
                    ClipboardMode.COPY -> repository.copyEntry(clip.entry.path, destPath, overwrite = overwrite)
                    ClipboardMode.MOVE -> repository.moveEntry(clip.entry.path, destPath)
                }
                result
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            if (clip.mode == ClipboardMode.MOVE) {
                                _uiState.update { it.copy(clipboard = null) }
                            }
                            _snackbarMessages.tryEmit(
                                if (clip.mode == ClipboardMode.COPY) {
                                    AppLocale.tr("Copiado para $destDir", "Copied to $destDir")
                                } else {
                                    AppLocale.tr("Movido para $destDir", "Moved to $destDir")
                                },
                            )
                            openDirectory(destDir)
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível concluir a operação.",
                                    "Could not complete the operation.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun swapWithClipboard(target: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        val clip = _uiState.value.clipboard ?: return
        if (clip.entry.path == target.path) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "Selecione um item diferente do item na área de transferência.",
                    "Select a different item from the one in the clipboard.",
                ),
            )
            return
        }
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.swapFiles(clip.entry.path, target.path)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(clipboard = null) }
                            _snackbarMessages.tryEmit(
                                AppLocale.tr(
                                    "Itens trocados entre si no console.",
                                    "Items swapped on the console.",
                                ),
                            )
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível trocar os arquivos.",
                                    "Could not swap files.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun copyToUsb(entry: FileEntry, usbRoot: StorageRoot, overwrite: Boolean = false) {
        val destPath = usbRoot.path.trimEnd('/') + "/" + entry.name
        runMutation(
            AppLocale.tr(
                "Cópia para ${usbRoot.label} iniciada/concluída",
                "Copy to ${usbRoot.label} started/completed",
            ),
        ) {
            repository.copyEntry(entry.path, destPath, overwrite = overwrite)
        }
    }

    fun zipFolder(entry: FileEntry, dstDir: String) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        val cleanDstDir = dstDir.trim().ifBlank { null }
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.zipFolder(entry.path, cleanDstDir)
                    .onSuccess { outPath ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(AppLocale.tr("ZIP criado: $outPath", "ZIP created: $outPath"))
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível compactar a pasta (verifique suporte/XMB).",
                                    "Could not zip folder (check support/XMB).",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun unzipEntry(entry: FileEntry, dstDir: String? = null) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.unzipEntry(entry.path, dstDir?.trim()?.ifBlank { null })
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(msg)
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível descompactar ${entry.name}.",
                                    "Could not unzip ${entry.name}.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun calculateMd5(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.calculateMd5(entry.path)
                    .onSuccess { text ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(inspectionTitle = "MD5 — ${entry.name}", inspectionResult = text) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr("Falha ao calcular MD5.", "Failed to calculate MD5."),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun viewParamSfo(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.viewParamSfo(entry.path)
                    .onSuccess { text ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(inspectionTitle = entry.name, inspectionResult = text) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr("Falha ao ler ${entry.name}.", "Failed to read ${entry.name}."),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun patchParamSfo(path: String, key: String, operator: String, value: String) {
        val profile = _uiState.value.activeProfile ?: return
        val cleanKey = key.trim()
        val cleanVal = value.trim()
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "Informe a chave e o valor para editar o PARAM.SFO.",
                    "Enter both key and value to edit PARAM.SFO.",
                ),
            )
            return
        }
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.patchParamSfo(path, cleanKey, operator, cleanVal)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(msg)
                            repository.viewParamSfo(path).onSuccess { refreshed ->
                                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                                    _uiState.update { it.copy(inspectionTitle = path.substringAfterLast('/'), inspectionResult = refreshed) }
                                }
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível editar o PARAM.SFO.",
                                    "Could not edit PARAM.SFO.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun inspectHex(path: String, offsetHex: String = "0", find: String? = null) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        hexJob?.cancel()
        hexJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHex = true, hexError = null) }
            try {
                repository.inspectFileHex(path, offsetHex.trim().ifBlank { "0" }, find?.trim()?.ifBlank { null })
                    .onSuccess { res ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(hexViewResult = res, isLoadingHex = false) }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    isLoadingHex = false,
                                    hexError = err.message ?: AppLocale.tr(
                                        "Não foi possível abrir o visualizador hexadecimal.",
                                        "Could not open hex viewer.",
                                    ),
                                )
                            }
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun dismissHexView() {
        hexJob?.cancel()
        hexJob = null
        _uiState.update { it.copy(hexViewResult = null, isLoadingHex = false, hexError = null) }
    }

    fun requestScriptPreview(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        scriptPreviewJob?.cancel()
        scriptPreviewJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scriptPreviewPath = entry.path,
                    scriptPreviewContent = null,
                    isLoadingScriptPreview = true,
                )
            }
            try {
                repository.readTextFile(entry.path)
                    .onSuccess { txt ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    scriptPreviewContent = txt,
                                    isLoadingScriptPreview = false,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    scriptPreviewPath = null,
                                    scriptPreviewContent = null,
                                    isLoadingScriptPreview = false,
                                )
                            }
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível ler o script para pré-visualização.",
                                    "Could not read script for preview.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun dismissScriptPreview() {
        scriptPreviewJob?.cancel()
        scriptPreviewJob = null
        _uiState.update {
            it.copy(
                scriptPreviewPath = null,
                scriptPreviewContent = null,
                isLoadingScriptPreview = false,
            )
        }
    }

    fun confirmRunScript() {
        val profile = _uiState.value.activeProfile ?: return
        val path = _uiState.value.scriptPreviewPath ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        dismissScriptPreview()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.runScript(path)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(msg)
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível executar o script.",
                                    "Could not run script.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun usbFakeEject(root: StorageRoot) = runMutationAndReload(
        AppLocale.tr("Ejeção virtual enviada: ${root.label}", "Virtual eject sent: ${root.label}"),
    ) {
        repository.usbFakeEject(root.path)
    }

    fun usbFakeInsert(root: StorageRoot) = runMutationAndReload(
        AppLocale.tr("Inserção virtual enviada: ${root.label}", "Virtual insert sent: ${root.label}"),
    ) {
        repository.usbFakeInsert(root.path)
    }

    fun dismissInspection() {
        _uiState.update { it.copy(inspectionTitle = null, inspectionResult = null) }
    }

    fun abortFileCopy() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        viewModelScope.launch {
            try {
                repository.abortFileCopy()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                AppLocale.tr(
                                    "Solicitação para abortar cópia enviada.",
                                    "Copy abort request sent.",
                                ),
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível abortar a cópia.",
                                    "Could not abort copy.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun setSearchMode(mode: FileSearchMode) {
        searchJob?.cancel()
        _uiState.update { state ->
            state.copy(
                searchMode = mode,
                isSearchingRecursive = false,
                filteredEntries = if (mode == FileSearchMode.LOCAL) {
                    sortAndFilter(state.entries, state.searchQuery, state.sortOption)
                } else {
                    state.filteredEntries
                },
            )
        }
        if (mode != FileSearchMode.LOCAL && _uiState.value.searchQuery.isNotBlank()) {
            runDirectorySearch()
        }
    }

    fun setRecursiveSearch(enabled: Boolean) {
        setSearchMode(if (enabled) FileSearchMode.RECURSIVE else FileSearchMode.LOCAL)
    }

    fun runRecursiveSearch() = runDirectorySearch()

    fun runDirectorySearch() {
        val profile = _uiState.value.activeProfile ?: return
        val state = _uiState.value
        val dir = state.currentPath ?: return
        val query = state.searchQuery.trim()
        if (query.isEmpty()) {
            _snackbarMessages.tryEmit(AppLocale.tr("Digite um termo para buscar.", "Enter a search term."))
            return
        }
        val expectedKey = profile.connectionKey()
        val mode = if (state.searchMode == FileSearchMode.LOCAL) FileSearchMode.RECURSIVE else state.searchMode
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingRecursive = true, searchMode = mode, errorMessage = null) }
            try {
                val res = when (mode) {
                    FileSearchMode.SERVER_DIR -> repository.searchInDir(dir, query)
                    else -> repository.searchFilesRecursive(dir, query)
                }
                res
                    .onSuccess { hits ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { curr ->
                                curr.copy(
                                    isSearchingRecursive = false,
                                    filteredEntries = sortAndFilter(hits, "", curr.sortOption),
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(isSearchingRecursive = false) }
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível executar a busca no console.",
                                    "Could not run search on the console.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun createDefaultIsoFolders() {
        runMutationAndReload(
            AppLocale.tr(
                "Pastas padrão de jogos criadas no armazenamento.",
                "Default game folders created on storage.",
            ),
        ) {
            repository.createDefaultIsoFolders()
        }
    }

    fun ripDiscToHdd(dstDir: String = "/dev_hdd0/PS3ISO") {
        runMutation(
            AppLocale.tr(
                "Cópia da unidade óptica iniciada no console.",
                "Optical drive copy started on console.",
            ),
        ) {
            repository.ripDiscToHdd(dstDir)
        }
    }

    fun loadSprxFile(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.loadSprxFile(entry.path)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                msg.ifBlank {
                                    AppLocale.tr("Plugin carregado: ${entry.name}", "Plugin loaded: ${entry.name}")
                                },
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível carregar ${entry.name}.",
                                    "Could not load ${entry.name}.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun installPackageOrTheme(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.installPackage(entry.path)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                msg.ifBlank {
                                    AppLocale.tr("Instalação iniciada: ${entry.name}", "Installation started: ${entry.name}")
                                },
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível instalar ${entry.name}.",
                                    "Could not install ${entry.name}.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun fixMountedOrDirGame(entry: FileEntry) {
        val profile = _uiState.value.activeProfile ?: return
        val targetPath = if (entry.name.equals("PARAM.SFO", ignoreCase = true)) {
            entry.path.substringBeforeLast("/PS3_GAME/PARAM.SFO").ifBlank { entry.path }
        } else {
            entry.path
        }
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.fixMountedGame(targetPath)
                    .onSuccess { msg ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                msg.ifBlank {
                                    AppLocale.tr(
                                        "Compatibilidade ajustada em ${entry.name}.",
                                        "Compatibility fixed on ${entry.name}.",
                                    )
                                },
                            )
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível corrigir ${entry.name}.",
                                    "Could not fix ${entry.name}.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun openTextFile(path: String) {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        editorJob?.cancel()
        editorJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    editorPath = path,
                    editorOriginalContent = "",
                    editorContent = "",
                    editorLoadError = null,
                    isLoadingEditor = true,
                )
            }
            try {
                repository.readTextFile(path)
                    .onSuccess { content ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    editorOriginalContent = content,
                                    editorContent = content,
                                    editorLoadError = null,
                                    isLoadingEditor = false,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            val msg = err.message ?: AppLocale.tr(
                                "Não foi possível abrir o arquivo para edição.",
                                "Could not open file for editing.",
                            )
                            _uiState.update {
                                it.copy(
                                    editorLoadError = msg,
                                    isLoadingEditor = false,
                                )
                            }
                            _snackbarMessages.tryEmit(msg)
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun onEditorContentChange(content: String) {
        if (_uiState.value.editorLoadError != null) return
        _uiState.update { it.copy(editorContent = content) }
    }

    fun saveTextEditor() {
        val profile = _uiState.value.activeProfile ?: return
        val state = _uiState.value
        val path = state.editorPath ?: return
        if (state.editorLoadError != null || state.isLoadingEditor || state.isSavingEditor) return
        val expectedKey = profile.connectionKey()
        editorJob?.cancel()
        editorJob = viewModelScope.launch {
            _uiState.update { it.copy(isSavingEditor = true) }
            try {
                repository.saveTextFile(path, state.editorContent)
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update {
                                it.copy(
                                    editorOriginalContent = state.editorContent,
                                    isSavingEditor = false,
                                )
                            }
                            _snackbarMessages.tryEmit(
                                AppLocale.tr("Arquivo salvo com sucesso.", "File saved successfully."),
                            )
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _uiState.update { it.copy(isSavingEditor = false) }
                            _snackbarMessages.tryEmit(
                                err.message ?: AppLocale.tr(
                                    "Não foi possível salvar o arquivo.",
                                    "Could not save file.",
                                ),
                            )
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            }
        }
    }

    fun closeTextEditor() {
        editorJob?.cancel()
        editorJob = null
        _uiState.update {
            it.copy(
                editorPath = null,
                editorOriginalContent = "",
                editorContent = "",
                editorLoadError = null,
                isLoadingEditor = false,
                isSavingEditor = false,
            )
        }
    }

    fun startDownload(entry: FileEntry, treeUri: Uri, rememberDefault: Boolean = false) {
        val profile = _uiState.value.activeProfile ?: return
        if (rememberDefault) {
            viewModelScope.launch { consolePreferences.setDefaultDownloadTreeUri(treeUri.toString()) }
        }
        transferManager.startDownload(
            profile = profile,
            remotePath = entry.path,
            fileName = entry.name,
            expectedBytes = entry.sizeBytes,
            treeUri = treeUri,
        )
        _snackbarMessages.tryEmit(AppLocale.tr("Download iniciado: ${entry.name}", "Download started: ${entry.name}"))
    }

    fun startUpload(sourceUri: Uri) {
        val profile = _uiState.value.activeProfile ?: return
        val dir = _uiState.value.currentPath ?: return
        transferManager.startUpload(
            profile = profile,
            sourceFileUri = sourceUri,
            targetRemoteDir = dir,
        )
        _snackbarMessages.tryEmit(
            AppLocale.tr("Envio FTP adicionado à fila para $dir", "FTP upload queued for $dir"),
        )
    }

    fun cancelTransfer(id: String) = transferManager.cancelTransfer(id)

    fun retryTransfer(record: TransferRecord) {
        if (!transferManager.retryTransfer(record, _uiState.value.allConsoles)) {
            _snackbarMessages.tryEmit(
                AppLocale.tr(
                    "Não foi possível retomar esta transferência (console ou arquivo indisponível).",
                    "Could not resume this transfer (console or file unavailable).",
                ),
            )
        }
    }

    fun clearCompletedTransfers() = transferManager.clearCompletedHistory()

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(successMessage)
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Falha na operação.", "Operation failed."))
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    private fun runMutationAndReload(successMessage: String, block: suspend () -> Result<Unit>) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val expectedKey = profile.connectionKey()
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
                    .onSuccess {
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(successMessage)
                            refreshCurrent()
                        }
                    }
                    .onFailure { err ->
                        if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                            _snackbarMessages.tryEmit(err.message ?: AppLocale.tr("Falha na operação.", "Operation failed."))
                        }
                    }
            } catch (c: CancellationException) {
                throw c
            } finally {
                if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                    _uiState.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    private fun sortAndFilter(
        entries: List<FileEntry>,
        query: String,
        sort: FileSortOption,
    ): List<FileEntry> {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) entries else {
            entries.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
        val comparator = when (sort) {
            FileSortOption.NAME -> compareBy<FileEntry> { !it.isDirectory }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            FileSortOption.SIZE -> compareBy<FileEntry> { !it.isDirectory }
                .thenByDescending { it.sizeBytes ?: -1L }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            FileSortOption.DATE -> compareBy<FileEntry> { !it.isDirectory }
                .thenByDescending { it.modifiedEpochMs ?: -1L }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        }
        return filtered.sortedWith(comparator)
    }

    class Factory(
        private val repository: WebmanRepository,
        private val consolePreferences: ConsolePreferences,
        private val transferManager: TransferManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FilesViewModel(repository, consolePreferences, transferManager) as T
    }
}
