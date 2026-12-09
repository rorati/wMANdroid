package com.webman.android.update

import android.content.Context
import android.content.ContextWrapper
import com.webman.android.data.update.AppUpdateManager
import com.webman.android.data.update.AppUpdateStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class AppUpdateManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var testScope: CoroutineScope
    private lateinit var fakeContext: Context
    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val cacheRoot = tempFolder.newFolder("cache")
        fakeContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getCacheDir(): File = cacheRoot
            override fun getPackageName(): String = "com.webman.android"
        }
    }

    @After
    fun tearDown() {
        testScope.cancel()
        runCatching { server.shutdown() }
    }

    @Test
    fun compareSemverAndUrlValidationWorkAsExpected() {
        assertTrue(AppUpdateManager.compareSemver("0.3.0", "0.2.0") > 0)
        assertEquals(0, AppUpdateManager.compareSemver("v0.3.0", "0.3.0"))
        assertTrue(AppUpdateManager.compareSemver("1.0.0", "0.9.9") > 0)
        assertTrue(AppUpdateManager.compareSemver("0.3.0-rc1", "0.3.0") < 0)

        assertTrue(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "https://github.com/rorati/wmandroid/releases/download/v0.3.0/wmandroid.apk",
            ),
        )
        assertTrue(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345",
            ),
        )
        assertTrue(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "https://release-assets.githubusercontent.com/asset/12345",
            ),
        )
        assertFalse(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "http://github.com/rorati/wmandroid/releases/download/v0.3.0/wmandroid.apk",
            ),
        )
        assertFalse(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "https://github.com/other/wmandroid/releases/download/v0.3.0/wmandroid.apk",
            ),
        )
        assertFalse(
            AppUpdateManager.isOfficialReleaseAssetUrl(
                "https://evil.example/wmandroid.apk",
            ),
        )
    }

    @Test
    fun parseSha256AndReleaseJsonExtractExpectedFields() {
        val checksums = """
            # generated
            aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa *other.zip
            0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef  wmandroid-v0.4.0.apk
        """.trimIndent()
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            AppUpdateManager.parseSha256ForFile(checksums, "wmandroid-v0.4.0.apk"),
        )
        assertEquals(
            "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            AppUpdateManager.parseSha256ForFile(
                "SHA256 (wmandroid-v0.4.0.apk) = BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                "wmandroid-v0.4.0.apk",
            ),
        )

        val releaseJson = """
            {
              "tag_name": "v0.4.0",
              "html_url": "https://github.com/rorati/wmandroid/releases/tag/v0.4.0",
              "published_at": "2026-12-09T00:00:00Z",
              "body": "Melhorias gerais",
              "assets": [
                {
                  "name": "wmandroid-v0.4.0.apk",
                  "browser_download_url": "https://github.com/rorati/wmandroid/releases/download/v0.4.0/wmandroid-v0.4.0.apk",
                  "size": 1024,
                  "digest": "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                }
              ]
            }
        """.trimIndent()
        val parsed = AppUpdateManager.parseGitHubReleaseJson(releaseJson, currentVersion = "0.3.0")
        assertTrue(parsed is AppUpdateStatus.UpdateAvailable)
        val avail = parsed as AppUpdateStatus.UpdateAvailable
        assertEquals("0.4.0", avail.latestVersion)
        assertEquals("wmandroid-v0.4.0.apk", avail.apkName)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", avail.expectedSha256)

        val upToDate = AppUpdateManager.parseGitHubReleaseJson(releaseJson, currentVersion = "0.4.0")
        assertTrue(upToDate is AppUpdateStatus.UpToDate)
    }

    @Test
    fun mockWebServerChecksUpdateDownloadsAndVerifiesSha256() = runBlocking {
        val fakeApkBytes = "FAKE-APK-PAYLOAD-0.4.0".toByteArray()
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(fakeApkBytes)
            .joinToString("") { "%02x".format(it) }
        val baseUrl = server.url("/").toString().trimEnd('/')
        val apkUrl = "$baseUrl/assets/wmandroid-v0.4.0.apk"
        val sumsUrl = "$baseUrl/assets/SHA256SUMS.txt"

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/repos/rorati/wmandroid/releases/latest" -> MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "tag_name": "v0.4.0",
                          "published_at": "2026-12-09T10:00:00Z",
                          "body": "Notas da versao",
                          "assets": [
                            {
                              "name": "wmandroid-v0.4.0.apk",
                              "browser_download_url": "$apkUrl",
                              "size": ${fakeApkBytes.size}
                            },
                            {
                              "name": "SHA256SUMS.txt",
                              "browser_download_url": "$sumsUrl",
                              "size": 120
                            }
                          ]
                        }
                        """.trimIndent(),
                    )
                "/assets/SHA256SUMS.txt" -> MockResponse()
                    .setResponseCode(200)
                    .setBody("$expectedSha  wmandroid-v0.4.0.apk\n")
                "/assets/wmandroid-v0.4.0.apk" -> MockResponse()
                    .setResponseCode(200)
                    .setBody(Buffer().write(fakeApkBytes))
                else -> MockResponse().setResponseCode(404)
            }
        }

        val manager = AppUpdateManager(
            context = fakeContext,
            httpClient = http,
            scope = testScope,
            baseUrl = baseUrl,
            currentVersion = "0.3.0",
        )

        val check = manager.checkForUpdates(force = true)
        assertTrue("Expected UpdateAvailable, got $check", check is AppUpdateStatus.UpdateAvailable)
        val info = check as AppUpdateStatus.UpdateAvailable
        assertEquals(expectedSha, info.expectedSha256)

        manager.startDownload(info)
        val ready = withTimeout(5_000L) {
            manager.status.first { it is AppUpdateStatus.ReadyToInstall || it is AppUpdateStatus.Error }
        }
        assertTrue("Expected ReadyToInstall, got $ready", ready is AppUpdateStatus.ReadyToInstall)
        val readyState = ready as AppUpdateStatus.ReadyToInstall
        assertEquals(true, readyState.sha256Verified)
        assertTrue(File(readyState.apkFilePath).isFile)
    }

    @Test
    fun checkForUpdatesHandles404ReleaseCleanly() = runBlocking {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = MockResponse().setResponseCode(404)
        }
        val manager = AppUpdateManager(
            context = fakeContext,
            httpClient = http,
            scope = testScope,
            baseUrl = baseUrl,
            currentVersion = "0.3.0",
        )
        val result = manager.checkForUpdates(force = true)
        assertTrue(result is AppUpdateStatus.Error)
        assertFalse((result as AppUpdateStatus.Error).isOffline)
    }
}
