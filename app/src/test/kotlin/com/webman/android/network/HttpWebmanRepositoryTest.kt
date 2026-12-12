package com.webman.android.network

import com.webman.android.TestFixtures
import com.webman.android.data.network.WebmanException
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.data.parser.SetupParser
import com.webman.android.data.repository.HttpWebmanRepository
import com.webman.android.model.FanMode
import com.webman.android.model.GamePlatform
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.Ps3Profile
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class HttpWebmanRepositoryTest {

    private lateinit var server: MockWebServer
    private val requests = CopyOnWriteArrayList<RecordedRequest>()
    private var handler: (RecordedRequest) -> MockResponse = { MockResponse().setResponseCode(404) }

    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return handler(request)
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun profile(password: String = "") =
        Ps3Profile(id = "1", name = "PS3", host = server.hostName, port = server.port, adminPassword = password)

    private fun repo(password: String = "") =
        HttpWebmanRepository(http, http).also { it.setActiveProfile(profile(password)) }

    private fun ok(body: String) = MockResponse().setResponseCode(200).setBody(body)

    private fun status(modeText: String, adminTag: String = "") =
        "<b>webMAN 1.47.50e MOD<br>" +
            "<a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 60°C $modeText<br>RSX: 55°C</a><hr>" +
            "<a class=\"s\" href=\"/cpursx.ps3?mode\">FAN SPEED:  30% (0x4C)</a><br>" +
            "<hr color=\"blue\"/>webMAN 1.47.50e MOD - Simple Web Server $adminTag<p>"

    private val adminDenied = MockResponse().setResponseCode(400)
        .setBody("webMAN 1.47.50e MOD<hr><h2>ERROR\nADMIN Disabled<hr>")

    @Test
    fun pingSendsConnectionCloseAndValidatesBody() = runBlocking {
        handler = { ok("<font color=\"#fff\">CPU: 62°C | RSX: 58°C</a>") }
        val r = repo()
        assertTrue(r.ping(profile()).isSuccess)
        assertEquals("/cpursx_ps3", requests.last().path)
        assertEquals("close", requests.last().getHeader("Connection"))

        handler = { ok("<html>roteador</html>") }
        assertTrue(r.ping(profile()).isFailure)
    }

    @Test
    fun offlineConsoleMapsToOfflineError() = runBlocking {
        val p = profile()
        server.shutdown()
        val error = HttpWebmanRepository(http, http).ping(p).exceptionOrNull()
        assertTrue("got $error", error is WebmanException.Offline)
    }

    @Test
    fun noActiveProfileFails() = runBlocking {
        val r = HttpWebmanRepository(http, http)
        assertTrue(r.getStatus().exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun dynamicModeIsRetriedWhenLeavingSyscon() = runBlocking {
        var calls = 0
        handler = {
            calls++
            if (calls == 1) ok(status("<small>[FAN: 40% Manual]</small>")) else ok(status("(MAX: 68°C)"))
        }
        val s = repo().setFanMode(FanMode.DYNAMIC).getOrThrow()
        assertEquals(FanMode.DYNAMIC, s.fanMode)
        assertEquals(68, s.dynamicMaxTempC)
        assertEquals(listOf("/cpursx.ps3?mode=dynamic", "/cpursx.ps3?mode=dynamic"), requests.map { it.path })
    }

    @Test
    fun gamesCascadeFallsBackToGamelistJsAndCaches() = runBlocking {
        handler = { req ->
            when (req.path) {
                "/dev_hdd0/xmlhost/game_plugin/gamelist.js" -> ok(
                    "slides = [{img:\"/dev_hdd0/game/BLES00001/ICON0.PNG\",width:320,height:176,desc:\"Demon's Souls [BLES00001]\",url:\"/dev_hdd0/GAMES/BLES00001\"},];",
                )
                else -> adminDenied // slist.bin bloqueado em modo USER
            }
        }
        val r = repo()
        val games = r.getGames().getOrThrow()
        assertEquals(1, games.size)
        assertEquals("Demon's Souls", games[0].title)
        assertEquals("BLES00001", games[0].titleId)
        assertEquals(GamePlatform.PS3, games[0].platform)
        assertEquals("/mount.ps3/dev_hdd0/GAMES/BLES00001", games[0].mountUrl)
        // Arquivos estáticos não forçam Connection: close.
        assertNotEquals("close", requests.first { it.path!!.endsWith("gamelist.js") }.getHeader("Connection"))

        val before = requests.size
        r.getGames().getOrThrow()
        assertEquals("deve usar o cache", before, requests.size)
    }

    @Test
    fun restartActivatesAdminWithPasswordAndRetries() = runBlocking {
        var admin = false
        handler = { req ->
            val path = req.path!!
            when {
                path == "/restart.ps3" -> if (admin) ok("restart.ps3 : OK") else adminDenied
                path == "/cpursx.ps3" -> ok(status("(AUTO)", if (admin) "[ADMIN]" else "[USER]"))
                path == "/admin.ps3?enable&pwd=s%2B1" -> { admin = true; ok("ADMIN Enabled") }
                else -> MockResponse().setResponseCode(404)
            }
        }
        assertTrue(repo(password = "s+1").restart().isSuccess)
        assertEquals(
            listOf("/restart.ps3", "/cpursx.ps3", "/admin.ps3?enable&pwd=s%2B1", "/cpursx.ps3", "/restart.ps3"),
            requests.map { it.path },
        )
    }

    @Test
    fun restartWithoutPasswordReportsAdminRequired() = runBlocking {
        handler = { adminDenied }
        val error = repo().shutdown().exceptionOrNull()
        assertTrue("got $error", error is WebmanException.AdminRequired)
        assertEquals(1, requests.size) // não tenta senha nenhuma
    }

    @Test
    fun mountUsesPlayForAutoplayAndKeepsEncoding() = runBlocking {
        handler = { ok("ok") }
        val r = repo()
        assertTrue(r.mount("/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso").isSuccess)
        assertTrue(r.mount("/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", autoPlay = true).isSuccess)
        assertTrue(r.reloadXmb().isSuccess)
        assertEquals(
            listOf(
                "/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso",
                "/play.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso",
                "/reloadxmb.ps3",
            ),
            requests.map { it.path },
        )
    }

    @Test
    fun busyServerMapsToBusyError() = runBlocking {
        handler = { MockResponse().setResponseCode(503).setBody("ERROR") }
        assertTrue(repo().eject().exceptionOrNull() is WebmanException.Busy)
    }

    // ---------------------------------------------------------------- jogo montado

    private fun bdvdStatus(fileName: String, encoded: String) = status("(AUTO)").replace(
        "<hr color=",
        "<hr><font size=\"3\"><a href=\"/play.ps3\">/dev_bdvd</a> -> " +
            "<a class=\"f\" href=\"/dev_hdd0\">/dev_hdd0</a>/<a class=\"f\" href=\"/dev_hdd0/PS3ISO\">PS3ISO</a>/" +
            "<a href=\"/mount.ps3/dev_hdd0/PS3ISO/$encoded\">$fileName</a></font><hr color=",
    )

    private fun binary(bytes: ByteArray) = MockResponse().setResponseCode(200).setBody(Buffer().write(bytes))

    @Test
    fun mountedBdvdGameIsEnrichedFromSlistAndCached() = runBlocking {
        val slist = TestFixtures.slaunch(
            3, "BCES00569", "Gran Turismo 5", "/mount_ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso",
            "/dev_hdd0/tmp/wmtmp/Gran Turismo 5.jpg",
        )
        handler = { req ->
            when (req.path) {
                "/cpursx.ps3" -> ok(bdvdStatus("Gran Turismo 5.iso", "Gran+Turismo+5.iso"))
                "/dev_hdd0/tmp/wmtmp/slist.bin" -> binary(slist)
                else -> MockResponse().setResponseCode(404)
            }
        }
        val r = repo()
        val g = r.getStatus().getOrThrow().mountedGame!!
        assertFalse(g.isRunning)
        assertEquals("BCES00569", g.titleId)
        assertEquals("Gran Turismo 5", g.title)
        assertEquals("/dev_hdd0/PS3ISO/Gran Turismo 5.iso", g.path)
        assertEquals("/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg", g.iconPath)

        r.getStatus().getOrThrow()
        assertEquals("slist.bin só 1x", 1, requests.count { it.path!!.endsWith("slist.bin") })
    }

    @Test
    fun mountedBdvdGameFallsBackToPathTitleIdAndDefaultIcon() = runBlocking {
        handler = { req ->
            if (req.path == "/cpursx.ps3") ok(bdvdStatus("Demon's Souls [BLES00001].iso", "Demon%27s+Souls+[BLES00001].iso"))
            else MockResponse().setResponseCode(404)
        }
        val r = repo()
        val g = r.getStatus().getOrThrow().mountedGame!!
        assertEquals("BLES00001", g.titleId)
        assertEquals("Demon's Souls", g.title)
        assertEquals("/dev_bdvd/PS3_GAME/ICON0.PNG", g.iconPath)

        val lookups = requests.count { it.path!!.startsWith("/dev_") }
        r.getStatus().getOrThrow()
        assertEquals("lookup leve só 1x por caminho", lookups, requests.count { it.path!!.startsWith("/dev_") })
    }

    @Test
    fun runningGameKeepsIconAndPlayTime() = runBlocking {
        val html = status("<small>[FAN: 40% Manual]</small>").replace(
            "<a class=\"s\" href=\"/cpursx.ps3?up\">",
            "<hr><span style=\"position:relative;top:-20px;\"><H2><a href=\"https://a0.ww.np.dl.playstation.net/tpl/np/BLUS30001/BLUS30001-ver.xml\" target=\"_blank\">BLUS30001</a>" +
                " <a href=\"https://www.google.com/search?q=Resistance\">Resistance 01.10</a> &nbsp; " +
                "<a href=\"/dev_bdvd/PS3_GAME\"><img src=\"/dev_bdvd/PS3_GAME/ICON0.PNG\" height=\"60\" border=0></a> </H2></span>" +
                "<a class=\"s\" href=\"/cpursx.ps3?up\">",
        ) + "<label title=\"Play\">&#9737;</label> 00:42:07<br>"
        handler = { ok(html) }
        val s = repo().getStatus().getOrThrow()
        val g = s.mountedGame!!
        assertTrue(g.isRunning)
        assertEquals("BLUS30001", g.titleId)
        assertEquals("Resistance", g.title)
        assertEquals("/dev_bdvd/PS3_GAME/ICON0.PNG", g.iconPath)
        assertEquals("00:42:07", s.playTime)
        assertEquals(1, requests.size) // nada a enriquecer
    }

    // ---------------------------------------------------------------- nome do console

    @Test
    fun deviceNameFromXRegistry() = runBlocking {
        val reg = TestFixtures.xRegistry("/setting/system/nickname", "Console Sala")
        handler = { req ->
            if (req.path == "/dev_flash2/etc/xRegistry.sys") binary(reg) else MockResponse().setResponseCode(404)
        }
        assertEquals("Console Sala", repo().getDeviceName(profile()))
    }

    @Test
    fun deviceNameFallsBackToXmbCommandThenNull() = runBlocking {
        handler = { req ->
            if (req.path!!.startsWith("/xmb.ps3")) ok("/xmb.ps3\$xregistry(/setting/system/nickname) => Quarto<hr>")
            else adminDenied
        }
        assertEquals("Quarto", repo().getDeviceName(profile()))

        handler = { MockResponse().setResponseCode(404) }
        assertNull(repo().getDeviceName(profile()))

        server.shutdown()
        assertNull(HttpWebmanRepository(http, http).getDeviceName(profile()))
    }

    @Test
    fun deviceNameSendsConnectionCloseReadsZeroOrAabbFlagsAndRetriesTransientDrop() = runBlocking {
        val reg = TestFixtures.xRegistry("/setting/system/nickname", "PS3 da Sala").also {
            it[0x10000] = 0xAA.toByte()
            it[0x10001] = 0xBB.toByte()
        }
        val attempts = AtomicInteger(0)
        handler = { req ->
            if (req.path == "/dev_flash2/etc/xRegistry.sys") {
                if (attempts.incrementAndGet() == 1) {
                    MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                } else {
                    binary(reg)
                }
            } else {
                MockResponse().setResponseCode(404)
            }
        }
        assertEquals("PS3 da Sala", repo().getDeviceName(profile()))
        val xregReqs = requests.filter { it.path == "/dev_flash2/etc/xRegistry.sys" }
        assertEquals(2, xregReqs.size)
        assertTrue(xregReqs.all { it.getHeader("Connection").equals("close", ignoreCase = true) })
    }

    @Test
    fun getStatusRetriesTransientErrorsAndToleratesSingleSilentFailure() = runBlocking {
        val statusCalls = AtomicInteger(0)
        var mode = "recover"
        handler = { req ->
            if (req.path == "/cpursx.ps3") {
                when (mode) {
                    "recover" -> if (statusCalls.incrementAndGet() == 1) {
                        MockResponse().setResponseCode(503)
                    } else {
                        ok(status("(AUTO)"))
                    }
                    "fail_network" -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                    else -> ok(status("(AUTO)"))
                }
            } else {
                MockResponse().setResponseCode(404)
            }
        }

        val r = repo()
        assertTrue(r.getStatus(includeMetrics = false).isSuccess)
        assertTrue(r.connectionState.value is com.webman.android.model.ConnectionState.Online)
        assertEquals(2, statusCalls.get())

        // 1 falha silenciosa (2 tentativas em fetchStatus falhando) mantém Online
        mode = "fail_network"
        assertTrue(r.getStatus(includeMetrics = false).isFailure)
        assertTrue(r.connectionState.value is com.webman.android.model.ConnectionState.Online)

        // 2ª falha silenciosa consecutiva transiciona para Offline
        assertTrue(r.getStatus(includeMetrics = false).isFailure)
        assertTrue(r.connectionState.value is com.webman.android.model.ConnectionState.Offline)

        // Recupera para Online e testa falha imediata com Offline real (server parado)
        mode = "ok"
        assertTrue(r.getStatus(includeMetrics = false).isSuccess)
        assertTrue(r.connectionState.value is com.webman.android.model.ConnectionState.Online)

        server.shutdown()
        assertTrue(r.getStatus(includeMetrics = false).isFailure)
        assertTrue(r.connectionState.value is com.webman.android.model.ConnectionState.Offline)
    }

    @Test
    fun getStatusWithMetricsReadsRootAndPs3MapiWithoutTriggeringCatalogScan() = runBlocking {
        val statusBody = status("(AUTO)", "[Full] [ADMIN]").replace(
            "<a class=\"s\" href=\"/cpursx.ps3?mode\">",
            "<a class=\"s\" href=\"/games.ps3\">MEM: 100,000 KB (XMB)</a><br><a href=\"/dev_hdd0\">HDD: 120.0 GB free</a><hr><a class=\"s\" href=\"/cpursx.ps3?mode\">",
        )
        val rootBody = """<a href="/mount.ps3/dev_hdd0" title="120.0 GB free (128,849,018,880 bytes) / 465.7 GB (500,107,862,016 bytes)">120.0 GB</a>"""
        handler = { req ->
            when (req.path) {
                "/cpursx.ps3" -> ok(statusBody)
                "/" -> ok(rootBody)
                "/ps3mapi.ps3?PS3%20GETSYSINFO%2017" -> ok("""{"response": "104857600"}""")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val r = repo()
        val s = r.getStatus(includeMetrics = true).getOrThrow()
        assertEquals(128_849_018_880L, s.hddFreeBytes)
        assertEquals(500_107_862_016L, s.hddTotalBytes)
        assertEquals(100_000L, s.freeRamKb)
        assertEquals(102_400L, s.usedRamKb)
        assertEquals(202_400L, s.totalRamKb)
        assertFalse(requests.any { it.path!!.contains("refresh") || it.path!!.contains("index") })
    }

    @Test
    fun pluginSettingsGetAndPatchWithAdminRetry() = runBlocking {
        var admin = false
        var scanDisabled = false
        fun setupFormHtml() = """
            <form action="/setup.ps3">
            <input type="checkbox" name="rf" value="1" ${if (scanDisabled) "checked" else ""}>
            <input type="checkbox" name="ng" value="1">
            <input type="checkbox" name="tid" value="1" checked>
            <input type="checkbox" name="lp" value="1">
            <input type="checkbox" name="wn" value="1">
            <input type="checkbox" name="warn" value="1">
            </form>
        """.trimIndent()

        handler = { req ->
            val path = req.path!!
            when {
                path == "/setup.ps3" -> if (admin) ok(setupFormHtml()) else adminDenied
                path == "/setup.ps3@${SetupParser.OFFSET_DISABLE_STARTUP_SCAN}=1" -> {
                    if (admin) {
                        scanDisabled = true
                        ok(setupFormHtml())
                    } else {
                        adminDenied
                    }
                }
                path == "/cpursx.ps3" -> ok(status("(AUTO)", if (admin) "[ADMIN]" else "[USER]"))
                path == "/admin.ps3?enable&pwd=secret" -> {
                    admin = true
                    ok("ADMIN Enabled")
                }
                else -> MockResponse().setResponseCode(404)
            }
        }

        val r = repo(password = "secret")
        val initial = r.getPluginSettings().getOrThrow()
        assertEquals(false, initial.disableStartupScan)
        assertEquals(true, initial.groupXmbContent)
        assertEquals(true, initial.showTitleId)

        val updated = r.updatePluginSetting(SetupParser.OFFSET_DISABLE_STARTUP_SCAN, 1).getOrThrow()
        assertEquals(true, updated.disableStartupScan)
    }

    @Test
    fun wave3ClockSearchDownloadAndAdminInvalidPasswordBehavior() = runBlocking {
        var coreMhz = 500
        var vramMhz = 650
        var adminModeEnabled = true
        handler = { req ->
            when (req.path) {
                "/cpursx.ps3" -> ok(status("(AUTO)", if (adminModeEnabled) "[Full] [ADMIN]" else "[Full] [USER]"))
                "/ps3mapi.ps3?PS3%20GETRSXCLOCK" -> ok("""{"response":[$coreMhz,$vramMhz,$vramMhz]}""")
                "/gpuclock.ps3?600|750" -> {
                    coreMhz = 600
                    vramMhz = 750
                    ok("GPU: 600 Mhz VRAM: 750/750 Mhz")
                }
                "/gpuclock.ps3?600" -> {
                    coreMhz = 600
                    ok("GPU: 600 Mhz")
                }
                "/memclock.ps3?750" -> {
                    vramMhz = 750
                    ok("VRAM: 750/750 Mhz")
                }
                "/ps3mapi.ps3/dev_hdd0///^halo*",
                "/ps3mapi.ps3/dev_hdd0///%5Ehalo*" -> ok("""{"files":[{"path":"/dev_hdd0/PS3ISO/Halo.iso","size":4096}]}""")
                "/download.ps3?to=/dev_hdd0/packages&url=http://192.168.1.2/pkg.pkg" -> ok("Downloading pkg.pkg")
                "/admin.ps3?enable&pwd=wrong" -> MockResponse().setResponseCode(400).setBody("ADMIN Disabled")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val r = repo(password = "wrong")
        val clocks = r.getRsxClocks().getOrThrow()
        assertEquals(500, clocks.coreMhz)
        assertEquals(650, clocks.vramMhz)

        val updatedClocks = r.setRsxClocks(coreMhz = 600, vramMhz = 750).getOrThrow()
        assertEquals(600, updatedClocks.coreMhz)
        assertEquals(750, updatedClocks.vramMhz)

        val searchHits = r.searchFilesRecursive("/dev_hdd0", "halo").getOrThrow()
        assertEquals(1, searchHits.size)
        assertEquals("Halo.iso", searchHits[0].name)

        val dlMsg = r.downloadRemoteFile("http://192.168.1.2/pkg.pkg", "/dev_hdd0/packages").getOrThrow()
        assertTrue(dlMsg.contains("Downloading"))

        // Com [USER], senha incorreta deve falhar na 1a tentativa e bloquear novas tentativas em cache
        adminModeEnabled = false
        val firstErr = r.enableAdmin(profile(password = "wrong")).exceptionOrNull()
        val secondErr = r.enableAdmin(profile(password = "wrong")).exceptionOrNull()
        assertTrue(firstErr is WebmanException.InvalidAdminPassword)
        assertTrue(secondErr is WebmanException.InvalidAdminPassword)
        assertEquals(1, requests.count { it.path?.startsWith("/admin.ps3") == true })
    }

    @Test
    fun installPackageVerifiedAvoidsFalseErrorsAndDoesNotRetryOnDisconnect() = runBlocking {
        fun pkgDirHtml(fileName: String) = """
            <html><base href="/dev_hdd0/packages/"><table id="files">
            <tr><td><a href="/dev_hdd0/packages/$fileName">$fileName</a></td><td>10 MB</td></tr>
            </table></html>
        """.trimIndent()

        // 1) <noscript>Erro Javascript Desativado</noscript> + palavra ERROR no nome do arquivo não devem falsificar erro
        handler = { req ->
            when (req.path) {
                "/install_ps3/dev_hdd0/packages/ERROR_FIX.pkg" -> ok(
                    "<html><body><noscript><h1 style='color:#f03'>Erro Javascript Desativado</h1></noscript>" +
                        "Installing /dev_hdd0/packages/ERROR_FIX.pkg<br>to: /dev_hdd0/game/BLES12345</body></html>",
                )
                "/cpursx.ps3" -> ok(status("(AUTO)"))
                "/dev_hdd0/game/BLES12345" -> MockResponse().setResponseCode(404)
                else -> MockResponse().setResponseCode(404)
            }
        }
        val noscriptResult = repo().installPackageVerified("/dev_hdd0/packages/ERROR_FIX.pkg")
        assertEquals(PackageOperationStatus.IN_PROGRESS, noscriptResult.status)
        assertEquals(1, requests.count { it.path == "/install_ps3/dev_hdd0/packages/ERROR_FIX.pkg" })

        // 2) Queda de conexão após envio + confirmação ativa em /cpursx.ps3 -> Em andamento, sem auto-retry
        requests.clear()
        handler = { req ->
            when (req.path) {
                "/install_ps3/dev_hdd0/packages/Game.pkg" -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_END)
                "/cpursx.ps3" -> ok(status("(AUTO)") + "<br>Installing PKG Game.pkg")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val confirmedDisconnect = repo().installPackageVerified("/dev_hdd0/packages/Game.pkg")
        assertEquals(PackageOperationStatus.IN_PROGRESS, confirmedDisconnect.status)
        assertEquals(1, requests.count { it.path == "/install_ps3/dev_hdd0/packages/Game.pkg" })

        // 3) Queda de conexão sem confirmação -> Não foi possível confirmar, sem auto-retry
        requests.clear()
        handler = { req ->
            when (req.path) {
                "/install_ps3/dev_hdd0/packages/Unknown.pkg" -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_END)
                "/cpursx.ps3" -> ok(status("(AUTO)"))
                else -> MockResponse().setResponseCode(404)
            }
        }
        val unconfirmed = repo().installPackageVerified("/dev_hdd0/packages/Unknown.pkg")
        assertEquals(PackageOperationStatus.UNCONFIRMED, unconfirmed.status)
        assertEquals(1, requests.count { it.path == "/install_ps3/dev_hdd0/packages/Unknown.pkg" })
    }

    @Test
    fun deletePackageVerifiedAvoidsFalseErrorsConfirmsListingAndDoesNotRetry() = runBlocking {
        fun dirWith(vararg names: String): String = buildString {
            append("""<html><base href="/dev_hdd0/packages/"><table id="files">""")
            for (n in names) {
                append("""<tr><td><a href="/dev_hdd0/packages/$n">$n</a></td><td>10 MB</td></tr>""")
            }
            append("</table></html>")
        }

        // 1) <noscript> + "FAILED" no nome do arquivo + listagem sem o arquivo -> Concluído
        handler = { req ->
            when (req.path) {
                "/delete.ps3/dev_hdd0/packages/FAILED_BUILD.pkg" -> ok(
                    "<html><body><noscript><h1 style='color:#f03'>Erro Javascript Desativado</h1></noscript>" +
                        "<a href='/delete.ps3/dev_hdd0/packages'>/dev_hdd0/packages</a>/FAILED_BUILD.pkg deleted</body></html>",
                )
                "/dev_hdd0/packages" -> ok(dirWith())
                else -> MockResponse().setResponseCode(404)
            }
        }
        val okRes = repo().deletePackageVerified("/dev_hdd0/packages/FAILED_BUILD.pkg")
        assertEquals(PackageOperationStatus.COMPLETED, okRes.status)
        assertEquals(1, requests.count { it.path == "/delete.ps3/dev_hdd0/packages/FAILED_BUILD.pkg" })

        // 2) Queda de socket no delete + listagem mostra que o arquivo sumiu -> Concluído, sem auto-retry
        requests.clear()
        handler = { req ->
            when (req.path) {
                "/delete.ps3/dev_hdd0/packages/Dropped.pkg" -> MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_END)
                "/dev_hdd0/packages" -> ok(dirWith())
                else -> MockResponse().setResponseCode(404)
            }
        }
        val disconnectCompleted = repo().deletePackageVerified("/dev_hdd0/packages/Dropped.pkg")
        assertEquals(PackageOperationStatus.COMPLETED, disconnectCompleted.status)
        assertEquals(1, requests.count { it.path == "/delete.ps3/dev_hdd0/packages/Dropped.pkg" })

        // 3) Arquivo ainda presente após comando -> Falhou
        requests.clear()
        handler = { req ->
            when (req.path) {
                "/delete.ps3/dev_hdd0/packages/Stuck.pkg" -> ok("ok")
                "/dev_hdd0/packages" -> ok(dirWith("Stuck.pkg"))
                else -> MockResponse().setResponseCode(404)
            }
        }
        val stillPresent = repo().deletePackageVerified("/dev_hdd0/packages/Stuck.pkg")
        assertEquals(PackageOperationStatus.FAILED, stillPresent.status)
        assertEquals(1, requests.count { it.path == "/delete.ps3/dev_hdd0/packages/Stuck.pkg" })
    }

    @Test
    fun saveFullSetupFormRejectsFalseSaveWhenReloadDoesNotPersist() = runBlocking {
        fun setupHtml(rfChecked: Boolean): String = """
            <html><body><form action="/setup.ps3">
              <input type="checkbox" name="rf" value="1" ${if (rfChecked) "checked" else ""} />
              <select name="ic"><option value="0" selected>Default</option></select>
            </form></body></html>
        """.trimIndent()

        // Servidor responde ao submit mas mantém `rf` desmarcado ao recarregar
        handler = { req ->
            when {
                req.path == "/setup.ps3" -> ok(setupHtml(rfChecked = false))
                req.path!!.startsWith("/setup.ps3?") -> ok(setupHtml(rfChecked = false))
                else -> MockResponse().setResponseCode(404)
            }
        }
        val r = repo()
        val orig = SetupFormParser.parse(setupHtml(rfChecked = false))
        val modified = orig.copy(
            fields = orig.fields.map { f -> if (f.name == "rf") f.copy(checked = true) else f },
        )
        val result = r.saveFullSetupForm(orig, modified)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is WebmanException.BadResponse)
    }

    @Test
    fun isWebmanHelpAvailableChecksHtmlResponseAnd404() = runBlocking {
        handler = { req ->
            when (req.path) {
                "/help.html" -> ok("<html><head><title>webMAN Help</title></head><body>OK</body></html>")
                    .addHeader("Content-Type", "text/html")
                else -> MockResponse().setResponseCode(404)
            }
        }
        assertEquals(true, repo().isWebmanHelpAvailable().getOrNull())

        handler = { MockResponse().setResponseCode(404) }
        assertEquals(false, repo().isWebmanHelpAvailable().getOrNull())

        handler = { ok("plain text not html").addHeader("Content-Type", "text/plain") }
        assertEquals(false, repo().isWebmanHelpAvailable().getOrNull())
    }

    @Test
    fun getXmbGamesSendsConnectionCloseRetriesTransientFailuresAndAvoidsPoisoningCache() = runBlocking {
        fun u16(v: Int) = byteArrayOf((v and 0xFF).toByte(), ((v ushr 8) and 0xFF).toByte())
        fun u32(v: Int) = byteArrayOf(
            (v and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 24) and 0xFF).toByte(),
        )
        fun sfo(title: String, titleId: String, category: String, bootable: Int = 1): ByteArray {
            val entries = listOf(
                Triple("BOOTABLE", 0x0404, u32(bootable)),
                Triple("CATEGORY", 0x0204, (category + "\u0000").toByteArray(Charsets.UTF_8)),
                Triple("TITLE", 0x0204, (title + "\u0000").toByteArray(Charsets.UTF_8)),
                Triple("TITLE_ID", 0x0204, (titleId + "\u0000").toByteArray(Charsets.UTF_8)),
            )
            val keyTableBuf = java.io.ByteArrayOutputStream()
            val dataTableBuf = java.io.ByteArrayOutputStream()
            val indexBuf = java.io.ByteArrayOutputStream()
            for ((k, fmt, data) in entries) {
                val keyRel = keyTableBuf.size()
                val dataRel = dataTableBuf.size()
                keyTableBuf.write((k + "\u0000").toByteArray(Charsets.US_ASCII))
                dataTableBuf.write(data)
                indexBuf.write(u16(keyRel))
                indexBuf.write(u16(fmt))
                indexBuf.write(u32(data.size))
                indexBuf.write(u32(data.size))
                indexBuf.write(u32(dataRel))
            }
            val keyOffset = 0x14 + entries.size * 0x10
            val dataOffset = keyOffset + keyTableBuf.size()
            val out = java.io.ByteArrayOutputStream()
            out.write(byteArrayOf(0x00, 'P'.code.toByte(), 'S'.code.toByte(), 'F'.code.toByte()))
            out.write(byteArrayOf(0x01, 0x01, 0x00, 0x00))
            out.write(u32(keyOffset))
            out.write(u32(dataOffset))
            out.write(u32(entries.size))
            out.write(indexBuf.toByteArray())
            out.write(keyTableBuf.toByteArray())
            out.write(dataTableBuf.toByteArray())
            return out.toByteArray()
        }

        val gameDirHtml = """
            <html><base href="/dev_hdd0/game/"><table id="files">
              <tr><td><a class="d" href="/dev_hdd0/game/APPAV0001">APPAV0001</a></td><td>&lt;dir&gt;</td></tr>
              <tr><td><a class="d" href="/dev_hdd0/game/BUSY00001">BUSY00001</a></td><td>&lt;dir&gt;</td></tr>
              <tr><td><a class="d" href="/dev_hdd0/game/DROP00001">DROP00001</a></td><td>&lt;dir&gt;</td></tr>
              <tr><td><a class="d" href="/dev_hdd0/game/GD0000001">GD0000001</a></td><td>&lt;dir&gt;</td></tr>
              <tr><td><a class="d" href="/dev_hdd0/game/TEMPFAIL1">TEMPFAIL1</a></td><td>&lt;dir&gt;</td></tr>
            </table></html>
        """.trimIndent()

        val busyAttempts = AtomicInteger(0)
        val dropAttempts = AtomicInteger(0)
        val tempFailAttempts = AtomicInteger(0)

        handler = { req ->
            when (req.path) {
                "/dev_hdd0/game" -> ok(gameDirHtml)
                "/dev_hdd0/game/APPAV0001/PARAM.SFO" -> MockResponse().setBody(Buffer().write(sfo("YouTube App", "APPAV0001", "AV")))
                "/dev_hdd0/game/BUSY00001/PARAM.SFO" -> if (busyAttempts.incrementAndGet() == 1) {
                    MockResponse().setResponseCode(503)
                } else {
                    MockResponse().setBody(Buffer().write(sfo("Watch Dogs", "BUSY00001", "HG")))
                }
                "/dev_hdd0/game/DROP00001/PARAM.SFO" -> if (dropAttempts.incrementAndGet() == 1) {
                    MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
                } else {
                    MockResponse().setBody(Buffer().write(sfo("Apollo Save Tool", "DROP00001", "HG")))
                }
                "/dev_hdd0/game/GD0000001/PARAM.SFO" -> MockResponse().setBody(Buffer().write(sfo("Game Data Only", "GD0000001", "GD")))
                "/dev_hdd0/game/TEMPFAIL1/PARAM.SFO" -> if (tempFailAttempts.incrementAndGet() <= 5) {
                    MockResponse().setResponseCode(503)
                } else {
                    MockResponse().setBody(Buffer().write(sfo("Recovered Late App", "TEMPFAIL1", "HG")))
                }
                else -> MockResponse().setResponseCode(404)
            }
        }

        val r = repo()
        // 1ª chamada: TEMPFAIL1 esgota retries, demais recuperam de 503 e DISCONNECT_AT_END e AV entra na lista
        val firstRun = r.getXmbGames(forceRefresh = false).getOrThrow()
        assertEquals(listOf("Apollo Save Tool", "Watch Dogs", "YouTube App"), firstRun.map { it.title })
        assertTrue(requests.filter { it.path?.startsWith("/dev_hdd0/game") == true }.all {
            it.getHeader("Connection").equals("close", ignoreCase = true)
        })

        // Como TEMPFAIL1 teve falha transitória persistente, o cache parcial não deve ter sido travado
        val secondRun = r.getXmbGames(forceRefresh = false).getOrThrow()
        assertEquals(
            listOf("Apollo Save Tool", "Recovered Late App", "Watch Dogs", "YouTube App"),
            secondRun.map { it.title },
        )
    }
}
