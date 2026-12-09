package com.webman.android.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.webman.android.BuildConfig
import com.webman.android.data.network.executeCancellable
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data class UpToDate(val currentVersion: String, val latestVersion: String, val checkedAtMs: Long) : AppUpdateStatus
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val publishedAt: String?,
        val releaseNotes: String,
        val apkName: String,
        val apkUrl: String,
        val apkSizeBytes: Long,
        val expectedSha256: String?,
        val releasePageUrl: String,
    ) : AppUpdateStatus
    data class Downloading(
        val info: UpdateAvailable,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float,
    ) : AppUpdateStatus
    data class Verifying(val info: UpdateAvailable) : AppUpdateStatus
    data class ReadyToInstall(
        val info: UpdateAvailable,
        val apkFilePath: String,
        val sha256Verified: Boolean?,
    ) : AppUpdateStatus
    data class NoCompatibleApk(val latestVersion: String, val releasePageUrl: String) : AppUpdateStatus
    data class Error(val message: String, val isOffline: Boolean = false) : AppUpdateStatus
}

class AppUpdateManager(
    context: Context,
    httpClient: OkHttpClient,
    private val scope: CoroutineScope,
    baseUrl: String = "https://api.github.com",
    private val currentVersion: String = BuildConfig.VERSION_NAME,
) {
    private val appContext = context.applicationContext ?: context
    private val apiBase = baseUrl.toHttpUrl()
    private val metadataClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val downloadClient = metadataClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()
    private val updatesDir get() = appContext.cacheDir.resolve("updates")

    private val updateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val status: StateFlow<AppUpdateStatus> = updateStatus.asStateFlow()
    private val checkMutex = Mutex()
    private val stateLock = Any()
    private var lastSuccessfulCheckAt: Long? = null
    private var downloadJob: Job? = null
    private var activeDownloadCall: Call? = null

    suspend fun checkForUpdates(force: Boolean = true): AppUpdateStatus = checkMutex.withLock {
        val previous = synchronized(stateLock) {
            val snapshot = status.value
            if (downloadJob != null || (!force && shouldSkipCheck(snapshot))) return@withLock snapshot
            updateStatus.value = AppUpdateStatus.Checking
            snapshot
        }
        try {
            val result = withContext(Dispatchers.IO) { fetchLatestRelease() }
            synchronized(stateLock) {
                if (result !is AppUpdateStatus.Error) lastSuccessfulCheckAt = System.currentTimeMillis()
                updateStatus.value = result
            }
            result
        } catch (cancelled: CancellationException) {
            synchronized(stateLock) { updateStatus.value = previous }
            throw cancelled
        } catch (error: Exception) {
            val result = errorStatus(error, duringDownload = false)
            synchronized(stateLock) { updateStatus.value = result }
            result
        }
    }

    fun startDownload(info: AppUpdateStatus.UpdateAvailable) {
        synchronized(stateLock) {
            if (downloadJob != null || status.value == AppUpdateStatus.Checking) return
            updateStatus.value = AppUpdateStatus.Downloading(info, 0L, info.apkSizeBytes, 0f)
            val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) { download(info) }
            downloadJob = job
            job.invokeOnCompletion { cause ->
                synchronized(stateLock) {
                    if (downloadJob === job) {
                        downloadJob = null
                        activeDownloadCall = null
                        if (cause is CancellationException) updateStatus.value = info
                    }
                }
            }
            job.start()
        }
    }

    fun cancelDownload() {
        synchronized(stateLock) {
            downloadJob?.cancel()
            activeDownloadCall?.cancel()
        }
    }

    fun canRequestPackageInstalls(): Boolean = appContext.packageManager.canRequestPackageInstalls()

    fun openUnknownSourcesSettings(): Boolean = runCatching {
        val uri = Uri.fromParts("package", appContext.packageName, null)
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }.isSuccess

    fun launchApkInstaller(apkFilePath: String): Result<Unit> = runCatching {
        check(canRequestPackageInstalls()) {
            AppLocale.tr(
                "Permita que o wMANdroid instale atualizações nas configurações do dispositivo.",
                "Allow wMANdroid to install updates in device settings.",
            )
        }
        val apk = File(apkFilePath).canonicalFile
        val ready = status.value as? AppUpdateStatus.ReadyToInstall
        check(ready?.apkFilePath == apk.path && apk.parentFile == updatesDir.canonicalFile && apk.isFile) {
            AppLocale.tr("Baixe a atualização novamente.", "Download the update again.")
        }
        try {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (error: Exception) {
            throw IOException(
                AppLocale.tr("Não foi possível abrir o instalador.", "Could not open the package installer."),
                error,
            )
        }
    }

    private fun shouldSkipCheck(snapshot: AppUpdateStatus): Boolean {
        if (snapshot is AppUpdateStatus.ReadyToInstall) return true
        return snapshot !is AppUpdateStatus.Error &&
            lastSuccessfulCheckAt?.let { System.currentTimeMillis() - it in 0 until AUTO_CHECK_INTERVAL_MS } == true
    }

    private suspend fun fetchLatestRelease(): AppUpdateStatus {
        val endpoint = apiBase.newBuilder().addPathSegments("repos/$OWNER/$REPO/releases/latest").build()
        val body = fetch(endpoint.toString(), accept = "application/vnd.github+json") {
            it.readText(MAX_RELEASE_BYTES)
        }
        val release = jsonCodec.decodeFromString<GitHubRelease>(body)
        val (result, checksumUrl) = release.toUpdateStatus(currentVersion, ::isAllowedUrl)
        if (result !is AppUpdateStatus.UpdateAvailable || result.expectedSha256 != null || checksumUrl == null) {
            return result
        }

        val checksum = fetch(checksumUrl) { it.readText(MAX_CHECKSUM_BYTES) }
        val expectedHash = parseSha256ForFile(checksum, result.apkName)
            ?: throw UpdateException(
                "O arquivo de verificação não contém o SHA-256 deste APK.",
                "The checksum file does not contain the SHA-256 for this APK.",
            )
        return result.copy(expectedSha256 = expectedHash)
    }

    private suspend fun download(info: AppUpdateStatus.UpdateAvailable) {
        var partial: File? = null
        val result = try {
            if (!updatesDir.isDirectory && !updatesDir.mkdirs()) throw IOException("updates")
            val target = updatesDir.resolve("wmandroid-update.apk").canonicalFile
            val temp = File.createTempFile("wmandroid-", ".part", updatesDir)
            partial = temp
            fetch(info.apkUrl, downloading = true) { response ->
                val body = response.body ?: throw IOException("empty response")
                val total = body.contentLength().takeIf { it > 0 } ?: info.apkSizeBytes
                val downloaded = temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytes = 0L
                    var lastProgressAt = System.nanoTime()
                    val input = body.byteStream()
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        bytes += count
                        if (System.nanoTime() - lastProgressAt >= PROGRESS_INTERVAL_NS) {
                            updateStatus.value = downloadProgress(info, bytes, total)
                            lastProgressAt = System.nanoTime()
                        }
                    }
                    bytes
                }
                if (downloaded == 0L || (total > 0L && downloaded != total) ||
                    (info.apkSizeBytes > 0L && downloaded != info.apkSizeBytes)
                ) throw IOException("incomplete APK")
                updateStatus.value = downloadProgress(info, downloaded, total)
            }

            updateStatus.value = AppUpdateStatus.Verifying(info)
            val expectedHash = info.expectedSha256
            if (expectedHash != null && !temp.inputStream().buffered().use { it.sha256() }.equals(expectedHash, true)) {
                throw UpdateException(
                    "O SHA-256 do APK diverge do publicado. Baixe novamente.",
                    "The APK SHA-256 differs from the published checksum. Download it again.",
                )
            }
            val coroutine = currentCoroutineContext()
            synchronized(stateLock) {
                coroutine.ensureActive()
                Files.move(
                    temp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
                )
            }
            AppUpdateStatus.ReadyToInstall(info, target.path, expectedHash?.let { true })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorStatus(error, duringDownload = true)
        } finally {
            partial?.delete()
        }
        val coroutine = currentCoroutineContext()
        synchronized(stateLock) {
            coroutine.ensureActive()
            downloadJob = null
            updateStatus.value = result
        }
    }

    private fun downloadProgress(
        info: AppUpdateStatus.UpdateAvailable,
        bytes: Long,
        total: Long,
    ): AppUpdateStatus.Downloading {
        val progress = if (total > 0) (bytes.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
        return AppUpdateStatus.Downloading(info, bytes, total, progress)
    }

    private suspend fun <T> fetch(
        url: String,
        accept: String = "application/octet-stream",
        downloading: Boolean = false,
        read: suspend (Response) -> T,
    ): T {
        var nextUrl = url
        val client = if (downloading) downloadClient else metadataClient
        repeat(MAX_REDIRECTS + 1) {
            if (!isAllowedUrl(nextUrl)) throw UpdateException(
                "O endereço da atualização não pertence ao GitHub oficial do wMANdroid.",
                "The update URL does not belong to the official wMANdroid GitHub repository.",
            )
            val request = Request.Builder().url(nextUrl)
                .header("Accept", accept)
                .header("User-Agent", "wMANdroid/${BuildConfig.VERSION_NAME}")
                .build()
            val call = client.newCall(request)
            if (downloading) {
                val coroutine = currentCoroutineContext()
                synchronized(stateLock) {
                    coroutine.ensureActive()
                    activeDownloadCall = call
                }
            }
            try {
                call.executeCancellable().use { response ->
                    if (response.isSuccessful) return read(response)
                    if (response.code == 404 && accept == "application/vnd.github+json") {
                        throw UpdateException(
                            "Nenhuma versão pública encontrada no GitHub.",
                            "No public release was found on GitHub.",
                        )
                    }
                    val location = response.header("Location")
                    if (response.code !in REDIRECT_CODES || location == null) {
                        throw IOException("GitHub HTTP ${response.code}")
                    }
                    nextUrl = response.request.url.resolve(location)?.toString() ?: throw IOException("redirect URL")
                }
            } finally {
                if (downloading) synchronized(stateLock) { activeDownloadCall = null }
            }
        }
        throw IOException("redirect limit")
    }

    private fun isAllowedUrl(url: String): Boolean {
        if (isOfficialReleaseAssetUrl(url)) return true
        val parsed = url.toHttpUrlOrNull() ?: return false
        // O servidor injetado para testes fica limitado à mesma origem de loopback.
        return apiBase.host in LOOPBACK_HOSTS && parsed.host == apiBase.host &&
            parsed.port == apiBase.port && parsed.scheme == apiBase.scheme &&
            parsed.username.isEmpty() && parsed.password.isEmpty()
    }

    private fun Response.readText(maxBytes: Long): String {
        val source = body?.source() ?: throw IOException("empty response")
        if (source.request(maxBytes + 1)) throw IOException("oversized response")
        return source.readUtf8()
    }

    private suspend fun InputStream.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun errorStatus(error: Exception, duringDownload: Boolean): AppUpdateStatus.Error = when (error) {
        is UpdateException -> AppUpdateStatus.Error(error.localizedText)
        is UnknownHostException, is ConnectException, is NoRouteToHostException, is SocketTimeoutException ->
            AppUpdateStatus.Error(
                AppLocale.tr("Sem conexão com o GitHub. Tente novamente.", "Could not reach GitHub. Try again."),
                isOffline = true,
            )
        else -> AppUpdateStatus.Error(
            if (duringDownload) {
                AppLocale.tr("Não foi possível baixar o APK.", "Could not download the APK.")
            } else {
                AppLocale.tr("Não foi possível consultar as atualizações.", "Could not check for updates.")
            },
        )
    }

    private class UpdateException(pt: String, en: String) : IOException() {
        val localizedText = AppLocale.tr(pt, en)
    }

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tag: String,
        @SerialName("html_url") val htmlUrl: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val body: String? = null,
        val assets: List<GitHubAsset> = emptyList(),
    ) {
        fun toUpdateStatus(
            currentVersion: String,
            allowedAsset: (String) -> Boolean,
        ): Pair<AppUpdateStatus, String?> {
            val latestVersion = tag.trim().trimStart('v', 'V')
            require(Semver.parse(latestVersion) != null)
            val releasePage = htmlUrl?.takeIf { isReleasePage(it) } ?: RELEASE_PAGE
            if (compareSemver(latestVersion, currentVersion) <= 0) {
                return AppUpdateStatus.UpToDate(currentVersion, latestVersion, System.currentTimeMillis()) to null
            }
            val officialAssets = assets.mapNotNull { asset ->
                val url = sequenceOf(asset.browserUrl, asset.apiUrl).filterNotNull()
                    .firstOrNull(allowedAsset) ?: return@mapNotNull null
                asset to url
            }
            val apk = officialAssets.filter { (asset, _) -> asset.name.endsWith(".apk", ignoreCase = true) }
                .minByOrNull { (asset, _) -> if (asset.name.contains("mandroid", ignoreCase = true)) 0 else 1 }
                ?: return AppUpdateStatus.NoCompatibleApk(latestVersion, releasePage) to null
            val (asset, url) = apk
            val checksumAsset = assets.firstOrNull { it.name.equals("SHA256SUMS.txt", ignoreCase = true) }
            val update = AppUpdateStatus.UpdateAvailable(
                currentVersion = currentVersion,
                latestVersion = latestVersion,
                publishedAt = publishedAt,
                releaseNotes = body.orEmpty().replace(CONSOLE_BRANDS, "Console"),
                apkName = asset.name,
                apkUrl = url,
                apkSizeBytes = asset.size,
                expectedSha256 = asset.digest?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(':')?.let(::normalizeSha256),
                releasePageUrl = releasePage,
            )
            if (update.expectedSha256 != null || checksumAsset == null) return update to null
            val checksum = officialAssets.firstOrNull { (asset, _) -> asset === checksumAsset }?.second
                ?: throw UpdateException(
                    "O arquivo de verificação não tem um endereço oficial.",
                    "The checksum file does not have an official download URL.",
                )
            return update to checksum
        }
    }

    @Serializable
    private data class GitHubAsset(
        val name: String,
        @SerialName("browser_download_url") val browserUrl: String? = null,
        @SerialName("url") val apiUrl: String? = null,
        val size: Long = -1L,
        val digest: String? = null,
    )

    private data class Semver(val core: List<String>, val prerelease: List<String>?) {
        companion object {
            fun parse(version: String): Semver? {
                val value = version.trim().trimStart('v', 'V').substringBefore('+')
                val parts = value.substringBefore('-').split('.')
                if (parts.size !in 1..3 || parts.any { !it.isNumericIdentifier() }) return null
                val pre = value.substringAfter('-', "").split('.').takeIf { '-' in value }
                if (pre != null && pre.any { it.isEmpty() || it.any { c -> !c.isSemverCharacter() } }) return null
                return Semver(parts, pre)
            }
        }
    }

    companion object {
        private const val OWNER = "rorati"
        private const val REPO = "wmandroid"
        private const val RELEASE_PAGE = "https://github.com/$OWNER/$REPO/releases/latest"
        private const val MAX_REDIRECTS = 5
        private const val MAX_RELEASE_BYTES = 1_048_576L
        private const val MAX_CHECKSUM_BYTES = 262_144L
        private const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
        private const val PROGRESS_INTERVAL_NS = 200_000_000L
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "::1")
        private val CONSOLE_BRANDS = Regex(
            """\b(?:PlayStation(?:\s*[123])?|PS3HEN|SingStar|Sony|PS[123XP]|PSN)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val jsonCodec = Json { ignoreUnknownKeys = true }

        fun compareSemver(a: String, b: String): Int {
            val first = Semver.parse(a)
            val second = Semver.parse(b)
            if (first == null) return if (second == null) a.compareTo(b) else -1
            if (second == null) return 1
            for (index in 0..2) {
                val cmp = compareNumbers(first.core.getOrElse(index) { "0" }, second.core.getOrElse(index) { "0" })
                if (cmp != 0) return cmp
            }
            val firstPre = first.prerelease
            val secondPre = second.prerelease
            if (firstPre == null) return if (secondPre == null) 0 else 1
            if (secondPre == null) return -1
            for (index in 0 until minOf(firstPre.size, secondPre.size)) {
                val left = firstPre[index]
                val right = secondPre[index]
                val cmp = when {
                    left.isNumericIdentifier() && right.isNumericIdentifier() -> compareNumbers(left, right)
                    left.isNumericIdentifier() -> -1
                    right.isNumericIdentifier() -> 1
                    else -> left.compareTo(right)
                }
                if (cmp != 0) return cmp
            }
            return firstPre.size.compareTo(secondPre.size)
        }

        fun parseSha256ForFile(checksumText: String, fileName: String): String? {
            return checksumText.lineSequence().mapNotNull { rawLine ->
                val line = rawLine.trim().trimStart('\uFEFF')
                if (line.startsWith("SHA256 (", ignoreCase = true)) {
                    val name = line.substringAfter('(').substringBeforeLast(")")
                    if (name.removePrefix("./") == fileName) normalizeSha256(line.substringAfterLast('='))
                    else null
                } else {
                    val separator = line.indexOfFirst(Char::isWhitespace)
                    if (separator < 0) return@mapNotNull null
                    val name = line.substring(separator).trimStart().removePrefix("*").removePrefix("./")
                    if (name == fileName) normalizeSha256(line.substring(0, separator)) else null
                }
            }.firstOrNull()
        }

        fun isOfficialReleaseAssetUrl(url: String, owner: String = OWNER, repo: String = REPO): Boolean {
            if (!url.startsWith("https://", ignoreCase = true) || url.any { it.isWhitespace() || it == '\\' }) {
                return false
            }
            val parsed = url.toHttpUrlOrNull() ?: return false
            if (!parsed.isHttps || parsed.port != 443 || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
                return false
            }
            val path = parsed.pathSegments
            return when (parsed.host) {
                "github.com" -> path.startsWithSegments(owner, repo, "releases")
                "api.github.com" -> path.startsWithSegments("repos", owner, repo)
                "objects.githubusercontent.com", "release-assets.githubusercontent.com" ->
                    path.any(String::isNotEmpty)
                else -> false
            }
        }

        fun parseGitHubReleaseJson(json: String, currentVersion: String): AppUpdateStatus {
            return runCatching {
                jsonCodec.decodeFromString<GitHubRelease>(json)
                    .toUpdateStatus(currentVersion) { isOfficialReleaseAssetUrl(it) }.first
            }.getOrElse {
                AppUpdateStatus.Error(AppLocale.tr("Dados da versão inválidos.", "Invalid release data."))
            }
        }

        private fun isReleasePage(url: String): Boolean =
            isOfficialReleaseAssetUrl(url) && url.toHttpUrlOrNull()?.host == "github.com"

        private fun List<String>.startsWithSegments(vararg prefix: String): Boolean =
            size > prefix.size && prefix.indices.all { this[it].equals(prefix[it], ignoreCase = true) } &&
                drop(prefix.size).any(String::isNotEmpty)

        private fun normalizeSha256(value: String): String? = value.trim().lowercase().takeIf { hash ->
            hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }
        }

        private fun compareNumbers(a: String, b: String): Int {
            val first = a.trimStart('0')
            val second = b.trimStart('0')
            return first.length.compareTo(second.length).takeIf { it != 0 } ?: first.compareTo(second)
        }

        private fun String.isNumericIdentifier(): Boolean = isNotEmpty() && all { it in '0'..'9' }

        private fun Char.isSemverCharacter(): Boolean =
            this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '-'
    }
}
