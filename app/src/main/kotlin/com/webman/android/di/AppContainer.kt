package com.webman.android.di

import android.app.Activity
import android.content.Context
import android.os.Looper
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.webman.android.data.network.LocalPkgHttpServer
import com.webman.android.data.network.WebmanClient
import com.webman.android.data.network.WebmanFtpClient
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.prefs.DataStoreConsolePreferences
import com.webman.android.data.repository.HttpWebmanRepository
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.data.session.AutoCloseDecision
import com.webman.android.data.session.OfflineAutoCloseController
import com.webman.android.data.transfer.TransferManager
import com.webman.android.data.update.AppUpdateManager
import com.webman.android.model.ConnectionState
import com.webman.android.model.WebmanEdition
import com.webman.android.model.connectionKey
import com.webman.android.service.ConsoleMonitorService
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit

/**
 * Injeção de dependências manual (sem Hilt/KSP).
 * Acesse via `(application as WebmanApp).container`.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    val application: android.app.Application = context.applicationContext as android.app.Application

    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Flag em memória para animar o título `wMANdroid` apenas uma vez por abertura do app. */
    @Volatile
    var hasAnimatedHomeTitle: Boolean = false

    /** Flag em memória para exibir a abertura animada com logo apenas uma vez por execução fria. */
    @Volatile
    var hasPlayedOpeningAnimation: Boolean = false

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_S, TimeUnit.SECONDS)
        .callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .dispatcher(Dispatcher().apply { maxRequests = 4; maxRequestsPerHost = 2 })
        .connectionPool(ConnectionPool(2, 2, TimeUnit.SECONDS))
        .build()

    /** Pool HTTP externo separado para nunca competir com os 4 slots do console (MAX_WWW_THREADS = 8). */
    val externalHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .dispatcher(Dispatcher().apply { maxRequests = 8; maxRequestsPerHost = 4 })
        .build()

    val slowOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .readTimeout(SLOW_READ_TIMEOUT_S, TimeUnit.SECONDS)
        .callTimeout(SLOW_CALL_TIMEOUT_S, TimeUnit.SECONDS)
        .build()

    private val coversCacheDir: File = appContext.cacheDir.resolve("covers")

    val imageLoader: ImageLoader = ImageLoader.Builder(appContext)
        .okHttpClient(okHttpClient)
        .memoryCache { MemoryCache.Builder(appContext).maxSizePercent(0.20).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(coversCacheDir)
                .maxSizeBytes(100L * 1024 * 1024)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(true)
        .build()

    val consolePreferences: ConsolePreferences = DataStoreConsolePreferences(appContext)

    val appUpdateManager: AppUpdateManager = AppUpdateManager(
        context = appContext,
        httpClient = externalHttpClient,
        scope = applicationScope,
    )

    val ftpClient: WebmanFtpClient = WebmanFtpClient()

    val webmanRepository: WebmanRepository = HttpWebmanRepository(
        client = WebmanClient(okHttpClient, slowOkHttpClient),
        rawOkHttpClient = okHttpClient,
        ftpClient = ftpClient,
        externalOkHttpClient = externalHttpClient,
    )

    val localPkgHttpServer: LocalPkgHttpServer = LocalPkgHttpServer(appContext)

    val transferManager: TransferManager = TransferManager(
        context = appContext,
        scope = applicationScope,
        consolePreferences = consolePreferences,
        repository = webmanRepository,
        baseOkHttpClient = okHttpClient,
        ftpClient = ftpClient,
    )

    val isPackageOperationActive: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val hasActiveBackgroundWork: StateFlow<Boolean> = combine(
        transferManager.hasActiveTransfers,
        localPkgHttpServer.hasActiveSession,
        isPackageOperationActive,
    ) { hasTransfers, hasSession, hasOperation ->
        hasTransfers || hasSession || hasOperation
    }.stateIn(applicationScope, SharingStarted.Eagerly, false)

    val offlineAutoCloseController = OfflineAutoCloseController()
    private val activityLock = Any()
    private var attachedActivity: WeakReference<Activity>? = null
    @Volatile
    var isClosingFromOfflineTimeout: Boolean = false
        private set

    init {
        applicationScope.launch {
            consolePreferences.preferences
                .map { it.appLanguage }
                .distinctUntilChanged()
                .collect { lang ->
                    AppLocale.currentLanguage = lang
                    AppLocale.writePersistedLanguage(appContext, lang)
                }
        }
        applicationScope.launch {
            consolePreferences.preferences
                .map { it.activeConsole }
                .distinctUntilChanged { a, b -> a?.connectionKey() == b?.connectionKey() }
                .collect { profile ->
                    webmanRepository.setActiveProfile(profile)
                }
        }
        applicationScope.launch {
            var lastNotifiedOnlineKey: String? = null
            var notifyJob: Job? = null
            webmanRepository.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Online -> {
                        val profile = webmanRepository.activeProfile.value ?: return@collect
                        val key = profile.connectionKey()
                        if (lastNotifiedOnlineKey == key) return@collect
                        lastNotifiedOnlineKey = key
                        if (state.status.webmanEdition == WebmanEdition.LITE) return@collect
                        notifyJob?.cancel()
                        notifyJob = applicationScope.launch {
                            delay(350L)
                            val enabled = runCatching {
                                consolePreferences.preferences.first().notifyConsoleOnConnect
                            }.getOrDefault(true)
                            if (!enabled) return@launch
                            if (webmanRepository.activeProfile.value?.connectionKey() == key &&
                                webmanRepository.connectionState.value is ConnectionState.Online
                            ) {
                                webmanRepository.sendConnectNotification(profile)
                            }
                        }
                    }
                    ConnectionState.Disconnected,
                    ConnectionState.Connecting,
                    is ConnectionState.Offline -> {
                        lastNotifiedOnlineKey = null
                        notifyJob?.cancel()
                        notifyJob = null
                    }
                }
            }
        }
        applicationScope.launch {
            combine(
                webmanRepository.activeProfile,
                webmanRepository.connectionState,
                hasActiveBackgroundWork,
            ) { profile, state, hasWork ->
                Triple(profile?.connectionKey(), state, hasWork)
            }.collect { (key, state, hasWork) ->
                handleAutoCloseDecision(
                    offlineAutoCloseController.updateContext(key, state, hasWork),
                )
            }
        }
        applicationScope.launch {
            while (true) {
                delay(5_000L)
                if (offlineAutoCloseController.isCountingDown) {
                    evaluateOfflineAutoCloseNow()
                }
            }
        }
    }

    fun attachActivity(activity: Activity) {
        synchronized(activityLock) {
            attachedActivity = WeakReference(activity)
            isClosingFromOfflineTimeout = false
        }
    }

    fun detachActivity(activity: Activity) {
        synchronized(activityLock) {
            if (attachedActivity?.get() === activity) {
                attachedActivity = null
            }
        }
    }

    fun onFreshUiSessionStarted() {
        isClosingFromOfflineTimeout = false
        offlineAutoCloseController.resetForNewUiSession()
        webmanRepository.resetOfflineStateForFreshLaunch()
    }

    fun evaluateOfflineAutoCloseNow() {
        handleAutoCloseDecision(offlineAutoCloseController.evaluateNow())
    }

    fun closeAppFromOfflineTimeout() {
        isClosingFromOfflineTimeout = true
        offlineAutoCloseController.resetForNewUiSession()
        ConsoleMonitorService.sync(appContext, shouldRun = false)
        val activity = synchronized(activityLock) { attachedActivity?.get() }
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            val finishBlock = {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    runCatching { activity.finishAndRemoveTask() }
                        .onFailure { runCatching { activity.finish() } }
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                finishBlock()
            } else {
                applicationScope.launch(Dispatchers.Main.immediate) { finishBlock() }
            }
        } else {
            isClosingFromOfflineTimeout = false
        }
    }

    internal fun handleAutoCloseDecision(decision: AutoCloseDecision) {
        if (decision == AutoCloseDecision.CLOSE_APP) {
            closeAppFromOfflineTimeout()
        }
    }

    fun coverCacheSizeBytes(): Long {
        if (!coversCacheDir.exists()) return 0L
        return coversCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearCoverCache() {
        runCatching {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun evictCoverCacheForUrl(url: String) {
        imageLoader.memoryCache?.let { cache ->
            cache.keys.filter { it.key == url }.forEach { cache.remove(it) }
        }
        imageLoader.diskCache?.remove(url)
    }

    companion object {
        const val CONNECT_TIMEOUT_S = 3L
        const val READ_TIMEOUT_S = 5L
        const val WRITE_TIMEOUT_S = 5L
        const val CALL_TIMEOUT_S = 8L
        const val SLOW_READ_TIMEOUT_S = 15L
        const val SLOW_CALL_TIMEOUT_S = 30L
    }
}
