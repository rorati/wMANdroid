package com.webman.android.data.session

import android.os.SystemClock
import com.webman.android.model.ConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decisão retornada após avaliar o tempo contínuo sem conexão com o console.
 */
enum class AutoCloseDecision {
    NONE,
    SHOW_WORK_WARNING,
    CLOSE_APP,
}

/**
 * Controla a contagem contínua de desconexão (`SystemClock.elapsedRealtime`) independente de a
 * interface estar visível ou em segundo plano, garantindo o fechamento automático após 3 minutos
 * sem conexão quando não houver transferência ou operação de pacotes pendente.
 */
class OfflineAutoCloseController(
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
) {

    private val lock = Any()
    private val _pendingWorkWarning = MutableStateFlow(false)
    val pendingWorkWarning: StateFlow<Boolean> = _pendingWorkWarning.asStateFlow()

    private var activeConsoleKey: String? = null
    private var lastConnectionState: ConnectionState = ConnectionState.Disconnected
    private var isSuppressed: Boolean = false
    private var offlineSinceElapsedMs: Long? = null
    private var hasActiveBackgroundWork: Boolean = false

    val isCountingDown: Boolean
        get() = synchronized(lock) {
            offlineSinceElapsedMs != null && !isSuppressed && activeConsoleKey != null
        }

    fun updateContext(
        consoleKey: String?,
        connectionState: ConnectionState,
        hasActiveBackgroundWork: Boolean,
    ): AutoCloseDecision = synchronized(lock) {
        if (consoleKey != activeConsoleKey) {
            activeConsoleKey = consoleKey
            offlineSinceElapsedMs = null
            _pendingWorkWarning.value = false
        }
        lastConnectionState = connectionState
        this.hasActiveBackgroundWork = hasActiveBackgroundWork

        if (consoleKey == null || isSuppressed || connectionState is ConnectionState.Online) {
            offlineSinceElapsedMs = null
            _pendingWorkWarning.value = false
            return@synchronized AutoCloseDecision.NONE
        }

        when (connectionState) {
            is ConnectionState.Connecting -> AutoCloseDecision.NONE
            is ConnectionState.Offline, is ConnectionState.Disconnected -> {
                if (offlineSinceElapsedMs == null) {
                    offlineSinceElapsedMs = elapsedRealtimeMs()
                }
                evaluateLocked()
            }
            is ConnectionState.Online -> AutoCloseDecision.NONE
        }
    }

    fun setSuppressed(suppressed: Boolean): AutoCloseDecision = synchronized(lock) {
        if (isSuppressed == suppressed) {
            return@synchronized if (suppressed) AutoCloseDecision.NONE else evaluateLocked()
        }
        isSuppressed = suppressed
        if (suppressed) {
            offlineSinceElapsedMs = null
            _pendingWorkWarning.value = false
            return@synchronized AutoCloseDecision.NONE
        }
        val state = lastConnectionState
        if (activeConsoleKey != null && (state is ConnectionState.Offline || state is ConnectionState.Disconnected)) {
            if (offlineSinceElapsedMs == null) {
                offlineSinceElapsedMs = elapsedRealtimeMs()
            }
            evaluateLocked()
        } else {
            AutoCloseDecision.NONE
        }
    }

    fun evaluateNow(): AutoCloseDecision = synchronized(lock) {
        evaluateLocked()
    }

    fun postponeAfterWorkWarning() {
        synchronized(lock) {
            _pendingWorkWarning.value = false
            val state = lastConnectionState
            offlineSinceElapsedMs = if (
                activeConsoleKey != null &&
                !isSuppressed &&
                (state is ConnectionState.Offline || state is ConnectionState.Disconnected)
            ) {
                elapsedRealtimeMs()
            } else {
                null
            }
        }
    }

    fun resetForNewUiSession() {
        synchronized(lock) {
            offlineSinceElapsedMs = null
            _pendingWorkWarning.value = false
        }
    }

    private fun evaluateLocked(): AutoCloseDecision {
        if (isSuppressed || activeConsoleKey == null) {
            return AutoCloseDecision.NONE
        }
        val state = lastConnectionState
        if (state !is ConnectionState.Offline && state !is ConnectionState.Disconnected) {
            return AutoCloseDecision.NONE
        }
        val since = offlineSinceElapsedMs ?: return AutoCloseDecision.NONE
        val elapsed = elapsedRealtimeMs() - since
        if (elapsed < timeoutMs) {
            return AutoCloseDecision.NONE
        }
        return if (hasActiveBackgroundWork) {
            if (_pendingWorkWarning.value) {
                AutoCloseDecision.NONE
            } else {
                _pendingWorkWarning.value = true
                AutoCloseDecision.SHOW_WORK_WARNING
            }
        } else {
            _pendingWorkWarning.value = false
            offlineSinceElapsedMs = null
            AutoCloseDecision.CLOSE_APP
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 180_000L
    }
}
