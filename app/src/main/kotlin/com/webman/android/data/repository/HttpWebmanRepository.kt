package com.webman.android.data.repository

import com.webman.android.data.network.WebmanClient
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanException
import com.webman.android.data.network.WebmanFtpClient
import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.data.network.executeCancellable
import com.webman.android.data.parser.FileManagerParser
import com.webman.android.data.parser.GamesParser
import com.webman.android.data.parser.ParamSfoParser
import com.webman.android.data.parser.Ps3MapiParser
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.data.parser.SetupParser
import com.webman.android.data.parser.StatusParser
import com.webman.android.data.parser.WmAppsXmlParser
import com.webman.android.data.parser.XRegistryParser
import com.webman.android.model.ArtemisState
import com.webman.android.model.CatalogNode
import com.webman.android.model.ConnectionState
import com.webman.android.model.ConsoleDiagnostics
import com.webman.android.model.ExtendedSystemInfo
import com.webman.android.model.FanMode
import com.webman.android.model.FileEntry
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import com.webman.android.model.HexViewResult
import com.webman.android.model.KernelPluginsState
import com.webman.android.model.KlicState
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.MemoryHexResult
import com.webman.android.model.MountedGame
import com.webman.android.model.NetworkServiceStatus
import com.webman.android.model.PackageAvailability
import com.webman.android.model.PackageFileItem
import com.webman.android.model.PackageOperationResult
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.PackageSource
import com.webman.android.model.ProcessModuleInfo
import com.webman.android.model.Ps3ProcessInfo
import com.webman.android.model.Ps3Profile
import com.webman.android.model.RsxClockState
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.StorageRoot
import com.webman.android.model.StorageRootType
import com.webman.android.model.SyscallsState
import com.webman.android.model.SystemStatus
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.VisualResourceType
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.WebmanEdition
import com.webman.android.model.WebmanPluginSettings
import com.webman.android.model.XRegistrySummary
import com.webman.android.model.connectionKey
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.i18n.localizedTitle
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.ConnectException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup

