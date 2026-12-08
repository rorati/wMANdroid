package com.webman.android.parser

import com.webman.android.data.parser.StatusParser
import com.webman.android.model.FanMode
import com.webman.android.model.WebmanEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixtures montadas exatamente com os `sprintf` de `cpu_rsx_stats()` / `add_game_info()`
 * (`include/cpursx.h`) e `/cpursx_ps3` (`include/cmd/cpursx_tempc.h`).
 */
class StatusParserTest {

    private val head =
        " <!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><meta http-equiv=\"Content-type\" content=\"text/html;charset=UTF-8\">" +
            "<meta http-equiv=\"refresh\" content=\"10;URL=/cpursx.ps3\"><head><title>webMAN MOD</title></head>" +
            "<body bgcolor=\"#101010\" text=\"#c0c0c0\"><font face=\"Courier New\">" +
            "<b>webMAN 1.47.50e MOD<br><font style=\"font-size:18px\">[<a href=\"/\">Files</a>] [<a href=\"/index.ps3\">Games</a>]" +
            " [<a href=\"/home.ps3mapi\">PS3MAPI</a>] [<a href=\"/setup.ps3\">Setup</a>]</b>"

    private fun footer(adminTag: String) =
        "<hr color=\"blue\"/>webMAN 1.47.50e MOD - Simple Web Server [PS3MAPI] $adminTag<p>" +
            "<div style=\"position:fixed;right:20px;bottom:10px;opacity:0.2\"><a href=\"#Top\">&#9650;</a></div><b></font></body></html>"

    /** XMB, fan dinâmico (MAX 68°C), ISO montada em /dev_bdvd, admin ativo, USB conectado. */
    private val dynamicXmbBdvd = head +
        " [<a href=\"/shutdown.ps3\">Shutdown</a>] [<a href=\"/restart.ps3\">Restart</a>]" +
        "<font size=2>Scan for content: 1,234 Games</font>" +
        "<hr><font size=\"42px\"><b><a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 62°C (MAX: 68°C)<br>RSX: 58°C</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?dn\">CPU: 143°F (MAX: 154°F)<br>RSX: 136°F</a><hr>" +
        "<a class=\"s\" href=\"/games.ps3\">MEM: 123,456 KB (XMB)</a><br>" +
        "<a href=\"/dev_hdd0\">HDD:  123.4 GB free</a><br><a href=\"/dev_usb000\">USB000:  10.5 GB free</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?mode\">FAN SPEED:  35% (0x59)</a><br><hr>" +
        "<a href=\"/dev_hdd0/home/00000001\"><label title=\"Startup\"><img src='/dev_hdd0/tmp/wm_icons/time.png' border=0 style='position:relative;top:8px;'></label> 01:23:45</a>" +
        "</font><H1><a href=\"/pad.html\"><img src='/dev_hdd0/tmp/wm_icons/power.png' style='position:relative;top:8px;'> 12d 03:04:05 • 1,234 ON • 1,230 OFF (4)</a></H1>" +
        "<hr><font size=\"3\"><a href=\"/play.ps3\">/dev_bdvd</a> -> " +
        "<a class=\"f\" href=\"/dev_hdd0\">/dev_hdd0</a>/<a class=\"f\" href=\"/dev_hdd0/PS3ISO\">PS3ISO</a>/" +
        "<a href=\"/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5+%5BBCES00569%5D.iso\">Gran Turismo 5 [BCES00569].iso</a></font>" +
        "<hr><h2><input type=button onclick=\"\$\$('ht').style.display='block';window.stop();\" value='&#x25BC;'> " +
        "<a class=\"s\" href=\"/setup.ps3\">NAND FW: 4.91 CEX Cobra 8.5<br><span id='ht' style='display:none;'>" +
        "MAC Addr : 00:11:22:33:44:55 - 192.168.1.10 LAN</span></h2></a></b>" +
        footer("[ADMIN]")

