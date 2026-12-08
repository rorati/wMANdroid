package com.webman.android.parser

import com.webman.android.data.network.WebmanFtpClient
import com.webman.android.data.parser.Ps3MapiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Ps3MapiParserTest {

    @Test
    fun parsesRunningProcessesFromGamePluginHtml() {
        val html = """
            <html><body><form>
            <select name="proc">
                <option value="0x01010200">vsh.self</option>
                <option value="0x02030400">EBOOT.BIN</option>
            </select>
            </form></body></html>
        """.trimIndent()

        val list = Ps3MapiParser.parseRunningProcesses(html)
        assertEquals(2, list.size)
        assertEquals("0x01010200", list[0].pidHex)
        assertEquals("vsh.self", list[0].name)
        assertEquals("0x02030400", list[1].pidHex)
        assertEquals("EBOOT.BIN", list[1].name)
    }

    @Test
    fun parsesFpsExtgdDevBlindAndPasvEndpoint() {
        val vshWithFps = "<html><b>VSH Plugins</b><table><tr><td>1</td><td>VshFpsCounter</td><td><input name=\"unload_slot\" value=\"1\">/dev_hdd0/plugins/VshFpsCounter.sprx</td></tr></table></html>"
        val vshWithoutFps = "<html><b>VSH Plugins</b><table><tr><td>1</td><td>webftp_server</td><td><input name=\"unload_slot\" value=\"1\">/dev_hdd0/plugins/webftp_server.sprx</td></tr></table></html>"
        assertEquals(true, Ps3MapiParser.parseFpsEnabled(vshWithFps))
        assertEquals(false, Ps3MapiParser.parseFpsEnabled(vshWithoutFps))

        assertTrue(Ps3MapiParser.parseExtgdEnabled("extGD enabled") == true)
        assertFalse(Ps3MapiParser.parseExtgdEnabled("extGD disabled") == true)
        assertTrue(Ps3MapiParser.parseDevBlindEnabled("/dev_blind enabled") == true)

        val (host, port) = WebmanFtpClient.parsePasvEndpoint(
            "Entering Passive Mode (192,168,1,7,195,80)",
            fallbackHost = "192.168.1.7",
        )
        assertEquals("192.168.1.7", host)
        assertEquals(195 * 256 + 80, port)
    }

    @Test
    fun avoidsFalsePositivesAndParsesExtendedMapiResponses() {
        // Datalist FPS placeholder não deve ser confundido com FPS ativo
        val vshWithDatalistOnly = "<html><form action=\"/vshplugin.ps3mapi\"><b>VSH Plugins</b><datalist id='plugins'><option value='/dev_hdd0/plugins/VshFpsCounter.sprx'/></datalist><table><tr><td>1</td><td>webftp_server</td><td>/dev_hdd0/plugins/webftp_server.sprx</td></tr></table></form></html>"
        assertEquals(false, Ps3MapiParser.parseFpsEnabled(vshWithDatalistOnly))

        // JSON RSX clocks [core, vram, vram2]
        val clocks = Ps3MapiParser.parseRsxClockResponse("""{"response":[550,700,725]}""")
        assertEquals(550, clocks.coreMhz)
        assertEquals(700, clocks.vramMhz)
        assertEquals(725, clocks.vram2Mhz)
        assertTrue(clocks.supported)

        // Thermal chart history
        val chart = Ps3MapiParser.parseThermalChartHtml("<pre>12:30:05 CPU: 61°C RSX: 64°C FAN: 38%\n12:31:05 CPU: 62°C RSX: 65°C FAN: 40%</pre>")
        assertEquals(2, chart.size)
        assertEquals(61, chart[0].cpuTempC)
        assertEquals(65, chart[1].rsxTempC)
        assertEquals(40, chart[1].fanPercent)

        // IDPS & PSID
        val (idps, psid) = Ps3MapiParser.parseIdpsPsidPage(
            """<input name="idps1" value="000000010082000B"><input name="idps2" value="1400123456789ABC"><input name="psid1" value="AAAA1111BBBB2222"><input name="psid2" value="CCCC3333DDDD4444">""",
        )
        assertEquals("000000010082000B1400123456789ABC", idps)
        assertEquals("AAAA1111BBBB2222CCCC3333DDDD4444", psid)

        // Syscalls + Syscall 8
        val syscalls = Ps3MapiParser.parseSyscallsPage(
            """
            <form><label><input type="checkbox" name="sc6" value="1" checked>[6] LV2 Peek</label>
            <label><input type="checkbox" name="sc11" value="1">[11] Cobra</label></form>
            <form><input type="radio" name="mode" value="1" checked><input type="radio" name="mode" value="5"></form>
            """.trimIndent(),
        )
        assertEquals(2, syscalls.entries.size)
        assertTrue(syscalls.entries[0].enabled)
        assertFalse(syscalls.entries[1].enabled)
        assertEquals(1, syscalls.syscall8Mode)
        assertTrue(syscalls.cobraDisableSupported)

        // Process modules & WWWD protection
        val mods = Ps3MapiParser.parseProcessModules(
            """<table><tr><td>1</td><td>WWWD</td><td><form><input name="unload_slot" value="0x01"><input name="sys" value="1">/dev_hdd0/plugins/webftp_server.sprx</form></td></tr>
            <tr><td>2</td><td>mod.sprx</td><td><form><input name="unload_slot" value="0x02">/dev_hdd0/tmp/mod.sprx</form></td></tr></table>""",
        )
        assertEquals(2, mods.size)
        assertTrue(mods[0].isSystemOrCore)
        assertFalse(mods[1].isSystemOrCore)

        // Artemis + NoBD
        val art = Ps3MapiParser.parseArtemisState("""<body>RUNNING &amp; ATTACHED<input name="f" value="/dev_hdd0/tmp/art.txt"><textarea name="t">00010203</textarea></body>""")
        assertTrue(art.running)
        assertTrue(art.attached)
        assertEquals("00010203", art.codelistText)

        assertEquals(true, Ps3MapiParser.parseNoBdEnabled("noBD: Enabled\n0000: 00 00 00 off"))
        assertEquals(false, Ps3MapiParser.parseNetworkServiceEnabled("FTP service: disabled"))
    }

    @Test
    fun parseSimpleHtmlResultStripsNoscriptAndBanners() {
        val html = """
            <html><body>
            <noscript><h1 style='color:#f03'>Erro Javascript Desativado</h1></noscript>
            <b>webMAN 1.47.50 MOD<hr>Installing ERROR_PATCH.pkg<br>to: /dev_hdd0/game/BLES00001
            <hr color="blue"/>webMAN 1.47.50 MOD - Simple Web Server
            </body></html>
        """.trimIndent()
        val parsed = Ps3MapiParser.parseSimpleHtmlResult(html)
        assertFalse(parsed.contains("Javascript Desativado"))
        assertTrue(parsed.contains("Installing ERROR_PATCH.pkg"))
        assertTrue(parsed.contains("to: /dev_hdd0/game/BLES00001"))
    }
}