/** Implementação HTTP completa de [WebmanRepository] para webMAN MOD. */
class HttpWebmanRepository(
    private val client: WebmanClient,
    private val rawOkHttpClient: OkHttpClient,
    initialProfile: Ps3Profile? = null,
    private val ftpClient: WebmanFtpClient = WebmanFtpClient(),
    private val externalOkHttpClient: OkHttpClient = rawOkHttpClient,
) : WebmanRepository {

    constructor(okHttpClient: OkHttpClient, slowOkHttpClient: OkHttpClient) :
        this(WebmanClient(okHttpClient, slowOkHttpClient), okHttpClient)

    private val _activeProfile = MutableStateFlow(initialProfile)
    override val activeProfile: StateFlow<Ps3Profile?> = _activeProfile.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(
        if (initialProfile == null) ConnectionState.Disconnected else ConnectionState.Connecting,
    )
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _cachedGames = MutableStateFlow<List<GameItem>>(emptyList())
    override val cachedGames: StateFlow<List<GameItem>> = _cachedGames.asStateFlow()

    private val _cachedXmbGames = MutableStateFlow<List<GameItem>>(emptyList())
    override val cachedXmbGames: StateFlow<List<GameItem>> = _cachedXmbGames.asStateFlow()

    private val gamesMutex = Mutex()
    private val xmbGamesMutex = Mutex()
    private val adminMutex = Mutex()
    @Volatile
    private var failedAdminCredentials: Pair<String, String>? = null
    @Volatile
    private var gamesCache: Pair<String, List<GameItem>>? = null
    @Volatile
    private var xmbGamesCache: Pair<String, List<GameItem>>? = null
    @Volatile
    private var lookupAttemptedFor: String? = null
    private val ftpPortsByKey = ConcurrentHashMap<String, Int>()
    @Volatile
    private var cachedMetricsByKey: CachedMetrics? = null
    @Volatile
    private var lastStatusAttemptNano: Long? = null
    @Volatile
    private var consecutiveStatusFailures: Int = 0

    private data class CachedMetrics(
        val connectionKey: String,
        val hddFreeBytes: Long?,
        val hddTotalBytes: Long?,
        val totalRamKb: Long?,
        val isXmb: Boolean,
    )

    override fun setActiveProfile(profile: Ps3Profile?) {
        val old = _activeProfile.value
        val changed = old?.connectionKey() != profile?.connectionKey()
        if (changed) {
            gamesCache = null
            xmbGamesCache = null
            _cachedXmbGames.value = emptyList()
            _cachedGames.value = emptyList()
            cachedMetricsByKey = null
            lookupAttemptedFor = null
            failedAdminCredentials = null
            lastStatusAttemptNano = null
            consecutiveStatusFailures = 0
        }
        _activeProfile.value = profile
        when {
            profile == null -> _connectionState.value = ConnectionState.Disconnected
            changed -> _connectionState.value = ConnectionState.Connecting
        }
    }

    // ---------------------------------------------------------------- status

    override suspend fun ping(profile: Ps3Profile): Result<Unit> = resultOf {
        val text = client.getText(profile, WebmanEndpoints.PING)
        if (StatusParser.parseQuickTemps(text) == null && !StatusParser.looksLikeWebman(text)) {
            throw WebmanException.BadResponse(AppLocale.tr("O dispositivo respondeu, mas não parece ser um console com webMAN MOD.", "The device responded, but its response did not identify webMAN MOD."))
        }
    }

    override suspend fun getStatus(profile: Ps3Profile, includeMetrics: Boolean): Result<SystemStatus> {
        lastStatusAttemptNano = System.nanoTime()
        return resultOf {
            val status = fetchEnrichedStatus(profile, WebmanEndpoints.STATUS)
            if (includeMetrics) enrichStorageAndMemory(profile, status) else applyCachedMetrics(profile, status)
        }.onSuccess { status ->
            if (_activeProfile.value?.connectionKey() == profile.connectionKey()) {
                consecutiveStatusFailures = 0
                _connectionState.value = ConnectionState.Online(status)
            }
        }.onFailure { error ->
            if (_activeProfile.value?.connectionKey() == profile.connectionKey()) {
                if (_connectionState.value is ConnectionState.Online) {
                    if (error is WebmanException.Busy) {
                        return@onFailure
                    }
                    if (!includeMetrics && (error is WebmanException.Timeout || error is WebmanException.Network)) {
                        if (++consecutiveStatusFailures < 2) {
                            return@onFailure
                        }
                    }
                }
                consecutiveStatusFailures = 0
                _connectionState.value = ConnectionState.Offline(
                    error.message?.takeIf { it.isNotBlank() } ?: AppLocale.tr("Console offline", "Console offline"),
                )
            }
        }
    }

    override suspend fun getStatus(includeMetrics: Boolean): Result<SystemStatus> =
        withActive { getStatus(it, includeMetrics).getOrThrow() }

    override suspend fun refreshStatusIfStale(profile: Ps3Profile, minIntervalMs: Long) {
        val last = lastStatusAttemptNano
        val elapsedMs = if (last == null) Long.MAX_VALUE else (System.nanoTime() - last) / 1_000_000L
        if (elapsedMs >= minIntervalMs) {
            getStatus(profile, includeMetrics = false)
        }
    }

    override fun resetOfflineStateForFreshLaunch() {
        val current = _activeProfile.value
        if (current != null && _connectionState.value is ConnectionState.Offline) {
            _connectionState.value = ConnectionState.Connecting
            lastStatusAttemptNano = null
            consecutiveStatusFailures = 0
            gamesCache = null
            xmbGamesCache = null
            _cachedGames.value = emptyList()
            _cachedXmbGames.value = emptyList()
        }
    }

    // ---------------------------------------------------------------- fan

    override suspend fun setFanMode(mode: FanMode): Result<SystemStatus> = withActiveProfileChecked { p ->
        val raw = when (mode) {
            FanMode.SYSCON -> withAdminRetry(p) { fetchStatus(p, WebmanEndpoints.fanSyscon()) }
            FanMode.AUTO2 -> withAdminRetry(p) { fetchStatus(p, WebmanEndpoints.fanAuto2()) }
            FanMode.DYNAMIC -> withAdminRetry(p) {
                fetchStatusUntil(p, WebmanEndpoints.fanModeDynamic()) { it.fanMode == FanMode.DYNAMIC }
            }
            FanMode.MANUAL -> withAdminRetry(p) {
                fetchStatusUntil(p, WebmanEndpoints.fanModeManual()) { it.fanMode == FanMode.MANUAL }
            }
            FanMode.PS2 -> throw IllegalArgumentException(AppLocale.tr("O modo de compatibilidade é automático e não pode ser selecionado.", "Compatibility mode is selected automatically by the console."))
        }
        p to applyCachedMetrics(p, enrich(p, raw))
    }.onSuccess { (p, status) ->
        if (_activeProfile.value?.connectionKey() == p.connectionKey()) {
            _connectionState.value = ConnectionState.Online(status)
        }
    }.map { it.second }

    override suspend fun setManualFan(percent: Int): Result<SystemStatus> = withActiveProfileChecked { p ->
        val raw = withAdminRetry(p) { fetchStatus(p, WebmanEndpoints.fanManual(percent)) }
        val resolved = if (raw.fanMode == FanMode.MANUAL) {
            raw
        } else {
            withAdminRetry(p) {
                fetchStatusUntil(p, WebmanEndpoints.fanModeManual()) { it.fanMode == FanMode.MANUAL }
                fetchStatus(p, WebmanEndpoints.fanManual(percent))
            }
        }
        p to applyCachedMetrics(p, enrich(p, resolved))
    }.onSuccess { (p, status) ->
        if (_activeProfile.value?.connectionKey() == p.connectionKey()) {
            _connectionState.value = ConnectionState.Online(status)
        }
    }.map { it.second }

    override suspend fun setDynamicMaxTemp(tempC: Int): Result<SystemStatus> = withActiveProfileChecked { p ->
        val status = withAdminRetry(p) { fetchStatus(p, WebmanEndpoints.fanMaxTemp(tempC)) }
        val resolved = if (status.fanMode == FanMode.DYNAMIC) {
            status
        } else {
            withAdminRetry(p) {
                fetchStatusUntil(p, WebmanEndpoints.fanModeDynamic()) { it.fanMode == FanMode.DYNAMIC }
                fetchStatus(p, WebmanEndpoints.fanMaxTemp(tempC))
            }
        }
        p to applyCachedMetrics(p, enrich(p, resolved))
    }.onSuccess { (p, status) ->
        if (_activeProfile.value?.connectionKey() == p.connectionKey()) {
            _connectionState.value = ConnectionState.Online(status)
        }
    }.map { it.second }

    override suspend fun stepFan(up: Boolean): Result<SystemStatus> = withActiveProfileChecked { p ->
        val raw = withAdminRetry(p) { fetchStatus(p, WebmanEndpoints.fanStep(up)) }
        p to applyCachedMetrics(p, enrich(p, raw))
    }.onSuccess { (p, status) ->
        if (_activeProfile.value?.connectionKey() == p.connectionKey()) {
            _connectionState.value = ConnectionState.Online(status)
        }
    }.map { it.second }

    // ---------------------------------------------------------------- disco / montagem

    override suspend fun eject(): Result<Unit> = command(WebmanEndpoints.EJECT)
    override suspend fun insert(): Result<Unit> = command(WebmanEndpoints.INSERT)
    override suspend fun unmount(): Result<Unit> = command(WebmanEndpoints.UNMOUNT, slow = true)

    override suspend fun mount(mountUrl: String, autoPlay: Boolean): Result<Unit> = withActive { p ->
        val stripped = WebmanEndpoints.stripMountPrefix(mountUrl)
        if (stripped.length <= 1) {
            throw IllegalArgumentException(AppLocale.tr("Caminho de montagem inválido.", "Invalid mount path."))
        }
        if (!autoPlay) {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.mount(mountUrl), slow = true) }
            return@withActive
        }
        val edition = (_connectionState.value as? ConnectionState.Online)?.status?.webmanEdition
        if (edition == WebmanEdition.LITE || stripped.startsWith("/net")) {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.mount(mountUrl), slow = true) }
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.PLAY, slow = true) }
        } else {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.mountAndPlay(mountUrl), slow = true) }
        }
    }

    override suspend fun mountWithOptions(
        mountUrl: String,
        autoPlay: Boolean,
        offline: Boolean,
        ps2Emu: String?,
        toAppHome: Boolean,
    ): Result<Unit> = withActive { p ->
        if (WebmanEndpoints.stripMountPrefix(mountUrl).length <= 1) {
            throw IllegalArgumentException(AppLocale.tr("Caminho de montagem inválido.", "Invalid mount path."))
        }
        val endpoint = WebmanEndpoints.mountWithOptions(
            mountUrlOrPath = mountUrl,
            autoPlay = false,
            offline = offline,
            ps2Emu = ps2Emu,
            toAppHome = toAppHome,
        )
        withAdminRetry(p) { client.getText(p, endpoint, slow = true) }
        if (autoPlay) {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.PLAY, slow = true) }
        }
    }

    override suspend fun play(): Result<Unit> = command(WebmanEndpoints.PLAY, slow = true)

    override suspend fun launchTitleOrSearch(query: String): Result<Unit> {
        val clean = query.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException(AppLocale.tr("Informe um Title ID ou termo de busca.", "Enter a title ID or search term.")))
        return command(WebmanEndpoints.playTitleOrSearch(clean), slow = true)
    }

    override suspend fun launchXmbGame(titleId: String): Result<Unit> = withActive { p ->
        val clean = titleId.trim()
        if (clean.isEmpty()) throw IllegalArgumentException(AppLocale.tr("Title ID inválido para iniciar jogo da XMB.", "Invalid title ID for launching a game from the main menu (XMB)."))
        try {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.playTitleOrSearch(clean), slow = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: WebmanException) {
            if (isFatal(e)) throw e
            val fallback = "/play.ps3?col=game&seg=${WebmanUrlCodec.encodeComponent(clean)}"
            withAdminRetry(p) { client.getText(p, fallback, slow = true) }
        }
        Unit
    }

    // ---------------------------------------------------------------- biblioteca

    override suspend fun refreshGames(reloadXmb: Boolean): Result<Unit> {
        val result = command(WebmanEndpoints.refresh(reloadXmb), slow = true)
        gamesMutex.withLock {
            gamesCache = null
            xmbGamesCache = null
            _cachedXmbGames.value = emptyList()
            _cachedGames.value = emptyList()
            lookupAttemptedFor = null
        }
        return result
    }

    override suspend fun refreshWithMode(mode: LibraryRefreshMode): Result<String> = withActive { p ->
        val endpoint = when (mode) {
            LibraryRefreshMode.FULL_SCAN -> WebmanEndpoints.REFRESH
            LibraryRefreshMode.REFRESH_XMB -> WebmanEndpoints.REFRESH_XMB
            LibraryRefreshMode.NTFS_REMOUNT -> WebmanEndpoints.REFRESH_NTFS
            LibraryRefreshMode.PREP_NTFS_PRESERVE -> WebmanEndpoints.REFRESH_PREP_NTFS_PRESERVE
            LibraryRefreshMode.REBUILD_HTML -> WebmanEndpoints.INDEX_REBUILD
            LibraryRefreshMode.LAUNCHPAD -> WebmanEndpoints.REFRESH_LAUNCHPAD
            LibraryRefreshMode.COVER_ICON0 -> WebmanEndpoints.refreshCoverMode("icon0")
            LibraryRefreshMode.COVER_MM -> WebmanEndpoints.refreshCoverMode("mm")
            LibraryRefreshMode.COVER_DISC -> WebmanEndpoints.refreshCoverMode("disc")
            LibraryRefreshMode.COVER_ONLINE -> WebmanEndpoints.refreshCoverMode("online")
        }
        val html = withAdminRetry(p) { client.getText(p, endpoint, slow = true) }
        gamesMutex.withLock {
            gamesCache = null
            xmbGamesCache = null
            _cachedXmbGames.value = emptyList()
            _cachedGames.value = emptyList()
            lookupAttemptedFor = null
        }
        val modeLabel = mode.localizedLabel()
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("$modeLabel concluído no console.", "$modeLabel completed on the console.") }
    }

    override suspend fun switchContentProfile(profileIndex: Int): Result<String> = withActive { p ->
        val idx = profileIndex.coerceIn(0, 5)
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.refreshProfile(idx), slow = true) }
        gamesMutex.withLock {
            gamesCache = null
            xmbGamesCache = null
            _cachedXmbGames.value = emptyList()
            _cachedGames.value = emptyList()
            lookupAttemptedFor = null
        }
        val name = if (idx == 0) AppLocale.tr("Padrão", "Default") else AppLocale.tr("Perfil $idx", "Profile $idx")
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Perfil de biblioteca alterado para $name.", "Library profile changed to $name.") }
    }

    override suspend fun mountPs2DiscSwap(isoPath: String): Result<Unit> =
        command(WebmanEndpoints.mountPs2DiscSwap(isoPath), slow = true)

    override suspend fun getBdInfoForPath(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.bdInfoForPath(path), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Sem informações de disco para este item.", "No disc information is available for this item.") }
    }

    override suspend fun getGames(forceRefresh: Boolean): Result<List<GameItem>> = withActive { p ->
        val expectedKey = p.connectionKey()
        gamesMutex.withLock {
            val cached = gamesCache
            if (!forceRefresh && cached != null && cached.first == expectedKey) {
                if (_activeProfile.value?.connectionKey() == expectedKey) {
                    _cachedGames.value = cached.second
                }
                return@withLock cached.second
            }
            val games = loadGames(p)
            if (_activeProfile.value?.connectionKey() == expectedKey) {
                gamesCache = expectedKey to games
                _cachedGames.value = games
            }
            games
        }
    }

    override suspend fun getXmbGames(forceRefresh: Boolean): Result<List<GameItem>> = withActive { p ->
        val expectedKey = p.connectionKey()
        xmbGamesMutex.withLock {
            val cached = xmbGamesCache
            if (!forceRefresh && cached != null && cached.first == expectedKey) {
                if (_activeProfile.value?.connectionKey() == expectedKey) {
                    _cachedXmbGames.value = cached.second
                }
                return@withLock cached.second
            }
            val html = fetchXmbDirHtmlWithRetry(p)
            val entries = FileManagerParser.parseDirectory(html, INSTALLED_CONTENT_DIR)
                .asSequence()
                .filter { it.isDirectory && !it.name.startsWith(".") }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
                .take(MAX_XMB_DIRS_TO_SCAN)
                .toList()
            val items = mutableListOf<GameItem>()
            val transientFailedDirs = mutableListOf<String>()
            var lastPublishedCount = 0
            var scannedAny = false
            for (entry in entries) {
                yield()
                val dirName = entry.name.trim()
                if (dirName.isEmpty()) continue
                if (scannedAny) delay(15L)
                scannedAny = true
                val sfoPath = WebmanUrlCodec.encodeRawPath("$INSTALLED_CONTENT_DIR/$dirName/PARAM.SFO")
                when (val fetchResult = fetchParamSfoWithRetry(p, sfoPath)) {
                    is ParamSfoFetch.Found -> {
                        buildXmbGameItem(dirName, fetchResult.bytes)?.let { item ->
                            items += item
                            if (items.size - lastPublishedCount >= 8 && _activeProfile.value?.connectionKey() == expectedKey) {
                                lastPublishedCount = items.size
                                _cachedXmbGames.value = items
                                    .distinctBy { it.id }
                                    .sortedBy { it.title.lowercase(Locale.ROOT) }
                            }
                        }
                    }
                    ParamSfoFetch.TransientFailure -> transientFailedDirs += dirName
                    ParamSfoFetch.Missing -> Unit
                }
            }
            var remainingTransientFailures = 0
            if (transientFailedDirs.isNotEmpty()) {
                delay(300L)
                for (dirName in transientFailedDirs) {
                    yield()
                    val sfoPath = WebmanUrlCodec.encodeRawPath("$INSTALLED_CONTENT_DIR/$dirName/PARAM.SFO")
                    when (val fetchResult = fetchParamSfoWithRetry(p, sfoPath, maxAttempts = 2)) {
                        is ParamSfoFetch.Found -> buildXmbGameItem(dirName, fetchResult.bytes)?.let { items += it }
                        ParamSfoFetch.TransientFailure -> remainingTransientFailures++
                        ParamSfoFetch.Missing -> Unit
                    }
                }
            }
            val sorted = items.distinctBy { it.id }.sortedBy { it.title.lowercase(Locale.ROOT) }
            if (_activeProfile.value?.connectionKey() == expectedKey) {
                xmbGamesCache = if (remainingTransientFailures == 0) expectedKey to sorted else null
                _cachedXmbGames.value = sorted
            }
            sorted
        }
    }

    // ---------------------------------------------------------------- energia / admin / setup legado

    override suspend fun restart(): Result<Unit> = powerCommand(WebmanEndpoints.restart())
    override suspend fun shutdown(): Result<Unit> = powerCommand(WebmanEndpoints.shutdown())
    override suspend fun reloadXmb(): Result<Unit> = command(WebmanEndpoints.RELOAD_XMB, slow = true)
    override suspend fun enableAdmin(profile: Ps3Profile): Result<Unit> = resultOf { activateAdmin(profile) }
    override suspend fun disableAdmin(): Result<Unit> = command(WebmanEndpoints.ADMIN_DISABLE)
    override suspend fun toggleFullLiteEdition(): Result<Unit> = powerCommand(WebmanEndpoints.RELOAD_PRX)

    override suspend fun getPluginSettings(): Result<WebmanPluginSettings> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.SETUP) }
        val settings = SetupParser.parseSetupForm(html)
        if (!hasAnyPluginField(settings)) {
            throw WebmanException.BadResponse(AppLocale.tr("Não foi possível ler as configurações do webMAN MOD neste console.", "Could not read the webMAN MOD settings on this console."))
        }
        settings
    }

    override suspend fun updatePluginSetting(offset: Int, value: Int): Result<WebmanPluginSettings> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.setupPatch(offset, value)) }
        val settings = SetupParser.parseSetupForm(html)
        if (!hasAnyPluginField(settings)) {
            throw WebmanException.BadResponse(AppLocale.tr("Não foi possível confirmar a alteração no webMAN MOD.", "Could not confirm the change in webMAN MOD."))
        }
        val expectedBool = value != 0
        val actualBool = when (offset) {
            SetupParser.OFFSET_DISABLE_STARTUP_SCAN -> settings.disableStartupScan
            SetupParser.OFFSET_NO_XMB_GROUP -> settings.groupXmbContent?.let { !it }
            SetupParser.OFFSET_SHOW_TITLE_ID -> settings.showTitleId
            SetupParser.OFFSET_DISABLE_STARTUP_NOTIFY -> settings.disableStartupNotify
            SetupParser.OFFSET_LOAD_LAST_GAME -> settings.loadLastGame
            SetupParser.OFFSET_DISABLE_TEMP_WARNINGS -> settings.disableTempWarnings
            else -> null
        }
        if (actualBool != null && actualBool != expectedBool) {
            throw WebmanException.BadResponse(AppLocale.tr("Esta edição do webMAN MOD não aplicou a alteração solicitada.", "This edition of webMAN MOD did not apply the requested change."))
        }
        settings
    }

    override suspend fun getDeviceName(profile: Ps3Profile): String? {
        for (attempt in 1..2) {
            try {
                val bytes = withAdminRetry(profile) {
                    client.getBytes(profile, WebmanEndpoints.XREGISTRY_SYS, slow = true, forceClose = true)
                }
                XRegistryParser.extractNickname(bytes)?.let { return it }
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: WebmanException) {
                if (isFatal(e)) return null
                if (!isTransientXmbError(e) || attempt >= 2) break
            } catch (_: Exception) {
                break
            }
            delay(200L)
        }
        for (attempt in 1..2) {
            try {
                val text = withAdminRetry(profile) { client.getText(profile, WebmanEndpoints.XREGISTRY_NICKNAME) }
                val after = text.substringAfter("=>", missingDelimiterValue = "")
                return if (after.isEmpty()) null else {
                    Jsoup.parseBodyFragment(after.substringBefore("<")).text()
                        .trim()
                        .takeIf { it.isNotBlank() && !it.startsWith("0 (0x") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WebmanException) {
                if (isFatal(e)) return null
                if (!isTransientXmbError(e) || attempt >= 2) return null
            } catch (_: Exception) {
                return null
            }
            delay(200L)
        }
        return null
    }

    // ---------------------------------------------------------------- gerenciador de pacotes (.pkg)

    override suspend fun listPackages(source: PackageSource): Result<List<PackageFileItem>> = withActive { p ->
        when (source) {
            PackageSource.NETWORK_CONTENT -> {
                val collected = mutableListOf<PackageFileItem>()
                val rootHtml = tryGetAdminText(p, WebmanEndpoints.VSH_TASK_DIR)
                if (rootHtml != null) {
                    collected += FileManagerParser.parsePkgEntries(
                        rootHtml, WebmanEndpoints.VSH_TASK_DIR, source, source.localizedTitle(),
                    )
                    val subdirs = FileManagerParser.parseDirectory(rootHtml, WebmanEndpoints.VSH_TASK_DIR)
                        .filter { it.isDirectory }
                    for (dir in subdirs.take(16)) {
                        val subHtml = tryGetAdminText(p, WebmanEndpoints.browseDir(dir.path)) ?: continue
                        collected += FileManagerParser.parsePkgEntries(
                            subHtml, dir.path, source, "${source.localizedTitle()} (${dir.name})",
                        )
                    }
                }
                collected
            }
            PackageSource.SYSTEM_STORAGE -> {
                val results = mutableListOf<PackageFileItem>()
                for (dir in listOf("/dev_hdd0/packages", "/dev_hdd0/PKG")) {
                    val html = tryGetAdminText(p, WebmanEndpoints.browseDir(dir)) ?: continue
                    results += FileManagerParser.parsePkgEntries(
                        html, dir, source, "${source.localizedTitle()} ($dir)",
                    )
                }
                results.distinctBy { it.path }
            }
            PackageSource.PACKAGES_FOLDER -> {
                val roots = FileManagerParser.parseRoots(
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.ROOT) },
                ).filter { it.type == StorageRootType.USB }
                val results = mutableListOf<PackageFileItem>()
                for (usb in roots) {
                    val lowerSub = "${usb.path}/packages"
                    val lowerHtml = tryGetAdminText(p, WebmanEndpoints.browseDir(lowerSub))
                    if (lowerHtml != null) {
                        results += FileManagerParser.parsePkgEntries(
                            lowerHtml, lowerSub, source, "${usb.label} (packages)",
                        )
                    } else {
                        val capSub = "${usb.path}/Packages"
                        tryGetAdminText(p, WebmanEndpoints.browseDir(capSub))?.let {
                            results += FileManagerParser.parsePkgEntries(it, capSub, source, "${usb.label} (packages)")
                        }
                    }
                    val pkgSub = "${usb.path}/PKG"
                    tryGetAdminText(p, WebmanEndpoints.browseDir(pkgSub))?.let {
                        results += FileManagerParser.parsePkgEntries(it, pkgSub, source, "${usb.label} (PKG)")
                    }
                }
                results.distinctBy { it.path.lowercase(Locale.ROOT) }
            }
            PackageSource.STANDARD_FOLDER -> {
                val roots = FileManagerParser.parseRoots(
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.ROOT) },
                ).filter { it.type == StorageRootType.USB }
                val results = mutableListOf<PackageFileItem>()
                for (usb in roots) {
                    val html = tryGetAdminText(p, WebmanEndpoints.browseDir(usb.path)) ?: continue
                    results += FileManagerParser.parsePkgEntries(
                        html, usb.path, source, "${source.localizedTitle()} (${usb.label})",
                    )
                }
                results.distinctBy { it.path.lowercase(Locale.ROOT) }
            }
            PackageSource.LAN_SERVER -> {
                val roots = FileManagerParser.parseRoots(
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.ROOT) },
                ).filter { it.type == StorageRootType.NETWORK }
                val results = mutableListOf<PackageFileItem>()
                for (net in roots) {
                    for (sub in listOf(net.path, "${net.path}/packages", "${net.path}/PKG")) {
                        val html = tryGetAdminText(p, WebmanEndpoints.browseDir(sub)) ?: continue
                        results += FileManagerParser.parsePkgEntries(
                            html, sub, source, "${net.label} (LAN)",
                        )
                    }
                }
                results.distinctBy { it.path.lowercase(Locale.ROOT) }
            }
            PackageSource.THEMES -> {
                val results = mutableListOf<PackageFileItem>()
                for (dir in listOf("/dev_hdd0/theme", "/dev_hdd0/packages")) {
                    val html = tryGetAdminText(p, WebmanEndpoints.browseDir(dir)) ?: continue
                    results += FileManagerParser.parseInstallableEntries(
                        html, dir, source, AppLocale.tr("Temas internos", "Internal themes"), extensions = setOf(".p3t"),
                    )
                }
                val roots = tryGetAdminText(p, WebmanEndpoints.ROOT)
                    ?.let { FileManagerParser.parseRoots(it) }
                    ?.filter { it.type == StorageRootType.USB }
                    .orEmpty()
                for (usb in roots) {
                    for (sub in listOf("${usb.path}/theme", "${usb.path}/themes", usb.path)) {
                        val html = tryGetAdminText(p, WebmanEndpoints.browseDir(sub)) ?: continue
                        results += FileManagerParser.parseInstallableEntries(
                            html, sub, source, usb.label, extensions = setOf(".p3t"),
                        )
                    }
                }
                results.distinctBy { it.path.lowercase(Locale.ROOT) }
            }
            PackageSource.LOCAL_WEB_SERVER -> emptyList()
        }
    }

    override suspend fun installPackage(path: String, deleteAfter: Boolean, conditional: Boolean): Result<String> = withActive { p ->
        val html = sendPackageInstall(p, path, deleteAfter, conditional)
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("O console não aceitou instalar o pacote.", "The console rejected the package installation."))
        clean.ifBlank {
            if (deleteAfter) AppLocale.tr("Comando de instalação enviado (instalador será removido após instalar).", "Install command sent. The console removes the package file after installation.")
            else AppLocale.tr("Comando de instalação enviado ao console (arquivo preservado).", "Install command sent to the console. The package file will be kept.")
        }
    }

    override suspend fun installPackageVerified(
        path: String,
        deleteAfter: Boolean,
        conditional: Boolean,
    ): PackageOperationResult = withActive { p ->
        val packagePath = "/" + path.trim().trimStart('/').trimEnd('/')
        val parentDir = packagePath.substringBeforeLast('/').ifBlank { "/" }
        val fileName = packagePath.substringAfterLast('/')
        if (!fileName.endsWith(".pkg", ignoreCase = true) && !fileName.endsWith(".p3t", ignoreCase = true)) {
            return@withActive PackageOperationResult(
                PackageOperationStatus.FAILED,
                AppLocale.tr("Selecione um arquivo de pacote ou de tema.", "Select a package or theme file."),
            )
        }
        val upperName = fileName.uppercase(Locale.ROOT)
        val titleId = (StatusParser.TITLE_ID_ANY.find(upperName)
            ?: StatusParser.TITLE_ID_ANY.find(upperName.replace('_', ' ')))
            ?.value?.replace("-", "")?.replace("_", "")
        val expectedTarget = titleId?.let { "$INSTALLED_CONTENT_DIR/$it" }
        val existedBefore = if (!deleteAfter && expectedTarget != null) {
            installedDirectoryExists(p, expectedTarget)
        } else {
            null
        }

        val response = resultOf { sendPackageInstall(p, packagePath, deleteAfter, conditional) }
        val error = response.exceptionOrNull()
        val html = response.getOrNull().orEmpty()
        val body = Ps3MapiParser.parseSimpleHtmlResult(html)
        val rejection = (error as? WebmanException.BadResponse)?.serverDetail ?: body
        val explicitError = hasExplicitInstallError(rejection)
        val rejectionDetail = if (explicitError) rejection.substringAfter(':').trimStart() else rejection
        val notInMenu = rejectionDetail.startsWith("Not in XMB", ignoreCase = true) ||
            explicitError && rejectionDetail.startsWith("install from XMB", ignoreCase = true)

        if (isPackageCommandRejection(error) || explicitError || notInMenu) {
            val detail = when {
                notInMenu -> AppLocale.tr(
                    "Retorne ao menu principal (XMB) do console antes de instalar o pacote.",
                    "Return to the console’s main menu (XMB) before installing the package.",
                )
                error != null && isPackageCommandRejection(error) -> error.message.orEmpty()
                else -> AppLocale.tr("O console recusou a instalação do pacote.", "The console rejected the package installation.")
            }
            return@withActive PackageOperationResult(PackageOperationStatus.FAILED, detail)
        }

        val listingTarget = if (conditional && response.isSuccess) {
            conditionalInstallTarget(html, body)
        } else {
            null
        }
        if (listingTarget != null) {
            return@withActive PackageOperationResult(
                PackageOperationStatus.COMPLETED,
                AppLocale.tr("Conteúdo já está instalado no console.", "Content is already installed on the console."),
                installTargetPath = listingTarget,
            )
        }

        val target = INSTALL_TARGET_LINE.find(body)?.groupValues?.get(1)
            ?.let(::normalizeInstallTarget) ?: expectedTarget
        if (deleteAfter && packageFileExists(p, parentDir, fileName) == false) {
            return@withActive PackageOperationResult(
                PackageOperationStatus.COMPLETED,
                AppLocale.tr("Pacote instalado e instalador removido.", "Package installed and installer removed."),
                installTargetPath = target,
            )
        }

        val taskKind = getStatus(p).getOrNull()?.activeTask?.kind.orEmpty()
        val installerActive = taskKind.startsWith("Installing", ignoreCase = true) ||
            taskKind.startsWith("Instalando", ignoreCase = true) ||
            taskKind.startsWith("Downloading", ignoreCase = true) ||
            taskKind.startsWith("Baixando", ignoreCase = true)
        val installerStarted = response.isSuccess && startsWithInstallOrDownload(body)
        val inProgress = PackageOperationResult(
            PackageOperationStatus.IN_PROGRESS,
            AppLocale.tr(
                "O instalador do console está em execução. Acompanhe o progresso e confirme a conclusão na TV (XMB).",
                "The console installer is running. Follow its progress and confirm completion on TV (XMB).",
            ),
            installTargetPath = target,
        )
        if (installerActive) return@withActive inProgress

        if (!deleteAfter && target != null && target.equals(expectedTarget, ignoreCase = true) && existedBefore == false &&
            installedDirectoryExists(p, target) == true
        ) {
            return@withActive PackageOperationResult(
                PackageOperationStatus.COMPLETED,
                AppLocale.tr("Pacote instalado no console.", "Package installed on the console."),
                installTargetPath = target,
            )
        }

        if (!deleteAfter && installerStarted) return@withActive inProgress
        PackageOperationResult(
            PackageOperationStatus.UNCONFIRMED,
            AppLocale.tr(
                "Não foi possível confirmar se a instalação iniciou ou concluiu. Verifique na TV/XMB.",
                "Could not confirm whether installation started or completed. Check on TV/XMB.",
            ),
            installTargetPath = target,
        )
    }.getOrElse { PackageOperationResult(PackageOperationStatus.FAILED, it.message.orEmpty()) }

    private suspend fun sendPackageInstall(
        profile: Ps3Profile,
        path: String,
        deleteAfter: Boolean,
        conditional: Boolean,
    ): String {
        val endpoint = when {
            conditional -> WebmanEndpoints.installPkgConditional(path)
            deleteAfter -> WebmanEndpoints.installPkgDeleteAfter(path)
            else -> WebmanEndpoints.installPkgPreserve(path)
        }
        return withAdminRetry(profile) { client.getPackageCommandText(profile, endpoint) }
    }

    private fun normalizeInstallTarget(text: String): String? =
        INSTALL_TARGET_PATH.find(text)?.groupValues?.get(1)?.let { "$INSTALLED_CONTENT_DIR/$it" }

    private fun conditionalInstallTarget(html: String, body: String): String? {
        val doc = Jsoup.parse(html)
        if (doc.selectFirst("table#files") == null) return null
        val base = doc.selectFirst("base[href]")?.attr("href").orEmpty()
        return normalizeInstallTarget(base) ?: body.lineSequence()
            .firstOrNull { it.isNotBlank() }?.let(::normalizeInstallTarget)
    }

    private suspend fun installedDirectoryExists(profile: Ps3Profile, target: String): Boolean? =
        try {
            listDirectoryFor(profile, target, verifyListing = true)
            true
        } catch (_: WebmanException.NotFound) {
            false
        } catch (_: WebmanException) {
            null
        }

    override suspend fun installPackageFromUrl(url: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getPackageCommandText(p, WebmanEndpoints.installPkgFromUrl(url)) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("O console retornou erro ao solicitar a URL do pacote.", "The console returned an error when requesting the package URL."))
        clean.ifBlank { AppLocale.tr("Comando de instalação por URL enviado ao console.", "Install URL sent to the console.") }
    }

    override suspend fun installPackagesInDirectory(dirPath: String, deleteAfter: Boolean): Result<String> = withActive { p ->
        val html = withAdminRetry(p) {
            client.getPackageCommandText(p, WebmanEndpoints.installPkgBatch(dirPath, deleteAfter))
        }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível concluir a instalação em lote.", "Could not complete the batch installation."))
        clean.ifBlank {
            if (deleteAfter && dirPath.trimEnd('/') == WebmanEndpoints.HDD_PACKAGES_DIR) {
                AppLocale.tr("Instalação em lote iniciada (removendo originais após instalar).", "Batch installation started. The console removes each package file after installation.")
            } else {
                AppLocale.tr("Instalação em lote iniciada (preservando os originais).", "Batch installation started. The console keeps the original files.")
            }
        }
    }

    override suspend fun downloadRemoteFile(url: String, targetDir: String?): Result<String> = withActive { p ->
        val endpoint = WebmanEndpoints.downloadTo(url, targetDir)
        val html = withAdminRetry(p) { client.getPackageCommandText(p, endpoint) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível iniciar o download remoto.", "Could not start the remote download."))
        clean.ifBlank { AppLocale.tr("Download enviado ao gerenciador do console.", "Download sent to the console’s download manager.") }
    }

    override suspend fun deletePackage(path: String): Result<Unit> = deleteEntry(path)

    override suspend fun deletePackageVerified(path: String): PackageOperationResult = withActive { p ->
        val packagePath = "/" + path.trim().trimStart('/').trimEnd('/')
        val parentDir = packagePath.substringBeforeLast('/').ifBlank { "/" }
        val fileName = packagePath.substringAfterLast('/')
        if (!fileName.endsWith(".pkg", ignoreCase = true) || '*' in packagePath) {
            return@withActive PackageOperationResult(
                PackageOperationStatus.FAILED,
                AppLocale.tr("Selecione um único arquivo .pkg para excluir.", "Select a single .pkg file to delete."),
            )
        }
        val response = resultOf {
            withAdminRetry(p) { client.getPackageCommandText(p, WebmanEndpoints.deletePath(packagePath)) }
        }
        val error = response.exceptionOrNull()
        if (isPackageCommandRejection(error)) {
            return@withActive PackageOperationResult(PackageOperationStatus.FAILED, error?.message.orEmpty())
        }
        val body = response.getOrNull()?.let(Ps3MapiParser::parseSimpleHtmlResult)
            ?: (error as? WebmanException.BadResponse)?.serverDetail.orEmpty()
        val explicitDeleteError = hasDeleteErrorPrefix(body)

        var stillExists = packageFileExists(p, parentDir, fileName)
        if (stillExists == true && response.isSuccess && !explicitDeleteError) {
            delay(250)
            stillExists = packageFileExists(p, parentDir, fileName)
        }
        when (stillExists) {
            false -> PackageOperationResult(
                PackageOperationStatus.COMPLETED,
                AppLocale.tr("Arquivo de pacote excluído com sucesso.", "Package file deleted successfully."),
            )
            true -> PackageOperationResult(
                PackageOperationStatus.FAILED,
                AppLocale.tr(
                    "O arquivo permanece no console e não foi excluído.",
                    "The file is still on the console and was not deleted.",
                ),
            )
            null -> PackageOperationResult(
                PackageOperationStatus.UNCONFIRMED,
                AppLocale.tr(
                    "Não foi possível confirmar se o pacote foi excluído. Atualize a lista para verificar.",
                    "Could not confirm whether the package was deleted. Refresh the list to verify.",
                ),
            )
        }
    }.getOrElse { PackageOperationResult(PackageOperationStatus.FAILED, it.message.orEmpty()) }

    private suspend fun packageFileExists(profile: Ps3Profile, dir: String, fileName: String): Boolean? =
        resultOf { listDirectoryFor(profile, dir, verifyListing = true) }.getOrNull()?.any {
            it.path.substringAfterLast('/') == fileName
        }

    private fun isPackageCommandRejection(error: Throwable?): Boolean =
        error is WebmanException.AdminRequired || error is WebmanException.InvalidAdminPassword ||
            error is WebmanException.Forbidden || error is WebmanException.InvalidAddress ||
            error is WebmanException.NotFound || error is WebmanException.Offline

    // ---------------------------------------------------------------- arquivos

    override suspend fun listStorageRoots(): Result<List<StorageRoot>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.ROOT, slow = true) }
        FileManagerParser.parseRoots(html)
    }

    override suspend fun listDirectory(path: String): Result<List<FileEntry>> = withActive { p ->
        listDirectoryFor(p, path)
    }

    private suspend fun listDirectoryFor(
        profile: Ps3Profile,
        path: String,
        verifyListing: Boolean = false,
    ): List<FileEntry> {
        val html = withAdminRetry(profile) { client.getText(profile, WebmanEndpoints.browseDir(path), slow = true) }
        if (verifyListing) {
            val doc = Jsoup.parse(html)
            val listingPath = doc.selectFirst("base[href]")?.attr("href")
                ?.let(WebmanUrlCodec::decode)?.trimEnd('/')
            if (doc.selectFirst("table#files") == null || listingPath != null && listingPath != path.trimEnd('/')) {
                throw WebmanException.BadResponse(AppLocale.tr(
                    "O console não retornou uma listagem da pasta.",
                    "The console did not return a directory listing.",
                ))
            }
        }
        return FileManagerParser.parseDirectory(html, path)
    }

    override suspend fun searchInDir(dirPath: String, query: String): Result<List<FileEntry>> = withActive { p ->
        val cleanQuery = query.trim()
        require(cleanQuery.isNotEmpty()) { AppLocale.tr("Informe um termo de busca.", "Enter a search term.") }
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.searchInDir(dirPath, cleanQuery), slow = true) }
        FileManagerParser.parseDirectory(html, dirPath)
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<Unit> = withActive { p ->
        val cleanName = name.trim().replace('/', '_')
        require(cleanName.isNotEmpty()) { AppLocale.tr("Nome de pasta inválido.", "Invalid folder name.") }
        val full = parentPath.trimEnd('/') + "/" + cleanName
        withAdminRetry(p) { client.getText(p, WebmanEndpoints.mkdir(full)) }
        Unit
    }

    override suspend fun createDefaultIsoFolders(): Result<Unit> =
        command(WebmanEndpoints.MKDIR_DEFAULTS, slow = true)

    override suspend fun ripDiscToHdd(dstDir: String): Result<Unit> =
        command(WebmanEndpoints.ripBdvd(dstDir), slow = true)

    override suspend fun readTextFile(path: String): Result<String> = withActive { p ->
        withAdminRetry(p) { client.getText(p, WebmanEndpoints.browseDir(path), slow = true) }
    }

    override suspend fun saveTextFile(path: String, content: String): Result<Unit> = withActive { p ->
        saveTextFileForProfile(p, path, content)
    }

    private suspend fun saveTextFileForProfile(p: Ps3Profile, path: String, content: String) {
        val cleanPath = if (path.startsWith("/")) path.trim() else "/${path.trim()}"
        val editEndpoint = WebmanEndpoints.editSave(cleanPath, content)
        if (editEndpoint.toByteArray(Charsets.UTF_8).size <= WebmanEndpoints.MAX_EDIT_URL_BYTES) {
            try {
                withAdminRetry(p) { client.getText(p, editEndpoint, slow = true) }
                return
            } catch (e: WebmanException.Http) {
                if (e.code != 501) throw e
                // Em edições Lite sem /edit.ps3 (HTTP 501), recorre ao FTP abaixo.
            }
        }
        val bytes = content.toByteArray(Charsets.UTF_8)
        val ftpReady = ensureFtpRunning(p).getOrElse { err ->
            throw WebmanException.BadResponse(err.message ?: AppLocale.tr("Serviço FTP indisponível para salvar arquivo.", "The FTP service is unavailable for saving the file."))
        }
        if (!ftpReady) throw WebmanException.BadResponse(AppLocale.tr("Não foi possível iniciar o servidor FTP.", "Could not start the FTP server."))
        uploadWithStartupRetry(
            profile = p,
            remotePath = cleanPath,
            totalBytes = bytes.size.toLong(),
            openInputStream = { ByteArrayInputStream(bytes) },
        )
    }

    private suspend fun uploadWithStartupRetry(
        profile: Ps3Profile,
        remotePath: String,
        totalBytes: Long,
        openInputStream: () -> ByteArrayInputStream,
    ) {
        val port = ftpPortFor(profile)
        var attempt = 0
        while (true) {
            try {
                ftpClient.upload(
                    host = profile.host,
                    port = port,
                    password = profile.adminPassword,
                    remotePath = remotePath,
                    totalBytes = totalBytes,
                    openInputStream = openInputStream,
                    onProgress = {},
                )
                return
            } catch (e: ConnectException) {
                if (attempt++ >= 2) throw e
                delay(500L)
            }
        }
    }

    override suspend fun searchFilesRecursive(dirPath: String, query: String): Result<List<FileEntry>> = withActive { p ->
        val cleanQuery = query.trim()
        require(cleanQuery.isNotEmpty()) { AppLocale.tr("Informe um termo de busca.", "Enter a search term.") }
        val raw = withAdminRetry(p) {
            client.getText(p, WebmanEndpoints.searchRecursiveJson(dirPath, cleanQuery), slow = true)
        }
        FileManagerParser.parseRecursiveSearchJson(raw)
    }

    override suspend fun loadSprxFile(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) {
            client.getText(p, WebmanEndpoints.loadPrxNoToggle(path), slow = true)
        }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível carregar o plugin PRX.", "Could not load the PRX plugin."))
        clean.ifBlank { AppLocale.tr("Plugin carregado no VSH.", "Plugin loaded in VSH.") }
    }

    override suspend fun renameEntry(srcPath: String, newName: String): Result<Unit> = withActive { p ->
        val cleanName = newName.trim().replace('/', '_')
        require(cleanName.isNotEmpty()) { AppLocale.tr("Nome inválido.", "Invalid name.") }
        val parent = srcPath.trimEnd('/').substringBeforeLast('/', "")
        val dstPath = if (parent.isEmpty()) "/$cleanName" else "$parent/$cleanName"
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.rename(srcPath, dstPath)) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível renomear o item.", "Could not rename the item."))
        Unit
    }

    override suspend fun deleteEntry(path: String): Result<Unit> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.deletePath(path), slow = true) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível excluir o item no console.", "Could not delete the item on the console."))
        Unit
    }

    override suspend fun removeEmptyDir(path: String): Result<Unit> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.rmdir(path), slow = true) }
        throwIfConsoleBodyError(html, AppLocale.tr("A pasta não está vazia ou não pôde ser removida.", "The folder is not empty or could not be removed."))
        Unit
    }

    override suspend fun swapFiles(srcPath: String, dstPath: String): Result<Unit> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.swapFiles(srcPath, dstPath), slow = true) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível trocar os arquivos.", "Could not swap the files."))
        Unit
    }

    override suspend fun chmodEntry(path: String, octalMode: String?): Result<Unit> {
        val ep = if (octalMode.isNullOrBlank()) WebmanEndpoints.chmod(path) else WebmanEndpoints.chmodWithMode(path, octalMode)
        return command(ep, slow = true)
    }

    override suspend fun getFolderSize(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.stat(path), slow = true) }
        FileManagerParser.parseStatResult(html)
    }

    override suspend fun copyEntry(srcPath: String, dstPath: String, overwrite: Boolean): Result<Unit> =
        command(WebmanEndpoints.copy(srcPath, dstPath, overwrite), slow = true)

    override suspend fun moveEntry(srcPath: String, dstPath: String): Result<Unit> =
        command(WebmanEndpoints.move(srcPath, dstPath), slow = true)

    override suspend fun zipFolder(srcDir: String, dstDir: String?): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.doZip(srcDir, dstDir), slow = true) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível compactar a pasta no console.", "Could not compress the folder on the console."))
        val baseName = srcDir.trimEnd('/').substringAfterLast('/').ifBlank { "arquivo" }
        val cleanDst = dstDir?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        if (cleanDst != null) "$cleanDst/$baseName.zip" else "${srcDir.trimEnd('/')}.zip"
    }

    override suspend fun unzipEntry(zipPath: String, dstDir: String?): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.unzip(zipPath, dstDir), slow = true) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível extrair o arquivo compactado.", "Could not extract the archive."))
        clean.ifBlank { AppLocale.tr("Descompactação iniciada/concluída.", "Archive extraction accepted by the console.") }
    }

    override suspend fun calculateMd5(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.md5(path), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Cálculo de MD5 concluído.", "MD5 calculation completed.") }
    }

    override suspend fun viewParamSfo(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.viewParamSfo(path)) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Sem metadados legíveis neste PARAM.SFO.", "No readable metadata was found in this PARAM.SFO.") }
    }

    override suspend fun patchParamSfo(path: String, key: String, operator: String, value: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.patchParamSfo(path, key, operator, value), slow = true) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível editar o PARAM.SFO.", "Could not edit PARAM.SFO."))
        clean.ifBlank { AppLocale.tr("PARAM.SFO atualizado (backup .bak criado no console).", "PARAM.SFO updated. The console created a .bak backup.") }
    }

    override suspend fun inspectFileHex(path: String, offsetHex: String, find: String?): Result<HexViewResult> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.hexView(path, offsetHex, find), slow = true) }
        FileManagerParser.parseHexViewPage(html, path, offsetHex)
    }

    override suspend fun runScript(scriptPath: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.runScript(scriptPath), slow = true) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Falha ao executar o script no console.", "Could not run the script on the console."))
        clean.ifBlank { AppLocale.tr("Script enviado para execução no console.", "Script sent to the console.") }
    }

    override suspend fun usbFakeEject(usbPath: String): Result<Unit> =
        command(WebmanEndpoints.usbFakeEject(usbPath), slow = true)

    override suspend fun usbFakeInsert(usbPath: String): Result<Unit> =
        command(WebmanEndpoints.usbFakeInsert(usbPath), slow = true)

    override suspend fun abortFileCopy(): Result<Unit> = command(WebmanEndpoints.ABORT_COPY)

    override fun ftpPortFor(profile: Ps3Profile): Int =
        ftpPortsByKey[profile.connectionKey()] ?: WebmanFtpClient.DEFAULT_FTP_PORT

    override suspend fun ensureFtpRunning(profile: Ps3Profile?): Result<Boolean> {
        val p = profile ?: _activeProfile.value
            ?: return Result.failure(IllegalStateException(AppLocale.tr("Nenhum console selecionado.", "No console selected.")))
        return resultOf {
            try {
                val statusHtml = tryGetAdminText(p, WebmanEndpoints.NETSTATUS_FTP) ?: ""
                if (Ps3MapiParser.parseNetworkServiceEnabled(statusHtml) == true) {
                    return@resultOf true
                }
                withAdminRetry(p) { client.getText(p, WebmanEndpoints.NETSTATUS_START_FTP) }
                delay(450L)
                val confirmHtml = tryGetAdminText(p, WebmanEndpoints.NETSTATUS_FTP) ?: ""
                Ps3MapiParser.parseNetworkServiceEnabled(confirmHtml) ?: true
            } catch (e: WebmanException.Http) {
                if (e.code == 501) {
                    // Edição Lite não possui /netstatus.ps3: tentar conexão FTP direta.
                    true
                } else {
                    throw e
                }
            }
        }
    }

    // ---------------------------------------------------------------- funções e catálogo dinâmico

    override suspend fun sendVpad(buttonsRaw: String): Result<Unit> =
        command(WebmanEndpoints.vpad(buttonsRaw))

    override suspend fun sendCombo(buttonsRaw: String): Result<Unit> =
        command(WebmanEndpoints.combo(buttonsRaw))

    override suspend fun getFpsCounterEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.VSH_PLUGINS_MAPI) }
        Ps3MapiParser.parseFpsEnabled(html)
    }

    override suspend fun toggleFpsCounter(): Result<Unit> = command(WebmanEndpoints.FPS_TOGGLE)

    override suspend fun openVshMenu(): Result<Unit> = command(WebmanEndpoints.OPEN_VSH_MENU)

    override suspend fun openSlaunch(): Result<Unit> = command(WebmanEndpoints.OPEN_SLAUNCH)

    override suspend fun showInfoPopupOnTv(): Result<Unit> = command(WebmanEndpoints.POPUP_INFO_ONCE)

    override suspend fun setPersistentInfoPopup(enabled: Boolean): Result<Unit> =
        command(if (enabled) WebmanEndpoints.POPUP_INFO_PERSIST_ON else WebmanEndpoints.POPUP_INFO_PERSIST_OFF)

    override suspend fun showWebmanVersionOnTv(): Result<Unit> = command(WebmanEndpoints.POPUP_VERSION)

    override suspend fun sendCustomTvMessage(
        message: String,
        icon: Int?,
        sound: Int?,
        bottomBar: Boolean,
    ): Result<Unit> {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException(AppLocale.tr("Digite uma mensagem para exibir na TV.", "Enter a message to display on TV.")))
        return command(WebmanEndpoints.popupCustom(trimmed, icon = icon, sound = sound, bottomBar = bottomBar))
    }

    override suspend fun sendConnectNotification(
        profile: Ps3Profile,
        message: String,
    ): Result<Unit> = resultOf {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return@resultOf
        client.getText(
            profile,
            WebmanEndpoints.popupCustom(trimmed, icon = 5, sound = 8, bottomBar = false),
        )
        Unit
    }

    override suspend fun showOverlayMessage(text: String): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException(AppLocale.tr("Digite o texto do overlay.", "Enter the overlay text.")))
        return command(WebmanEndpoints.popupOverlay(trimmed))
    }

    override suspend fun hideOverlayMessage(): Result<Unit> = command(WebmanEndpoints.POPUP_OVERLAY_OFF)

    override suspend fun openConsoleBrowser(url: String, useWebkit: Boolean): Result<Unit> {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
            return Result.failure(IllegalArgumentException(AppLocale.tr("Informe uma URL iniciando com http:// ou https://.", "Enter a URL starting with http:// or https://.")))
        }
        return command(WebmanEndpoints.openConsoleBrowser(trimmed, useWebkit))
    }

    override suspend fun runXmbShortcut(endpoint: String): Result<Unit> {
        val allowed = setOf(
            WebmanEndpoints.XMB_HOME,
            WebmanEndpoints.XMB_HOME_REFRESH,
            WebmanEndpoints.XMB_EJECT,
            WebmanEndpoints.XMB_INSERT,
            WebmanEndpoints.XMB_MUSIC,
            WebmanEndpoints.XMB_VIDEO,
        )
        if (endpoint !in allowed) {
            return Result.failure(IllegalArgumentException(AppLocale.tr("Atalho de XMB não permitido.", "This main menu (XMB) shortcut is unavailable.")))
        }
        return command(endpoint)
    }

    override suspend fun getSysBgmEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.SYS_BGM_STATUS) }
        Ps3MapiParser.parseNetworkServiceEnabled(html)
    }

    override suspend fun setSysBgm(enable: Boolean?): Result<Boolean> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.setSysBgm(enable)) }
        Ps3MapiParser.parseNetworkServiceEnabled(html) ?: (enable ?: true)
    }

    override suspend fun captureXmbScreenshot(fast: Boolean): Result<ByteArray> = withActive { p ->
        val path = if (fast) WebmanEndpoints.XMB_SCREENSHOT_FAST else WebmanEndpoints.XMB_SCREENSHOT_FULL
        val bytes = withAdminRetry(p) { client.getBytes(p, path, slow = true) }
        val isBmp = bytes.size >= 54 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()
        val isPng = bytes.size >= 24 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()
        val isJpg = bytes.size >= 24 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        if (!isBmp && !isPng && !isJpg) {
            val raw = String(bytes, Charsets.UTF_8)
            val parsed = Ps3MapiParser.parseSimpleHtmlResult(raw)
            val msg = if (raw.contains("Not in XMB", ignoreCase = true)) {
                AppLocale.tr("Captura de tela disponível apenas no menu principal (XMB).", "Screenshots are available from the main menu (XMB).")
            } else {
                parsed.ifBlank { AppLocale.tr("Não foi possível capturar a tela do XMB agora.", "Could not capture the main menu (XMB) right now.") }
            }
            throw WebmanException.BadResponse(msg)
        }
        bytes
    }

    override suspend fun enableIngameScreenshot(): Result<Unit> = command(WebmanEndpoints.ENABLE_INGAME_SCREENSHOT)

    override suspend fun toggleVideoRecording(): Result<String> = toggleVideoRecordingWithPreset(null)

    override suspend fun toggleVideoRecordingWithPreset(presetQuery: String?): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.videoRec(presetQuery), slow = true) }
        val res = Ps3MapiParser.parseVideoRecResult(html)
        val cachedXmb = (_connectionState.value as? ConnectionState.Online)?.status?.isXmb == true
        if (res.isRecording == false && res.recordedFilePath == null && cachedXmb) {
            AppLocale.tr("Gravação de vídeo disponível apenas com um jogo em execução.", "Video recording is available while a game is running.")
        } else {
            res.message
        }
    }

    override suspend fun exitRunningGame(): Result<Unit> = command(WebmanEndpoints.EXIT_GAME, slow = true)

    override suspend fun reloadRunningGame(): Result<Unit> = command(WebmanEndpoints.RELOAD_GAME, slow = true)

    override suspend fun setRsxPaused(paused: Boolean): Result<Unit> =
        command(if (paused) WebmanEndpoints.RSX_PAUSE else WebmanEndpoints.RSX_CONTINUE)

    override suspend fun getRsxClocks(): Result<RsxClockState> = withActive { p ->
        val mapi = tryGetAdminText(p, WebmanEndpoints.PS3MAPI_GET_RSX_CLOCK)
        val parsedMapi = mapi?.let { Ps3MapiParser.parseRsxClockResponse(it) }
        if (parsedMapi != null && parsedMapi.supported) return@withActive parsedMapi
        val html = tryGetAdminText(p, WebmanEndpoints.RSX_CLOCK_PAGE) ?: ""
        Ps3MapiParser.parseRsxClockResponse(html)
    }

    override suspend fun setRsxClocks(coreMhz: Int?, vramMhz: Int?, vram2Mhz: Int?): Result<RsxClockState> = withActive { p ->
        when {
            coreMhz != null && vramMhz != null -> {
                withAdminRetry(p) {
                    client.getText(p, WebmanEndpoints.setRsxClocksAtomic(coreMhz, vramMhz, vram2Mhz), slow = true)
                }
            }
            else -> {
                if (coreMhz != null) {
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.setGpuClock(coreMhz), slow = true) }
                }
                if (vramMhz != null) {
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.setVramClock(vramMhz), slow = true) }
                }
                if (vram2Mhz != null) {
                    withAdminRetry(p) { client.getText(p, WebmanEndpoints.setVramClock2(vram2Mhz), slow = true) }
                }
            }
        }
        val verify = tryGetAdminText(p, WebmanEndpoints.PS3MAPI_GET_RSX_CLOCK)
            ?: withAdminRetry(p) { client.getText(p, WebmanEndpoints.RSX_CLOCK_PAGE, slow = true) }
        Ps3MapiParser.parseRsxClockResponse(verify)
    }

    override suspend fun getThermalChart(): Result<List<ThermalChartPoint>> = withActive { p ->
        val html = try {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.CPU_RSX_CHART_HTML, slow = true) }
        } catch (_: WebmanException.NotFound) {
            return@withActive emptyList()
        }
        Ps3MapiParser.parseThermalChartHtml(html)
    }

    override suspend fun getDevBlindEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.DEV_BLIND_STATUS) }
        Ps3MapiParser.parseDevBlindEnabled(html)
    }

    override suspend fun setDevBlind(enabled: Boolean): Result<Unit> =
        command(WebmanEndpoints.devBlind(enabled))

    override suspend fun restartWithMode(mode: WebmanEndpoints.RestartMode): Result<Unit> =
        powerCommand(WebmanEndpoints.restart(mode))

    override suspend fun shutdownConsole(powerOff: Boolean): Result<Unit> =
        powerCommand(WebmanEndpoints.shutdown(powerOff))

    override suspend fun fixClock(): Result<Unit> = command(WebmanEndpoints.fixClockTicks(), slow = true)

    override suspend fun getConsoleDiagnostics(): Result<ConsoleDiagnostics> = withActive { p ->
        val minVer = tryGetAdminText(p, WebmanEndpoints.MIN_VERSION)
            ?.let { Ps3MapiParser.parseMinVersionResult(it) }
            ?.ifBlank { null }
        val bdInfo = tryGetAdminText(p, WebmanEndpoints.BD_INFO)
            ?.let { Ps3MapiParser.parseBdInfoResult(it) }
            ?.ifBlank { null }
        val clock = tryGetAdminText(p, WebmanEndpoints.PS3MAPI_CLOCK_INFO)
            ?.let { Ps3MapiParser.parseClockJson(it) }
        ConsoleDiagnostics(
            minFirmwareVersion = minVer,
            bdDriveInfo = bdInfo,
            clockInfo = clock,
        )
    }

    override suspend fun lookupErrorCode(code: String): Result<String> = withActive { p ->
        val cleaned = code.trim()
        if (cleaned.isEmpty()) throw IllegalArgumentException(AppLocale.tr("Informe um código de erro (ex.: 80010002).", "Enter an error code, such as 80010002."))
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.errorLookup(cleaned)) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Sem descrição retornada para $cleaned.", "No description was returned for $cleaned.") }
    }

    override suspend fun clearHistory(): Result<Unit> = command(WebmanEndpoints.DELETE_HISTORY, slow = true)

    override suspend fun clearWmtmpCache(): Result<Unit> = command(WebmanEndpoints.DELETE_WMTMP, slow = true)

    override suspend fun resetWebmanConfig(): Result<Unit> = command(WebmanEndpoints.DELETE_WMCONFIG, slow = true)

    override suspend fun rebuildDatabase(): Result<Unit> = powerCommand(WebmanEndpoints.REBUILD_DB)

    override suspend fun enterRecoveryMode(): Result<Unit> = powerCommand(WebmanEndpoints.RECOVERY_MODE)

    override suspend fun getNoBdEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.NOBD_STATUS) }
        Ps3MapiParser.parseNoBdEnabled(html)
    }

    override suspend fun toggleNoBdPatch(): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.NOBD_TOGGLE) }
        when (Ps3MapiParser.parseNoBdEnabled(html)) {
            true -> AppLocale.tr("Patch noBD ativado.", "noBD patch enabled.")
            false -> AppLocale.tr("Patch noBD desativado.", "noBD patch disabled.")
            null -> Ps3MapiParser.parseSimpleHtmlResult(html)
                .lineSequence()
                .firstOrNull()
                ?: AppLocale.tr("Estado do patch noBD alternado.", "noBD patch state toggled.")
        }
    }

    override suspend fun listNetworkSources(): Result<List<StorageRoot>> = withActive { p ->
        listStorageRoots().getOrThrow().filter { it.type == StorageRootType.NETWORK }
    }

    override suspend fun mountNetworkSource(netPath: String): Result<Unit> {
        val normalized = if (netPath.endsWith("/.")) netPath else "${netPath.trimEnd('/')}/."
        return mount(WebmanEndpoints.MOUNT_PREFIX + normalized, autoPlay = false)
    }

    override suspend fun getNetworkServicesStatus(): Result<List<NetworkServiceStatus>> = withActive { p ->
        val services = listOf(
            "ftp" to AppLocale.tr("Servidor FTP", "FTP server"),
            "netsrv" to AppLocale.tr("Servidor LAN", "LAN server"),
            "ps3mapi" to "PS3MAPI",
            "artemis" to "Artemis",
        )
        services.mapNotNull { (id, label) ->
            val html = tryGetAdminText(p, WebmanEndpoints.netServiceStatus(id)) ?: return@mapNotNull null
            val enabled = Ps3MapiParser.parseNetworkServiceEnabled(html) ?: return@mapNotNull null
            NetworkServiceStatus(serviceId = id, label = label, enabled = enabled)
        }
    }

    override suspend fun setNetworkService(serviceId: String, start: Boolean): Result<Boolean> = withActive { p ->
        withAdminRetry(p) { client.getText(p, WebmanEndpoints.netServiceControl(serviceId, start)) }
        val statusHtml = withAdminRetry(p) { client.getText(p, WebmanEndpoints.netServiceStatus(serviceId)) }
        Ps3MapiParser.parseNetworkServiceEnabled(statusHtml) ?: start
    }

    override suspend fun resetNetworkService(serviceId: String): Result<Boolean> = withActive { p ->
        withAdminRetry(p) { client.getText(p, WebmanEndpoints.netServiceReset(serviceId), slow = true) }
        val statusHtml = withAdminRetry(p) { client.getText(p, WebmanEndpoints.netServiceStatus(serviceId)) }
        Ps3MapiParser.parseNetworkServiceEnabled(statusHtml) ?: true
    }

    override suspend fun setBlockServers(block: Boolean): Result<Unit> =
        command(if (block) WebmanEndpoints.BLOCK_SERVERS else WebmanEndpoints.RESTORE_SERVERS)

    override suspend fun setSyscallsDisabled(disable: Boolean): Result<Unit> =
        command(if (disable) WebmanEndpoints.DISABLE_SYSCALLS else WebmanEndpoints.RESTORE_SYSCALLS)

    override suspend fun remapPath(src: String, dst: String): Result<Unit> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.remap(src, dst)) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível mapear a pasta no console.", "Could not map the folder on the console."))
        Unit
    }

    override suspend fun unmapPath(src: String): Result<Unit> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.unmap(src)) }
        throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível remover o mapeamento.", "Could not remove the mapping."))
        Unit
    }

    override suspend fun unmapUsb000All(): Result<Unit> =
        command(WebmanEndpoints.UNMAP_USB000_ALL)

    override suspend fun getExtgdEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.EXTGD_STATUS) }
        Ps3MapiParser.parseExtgdEnabled(html)
    }

    override suspend fun toggleExtgd(enable: Boolean?): Result<Unit> =
        command(WebmanEndpoints.extgd(enable), slow = true)

    override suspend fun fixMountedGame(path: String): Result<String> = withActive { p ->
        try {
            val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.fixGame(path), slow = true) }
            val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível aplicar a correção ao jogo.", "Could not apply the fix to the game."))
            clean.ifBlank { AppLocale.tr("Correção aplicada ao jogo montado.", "Fix applied to the mounted game.") }
        } catch (e: WebmanException.Http) {
            if (e.code == 501) {
                throw WebmanException.BadResponse(AppLocale.tr("Esta versão do webMAN MOD não suporta correção de jogos (HTTP 501).", "This version of webMAN MOD does not support applying game fixes (HTTP 501)."))
            }
            throw e
        }
    }

    override suspend fun scanPrepNtfs(): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.REFRESH_PREP_NTFS, slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Varredura NTFS concluída.", "NTFS scan finished.") }
    }

    override suspend fun setUnlockHdd(enable: Boolean): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.unlockHdd(enable), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank {
            if (enable) AppLocale.tr("Espaço extra do HDD liberado.", "Extra disk space unlocked.") else AppLocale.tr("Reserva padrão do HDD restaurada.", "Default disk reserve restored.")
        }
    }

    override suspend fun getUpdatesCatalog(): Result<List<CatalogNode>> = withActive { p ->
        val menuXml = tryGetAdminText(p, WebmanEndpoints.WEBMAN_PT_XML)
            ?: tryGetAdminText(p, WebmanEndpoints.WEBMAN_XML)
        val menuRefs = menuXml?.let { WmAppsXmlParser.parseWebmanMenuUpdateRefs(it) }

        val targetPath = menuRefs?.wmAppsXmlPath ?: WebmanEndpoints.WM_APPS_XML
        val rootSeg = menuRefs?.rootSegmentId ?: "seg_apps_items"
        val appsXml = withAdminRetry(p) { client.getText(p, targetPath, slow = true) }
        val parsed = WmAppsXmlParser.parse(appsXml, rootSegmentId = rootSeg)

        val updateNode = menuRefs?.updatePkgNode
        if (updateNode != null && parsed.none { it.pkgUrl == updateNode.pkgUrl }) {
            listOf(updateNode) + parsed
        } else {
            parsed
        }
    }

    override suspend fun checkPackageAvailability(url: String): PackageAvailability = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext PackageAvailability.REMOVED
        }
        try {
            val headReq = Request.Builder().url(url).head().build()
            externalOkHttpClient.newCall(headReq).executeCancellable().use { resp ->
                when (resp.code) {
                    in 200..299 -> return@withContext PackageAvailability.AVAILABLE
                    404, 410 -> return@withContext PackageAvailability.REMOVED
                    405 -> Unit // tenta GET com Range: bytes=0-0 abaixo
                    else -> return@withContext PackageAvailability.CHECK_FAILED
                }
            }
            val getReq = Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
            externalOkHttpClient.newCall(getReq).executeCancellable().use { resp ->
                when (resp.code) {
                    in 200..299 -> PackageAvailability.AVAILABLE
                    404, 410 -> PackageAvailability.REMOVED
                    else -> PackageAvailability.CHECK_FAILED
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PackageAvailability.CHECK_FAILED
        }
    }

    override suspend fun unloadWebman(): Result<Unit> = powerCommand(WebmanEndpoints.QUIT_WEBMAN)
    override suspend fun uninstallWebman(): Result<Unit> = powerCommand(WebmanEndpoints.UNINSTALL_WEBMAN)

    override suspend fun isWebmanHelpAvailable(): Result<Boolean> = withActive { p ->
        val url = WebmanClient.buildUrl(p, WebmanEndpoints.HELP_HTML)
        val req = Request.Builder().url(url).get().build()
        try {
            withContext(Dispatchers.IO) {
                rawOkHttpClient.newCall(req).executeCancellable().use { resp ->
                    when (resp.code) {
                        200 -> {
                            val contentType = resp.header("Content-Type").orEmpty()
                            val sample = resp.peekBody(64L * 1024L).string()
                            val hasHtmlType = contentType.contains("text/html", ignoreCase = true) ||
                                contentType.contains("application/xhtml", ignoreCase = true)
                            val looksHtml = sample.contains("<html", ignoreCase = true) ||
                                sample.contains("<!doctype", ignoreCase = true) ||
                                sample.contains("<head", ignoreCase = true) ||
                                sample.contains("<body", ignoreCase = true) ||
                                sample.contains("<title", ignoreCase = true)
                            sample.isNotBlank() && (hasHtmlType || looksHtml)
                        }
                        404 -> false
                        403 -> throw WebmanException.Forbidden()
                        503 -> throw WebmanException.Busy()
                        else -> false
                    }
                }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (e: WebmanException) {
            throw e
        } catch (e: IOException) {
            throw WebmanClient.mapIoException(e)
        }
    }

    // ---------------------------------------------------------------- PS3MAPI

    override suspend fun triggerBuzzer(soundId: Int): Result<Unit> =
        command(WebmanEndpoints.buzzer(soundId))

    override suspend fun setLed(color: Int, mode: Int): Result<Unit> =
        command(WebmanEndpoints.led(color, mode))

    override suspend fun mapFolderMapi(src: String, dst: String): Result<Unit> =
        command(WebmanEndpoints.mapiMapPath(src, dst))

    override suspend fun unmapFolderMapi(src: String): Result<Unit> =
        command(WebmanEndpoints.mapiMapPath(src, ""))

    override suspend fun getRunningProcesses(): Result<List<Ps3ProcessInfo>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.GAME_PLUGINS_MAPI) }
        Ps3MapiParser.parseRunningProcesses(html)
    }

    override suspend fun getVshPlugins(): Result<List<VshPluginSlot>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.VSH_PLUGINS_MAPI) }
        Ps3MapiParser.parseVshPluginSlots(html)
    }

    override suspend fun loadVshPlugin(slot: Int, prxPath: String): Result<List<VshPluginSlot>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.vshPluginLoad(slot, prxPath)) }
        Ps3MapiParser.parseVshPluginSlots(html)
    }

    override suspend fun unloadVshPlugin(slot: Int): Result<List<VshPluginSlot>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.vshPluginUnload(slot)) }
        Ps3MapiParser.parseVshPluginSlots(html)
    }

    override suspend fun saveVshPluginsBootFile(slotType: Int): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.saveVshPluginsFile(slotType), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Lista de inicialização salva no console.", "Startup list saved on the console.") }
    }

    override suspend fun getSyscallsState(): Result<SyscallsState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.SYSCALLS_MAPI) }
        val parsed = Ps3MapiParser.parseSyscallsPage(html)
        if (parsed.syscall8Mode != null) {
            parsed
        } else {
            val html8 = tryGetAdminText(p, WebmanEndpoints.SYSCALL8_MAPI).orEmpty()
            if (html8.isBlank()) parsed else Ps3MapiParser.parseSyscallsPage(html + "\n" + html8)
        }
    }

    override suspend fun applySyscalls(
        disabledCodes: List<Int>,
        enableAll: Boolean,
        disableAll: Boolean,
    ): Result<SyscallsState> = withActive { p ->
        val html = withAdminRetry(p) {
            client.getText(p, WebmanEndpoints.submitSyscalls(disabledCodes, enableAll, disableAll), slow = true)
        }
        Ps3MapiParser.parseSyscallsPage(html)
    }

    override suspend fun setSyscall8Mode(mode: Int): Result<SyscallsState> = withActive { p ->
        val html = withAdminRetry(p) {
            client.getText(p, WebmanEndpoints.setSyscall8Mode(mode), slow = true)
        }
        Ps3MapiParser.parseSyscallsPage(html)
    }

    override suspend fun getIdpsPsid(): Result<Pair<String, String>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.SET_IDPS_MAPI) }
        Ps3MapiParser.parseIdpsPsidPage(html)
    }

    override suspend fun setIdpsPsid(
        idps1: String?,
        idps2: String?,
        psid1: String?,
        psid2: String?,
    ): Result<Pair<String, String>> = withActive { p ->
        val html = withAdminRetry(p) {
            client.getText(p, WebmanEndpoints.setIdpsPsid(idps1, idps2, psid1, psid2))
        }
        Ps3MapiParser.parseIdpsPsidPage(html)
    }

    override suspend fun getProcessModules(pidHex: String): Result<List<ProcessModuleInfo>> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.gamePluginsForProcess(pidHex)) }
        Ps3MapiParser.parseProcessModules(html)
    }

    override suspend fun loadProcessModule(pidHex: String, slot: Int, prxPath: String): Result<List<ProcessModuleInfo>> =
        withActive { p ->
            val html = withAdminRetry(p) {
                client.getText(p, WebmanEndpoints.gamePluginLoad(pidHex, slot, prxPath), slow = true)
            }
            Ps3MapiParser.parseProcessModules(html)
        }

    override suspend fun unloadProcessModule(
        pidHex: String,
        moduleSlotHex: String,
        sysFlag: Int,
    ): Result<List<ProcessModuleInfo>> =
        withActive { p ->
            val html = withAdminRetry(p) {
                client.getText(p, WebmanEndpoints.gamePluginUnload(pidHex, moduleSlotHex, sysFlag), slow = true)
            }
            Ps3MapiParser.parseProcessModules(html)
        }

    override suspend fun getArtemisState(): Result<ArtemisState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.ARTEMIS_HOME, slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun artemisAttach(): Result<ArtemisState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.ARTEMIS_ATTACH, slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun artemisDetach(): Result<ArtemisState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.ARTEMIS_DETACH, slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun artemisSaveCodes(path: String, code: String): Result<ArtemisState> = withActive { p ->
        val cleanPath = path.trim().ifBlank { WebmanEndpoints.ARTEMIS_CODELIST_FILE }
        saveTextFileForProfile(p, cleanPath, code)
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.artemisLoadNcl(cleanPath), slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun loadArtemisSlot(slot: String): Result<ArtemisState> = withActive { p ->
        val ep = when (slot.lowercase(Locale.ROOT)) {
            "l2" -> WebmanEndpoints.ARTEMIS_SLOT_L2_URL
            "r2" -> WebmanEndpoints.ARTEMIS_SLOT_R2_URL
            else -> WebmanEndpoints.ARTEMIS_HOME
        }
        val html = withAdminRetry(p) { client.getText(p, ep, slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun loadArtemisNcl(nclPath: String): Result<ArtemisState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.artemisLoadNcl(nclPath), slow = true) }
        Ps3MapiParser.parseArtemisState(html)
    }

    override suspend fun readArtemisLog(): Result<String> = readTextFile(WebmanEndpoints.ARTEMIS_LOG_FILE)

    // ---------------------------------------------------------------- Diagnóstico estendido, Kernel, Memória, KLIC, Extras

    override suspend fun getExtendedSystemInfo(): Result<ExtendedSystemInfo> = withActive { p ->
        fun sysText(raw: String?): String? = raw?.let { Ps3MapiParser.parsePs3MapiPlainResponse(it) }
        val core = sysText(tryGetAdminText(p, WebmanEndpoints.PS3MAPI_CORE_VERSION))
        val server = sysText(tryGetAdminText(p, WebmanEndpoints.PS3MAPI_SERVER_VERSION))
        val fwVer = sysText(tryGetAdminText(p, WebmanEndpoints.PS3MAPI_FW_VERSION))
        val fwType = sysText(tryGetAdminText(p, WebmanEndpoints.PS3MAPI_FW_TYPE))
        val flash = sysText(tryGetAdminText(p, WebmanEndpoints.ps3mapiSysInfo(11)))
        val cobra = sysText(tryGetAdminText(p, WebmanEndpoints.ps3mapiSysInfo(6)))
        val userHome = sysText(tryGetAdminText(p, WebmanEndpoints.ps3mapiSysInfo(15)))
        val lanMac = sysText(tryGetAdminText(p, WebmanEndpoints.ps3mapiSysInfo(1)))
        val wlanMac = sysText(tryGetAdminText(p, WebmanEndpoints.ps3mapiSysInfo(2)))
        ExtendedSystemInfo(
            coreVersion = core,
            serverVersion = server,
            fwVersion = fwVer,
            fwType = fwType,
            flashType = flash,
            cobraVersion = cobra,
            activeUserHome = userHome,
            lanMac = lanMac,
            wlanMac = wlanMac,
        )
    }

    override suspend fun getXRegistrySummary(): Result<XRegistrySummary> = withActive { p ->
        val bytes = withAdminRetry(p) { client.getBytes(p, WebmanEndpoints.XREGISTRY_SYS, slow = true, forceClose = true) }
        XRegistryParser.parseSystemSummary(bytes)
    }

    override suspend fun getKernelPlugins(): Result<KernelPluginsState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.KERNEL_PLUGINS_MAPI, slow = true) }
        Ps3MapiParser.parseKernelPluginsPage(html)
    }

    override suspend fun loadKernelPlugin(slot: Int, binPath: String): Result<KernelPluginsState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.kernelPluginLoad(slot, binPath), slow = true) }
        Ps3MapiParser.parseKernelPluginsPage(html)
    }

    override suspend fun unloadKernelPlugin(slot: Int): Result<KernelPluginsState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.kernelPluginUnload(slot), slow = true) }
        Ps3MapiParser.parseKernelPluginsPage(html)
    }

    override suspend fun saveKernelPluginsBoot(noCobra: Boolean): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.saveKernelPluginsBoot(noCobra), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Lista de inicialização de kernel salva no console.", "Kernel startup list saved on the console.") }
    }

    override suspend fun inspectMemoryHex(proc: String, addrHex: String, len: Int): Result<MemoryHexResult> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.getMemHex(proc, addrHex, len), slow = true) }
        Ps3MapiParser.parseMemoryHexPage(html, proc, addrHex)
    }

    override suspend fun peekLvMemory(level: Int, addrHex: String): Result<MemoryHexResult> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.peekLv(level, addrHex), slow = true) }
        Ps3MapiParser.parseMemoryHexPage(html, if (level <= 1) "LV1" else "LV2", addrHex)
    }

    override suspend fun findLvMemory(level: Int, addrHex: String, pattern: String): Result<MemoryHexResult> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.findLv(level, addrHex, pattern), slow = true) }
        Ps3MapiParser.parseMemoryHexPage(html, if (level <= 1) "Busca LV1" else "Busca LV2", addrHex)
    }

    override suspend fun dumpMemory(target: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.dumpMemory(target), slow = true) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Falha ao exportar memória para o disco do console.", "Could not export memory to the console’s drive."))
        clean.ifBlank { AppLocale.tr("Dump de memória ($target) gravado no disco do console.", "Memory dump ($target) saved to the console’s drive.") }
    }

    override suspend fun getKlicState(): Result<KlicState> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.KLIC_STATUS, slow = true) }
        Ps3MapiParser.parseKlicPage(html)
    }

    override suspend fun setKlicMode(mode: String): Result<KlicState> = withActive { p ->
        val ep = when (mode.lowercase(Locale.ROOT)) {
            "log" -> WebmanEndpoints.KLIC_LOG_NOW
            "auto" -> WebmanEndpoints.KLIC_AUTO
            else -> WebmanEndpoints.KLIC_OFF
        }
        val html = withAdminRetry(p) { client.getText(p, ep, slow = true) }
        Ps3MapiParser.parseKlicPage(html)
    }

    override suspend fun readKlicLog(): Result<String> = readTextFile(WebmanEndpoints.KLIC_LOG_FILE)

    override suspend fun backupConsoleId(): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.BACKUP_CONSOLE_ID, slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Backup de IDs exportado para o armazenamento interno.", "ID backup exported to internal storage.") }
    }

    override suspend fun showIdpsOnTv(): Result<Unit> = command(WebmanEndpoints.SHOW_IDPS_TV)

    override suspend fun playSystemSound(soundName: String): Result<Unit> =
        command(WebmanEndpoints.playRcoSound(soundName))

    override suspend fun sendBeep(index: Int): Result<Unit> =
        command(WebmanEndpoints.beep(index))

    override suspend fun swapEnterButton(mode: String): Result<String> = withActive { p ->
        val ep = when (mode.lowercase(Locale.ROOT)) {
            "cross" -> WebmanEndpoints.ENTER_BUTTON_CROSS
            "circle" -> WebmanEndpoints.ENTER_BUTTON_CIRCLE
            else -> WebmanEndpoints.ENTER_BUTTON_SWAP
        }
        val html = withAdminRetry(p) { client.getText(p, ep, slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Botão de confirmação atualizado (pode reiniciar o console).", "Confirm button updated. The console may restart.") }
    }

    override suspend fun setVisualResource(type: VisualResourceType, action: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.visualResource(type.endpointKey, action), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("${type.localizedLabel()} atualizado.", "${type.localizedLabel()} updated.") }
    }

    override suspend fun sendPersistentPopup(message: String): Result<Unit> {
        val clean = message.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException(AppLocale.tr("Digite uma mensagem para exibir.", "Enter a message to display.")))
        return command(WebmanEndpoints.popupPersistent(clean))
    }

    override suspend fun openSilkBrowser(url: String): Result<Unit> {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
            return Result.failure(IllegalArgumentException(AppLocale.tr("Informe uma URL iniciando com http:// ou https://.", "Enter a URL starting with http:// or https://.")))
        }
        return command(WebmanEndpoints.openSilkBrowser(trimmed))
    }

    override suspend fun saveScreenshotToDisk(path: String): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.saveScreenshotToDisk(path), slow = true) }
        val clean = throwIfConsoleBodyError(html, AppLocale.tr("Não foi possível salvar a captura no disco do console.", "Could not save the screenshot to the console’s drive."))
        clean.ifBlank { AppLocale.tr("Captura de tela salva em $path.", "Screenshot saved to $path.") }
    }

    override suspend fun restartWithScan(): Result<Unit> = powerCommand(WebmanEndpoints.RESTART_WITH_SCAN)

    override suspend fun unloadWebmanWithFanMode(mode: Int?): Result<Unit> {
        val ep = when (mode) {
            0 -> WebmanEndpoints.QUIT_WEBMAN_SYSCON
            1 -> WebmanEndpoints.QUIT_WEBMAN_CLASSIC2
            else -> WebmanEndpoints.QUIT_WEBMAN
        }
        return powerCommand(ep)
    }

    override suspend fun resetWebmanConfigAndCache(): Result<Unit> = command(WebmanEndpoints.DELETE_WMRESET, slow = true)

    override suspend fun setHddUnlockGranular(percent: Int, optimize: Boolean): Result<String> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.unlockHddGranular(percent, optimize), slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Reserva de disco ajustada para $percent%.", "Disk reserve set to $percent%.") }
    }

    override suspend fun togglePs2Emu(useNetEmu: Boolean): Result<String> = withActive { p ->
        val ep = if (useNetEmu) WebmanEndpoints.TOGGLE_PS2_NETEMU else WebmanEndpoints.TOGGLE_PS2_EMU
        val html = withAdminRetry(p) { client.getText(p, ep, slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank { AppLocale.tr("Emulador do modo Clássico 2 alternado.", "Classic 2 mode emulator switched.") }
    }

    override suspend fun setClassicPs2Mode(enable: Boolean): Result<String> = withActive { p ->
        val ep = if (enable) WebmanEndpoints.CLASSIC_PS2_ENABLE else WebmanEndpoints.CLASSIC_PS2_DISABLE
        val html = withAdminRetry(p) { client.getText(p, ep, slow = true) }
        Ps3MapiParser.parseSimpleHtmlResult(html).ifBlank {
            if (enable) AppLocale.tr("Modo Clássico 2 ativado.", "Classic 2 mode enabled.") else AppLocale.tr("Modo Clássico 2 desativado.", "Classic 2 mode disabled.")
        }
    }

    override suspend fun controlAllNetworkServices(action: String): Result<List<NetworkServiceStatus>> = withActive { p ->
        val ep = when (action.lowercase(Locale.ROOT)) {
            "start" -> WebmanEndpoints.NETSTATUS_ALL_START
            "stop" -> WebmanEndpoints.NETSTATUS_ALL_STOP
            else -> WebmanEndpoints.NETSTATUS_ALL_RESET
        }
        withAdminRetry(p) { client.getText(p, ep, slow = true) }
        getNetworkServicesStatus().getOrDefault(emptyList())
    }

    override suspend fun getConsoleNetworkEnabled(): Result<Boolean?> = withActive { p ->
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.NETSTATUS_NETWORK) }
        Ps3MapiParser.parseNetworkServiceEnabled(html)
    }

    // ---------------------------------------------------------------- setup completo

    override suspend fun getFullSetupForm(): Result<SetupFormState> = withActive { p ->
        loadFullSetupFormFor(p)
    }

    private suspend fun loadFullSetupFormFor(p: Ps3Profile): SetupFormState {
        val html = withAdminRetry(p) { client.getText(p, WebmanEndpoints.SETUP, slow = true) }
        val form = SetupFormParser.parse(html)
        if (form.fields.isEmpty() && form.version.isNullOrBlank()) {
            throw WebmanException.BadResponse(AppLocale.tr("Não foi possível ler as configurações do webMAN MOD neste console.", "Could not read the webMAN MOD settings on this console."))
        }
        form.fields.firstOrNull { it.name.equals("ff", ignoreCase = true) }
            ?.value?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 && it != 80 }
            ?.let { port -> ftpPortsByKey[p.connectionKey()] = port }

        val ignoreText = try {
            withAdminRetry(p) { client.getText(p, WebmanEndpoints.WM_IGNORE_TXT) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: WebmanException.NotFound) {
            ""
        } catch (_: Exception) {
            null
        }
        val comboText = if (form.edition != WebmanEdition.LITE) {
            try {
                withAdminRetry(p) { client.getText(p, WebmanEndpoints.WM_CUSTOM_COMBO_FILE) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: WebmanException.NotFound) {
                ""
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        return form.copy(
            ignoreListContent = ignoreText,
            ignoreListEditable = form.edition != WebmanEdition.LITE && ignoreText != null,
            customComboContent = comboText,
            customComboEditable = form.edition != WebmanEdition.LITE && comboText != null,
        )
    }

    override suspend fun saveFullSetupForm(
        original: SetupFormState,
        updated: SetupFormState,
    ): Result<Pair<SetupFormState, SetupSaveImpact>> = withActive { p ->
        val syncedFields = SetupFormParser.synchronizeCoupledFields(updated.fields)
        val validationError = SetupFormParser.validate(syncedFields)
        if (validationError != null) {
            throw IllegalArgumentException(AppLocale.tr(
                validationError,
                "Some settings are invalid. Check the values and try again.",
            ))
        }
        val ccboValue = syncedFields.firstOrNull { it.name.equals("ccbo", ignoreCase = true) }?.value
        val splitCcbo = ccboValue?.takeIf { it.contains('&') }
        val fieldsForQuery = if (splitCcbo != null) {
            syncedFields.map { f ->
                if (f.name.equals("ccbo", ignoreCase = true)) f.copy(value = "") else f
            }
        } else {
            syncedFields
        }
        val query = SetupFormParser.buildQueryString(fieldsForQuery)
        val submitPath = WebmanEndpoints.setupSubmit(query)
        val hasPwdInQuery = submitPath.contains("&pwd=", ignoreCase = true) || submitPath.contains("?pwd=", ignoreCase = true)
        val extraSecrets = listOfNotNull(
            p.adminPassword.takeIf { it.isNotBlank() },
            original.hardwareIdpsPart1,
            original.hardwareIdpsPart2,
            original.hardwarePsidPart1,
            original.hardwarePsidPart2,
        )
        try {
            // Em modo USER, o servidor pode consumir pwd= antes de interpretar o formulário.
            // Uma leitura restrita confirma se de fato precisamos ativar o modo Admin.
            if (hasPwdInQuery && p.adminPassword.isNotBlank()) {
                withAdminRetry(p) { client.getText(p, WebmanEndpoints.stat("/dev_hdd0")) }
            }
            val submitHtml = withAdminRetry(p) { client.getText(p, submitPath, slow = true) }
            if (SetupFormParser.parse(submitHtml).rawFieldCount == 0) {
                val rejected = AppLocale.tr("O console recusou as configurações.", "The console rejected the settings.")
                val responseText = throwIfConsoleBodyError(submitHtml, rejected)
                // Algumas versões anexaram o erro de gravação ao fim da página sem devolver o formulário.
                if (responseText.endsWith("Error!", ignoreCase = true) ||
                    responseText.endsWith("Erro!", ignoreCase = true)
                ) {
                    throw WebmanException.BadResponse(rejected)
                }
            }
            if (splitCcbo != null) {
                saveTextFileForProfile(p, WebmanEndpoints.WM_CUSTOM_COMBO_FILE, splitCcbo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: WebmanException.AdminRequired) {
            throw e
        } catch (e: WebmanException.InvalidAdminPassword) {
            throw e
        } catch (e: Exception) {
            val safeMsg = SetupFormParser.sanitizeForLog(
                e.message ?: AppLocale.tr("Falha ao salvar configurações.", "Could not save the settings."),
                syncedFields,
                extraSecrets,
            )
            throw WebmanException.BadResponse(safeMsg)
        }

        val origPwd = original.fields.firstOrNull { it.name.equals("pwd", ignoreCase = true) }?.value
        val newPwd = syncedFields.firstOrNull { it.name.equals("pwd", ignoreCase = true) }?.value
        val reloadProfile = if (newPwd != null && !newPwd.isWriteOnlyPassword() && newPwd != origPwd) {
            p.copy(adminPassword = newPwd)
        } else {
            p
        }

        val impact = SetupFormParser.classifyImpact(original.fields, syncedFields)
        val reloaded = loadFullSetupFormFor(reloadProfile)
        val originalFields = original.fields.associateBy { Triple(it.name.lowercase(Locale.ROOT), it.kind, it.radioValue) }
        val reloadedFields = reloaded.fields.associateBy { Triple(it.name.lowercase(Locale.ROOT), it.kind, it.radioValue) }
        val settingsDidNotPersist = syncedFields.any { field ->
            val name = field.name.lowercase(Locale.ROOT)
            val key = Triple(name, field.kind, field.radioValue)
            val previous = originalFields[key] ?: return@any false
            val actual = reloadedFields[key] ?: return@any false
            if (name == "pwd" && (field.value.isWriteOnlyPassword() || actual.value.isWriteOnlyPassword())) {
                return@any false
            }

            when {
                field.kind == SetupFieldKind.CHECKBOX ->
                    field.checked != previous.checked && field.checked != actual.checked
                field.value == previous.value -> false
                name == "ccbo" && splitCcbo != null -> reloaded.customComboContent != splitCcbo
                field.kind == SetupFieldKind.NUMBER && field.value.toIntOrNull() != null ->
                    field.value.toIntOrNull() != actual.value.toIntOrNull()
                else -> field.value != actual.value
            }
        }
        if (reloaded.rawFieldCount == 0 || settingsDidNotPersist) {
            throw WebmanException.BadResponse(AppLocale.tr(
                "O console não manteve uma ou mais alterações nas configurações.",
                "The console did not persist one or more settings changes.",
            ))
        }
        reloaded to impact
    }

    private fun String.isWriteOnlyPassword(): Boolean = isBlank() || all { it == '*' || it == '•' }

    override suspend fun saveIgnoreList(content: String): Result<Unit> =
        saveTextFile(WebmanEndpoints.WM_IGNORE_TXT, content)

    override suspend fun saveCustomCombo(commandText: String): Result<Unit> =
        saveTextFile(WebmanEndpoints.WM_CUSTOM_COMBO_FILE, commandText)

    // ================================================================ internos

    private suspend fun tryGetAdminText(profile: Ps3Profile, path: String): String? = try {
        withAdminRetry(profile) { client.getText(profile, path, slow = true) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: WebmanException) {
        if (isFatal(e)) throw e
        null
    }

    private suspend fun fetchEnrichedStatus(profile: Ps3Profile, path: String): SystemStatus =
        enrich(profile, fetchStatus(profile, path))

    private suspend fun enrich(profile: Ps3Profile, status: SystemStatus): SystemStatus {
        val mounted = status.mountedGame ?: return status
        if (mounted.iconPath.isNotBlank() && mounted.titleId.isNotBlank()) return status

        val match = try {
            findLibraryMatch(profile, mounted)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        var titleId = mounted.titleId.ifBlank { match?.titleId.orEmpty() }
        if (titleId.isBlank()) {
            titleId = StatusParser.TITLE_ID_ANY.find(mounted.path)?.groupValues?.get(1)
                ?: StatusParser.TITLE_ID_ANY.find(mounted.title)?.groupValues?.get(1).orEmpty()
        }
        val icon = mounted.iconPath
            .ifBlank { match?.iconPath.orEmpty() }
            .ifBlank { DEFAULT_BDVD_ICON }
        val title = when {
            match != null && match.title.isNotBlank() -> match.title
            else -> StatusParser.displayNameFromFile(mounted.title.ifBlank { mounted.path.trimEnd('/').substringAfterLast('/') })
        }
        return status.copy(mountedGame = mounted.copy(titleId = titleId, title = title, iconPath = icon))
    }

    private suspend fun findLibraryMatch(profile: Ps3Profile, mounted: MountedGame): GameItem? =
        gamesMutex.withLock {
            val expectedKey = profile.connectionKey()
            var games = gamesCache?.takeIf { it.first == expectedKey }?.second
            val key = expectedKey + mounted.path
            if (games == null && lookupAttemptedFor != key) {
                lookupAttemptedFor = key
                games = lightGamesLookup(profile)
                if (!games.isNullOrEmpty() && _activeProfile.value?.connectionKey() == expectedKey) {
                    gamesCache = expectedKey to games
                    _cachedGames.value = games
                }
            }
            games?.let { matchGame(it, mounted) }
        }

    private suspend fun enrichStorageAndMemory(profile: Ps3Profile, status: SystemStatus): SystemStatus {
        var hddPair: Pair<Long, Long>? = try {
            val rootHtml = client.getText(profile, WebmanEndpoints.ROOT)
            StatusParser.parseRootStorage(rootHtml)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (hddPair == null && status.isAdmin) {
            hddPair = try {
                val hddJson = client.getText(profile, WebmanEndpoints.PS3MAPI_HDD_INFO)
                StatusParser.parsePs3MapiHddInfo(hddJson)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

        var usedRamKb: Long? = null
        var totalRamKb: Long? = null
        if (status.isAdmin && status.freeRamKb != null) {
            val usedBytes = try {
                val memJson = client.getText(profile, WebmanEndpoints.PS3MAPI_MEM_USED)
                StatusParser.parsePs3MapiUsedBytes(memJson)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (usedBytes != null) {
                usedRamKb = usedBytes / 1024L
                totalRamKb = status.freeRamKb + usedRamKb
            }
        }
        if (totalRamKb == null && status.webmanEdition != WebmanEdition.LITE) {
            val rawPair = try {
                val rawMem = client.getText(profile, WebmanEndpoints.POPUP_RAW_MEM_USAGE)
                StatusParser.parseRawMemUsageKb(rawMem)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (rawPair != null) {
                usedRamKb = rawPair.first
                totalRamKb = rawPair.second
            }
        }

        val profileKey = profile.connectionKey()
        val previous = cachedMetricsByKey?.takeIf { it.connectionKey == profileKey }
        val resolvedFreeBytes = hddPair?.first ?: previous?.hddFreeBytes
        val resolvedTotalBytes = hddPair?.second ?: previous?.hddTotalBytes
        val resolvedTotalRamKb = totalRamKb ?: previous?.takeIf { it.isXmb == status.isXmb }?.totalRamKb
        val resolvedUsedRamKb = when {
            usedRamKb != null -> usedRamKb
            resolvedTotalRamKb != null && status.freeRamKb != null && status.freeRamKb <= resolvedTotalRamKb ->
                resolvedTotalRamKb - status.freeRamKb
            else -> null
        }

        if (_activeProfile.value?.connectionKey() == profileKey || _activeProfile.value == null) {
            cachedMetricsByKey = CachedMetrics(
                connectionKey = profileKey,
                hddFreeBytes = resolvedFreeBytes,
                hddTotalBytes = resolvedTotalBytes,
                totalRamKb = resolvedTotalRamKb,
                isXmb = status.isXmb,
            )
        }

        return status.copy(
            hddFreeBytes = resolvedFreeBytes,
            hddTotalBytes = resolvedTotalBytes,
            usedRamKb = resolvedUsedRamKb,
            totalRamKb = resolvedTotalRamKb,
        )
    }

    private fun applyCachedMetrics(profile: Ps3Profile, status: SystemStatus): SystemStatus {
        val cached = cachedMetricsByKey?.takeIf { it.connectionKey == profile.connectionKey() } ?: return status
        val totalRam = cached.takeIf { it.isXmb == status.isXmb }?.totalRamKb
        val usedRam = if (totalRam != null && status.freeRamKb != null && status.freeRamKb <= totalRam) {
            totalRam - status.freeRamKb
        } else {
            null
        }
        return status.copy(
            hddFreeBytes = cached.hddFreeBytes,
            hddTotalBytes = cached.hddTotalBytes,
            usedRamKb = usedRam,
            totalRamKb = totalRam,
        )
    }

    private fun hasAnyPluginField(settings: WebmanPluginSettings): Boolean =
        settings.disableStartupScan != null ||
            settings.groupXmbContent != null ||
            settings.showTitleId != null ||
            settings.loadLastGame != null ||
            settings.disableStartupNotify != null ||
            settings.disableTempWarnings != null ||
            settings.dynamicMaxTempC != null

    private suspend fun lightGamesLookup(profile: Ps3Profile): List<GameItem>? {
        try {
            val list = GamesParser.parseSlistBin(client.getBytes(profile, WebmanEndpoints.SLIST_BIN, slow = true))
            if (list.isNotEmpty()) return list
        } catch (e: WebmanException) {
            if (isFatal(e)) return null
        }
        return try {
            GamesParser.parseGamelistJs(client.getText(profile, WebmanEndpoints.GAMELIST_JS, slow = true))
                .takeIf { it.isNotEmpty() }
        } catch (_: WebmanException) {
            null
        }
    }

    private fun matchGame(games: List<GameItem>, mounted: MountedGame): GameItem? {
        if (mounted.titleId.isNotBlank()) {
            games.firstOrNull { it.titleId.equals(mounted.titleId, ignoreCase = true) }?.let { return it }
        }
        val path = mounted.path.trimEnd('/')
        if (path.isBlank()) return null
        games.firstOrNull { it.path.trimEnd('/').equals(path, ignoreCase = true) }?.let { return it }
        val name = path.substringAfterLast('/')
        return games.firstOrNull { it.path.trimEnd('/').substringAfterLast('/').equals(name, ignoreCase = true) }
    }

    private suspend fun fetchStatus(profile: Ps3Profile, path: String): SystemStatus {
        val maxAttempts = if (path == WebmanEndpoints.STATUS) 2 else 1
        var attempt = 0
        while (true) {
            attempt++
            try {
                val html = client.getText(profile, path)
                val status = StatusParser.parseStatus(html)
                if (status.cpuTempC == null && status.webmanVersion == null) {
                    throw WebmanException.BadResponse(AppLocale.tr("Resposta inesperada do console (status do webMAN MOD não reconhecido).", "Unexpected console response. The webMAN MOD status was not recognized."))
                }
                return status
            } catch (e: CancellationException) {
                throw e
            } catch (e: WebmanException) {
                if (attempt >= maxAttempts || !isTransientXmbError(e)) throw e
            }
            delay(250L)
        }
    }

    private suspend fun fetchStatusUntil(
        profile: Ps3Profile,
        path: String,
        accept: (SystemStatus) -> Boolean,
    ): SystemStatus {
        val first = fetchStatus(profile, path)
        return if (accept(first)) first else fetchStatus(profile, path)
    }

    private suspend fun loadGames(profile: Ps3Profile): List<GameItem> {
        try {
            val bytes = client.getBytes(profile, WebmanEndpoints.SLIST_BIN, slow = true)
            val games = GamesParser.parseSlistBin(bytes)
            if (games.isNotEmpty()) return games
        } catch (e: WebmanException) {
            if (isFatal(e)) throw e
        }

        tryJsList(profile)?.let { return it }

        try {
            val html = client.getText(profile, WebmanEndpoints.GAMES_HTML_CACHE, slow = true)
            val games = GamesParser.parseGamesHtml(html)
            if (games.isNotEmpty()) return games
        } catch (e: WebmanException) {
            if (isFatal(e)) throw e
        }

        softCommand(profile, WebmanEndpoints.INDEX_MOBILE)
        tryJsList(profile)?.let { return it }

        val html = client.getText(profile, WebmanEndpoints.INDEX, slow = true)
        return GamesParser.parseGamesHtml(html)
    }

    private suspend fun tryJsList(profile: Ps3Profile): List<GameItem>? = try {
        GamesParser.parseGamelistJs(client.getText(profile, WebmanEndpoints.GAMELIST_JS, slow = true))
            .takeIf { it.isNotEmpty() }
    } catch (e: WebmanException) {
        if (isFatal(e)) throw e
        null
    }

    private suspend fun softCommand(profile: Ps3Profile, path: String) {
        try {
            client.getText(profile, path, slow = true)
        } catch (e: WebmanException) {
            if (isFatal(e)) throw e
        }
    }

    private suspend fun fetchXmbDirHtmlWithRetry(profile: Ps3Profile): String {
        var attempt = 0
        while (true) {
            attempt++
            try {
                return withAdminRetry(profile) {
                    client.getText(profile, INSTALLED_CONTENT_DIR, slow = true, forceClose = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WebmanException) {
                if (isFatal(e) || !isTransientXmbError(e) || attempt >= 2) throw e
            }
            delay(200L)
        }
    }

    private suspend fun fetchParamSfoWithRetry(
        profile: Ps3Profile,
        sfoPath: String,
        maxAttempts: Int = 3,
    ): ParamSfoFetch {
        val delays = longArrayOf(150L, 350L)
        for (attempt in 1..maxAttempts) {
            try {
                val bytes = withAdminRetry(profile) {
                    client.getBytes(profile, sfoPath, forceClose = true)
                }
                if (isTransientParamSfoPayload(bytes)) {
                    if (attempt < maxAttempts) {
                        delay(delays.getOrElse(attempt - 1) { 350L })
                        continue
                    }
                    return ParamSfoFetch.TransientFailure
                }
                return ParamSfoFetch.Found(bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: WebmanException.NotFound) {
                return ParamSfoFetch.Missing
            } catch (e: WebmanException) {
                if (isFatal(e)) throw e
                if (!isTransientXmbError(e)) return ParamSfoFetch.Missing
                if (attempt < maxAttempts) {
                    delay(delays.getOrElse(attempt - 1) { 350L })
                } else {
                    return ParamSfoFetch.TransientFailure
                }
            } catch (_: Exception) {
                return ParamSfoFetch.Missing
            }
        }
        return ParamSfoFetch.TransientFailure
    }

    private fun buildXmbGameItem(dirName: String, sfoBytes: ByteArray): GameItem? {
        val info = ParamSfoParser.parse(sfoBytes) ?: return null
        if (!info.isLaunchable) return null
        val resolvedId = info.titleId.ifBlank { dirName.uppercase(Locale.ROOT) }
        return GameItem(
            id = "xmb:${dirName.uppercase(Locale.ROOT)}",
            title = info.title,
            titleId = resolvedId,
            platform = GamePlatform.XMB,
            mountUrl = WebmanEndpoints.playTitleOrSearch(resolvedId),
            path = "$INSTALLED_CONTENT_DIR/$dirName",
            iconPath = WebmanUrlCodec.encodeRawPath("$INSTALLED_CONTENT_DIR/$dirName/ICON0.PNG"),
            isXmbInstalled = true,
        )
    }

    private fun isTransientXmbError(e: WebmanException): Boolean =
        e is WebmanException.Network || e is WebmanException.Busy || e is WebmanException.Timeout

    private fun isTransientParamSfoPayload(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        return bytes.size >= 7 &&
            bytes[0] == 'H'.code.toByte() &&
            bytes[1] == 'T'.code.toByte() &&
            bytes[2] == 'T'.code.toByte() &&
            bytes[3] == 'P'.code.toByte() &&
            bytes[4] == '/'.code.toByte()
    }

    private fun isFatal(e: WebmanException): Boolean =
        e is WebmanException.Offline || e is WebmanException.Forbidden || e is WebmanException.InvalidAddress

    private suspend fun command(path: String, slow: Boolean = false): Result<Unit> = withActive { p ->
        withAdminRetry(p) { client.getText(p, path, slow) }
        Unit
    }

    private suspend fun powerCommand(path: String): Result<Unit> = withActive { p ->
        try {
            withAdminRetry(p) { client.getText(p, path) }
        } catch (_: WebmanException.Network) {
        }
        gamesMutex.withLock {
            gamesCache = null
            _cachedGames.value = emptyList()
            lookupAttemptedFor = null
        }
        cachedMetricsByKey = null
        Unit
    }

    private suspend fun <T> withAdminRetry(profile: Ps3Profile, block: suspend () -> T): T =
        try {
            block()
        } catch (e: WebmanException.AdminRequired) {
            if (profile.adminPassword.isBlank()) throw e
            activateAdmin(profile)
            block()
        }

    private suspend fun activateAdmin(profile: Ps3Profile) = adminMutex.withLock {
        val credKey = profile.connectionKey() to profile.adminPassword
        if (failedAdminCredentials == credKey) {
            throw WebmanException.InvalidAdminPassword()
        }
        val status = fetchStatus(profile, WebmanEndpoints.STATUS)
        if (status.isAdmin) {
            failedAdminCredentials = null
            return@withLock
        }
        if (profile.adminPassword.isBlank()) throw WebmanException.AdminRequired()
        try {
            client.getText(profile, WebmanEndpoints.adminEnable(profile.adminPassword))
        } catch (_: WebmanException.AdminRequired) {
            failedAdminCredentials = credKey
            throw WebmanException.InvalidAdminPassword()
        } catch (_: WebmanException.BadResponse) {
            failedAdminCredentials = credKey
            throw WebmanException.InvalidAdminPassword()
        }
        if (!fetchStatus(profile, WebmanEndpoints.STATUS).isAdmin) {
            failedAdminCredentials = credKey
            throw WebmanException.InvalidAdminPassword()
        }
        failedAdminCredentials = null
    }

    private fun startsWithInstallOrDownload(body: String): Boolean =
        body.startsWith("Installing ", ignoreCase = true) ||
            body.startsWith("Instalando ", ignoreCase = true) ||
            body.startsWith("Downloading", ignoreCase = true) ||
            body.startsWith("Baixando", ignoreCase = true)

    private fun hasExplicitInstallError(body: String): Boolean =
        body.startsWith("ERROR:", ignoreCase = true) || body.startsWith("ERRO:", ignoreCase = true)

    private fun hasDeleteErrorPrefix(body: String): Boolean =
        DELETE_ERROR_PREFIX.containsMatchIn(body.lineSequence().firstOrNull().orEmpty().substringBefore(':'))

    private fun throwIfConsoleBodyError(rawHtml: String, fallbackMsg: String): String {
        val clean = Ps3MapiParser.parseSimpleHtmlResult(rawHtml)
        if (startsWithInstallOrDownload(clean)) return clean

        val hasError = hasDeleteErrorPrefix(clean) || LEADING_COMMAND_FAILURE.containsMatchIn(clean) ||
            clean.startsWith("unload slot:", ignoreCase = true)
        if (hasError) throw WebmanException.BadResponse(fallbackMsg, serverDetail = clean)
        return clean
    }

    private suspend fun <T> withActive(block: suspend (Ps3Profile) -> T): Result<T> {
        val profile = _activeProfile.value
            ?: return Result.failure(IllegalStateException(AppLocale.tr("Nenhum console selecionado.", "No console selected.")))
        return resultOf { block(profile) }
    }

    private suspend fun <T> withActiveProfileChecked(block: suspend (Ps3Profile) -> T): Result<T> =
        withActive(block)

    private inline fun <T> resultOf(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        private const val DEFAULT_BDVD_ICON = "/dev_bdvd/PS3_GAME/ICON0.PNG"
        private const val MAX_XMB_DIRS_TO_SCAN = 400
        private const val INSTALLED_CONTENT_DIR = "/dev_hdd0/game"
        private val DELETE_ERROR_PREFIX = Regex("""^(?:delete|excluir)\s+(?:error|erro|failed)\b""", RegexOption.IGNORE_CASE)
        private val LEADING_COMMAND_FAILURE = Regex(
            """^(?:error|erro|failed|not in xmb|not found|not available)(?=\s|[:!.]|$)""",
            RegexOption.IGNORE_CASE,
        )
        private val INSTALL_TARGET_LINE = Regex("""\bto:\s*([^\r\n]+)""", RegexOption.IGNORE_CASE)
        private val INSTALL_TARGET_PATH = Regex(
            """/?\s*dev_hdd0\s*/\s*game\s*/\s*([A-Z0-9_]{4,16})(?=\s|[:/]|$)""",
            RegexOption.IGNORE_CASE,
        )

        internal val allPatterns: List<Regex>
            get() = listOf(DELETE_ERROR_PREFIX, LEADING_COMMAND_FAILURE, INSTALL_TARGET_LINE, INSTALL_TARGET_PATH)
    }
}

private sealed interface ParamSfoFetch {
    data class Found(val bytes: ByteArray) : ParamSfoFetch
    data object Missing : ParamSfoFetch
    data object TransientFailure : ParamSfoFetch
}