    /** Em jogo, fan manual 40%, sem admin-combo (sem tag). */
    private val manualInGame = head +
        " [<a href=\"/shutdown.ps3\">Shutdown</a>] [<a href=\"/restart.ps3\">Restart</a>]" +
        "<hr><span style=\"position:relative;top:-20px;\"><H2><a href=\"https://a0.ww.np.dl.playstation.net/tpl/np/BCES00569/BCES00569-ver.xml\" target=\"_blank\">BCES00569</a>" +
        " <a href=\"https://www.google.com/search?q=Gran Turismo 5\">Gran Turismo 5 02.11</a> &nbsp; " +
        "<a href=\"/dev_hdd0/game/BCES00569\"><img src=\"/dev_hdd0/game/BCES00569/ICON0.PNG\" height=\"60\" border=0 style=\"position:relative;top:20px;\"></a> " +
        "<a href=\"/gameplugin.ps3mapi?proc=0x1010200\"><small>pid=01010200</small></a></H2></span>" +
        "<hr><font size=\"42px\"><b><a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 70°C <small>[FAN: 40% Manual]</small><br>RSX: 65°C</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?dn\">CPU: 158°F <br>RSX: 149°F</a><hr>" +
        "<a class=\"s\" href=\"/games.ps3\">MEM: 98765 KB </a><br><a href=\"/dev_hdd0\">HDD:  512 MB free</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?mode\">FAN SPEED:  41% (0x69)</a><br>" +
        "<input type=\"range\" value=\"40\" min=\"25\" max=\"80\" style=\"width:600px\" onchange=\"self.location='/cpursx.ps3?fan='+this.value\"><hr>" +
        "<label title=\"Play\">&#9737;</label> 00:10:00<br>" +
        "<a href=\"/dev_hdd0/home/00000001\"><label title=\"Startup\"><img src='/dev_hdd0/tmp/wm_icons/time.png' border=0></label> 1d 02:00:00</a>" +
        "</font><H1><a href=\"/pad.html\"><img src='/dev_hdd0/tmp/wm_icons/power.png' style='position:relative;top:8px;'> 30d 00:00:01 • 10 ON • 9 OFF (1)</a></H1>" +
        footer("")

    /** XMB, SYSCON, modo USER (admin ativado nas configurações mas inativo). */
    private val sysconUser = head +
        "<hr><font size=\"42px\"><b><a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 55°C <small>[Fan control: SYSCON]</small><br>RSX: 50°C</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?dn\">CPU: 131°F <br>RSX: 122°F</a><hr>" +
        "<a class=\"s\" href=\"/games.ps3\">MEM: 150,000 KB (XMB)</a><br><a href=\"/dev_hdd0\">HDD:  1.0 GB free</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?mode\">FAN SPEED:  20% (0x33)</a><br><hr>" +
        footer("[USER]")

    private val auto2 = head +
        "<hr><font size=\"42px\"><b><a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 60°C (AUTO)<br>RSX: 55°C</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?dn\">CPU: 140°F (AUTO)<br>RSX: 131°F</a><hr>" +
        "<a class=\"s\" href=\"/cpursx.ps3?mode\">FAN SPEED:  50% (0x7F)</a><br><hr>" + footer("")

    private val ps2Mode = head +
        "<hr><font size=\"42px\"><b><a class=\"s\" href=\"/cpursx.ps3?up\">CPU: 66°C  (PS2 Mode: 60%)<br>RSX: 61°C</a><hr>" + footer("")

    @Test
    fun dynamicFanXmbWithMountedIso() {
        val s = StatusParser.parseStatus(dynamicXmbBdvd)
        assertEquals(62, s.cpuTempC)
        assertEquals(58, s.rsxTempC)
        assertEquals(143, s.cpuTempF)
        assertEquals(136, s.rsxTempF)
        assertEquals(FanMode.DYNAMIC, s.fanMode)
        assertEquals(68, s.dynamicMaxTempC)
        assertEquals(35, s.fanSpeedPercent)
        assertEquals("0x59", s.fanHex)
        assertEquals(123456L, s.freeRamKb)
        assertTrue(s.isXmb)
        assertEquals("123.4 GB free", s.freeHddText)
        assertEquals(listOf("USB000: 10.5 GB free"), s.usbDrives)
        assertEquals("01:23:45", s.uptime)
        assertEquals("12d 03:04:05 • 1,234 ON • 1,230 OFF (4)", s.totalRuntime)
        assertNull(s.playTime)
        assertEquals("4.91 CEX Cobra 8.5", s.firmware)
        assertEquals("1.47.50e MOD", s.webmanVersion)
        assertTrue(s.isAdmin)

        assertNotNull(s.mountedGame)
        val g = s.mountedGame!!
        assertFalse(g.isRunning)
        assertEquals("/dev_hdd0/PS3ISO/Gran Turismo 5 [BCES00569].iso", g.path)
        assertEquals("Gran Turismo 5", g.title)
        assertEquals("BCES00569", g.titleId)
    }

