package com.webman.android.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.webman.android.MainActivity
import com.webman.android.R
import com.webman.android.model.ConnectionState
import com.webman.android.model.RemoteOverheatAlert
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.ui.i18n.AppLocale

/** Canais e utilitários de notificação do wMANdroid. */
object NotificationHelper {

    const val CHANNEL_CONNECTION = "mandroid_connection"
    const val CHANNEL_OVERHEAT = "mandroid_overheat"
    const val NOTIFICATION_CONNECTION_ID = 1001
    const val NOTIFICATION_OVERHEAT_ID = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val connChannel = NotificationChannel(
            CHANNEL_CONNECTION,
            AppLocale.tr("Monitoramento de conexão", "Connection monitoring"),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = AppLocale.tr(
                "Exibe o console monitorado e o estado atual da conexão em segundo plano.",
                "Shows the monitored console and its current connection status in the background.",
            )
            setShowBadge(false)
        }
        val heatChannel = NotificationChannel(
            CHANNEL_OVERHEAT,
            AppLocale.tr("Alertas de temperatura do console", "Console temperature alerts"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = AppLocale.tr(
                "Notifica sobre temperaturas elevadas ou críticas no console.",
                "Notifies you of high or critical console temperatures.",
            )
        }
        manager.createNotificationChannel(connChannel)
        manager.createNotificationChannel(heatChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    internal fun connectionText(
        connectionState: ConnectionState,
        thermalMonitoringEnabled: Boolean,
    ): String = when (connectionState) {
        is ConnectionState.Online -> {
            val temperatures = listOfNotNull(
                connectionState.status.cpuTempC?.let { "CPU ${it}°C" },
                connectionState.status.rsxTempC?.let { "RSX ${it}°C" },
            )
            (listOf(AppLocale.tr("Conectado", "Connected")) + temperatures).joinToString(" • ")
        }
        is ConnectionState.Connecting -> AppLocale.tr("Reconectando…", "Reconnecting…")
        is ConnectionState.Offline -> if (thermalMonitoringEnabled) {
            AppLocale.tr(
                "Console inacessível — monitoramento térmico aguardando",
                "Console unreachable — thermal monitoring waiting",
            )
        } else {
            AppLocale.tr("Desconectado", "Disconnected")
        }
        is ConnectionState.Disconnected -> AppLocale.tr("Aguardando conexão", "Waiting for connection")
    }

    fun buildConnectionNotification(
        context: Context,
        consoleName: String,
        connectionState: ConnectionState,
        thermalMonitoringEnabled: Boolean = false,
    ): Notification {
        ensureChannels(context)
        val statusText = connectionText(connectionState, thermalMonitoringEnabled)
        return NotificationCompat.Builder(context, CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.wmandroid_monochrome)
            .setContentTitle(consoleName.ifBlank { "wMANdroid" })
            .setContentText(statusText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(temperaturesPendingIntent(context))
            .build()
    }

    fun showOverheatNotification(
        context: Context,
        consoleName: String,
        alert: RemoteOverheatAlert,
        pluginSettings: WebmanPluginSettings?,
        critical: Boolean,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val summary = buildString {
            append(consoleName.ifBlank { AppLocale.tr("Console", "Console") })
            if (!alert.component.isNullOrBlank()) append(" • ${alert.component}")
            if (alert.tempC != null) append(" (${alert.tempC}°C)")
        }
        val detail = buildList {
            add(summary)
            add(alert.message)
            pluginSettings?.dynamicMaxTempC?.let { limit ->
                add(AppLocale.tr("Temperatura-alvo do webMAN MOD: ${limit}°C", "webMAN MOD target temperature: ${limit}°C"))
            }
            pluginSettings?.disableTempWarnings?.let { disabled ->
                add(if (disabled) {
                    AppLocale.tr("Alertas no webMAN MOD desativados", "webMAN MOD warnings off")
                } else {
                    AppLocale.tr("Alertas no webMAN MOD ativados", "webMAN MOD warnings on")
                })
            }
        }.joinToString("\n")
        val title = if (critical) {
            AppLocale.tr("Temperatura crítica no console", "Critical console temperature")
        } else {
            AppLocale.tr("Alerta de temperatura no console", "Console temperature warning")
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_OVERHEAT)
            .setSmallIcon(R.drawable.wmandroid_monochrome)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(temperaturesPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_OVERHEAT_ID, notification)
    }

    fun cancelOverheatNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_OVERHEAT_ID)
    }

    private fun temperaturesPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_SECTION, MainActivity.SECTION_TEMPERATURES)
        }
        return PendingIntent.getActivity(
            context,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
