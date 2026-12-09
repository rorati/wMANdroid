package com.webman.android.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.network.WebmanException
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.Ps3Profile
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormField
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.SystemStatus
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.WebmanEdition
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThermalSample(
    val cpuTempC: Int,
    val rsxTempC: Int,
    val fanPercent: Int,
)

data class WebmanSettingsUiState(
    val activeProfile: Ps3Profile? = null,
    val status: SystemStatus? = null,
    val originalForm: SetupFormState? = null,
    val editedForm: SetupFormState? = null,
    val ignoreListDraft: String = "",
    val ignoreListDirty: Boolean = false,
    val customComboDraft: String = "",
    val customComboDirty: Boolean = false,
    val isOnline: Boolean = false,
    val isAdminError: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isLoadingChart: Boolean = false,
    val settingsError: String? = null,
    val validationError: String? = null,
    val lastSaveImpact: SetupSaveImpact? = null,
    val showSensitiveIds: Boolean = false,
    val showPassword: Boolean = false,
    val thermalSamples: List<ThermalSample> = emptyList(),
    val thermalChartPoints: List<ThermalChartPoint> = emptyList(),
) {
    val changedFieldCount: Int
        get() {
            val orig = originalForm?.fields ?: return 0
            val edit = editedForm?.fields ?: return 0
            val origByKey = orig.associateBy { "${it.kind}:${it.name.lowercase()}" }
            var count = edit.count { f ->
                val prev = origByKey["${f.kind}:${f.name.lowercase()}"]
                prev == null || prev.checked != f.checked || prev.value != f.value
            }
            if (ignoreListDirty) count++
            if (customComboDirty && edit.none { it.name.equals("ccbo", ignoreCase = true) }) count++
            return count
        }

    val hasFormEdits: Boolean
        get() = originalForm != null && editedForm != null && originalForm.fields != editedForm.fields

    val hasAnyUnsavedChanges: Boolean
        get() = hasFormEdits || ignoreListDirty || customComboDirty

    val displayVersion: String?
        get() = editedForm?.version?.takeIf { it.isNotBlank() } ?: status?.webmanVersion

    val displayEdition: WebmanEdition
        get() = editedForm?.edition?.takeIf { it != WebmanEdition.UNKNOWN }
            ?: status?.webmanEdition
            ?: WebmanEdition.UNKNOWN
}