    @Test
    fun manualFanInGame() {
        val s = StatusParser.parseStatus(manualInGame)
        assertEquals(70, s.cpuTempC)
        assertEquals(65, s.rsxTempC)
        assertEquals(158, s.cpuTempF)
        assertEquals(FanMode.MANUAL, s.fanMode)
        assertEquals(40, s.manualFanPercent)
        assertNull(s.dynamicMaxTempC)
        assertEquals(41, s.fanSpeedPercent)
        assertEquals("0x69", s.fanHex)
        assertEquals(98765L, s.freeRamKb)
        assertFalse(s.isXmb)
        assertEquals("512 MB free", s.freeHddText)
        assertTrue(s.usbDrives.isEmpty())
        assertEquals("00:10:00", s.playTime)
        assertEquals("1d 02:00:00", s.uptime)
        assertEquals("30d 00:00:01 • 10 ON • 9 OFF (1)", s.totalRuntime)
        assertNull(s.firmware)
        assertTrue(s.isAdmin)

        val g = s.mountedGame!!
        assertTrue(g.isRunning)
        assertEquals("BCES00569", g.titleId)
        assertEquals("Gran Turismo 5", g.title)
        assertEquals("/dev_hdd0/game/BCES00569", g.path)
        assertEquals("/dev_hdd0/game/BCES00569/ICON0.PNG", g.iconPath)
    }

    @Test
    fun sysconUserMode() {
        val s = StatusParser.parseStatus(sysconUser)
        assertEquals(FanMode.SYSCON, s.fanMode)
        assertEquals(55, s.cpuTempC)
        assertEquals(20, s.fanSpeedPercent)
        assertEquals("0x33", s.fanHex)
        assertEquals(150000L, s.freeRamKb)
        assertFalse(s.isAdmin)
        assertNull(s.mountedGame)
        assertEquals("1.0 GB free", s.freeHddText)
    }

    @Test
    fun auto2AndPs2Modes() {
        assertEquals(FanMode.AUTO2, StatusParser.parseStatus(auto2).fanMode)
        assertEquals(50, StatusParser.parseStatus(auto2).fanSpeedPercent)
        val ps2 = StatusParser.parseStatus(ps2Mode)
        assertEquals(FanMode.PS2, ps2.fanMode)
        assertEquals(66, ps2.cpuTempC)
        assertEquals(61, ps2.rsxTempC)
    }

    @Test
    fun quickTempsFromCpursxPs3() {
        val body = " <!DOCTYPE html><html><meta http-equiv=\"refresh\" content=\"15;URL=/cpursx_ps3\">" +
            "<body bgcolor=\"#101010\" text=\"#c0c0c0\"><font face=\"Courier New\">" +
            "<a href=\"/cpursx.ps3\" target=\"_parent\" style=\"text-decoration:none;\"><font color=\"#fff\">CPU: 62°C | RSX: 58°C</a></font></body></html>"
        assertEquals(62 to 58, StatusParser.parseQuickTemps(body))
        assertNull(StatusParser.parseQuickTemps("<html>router login</html>"))
    }

    @Test
    fun displayNameStripsExtensions() {
        assertEquals("God of War", StatusParser.displayNameFromFile("God of War.BIN.ENC"))
        assertEquals("Crash", StatusParser.displayNameFromFile("Crash.iso.0"))
        assertEquals("Jogo", StatusParser.displayNameFromFile("Jogo.ntfs[PS3ISO]"))
    }

