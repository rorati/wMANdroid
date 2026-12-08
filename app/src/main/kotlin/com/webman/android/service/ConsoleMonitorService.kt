package com.webman.android.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import com.webman.android.appContainer
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.ConnectionState
import com.webman.android.model.Ps3Profile
import com.webman.android.model.RemoteOverheatAlert
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Serviço em primeiro plano que mantém a notificação com o nome do console e o estado da conexão,
 * respeitando permissões do Android e intervalos seguros de consulta ao webMAN MOD.
 */
class ConsoleMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastAlertedLevel: ThermalLevel? = null
    private var lastAlertAtMs: Long? = null
    private var pluginSettings: WebmanPluginSettings? = null
    private var nextSettingsReadAtMs = 0L

    private enum class ThermalLevel { WARNING, CRITICAL }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!NotificationHelper.hasNotificationPermission(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (observing) return START_NOT_STICKY
        val container = applicationContext.appContainer
        val active = container.webmanRepository.activeProfile.value
        val state = container.webmanRepository.connectionState.value
        val initialNotification = NotificationHelper.buildConnectionNotification(
            context = this,
            consoleName = active?.let { it.name.ifBlank { it.host } } ?: "webMAN MOD",
            connectionState = state,
        )
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.NOTIFICATION_CONNECTION_ID,
                initialNotification,
                foregroundType,
            )
        } catch (_: SecurityException) {
            stopSelf(startId)
            return START_NOT_STICKY
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                stopSelf(startId)
                return START_NOT_STICKY
            }
            throw e
        }
        startObservers()
        return START_NOT_STICKY
    }

    private var observing = false

    private fun startObservers() {
        if (observing) return
        observing = true
        val container = applicationContext.appContainer
        val prefsFlow = container.consolePreferences.preferences
        val repo = container.webmanRepository

        serviceScope.launch {
            val initialPrefs = prefsFlow.first()
            if (initialPrefs.activeConsole != null && repo.activeProfile.value == null) {
                repo.setActiveProfile(initialPrefs.activeConsole)
            }
            var monitoredConsole: String? = null
            var lastNotificationText: Pair<String, String>? = null
            val notifications = getSystemService(NotificationManager::class.java)

            combine(prefsFlow, repo.activeProfile, repo.connectionState) { prefs, profile, connState ->
                val active = prefs.activeConsole
                val state = if (profile?.connectionKey() == active?.connectionKey()) {
                    connState
                } else {
                    ConnectionState.Connecting
                }
                Triple(prefs, state, active)
            }.collect { (prefs, connState, active) ->
                if ((!prefs.backgroundNotificationEnabled && !prefs.overheatNotificationEnabled) ||
                    active == null || !NotificationHelper.hasNotificationPermission(this@ConsoleMonitorService)
                ) {
                    stopSelf()
                    return@collect
                }

                val consoleKey = active.connectionKey()
                if (monitoredConsole != consoleKey) {
                    monitoredConsole = consoleKey
                    lastAlertedLevel = null
                    lastAlertAtMs = null
                    clearSettingsCache()
                    NotificationHelper.cancelOverheatNotification(this@ConsoleMonitorService)
                }

                val consoleName = active.name.ifBlank { active.host }
                val notificationText = NotificationHelper.connectionText(
                    connState,
                    thermalMonitoringEnabled = prefs.overheatNotificationEnabled,
                )
                val notificationKey = consoleName to notificationText
                if (notificationKey != lastNotificationText) {
                    lastNotificationText = notificationKey
                    notifications?.notify(
                        NotificationHelper.NOTIFICATION_CONNECTION_ID,
                        NotificationHelper.buildConnectionNotification(
                            context = this@ConsoleMonitorService,
                            consoleName = consoleName,
                            connectionState = connState,
                            thermalMonitoringEnabled = prefs.overheatNotificationEnabled,
                        ),
                    )
                }

                if (!prefs.overheatNotificationEnabled) {
                    lastAlertedLevel = null
                    lastAlertAtMs = null
                    clearSettingsCache()
                    NotificationHelper.cancelOverheatNotification(this@ConsoleMonitorService)
                    return@collect
                }

                if (connState !is ConnectionState.Online) {
                    clearSettingsCache()
                    return@collect
                }
                updateThermalAlert(repo, active, consoleName)
            }
        }

        // Uma consulta regular também mantém o monitor ativo quando só os alertas estão habilitados.
        serviceScope.launch {
            while (isActive) {
                delay(BACKGROUND_POLL_INTERVAL_MS)
                val prefs = prefsFlow.first()
                val active = prefs.activeConsole ?: continue
                if (!prefs.backgroundNotificationEnabled && !prefs.overheatNotificationEnabled) continue
                if (repo.activeProfile.value?.connectionKey() != active.connectionKey()) {
                    repo.setActiveProfile(active)
                }
                repo.getStatus(active, includeMetrics = false)
            }
        }
    }

    private suspend fun updateThermalAlert(
        repo: WebmanRepository,
        active: Ps3Profile,
        consoleName: String,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now >= nextSettingsReadAtMs) {
            nextSettingsReadAtMs = now + SETTINGS_REFRESH_INTERVAL_MS
            pluginSettings = repo.getPluginSettings().getOrNull()
        }

        val prefs = applicationContext.appContainer.consolePreferences.preferences.first()
        if (prefs.activeConsole?.connectionKey() != active.connectionKey() ||
            repo.activeProfile.value?.connectionKey() != active.connectionKey() ||
            !prefs.overheatNotificationEnabled
        ) return

        val current = (repo.connectionState.value as? ConnectionState.Online)?.status ?: return
        val hottest = listOf(
            "CPU" to current.cpuTempC,
            "RSX" to current.rsxTempC,
            current.remoteOverheatAlert?.component?.takeIf { it == "CPU" || it == "RSX" } to
                current.remoteOverheatAlert?.tempC,
        ).filter { (component, temp) -> component != null && temp != null }
            .maxByOrNull { it.second ?: 0 } ?: return
        val temp = hottest.second ?: return
        if (temp <= HYSTERESIS_RESET_C) {
            if (lastAlertedLevel != null) NotificationHelper.cancelOverheatNotification(this)
            lastAlertedLevel = null
            return
        }

        val level = when {
            temp >= CRITICAL_THRESHOLD_C -> ThermalLevel.CRITICAL
            temp >= WARNING_THRESHOLD_C -> ThermalLevel.WARNING
            else -> return
        }
        val escalated = lastAlertedLevel == ThermalLevel.WARNING && level == ThermalLevel.CRITICAL
        val cooldownPassed = lastAlertAtMs?.let { now - it >= REPEAT_COOLDOWN_MS } ?: true
        if (!escalated && (lastAlertedLevel != null || !cooldownPassed)) return

        lastAlertedLevel = level
        lastAlertAtMs = now
        val message = if (level == ThermalLevel.CRITICAL) {
            AppLocale.tr("Temperatura crítica no console.", "Critical console temperature.")
        } else {
            AppLocale.tr("Temperatura elevada no console.", "High console temperature.")
        }
        NotificationHelper.showOverheatNotification(
            context = this,
            consoleName = consoleName,
            alert = RemoteOverheatAlert(component = hottest.first, tempC = temp, message = message),
            pluginSettings = pluginSettings,
            critical = level == ThermalLevel.CRITICAL,
        )
    }

    private fun clearSettingsCache() {
        pluginSettings = null
        nextSettingsReadAtMs = 0L
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        serviceScope.cancel()
        observing = false
        stopSelf(startId)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        NotificationHelper.cancelOverheatNotification(this)
        super.onDestroy()
    }

    companion object {
        private const val BACKGROUND_POLL_INTERVAL_MS = 15_000L
        private const val SETTINGS_REFRESH_INTERVAL_MS = 5 * 60 * 1000L
        private const val WARNING_THRESHOLD_C = 84
        private const val CRITICAL_THRESHOLD_C = 86
        private const val HYSTERESIS_RESET_C = 80
        private const val REPEAT_COOLDOWN_MS = 10 * 60 * 1000L

        fun sync(context: Context, shouldRun: Boolean) {
            if (shouldRun && NotificationHelper.hasNotificationPermission(context)) {
                val intent = Intent(context, ConsoleMonitorService::class.java)
                runCatching {
                    context.startForegroundService(intent)
                }
            } else {
                runCatching {
                    context.stopService(Intent(context, ConsoleMonitorService::class.java))
                }
            }
        }
    }
}
