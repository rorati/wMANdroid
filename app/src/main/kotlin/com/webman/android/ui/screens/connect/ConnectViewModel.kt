package com.webman.android.ui.screens.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.Ps3Profile
import com.webman.android.model.WebmanEdition
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

sealed interface ConnectTestResult {
    data class Success(val message: String) : ConnectTestResult
    data class Error(val message: String) : ConnectTestResult
}

data class ConnectUiState(
    val host: String = "",
    val name: String = "",
    val portText: String = Ps3Profile.DEFAULT_PORT.toString(),
    val adminPassword: String = "",
    val showAdvanced: Boolean = false,
    val isEditing: Boolean = false,
    val hostError: String? = null,
    val portError: String? = null,
    val isTesting: Boolean = false,
    val testingStatus: String = "",
    val testResult: ConnectTestResult? = null,
)

class ConnectViewModel(
    private val repository: WebmanRepository,
    private val consolePreferences: ConsolePreferences,
    private val editingProfile: Ps3Profile? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        if (editingProfile != null) {
            ConnectUiState(
                host = editingProfile.host,
                name = editingProfile.name,
                portText = editingProfile.port.toString(),
                adminPassword = editingProfile.adminPassword,
                showAdvanced = editingProfile.port != Ps3Profile.DEFAULT_PORT ||
                    editingProfile.adminPassword.isNotBlank(),
                isEditing = true,
            )
        } else {
            ConnectUiState()
        },
    )
    val uiState: StateFlow<ConnectUiState> = _uiState.asStateFlow()

    private val _connectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val connectedEvents: SharedFlow<Unit> = _connectedEvents.asSharedFlow()

    fun onHostChange(value: String) {
        _uiState.update {
            it.copy(
                host = value,
                hostError = null,
                testResult = null,
            )
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value) }
    }

    fun onPortChange(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(5)
        _uiState.update {
            it.copy(
                portText = digitsOnly,
                portError = null,
                testResult = null,
            )
        }
    }

    fun onAdminPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                adminPassword = value.take(20),
                testResult = null,
            )
        }
    }

    fun onToggleAdvanced() {
        _uiState.update { it.copy(showAdvanced = !it.showAdvanced) }
    }

    fun testAndConnect() {
        if (_uiState.value.isTesting) return
        val userEnteredBlankName = _uiState.value.name.isBlank()
        val initialProfile = buildValidatedProfile() ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTesting = true,
                    testingStatus = AppLocale.tr("Conectando ao console...", "Connecting to console..."),
                    testResult = null,
                )
            }

            val pingResult = repository.ping(initialProfile)
            if (pingResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        testingStatus = "",
                        testResult = ConnectTestResult.Error(
                            friendlyConnectionError(pingResult.exceptionOrNull()),
                        ),
                    )
                }
                return@launch
            }

            val resolvedProfile = if (userEnteredBlankName) {
                _uiState.update { it.copy(testingStatus = AppLocale.tr("Lendo nome do dispositivo...", "Reading device name...")) }
                val deviceName = repository.getDeviceName(initialProfile)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val finalName = deviceName ?: defaultNameForHost(initialProfile.host)
                initialProfile.copy(name = finalName)
            } else {
                initialProfile
            }

            val wasAlreadyOnlineSameConsole = repository.connectionState.value is ConnectionState.Online &&
                repository.activeProfile.value?.connectionKey() == resolvedProfile.connectionKey()
            _uiState.update { it.copy(testingStatus = AppLocale.tr("Carregando status do console...", "Loading console status...")) }
            consolePreferences.upsertConsole(resolvedProfile)
            consolePreferences.setActiveConsole(resolvedProfile.id)
            repository.setActiveProfile(resolvedProfile)
            val status = repository.getStatus(resolvedProfile, includeMetrics = true).getOrNull()
            if (wasAlreadyOnlineSameConsole &&
                status != null &&
                status.webmanEdition != WebmanEdition.LITE
            ) {
                val notifyEnabled = runCatching {
                    consolePreferences.preferences.first().notifyConsoleOnConnect
                }.getOrDefault(true)
                if (notifyEnabled) {
                    viewModelScope.launch {
                        repository.sendConnectNotification(resolvedProfile)
                    }
                }
            }

            val versionText = status?.webmanVersion?.takeIf { it.isNotBlank() } ?: "webMAN MOD"
            val tempSuffix = status?.cpuTempC?.let { " • CPU ${it}°C" } ?: ""
            _uiState.update {
                it.copy(
                    name = resolvedProfile.name,
                    isTesting = false,
                    testingStatus = "",
                    testResult = ConnectTestResult.Success(
                        AppLocale.tr("Conectado a ${resolvedProfile.name}! $versionText$tempSuffix", "Connected to ${resolvedProfile.name}! $versionText$tempSuffix"),
                    ),
                )
            }

            delay(650L)
            _connectedEvents.tryEmit(Unit)
        }
    }

    fun saveWithoutTesting() {
        if (_uiState.value.isTesting) return
        val profile = buildValidatedProfile() ?: return
        viewModelScope.launch {
            consolePreferences.upsertConsole(profile)
            consolePreferences.setActiveConsole(profile.id)
            repository.setActiveProfile(profile)
            _connectedEvents.tryEmit(Unit)
        }
    }

    private fun buildValidatedProfile(): Ps3Profile? {
        val state = _uiState.value
        val cleanedHost = sanitizeHost(state.host)
        val port = if (state.portText.isBlank()) {
            Ps3Profile.DEFAULT_PORT
        } else {
            state.portText.toIntOrNull()
        }

        val hostError = when {
            cleanedHost.isBlank() -> AppLocale.tr("Informe o endereço IP do console (ex.: 192.168.1.100).", "Enter the console IP address (e.g., 192.168.1.100).")
            cleanedHost.contains(" ") -> AppLocale.tr("O endereço IP não pode conter espaços.", "IP address cannot contain spaces.")
            else -> null
        }
        val portError = if (port == null || port !in 1..65535) {
            AppLocale.tr("Informe uma porta válida entre 1 e 65535.", "Enter a valid port between 1 and 65535.")
        } else {
            null
        }

        if (hostError != null || portError != null) {
            _uiState.update { it.copy(hostError = hostError, portError = portError) }
            return null
        }

        return Ps3Profile(
            id = editingProfile?.id ?: UUID.randomUUID().toString(),
            name = state.name.trim().ifBlank { defaultNameForHost(cleanedHost) },
            host = cleanedHost,
            port = port ?: Ps3Profile.DEFAULT_PORT,
            adminPassword = state.adminPassword.trim(),
            isActive = true,
        )
    }

    private fun defaultNameForHost(host: String): String {
        val lastSegment = host.substringAfterLast('.').trim()
        return if (host.contains('.') && lastSegment.isNotBlank()) {
            AppLocale.tr("Console ($lastSegment)", "Console ($lastSegment)")
        } else {
            AppLocale.tr("Meu Console", "My Console")
        }
    }

    private fun sanitizeHost(raw: String): String {
        return raw.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
    }

    private fun friendlyConnectionError(error: Throwable?): String {
        return when (error) {
            is SocketTimeoutException ->
                AppLocale.tr("Tempo esgotado. Verifique se o console está ligado, na mesma rede Wi-Fi e se o IP está correto.", "Timeout. Check if the console is on, on the same Wi-Fi network, and if the IP is correct.")
            is UnknownHostException ->
                AppLocale.tr("Endereço não encontrado. Confira se digitou o IP do console corretamente.", "Address not found. Check if you entered the console IP correctly.")
            is IOException ->
                AppLocale.tr("Não foi possível alcançar o console. Confira se ele está ligado na mesma rede Wi-Fi e com o webMAN MOD ativo.", "Could not reach the console. Check if it's on the same Wi-Fi network with webMAN MOD active.")
            else ->
                error?.message?.takeIf { it.isNotBlank() }
                    ?: AppLocale.tr("Não foi possível conectar ao console. Verifique o IP e a rede Wi-Fi.", "Could not connect to the console. Check the IP and Wi-Fi network.")
        }
    }

    companion object {
        fun Factory(
            repository: WebmanRepository,
            consolePreferences: ConsolePreferences,
            editingProfile: Ps3Profile? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ConnectViewModel(
                    repository = repository,
                    consolePreferences = consolePreferences,
                    editingProfile = editingProfile,
                ) as T
            }
        }
    }
}