    @Test
    fun parsesEditionFullLiteAndUnknown() {
        val fullHtml = head + footer("[Full] [ADMIN]")
        val liteHtml = head + "<hr color=\"blue\"/>webMAN 1.47.50e MOD - Simple Web Server (NTFS) [Lite] [USER]<p>"
        val genericHtml = head + footer("[ADMIN]")
        val ps3mapiHtml = head + footer("[PS3MAPI] [ADMIN]")
        val ambiguousHtml = head + footer("[Full] [Lite] [ADMIN]")

        assertEquals(WebmanEdition.FULL, StatusParser.parseStatus(fullHtml).webmanEdition)
        assertEquals(WebmanEdition.LITE, StatusParser.parseStatus(liteHtml).webmanEdition)
        assertEquals(WebmanEdition.UNKNOWN, StatusParser.parseStatus(genericHtml).webmanEdition)
        assertEquals(WebmanEdition.UNKNOWN, StatusParser.parseStatus(ps3mapiHtml).webmanEdition)
        assertEquals(WebmanEdition.UNKNOWN, StatusParser.parseStatus(ambiguousHtml).webmanEdition)
        assertEquals(WebmanEdition.UNKNOWN, StatusParser.parseEdition("<html>sem rodape</html>"))
    }

    @Test
    fun parsesRuntimeBreakdownAndStorageMetrics() {
        val status = StatusParser.parseStatus(dynamicXmbBdvd)
        val breakdown = status.runtimeBreakdown!!
        assertEquals("12d 03:04:05", breakdown.totalDuration)
        assertEquals(1234, breakdown.powerOnCount)
        assertEquals(1230, breakdown.powerOffCount)
        assertEquals(4, breakdown.unexpectedShutdownCount)

        val rootHtml = """
            <tr><td><a class="d" href="/dev_hdd0">dev_hdd0</a></td>
            <td><div class='bf'><div class='bu' style='width:73%'></div><div>
            <a href="/mount.ps3/dev_hdd0" title="123.4 GB livre (132,499,742,720 bytes) / 465.7 GB (500,107,862,016 bytes)">&nbsp;123.4 GB&nbsp;</a>
            </div></div></td></tr>
        """.trimIndent()
        assertEquals(132_499_742_720L to 500_107_862_016L, StatusParser.parseRootStorage(rootHtml))

        val liteRootHtml = """<tr><td><a href="/dev_hdd0">dev_hdd0</a></td><td><a href="/mount.ps3/dev_hdd0">&lt;dir&gt;</a></td></tr>"""
        assertNull(StatusParser.parseRootStorage(liteRootHtml))

        assertEquals(
            132_499_742_720L to 500_107_862_016L,
            StatusParser.parsePs3MapiHddInfo("""{"response": [132499742720,500107862016,1024,0]}"""),
        )
        assertEquals(104_857_600L, StatusParser.parsePs3MapiUsedBytes("""{"response": "104857600"}"""))
        assertNull(StatusParser.parsePs3MapiUsedBytes("""{"code": 400, "status": "Error"}"""))
    }

    @Test
    fun parsesRsxClocksActiveTaskSyscallsAndAnchoredBdvd() {
        val html = """
            <!DOCTYPE html><html><body>
            <a class="s" href="/cpursx.ps3?mode">CPU: 60°C | RSX: 58°C (AUTO)</a>
            <h1>Syscalls disabled</h1>
            Copying /dev_hdd0/PS3ISO/Backup.iso
            <a href="/gpuclock.ps3">GPU: 600 Mhz</a> | <a href="/memclock.ps3">VRAM: 750/775 Mhz</a>
            <a href="/dev_hdd0/dev_bdvd_extra">fake</a>
            webMAN 1.47.50 MOD - Simple Web Server [Full] [ADMIN]
            </body></html>
        """.trimIndent()
        val parsed = StatusParser.parseStatus(html)
        assertEquals(600, parsed.rsxCoreClockMhz)
        assertEquals(750, parsed.rsxVramClockMhz)
        assertEquals(775, parsed.rsxVramClock2Mhz)
        assertTrue(parsed.overclockSupported)
        assertTrue(parsed.syscallsRemoved)
        assertEquals("Copying", parsed.activeTask?.kind)
        assertNull("Sibling path containing dev_bdvd must NOT count as mounted /dev_bdvd!", parsed.mountedGame)
    }
}
