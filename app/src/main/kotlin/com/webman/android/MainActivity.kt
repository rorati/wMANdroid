package com.webman.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.AppPreferences
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.navigation.WebmanNavGraph
import com.webman.android.ui.theme.WebmanTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity() {

    private val pendingOpenSection = MutableStateFlow<String?>(null)
    private val pendingPowerAction = MutableStateFlow<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppLocale.currentLanguage = AppLocale.readPersistedLanguage(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        extractNotificationIntent(intent)
        val container = applicationContext.appContainer
        container.attachActivity(this)
        if (savedInstanceState == null) {
            container.onFreshUiSessionStarted()
        }
        setContent {
            val prefs by container.consolePreferences.preferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())
            val requestedSection by pendingOpenSection.collectAsStateWithLifecycle()
            val requestedPowerAction by pendingPowerAction.collectAsStateWithLifecycle()
            WebmanTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
            ) {
                WebmanNavGraph(
                    container = container,
                    activity = this,
                    requestedSection = requestedSection,
                    onConsumeRequestedSection = { pendingOpenSection.value = null },
                    pendingPowerAction = requestedPowerAction,
                    onConsumePendingPowerAction = { pendingPowerAction.value = null },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        applicationContext.appContainer.evaluateOfflineAutoCloseNow()
    }

    override fun onDestroy() {
        applicationContext.appContainer.detachActivity(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationIntent(intent)
    }

    private fun extractNotificationIntent(intent: Intent?) {
        val section = intent?.consumeStringExtra(EXTRA_OPEN_SECTION)
        if (section == SECTION_TEMPERATURES) pendingOpenSection.value = section

        val powerAction = intent?.consumeStringExtra(EXTRA_PENDING_POWER_ACTION)
        if (powerAction == POWER_ACTION_SHUTDOWN || powerAction == POWER_ACTION_RESTART) {
            pendingPowerAction.value = powerAction
        }
    }

    private fun Intent.consumeStringExtra(key: String): String? = runCatching {
        val value = getStringExtra(key)
        removeExtra(key)
        value
    }.getOrNull()

    companion object {
        const val EXTRA_OPEN_SECTION = "extra_open_section"
        const val SECTION_TEMPERATURES = "temperatures"
        const val EXTRA_PENDING_POWER_ACTION = "extra_pending_power_action"
        const val POWER_ACTION_SHUTDOWN = "shutdown"
        const val POWER_ACTION_RESTART = "restart"
    }
}