class WebmanSettingsViewModel(
    private val repository: WebmanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WebmanSettingsUiState(activeProfile = repository.activeProfile.value),
    )
    val uiState: StateFlow<WebmanSettingsUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var hasRequestedInitialLoad = false
    private var hasRequestedLoadThisVisit = false
    private var refreshJob: Job? = null
    private var chartJob: Job? = null

    @Volatile
    private var lastSelfOnlineState: ConnectionState? = null

    init {
        viewModelScope.launch {
            var lastKey: String? = repository.activeProfile.value?.connectionKey()
            repository.activeProfile.collect { profile ->
                val newKey = profile?.connectionKey()
                val changed = lastKey != newKey
                lastKey = newKey
                if (changed) {
                    hasRequestedInitialLoad = false
                    hasRequestedLoadThisVisit = false
                    lastSelfOnlineState = null
                    refreshJob?.cancel()
                    chartJob?.cancel()
                }
                _uiState.update { state ->
                    if (changed || profile == null) {
                        WebmanSettingsUiState(activeProfile = profile)
                    } else {
                        state.copy(activeProfile = profile)
                    }
                }
            }
        }

        viewModelScope.launch {
            var wasOnline = repository.connectionState.value is ConnectionState.Online
            repository.connectionState.collect { conn ->
                val nowOnline = conn is ConnectionState.Online
                val isSelfTriggered = conn === lastSelfOnlineState
                if (isSelfTriggered) {
                    lastSelfOnlineState = null
                } else {
                    when (conn) {
                        is ConnectionState.Online -> {
                            if (!wasOnline && hasRequestedInitialLoad && refreshJob?.isActive != true &&
                                _uiState.value.activeProfile != null && !_uiState.value.hasAnyUnsavedChanges
                            ) {
                                refresh()
                            } else {
                                _uiState.update { it.copy(status = conn.status, isOnline = true) }
                            }
                        }
                        is ConnectionState.Offline -> {
                            if (refreshJob?.isActive != true) {
                                _uiState.update {
                                    it.copy(
                                        isOnline = false,
                                        isLoading = false,
                                        settingsError = AppLocale.tr("Console offline ou inacessível", "Console offline or unreachable"),
                                    )
                                }
                            }
                        }
                        is ConnectionState.Disconnected -> {
                            _uiState.update { it.copy(isOnline = false, isLoading = false, status = null) }
                        }
                        is ConnectionState.Connecting -> Unit
                    }
                }
                wasOnline = nowOnline
            }
        }
    }

    fun ensureLoaded() {
        val state = _uiState.value
        if (state.activeProfile == null || state.editedForm != null || hasRequestedLoadThisVisit) return
        hasRequestedLoadThisVisit = true
        if (refreshJob?.isActive != true) refresh()
    }

    fun onScreenLeft() {
        hasRequestedLoadThisVisit = false
        hideSensitiveFields()
    }

    fun refresh() {
        val profile = _uiState.value.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        hasRequestedInitialLoad = true
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            _uiState.update {
                it.copy(isLoading = true, settingsError = null, isAdminError = false, validationError = null)
            }
            val statusResult = repository.getStatus(profile, includeMetrics = false)
            if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
            if (statusResult.isFailure) {
                val error = statusResult.exceptionOrNull()
                _uiState.update { state ->
                    state.copy(
                        status = null,
                        isOnline = false,
                        isAdminError = false,
                        isLoading = false,
                        settingsError = safeMsg(
                            error,
                            state.editedForm,
                            AppLocale.tr("Console offline ou inacessível", "Console offline or unreachable"),
                        ),
                    )
                }
                return@launch
            }

            val st = statusResult.getOrNull()
            if (repository.connectionState.value is ConnectionState.Online) {
                lastSelfOnlineState = repository.connectionState.value
            }
            val fullSetup = repository.getFullSetupForm()
            if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@launch
            val mainErr = fullSetup.exceptionOrNull()
            val loadedForm = fullSetup.getOrNull()

            _uiState.update { state ->
                val nextSamples = appendSample(state.thermalSamples, st)
                val syncedCombo = loadedForm?.customComboContent
                    ?: loadedForm?.fields?.firstOrNull { it.name.equals("ccbo", true) }?.value
                    ?: state.customComboDraft
                state.copy(
                    status = st,
                    originalForm = loadedForm ?: state.originalForm,
                    editedForm = loadedForm ?: state.editedForm,
                    ignoreListDraft = loadedForm?.ignoreListContent ?: state.ignoreListDraft,
                    ignoreListDirty = false,
                    customComboDraft = syncedCombo,
                    customComboDirty = false,
                    isOnline = true,
                    isLoading = false,
                    settingsError = if (loadedForm == null) mainErr?.let { safeMsg(it, state.editedForm) } else null,
                    isAdminError = mainErr is WebmanException.AdminRequired,
                    thermalSamples = nextSamples,
                )
            }
            if (loadedForm?.hasChartLink == true) {
                loadThermalChart()
            }
        }
        refreshJob?.start()
    }

    fun loadThermalChart() {
        val expectedKey = _uiState.value.activeProfile?.connectionKey() ?: return
        chartJob?.cancel()
        chartJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingChart = true) }
            repository.getThermalChart()
                .onSuccess { points ->
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(thermalChartPoints = points, isLoadingChart = false) }
                    }
                }
                .onFailure {
                    if (_uiState.value.activeProfile?.connectionKey() == expectedKey) {
                        _uiState.update { it.copy(isLoadingChart = false) }
                    }
                }
        }
    }

    fun updateFieldChecked(name: String, checked: Boolean) {
        updateEditedField(name, SetupFieldKind.CHECKBOX) { it.copy(checked = checked) }
        val lower = name.lowercase()
        if (lower == "fc") {
            val currentTemp = _uiState.value.editedForm?.fields
                ?.firstOrNull { it.name.equals("temp", ignoreCase = true) }?.value
            if (!checked && currentTemp != "2") {
                updateEditedField("temp", SetupFieldKind.RADIO) { it.copy(value = "2") }
            } else if (checked && currentTemp == "2") {
                updateEditedField("temp", SetupFieldKind.RADIO) { it.copy(value = "0") }
            }
        } else if (lower == "nc") {
            val currentIc = _uiState.value.editedForm?.fields
                ?.firstOrNull { it.name.equals("ic", ignoreCase = true) }?.value
            if (checked) {
                updateEditedField("ic", SetupFieldKind.SELECT) { it.copy(value = "1") }
            } else if (currentIc == "1") {
                updateEditedField("ic", SetupFieldKind.SELECT) { it.copy(value = "0") }
            }
        }
    }

    fun updateFieldValue(name: String, kind: SetupFieldKind, value: String) {
        updateEditedField(name, kind) { it.copy(value = value) }
        val lower = name.lowercase()
        if (lower == "temp" && kind == SetupFieldKind.RADIO) {
            when (value) {
                "0", "1", "3" -> updateEditedField("fc", SetupFieldKind.CHECKBOX) { it.copy(checked = true) }
                "2" -> updateEditedField("fc", SetupFieldKind.CHECKBOX) { it.copy(checked = false) }
            }
        } else if (lower == "ic" && kind == SetupFieldKind.SELECT) {
            updateEditedField("nc", SetupFieldKind.CHECKBOX) { it.copy(checked = value == "1") }
        } else if (lower == "ccbo") {
            val origCombo = _uiState.value.originalForm?.customComboContent
                ?: _uiState.value.originalForm?.fields?.firstOrNull { it.name.equals("ccbo", true) }?.value
                ?: ""
            _uiState.update { it.copy(customComboDraft = value, customComboDirty = value != origCombo) }
        }
    }

    fun disableAllPadShortcuts() {
        val comboNames = setOf(
            "vs", "gm", "fps", "adm", "pfs", "pss", "ppv", "pnx", "umt", "pgd", "pxr", "vrc",
            "pid", "puw", "psd", "prs", "psv", "pdf", "pf1", "pf2", "psc", "dsc", "kcc",
            "pn0", "pn1", "pdc", "pr0", "pr1", "pr2", "p2c", "p2s", "pkg", "hom", "pld", "xp",
        )
        _uiState.update { state ->
            val currentForm = state.editedForm ?: return@update state
            val updatedFields = currentForm.fields.map { f ->
                if (f.kind == SetupFieldKind.CHECKBOX && f.name.lowercase() in comboNames) {
                    f.copy(checked = false)
                } else {
                    f
                }
            }
            state.copy(
                editedForm = currentForm.copy(fields = updatedFields),
                validationError = SetupFormParser.validate(updatedFields),
                lastSaveImpact = null,
            )
        }
        _snackbarMessages.tryEmit(AppLocale.tr("Atalhos do controle desmarcados (toque em Salvar para aplicar).", "Controller shortcuts cleared. Tap Save to apply."))
    }

    fun fillHardwareIdps() {
        val form = _uiState.value.editedForm ?: return
        val p1 = form.hardwareIdpsPart1 ?: return
        val p2 = form.hardwareIdpsPart2 ?: return
        updateEditedField("vID1", SetupFieldKind.TEXT) { it.copy(value = p1) }
        updateEditedField("vID2", SetupFieldKind.TEXT) { it.copy(value = p2) }
        _snackbarMessages.tryEmit(AppLocale.tr("IDPS real do console preenchido no formulário.", "The console's hardware IDPS was inserted into the form."))
    }

    fun fillHardwarePsid() {
        val form = _uiState.value.editedForm ?: return
        val p1 = form.hardwarePsidPart1 ?: return
        val p2 = form.hardwarePsidPart2 ?: return
        updateEditedField("vPS1", SetupFieldKind.TEXT) { it.copy(value = p1) }
        updateEditedField("vPS2", SetupFieldKind.TEXT) { it.copy(value = p2) }
        _snackbarMessages.tryEmit(AppLocale.tr("PSID real do console preenchido no formulário.", "The console's hardware PSID was inserted into the form."))
    }

    fun restoreDefaultClocks() {
        for (name in listOf("gc", "gv", "g1", "g2")) {
            updateEditedField(name, SetupFieldKind.SELECT) { field ->
                val defaultValue = field.options.firstOrNull { it.value.toIntOrNull() == 0 }?.value ?: "0000"
                field.copy(value = defaultValue)
            }
        }
        _snackbarMessages.tryEmit(AppLocale.tr("Clocks restaurados para o padrão (toque em Salvar para aplicar).", "Default clock speeds restored. Tap Save to apply."))
    }

    fun updateIgnoreListDraft(text: String) {
        val orig = _uiState.value.originalForm?.ignoreListContent ?: ""
        _uiState.update { it.copy(ignoreListDraft = text, ignoreListDirty = text != orig) }
    }

    fun updateCustomComboDraft(text: String) {
        val orig = _uiState.value.originalForm?.customComboContent
            ?: _uiState.value.originalForm?.fields?.firstOrNull { it.name.equals("ccbo", true) }?.value
            ?: ""
        _uiState.update { it.copy(customComboDraft = text, customComboDirty = text != orig) }
        updateEditedField("ccbo", SetupFieldKind.TEXT) { it.copy(value = text) }
    }

    fun applyCustomComboPreset(preset: String) {
        updateCustomComboDraft(preset)
    }

    fun toggleShowSensitiveIds() {
        _uiState.update { it.copy(showSensitiveIds = !it.showSensitiveIds) }
    }

    fun toggleShowPassword() {
        _uiState.update { it.copy(showPassword = !it.showPassword) }
    }

    fun hideSensitiveFields() {
        _uiState.update { it.copy(showSensitiveIds = false, showPassword = false) }
    }

    fun dismissSaveImpact() {
        _uiState.update { it.copy(lastSaveImpact = null) }
    }

    fun discardFormEdits() {
        _uiState.update { state ->
            state.copy(
                editedForm = state.originalForm,
                ignoreListDraft = state.originalForm?.ignoreListContent ?: "",
                ignoreListDirty = false,
                customComboDraft = state.originalForm?.customComboContent
                    ?: state.originalForm?.fields?.firstOrNull { it.name.equals("ccbo", true) }?.value
                    ?: "",
                customComboDirty = false,
                validationError = null,
            )
        }
    }

    fun saveFullSetup() {
        val state = _uiState.value
        val expectedKey = state.activeProfile?.connectionKey() ?: return
        val original = state.originalForm ?: return
        val edited = state.editedForm ?: return
        if (state.isSaving) return

        val validationErr = SetupFormParser.validate(edited.fields)
        if (validationErr != null) {
            _uiState.update { it.copy(validationError = validationErr) }
            _snackbarMessages.tryEmit(validationErr)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null, lastSaveImpact = null) }
            repository.saveFullSetupForm(original, edited)
                .onSuccess { (reloaded, impact) ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    val syncedCombo = reloaded.customComboContent
                        ?: reloaded.fields.firstOrNull { it.name.equals("ccbo", true) }?.value
                        ?: state.customComboDraft
                    _uiState.update {
                        it.copy(
                            originalForm = reloaded,
                            editedForm = reloaded,
                            customComboDraft = syncedCombo,
                            customComboDirty = false,
                            isSaving = false,
                            lastSaveImpact = impact,
                            settingsError = null,
                        )
                    }
                    val msg = when (impact) {
                        SetupSaveImpact.IMMEDIATE -> AppLocale.tr("Configurações salvas no webMAN MOD.", "Settings saved to webMAN MOD.")
                        SetupSaveImpact.RELOAD_XMB_OR_REFRESH -> AppLocale.tr("Salvo! Recarregue o XMB ou atualize os jogos para aplicar.", "Settings saved. Reload the XMB or refresh the game list to apply them.")
                        SetupSaveImpact.REBOOT_REQUIRED -> AppLocale.tr("Salvo! Reinicie o console para aplicar todas as alterações.", "Settings saved. Restart the console to apply all changes.")
                    }
                    _snackbarMessages.tryEmit(msg)
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    val safe = safeMsg(err, edited)
                    _uiState.update { it.copy(isSaving = false, settingsError = safe) }
                    _snackbarMessages.tryEmit(safe)
                }
        }
    }

    fun saveIgnoreList() {
        val state = _uiState.value
        val expectedKey = state.activeProfile?.connectionKey() ?: return
        if (state.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.saveIgnoreList(state.ignoreListDraft)
                .onSuccess {
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { cur ->
                        cur.copy(
                            isSaving = false,
                            ignoreListDirty = false,
                            originalForm = cur.originalForm?.copy(ignoreListContent = state.ignoreListDraft),
                        )
                    }
                    _snackbarMessages.tryEmit(AppLocale.tr("Lista de exclusão (wm_ignore.txt) salva no console.", "Exclusion list (wm_ignore.txt) saved to the console."))
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(safeMsg(err, _uiState.value.editedForm, AppLocale.tr("Não foi possível salvar a lista de exclusão.", "Could not save the exclusion list.")))
                }
        }
    }

    fun saveCustomCombo() {
        val state = _uiState.value
        val expectedKey = state.activeProfile?.connectionKey() ?: return
        if (state.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.saveCustomCombo(state.customComboDraft)
                .onSuccess {
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { cur ->
                        val syncOrig = cur.originalForm?.copy(
                            customComboContent = state.customComboDraft,
                            fields = cur.originalForm.fields.map { f ->
                                if (f.name.equals("ccbo", true)) f.copy(value = state.customComboDraft) else f
                            },
                        )
                        cur.copy(
                            isSaving = false,
                            customComboDirty = false,
                            originalForm = syncOrig,
                        )
                    }
                    _snackbarMessages.tryEmit(AppLocale.tr("Comando personalizado (wm_custom_r2_square) salvo no console.", "Custom shortcut command saved to the console."))
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(safeMsg(err, _uiState.value.editedForm, AppLocale.tr("Não foi possível salvar o combo personalizado.", "Could not save the custom shortcut.")))
                }
        }
    }

    fun resetWebmanConfig() = runMaintenance(AppLocale.tr("Configurações do webMAN MOD redefinidas para o padrão.", "Default webMAN MOD settings restored."), reloadAfter = true) {
        repository.resetWebmanConfig()
    }

    fun resetWebmanConfigAndCache() = runMaintenance(AppLocale.tr("Configurações e cache temporário redefinidos no console.", "Settings and temporary cache reset on the console."), reloadAfter = true) {
        repository.resetWebmanConfigAndCache()
    }

    fun clearWmtmpCache() = runMaintenance(AppLocale.tr("Cache temporário (wmtmp) limpo no console.", "Temporary cache (wmtmp) cleared on the console."), reloadAfter = false) {
        repository.clearWmtmpCache()
    }

    fun clearHistory() = runMaintenance(AppLocale.tr("Histórico de jogos limpo no console.", "Game history cleared on the console."), reloadAfter = false) {
        repository.clearHistory()
    }

    fun rebuildDatabase() = runMaintenance(AppLocale.tr("Reconstrução do banco de dados iniciada. O console será reiniciado.", "Database rebuild started. The console will restart."), reloadAfter = false) {
        repository.rebuildDatabase()
    }

    fun enterRecoveryMode() = runMaintenance(AppLocale.tr("Modo Recovery agendado. O console será reiniciado.", "The console will restart in Recovery Mode."), reloadAfter = false) {
        repository.enterRecoveryMode()
    }

    fun toggleNoBdPatch() {
        val expectedKey = _uiState.value.activeProfile?.connectionKey() ?: return
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.toggleNoBdPatch()
                .onSuccess { result ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { it.copy(isSaving = false) }
                    val enabled = AppLocale.tr("Patch noBD ativado.", "noBD patch enabled.")
                    val disabled = AppLocale.tr("Patch noBD desativado.", "noBD patch disabled.")
                    val message = when (result) {
                        enabled, disabled -> result
                        else -> AppLocale.tr("Estado do patch noBD alternado.", "noBD patch state toggled.")
                    }
                    _snackbarMessages.tryEmit(message)
                    if (!_uiState.value.hasAnyUnsavedChanges) refresh()
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(safeMsg(err, _uiState.value.editedForm, AppLocale.tr("Patch noBD indisponível neste console.", "The noBD patch is unavailable on this console.")))
                }
        }
    }

    private fun runMaintenance(
        successMessage: String,
        reloadAfter: Boolean,
        block: suspend () -> Result<Unit>,
    ) {
        val expectedKey = _uiState.value.activeProfile?.connectionKey() ?: return
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            block()
                .onSuccess {
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(successMessage)
                    if (reloadAfter) refresh()
                }
                .onFailure { err ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(safeMsg(err, _uiState.value.editedForm, AppLocale.tr("Não foi possível executar a ação.", "Could not complete the action.")))
                }
        }
    }

    fun enableAdminMode() {
        val state = _uiState.value
        val profile = state.activeProfile ?: return
        val expectedKey = profile.connectionKey()
        if (state.isSaving || !state.isAdminError) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repository.enableAdmin(profile)
                .onSuccess {
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onSuccess
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(AppLocale.tr("Modo Admin ativado", "Admin mode enabled"))
                    refresh()
                }
                .onFailure { error ->
                    if (_uiState.value.activeProfile?.connectionKey() != expectedKey) return@onFailure
                    _uiState.update { it.copy(isSaving = false) }
                    _snackbarMessages.tryEmit(safeMsg(error, _uiState.value.editedForm, AppLocale.tr("Não foi possível ativar o modo Admin", "Could not enable Admin mode")))
                }
        }
    }

    fun reloadXmb() = runMaintenance(AppLocale.tr("Comando para recarregar XMB enviado.", "XMB reload command sent."), reloadAfter = false) {
        repository.reloadXmb()
    }

    fun refreshGamesNow() = runMaintenance(AppLocale.tr("Atualização da lista de jogos enviada ao console.", "Game list refresh requested on the console."), reloadAfter = false) {
        repository.refreshGames(reloadXmb = false)
    }

    fun restartConsole() = runMaintenance(AppLocale.tr("Reinicialização solicitada ao console.", "Console restart requested."), reloadAfter = false) {
        repository.restart()
    }

    private fun updateEditedField(
        name: String,
        kind: SetupFieldKind,
        transform: (SetupFormField) -> SetupFormField,
    ) {
        _uiState.update { state ->
            val currentForm = state.editedForm ?: return@update state
            val updatedFields = currentForm.fields.map { f ->
                if (f.name.equals(name, ignoreCase = true) && f.kind == kind) transform(f) else f
            }
            state.copy(
                editedForm = currentForm.copy(fields = updatedFields),
                validationError = SetupFormParser.validate(updatedFields),
                lastSaveImpact = null,
            )
        }
    }

    private fun appendSample(existing: List<ThermalSample>, status: SystemStatus?): List<ThermalSample> {
        val cpu = status?.cpuTempC ?: return existing
        val rsx = status.rsxTempC ?: return existing
        val fan = status.fanSpeedPercent ?: 0
        return (existing + ThermalSample(cpu, rsx, fan)).takeLast(30)
    }

    private fun safeMsg(
        err: Throwable?,
        form: SetupFormState?,
        fallback: String = AppLocale.tr("Não foi possível processar a solicitação.", "Could not complete the request."),
    ): String {
        val raw = (err as? WebmanException)?.message?.takeIf { it.isNotBlank() } ?: fallback
        val adminPassword = _uiState.value.activeProfile?.adminPassword.orEmpty()
        val sanitized = SetupFormParser.sanitizeForLog(
            raw,
            form?.fields.orEmpty(),
            listOfNotNull(
                form?.hardwareIdpsPart1,
                form?.hardwareIdpsPart2,
                form?.hardwarePsidPart1,
                form?.hardwarePsidPart2,
            ),
        )
        val redacted = if (adminPassword.isNotEmpty()) sanitized.replace(adminPassword, "********") else sanitized
        return SetupFormParser.sanitizeServerText(redacted, localized = true)
    }

    class Factory(private val repository: WebmanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = WebmanSettingsViewModel(repository) as T
    }
}
