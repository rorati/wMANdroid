package com.webman.android.network

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanUrlCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class WebmanEndpointsTest {

    @Test
    fun statusAndPing() {
        assertEquals("/cpursx_ps3", WebmanEndpoints.PING)
        assertEquals("/cpursx.ps3", WebmanEndpoints.STATUS)
    }

    @Test
    fun fanCommands() {
        assertEquals("/cpursx.ps3?fan=0", WebmanEndpoints.fanSyscon())
        assertEquals("/cpursx.ps3?fan=2", WebmanEndpoints.fanAuto2())
        assertEquals("/cpursx.ps3?mode=dynamic", WebmanEndpoints.fanModeDynamic())
        assertEquals("/cpursx.ps3?mode=manual", WebmanEndpoints.fanModeManual())
        assertEquals("/cpursx.ps3?fan=45", WebmanEndpoints.fanManual(45))
        assertEquals("/cpursx.ps3?fan=20", WebmanEndpoints.fanManual(2)) // nunca vira SYSCON/AUTO2
        assertEquals("/cpursx.ps3?fan=95", WebmanEndpoints.fanManual(150))
        assertEquals("/cpursx.ps3?max=70", WebmanEndpoints.fanMaxTemp(70))
        assertEquals("/cpursx.ps3?max=40", WebmanEndpoints.fanMaxTemp(10))
        assertEquals("/cpursx.ps3?max=85", WebmanEndpoints.fanMaxTemp(99))
        assertEquals("/cpursx.ps3?up", WebmanEndpoints.fanStep(true))
        assertEquals("/cpursx.ps3?dn", WebmanEndpoints.fanStep(false))
    }

    @Test
    fun mountCommands() {
        val url = "/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso"
        assertEquals("/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", WebmanEndpoints.stripMountPrefix(url))
        assertEquals("/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", WebmanEndpoints.stripMountPrefix("/mount_ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso"))
        assertEquals(url, WebmanEndpoints.mount(url))
        assertEquals(url, WebmanEndpoints.mount("/dev_hdd0/PS3ISO/Gran+Turismo+5.iso"))
        assertEquals("/play.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", WebmanEndpoints.mountAndPlay(url))
        assertEquals("/mount_ps3/net0/PS3ISO/x.iso", WebmanEndpoints.mountAndPlay("/mount.ps3/net0/PS3ISO/x.iso"))
        assertEquals("/mount.ps3/dev_hdd0/GAMES/My%20Game", WebmanEndpoints.mount("/dev_hdd0/GAMES/My Game"))
        assertEquals("/mount.ps3/unmount", WebmanEndpoints.UNMOUNT)
        assertEquals("/eject.ps3", WebmanEndpoints.EJECT)
        assertEquals("/insert.ps3", WebmanEndpoints.INSERT)
        assertEquals("/play.ps3", WebmanEndpoints.PLAY)
    }

    @Test
    fun libraryPowerAndAdmin() {
        assertEquals("/refresh.ps3", WebmanEndpoints.refresh(false))
        assertEquals("/refresh.ps3?xmb", WebmanEndpoints.refresh(true))
        assertEquals("/dev_hdd0/tmp/wmtmp/slist.bin", WebmanEndpoints.SLIST_BIN)
        assertEquals("/dev_hdd0/xmlhost/game_plugin/gamelist.js", WebmanEndpoints.GAMELIST_JS)
        assertEquals("/dev_hdd0/tmp/wmtmp/games.html", WebmanEndpoints.GAMES_HTML_CACHE)
        assertEquals("/index.ps3?mobile", WebmanEndpoints.INDEX_MOBILE)
        assertEquals("/restart.ps3", WebmanEndpoints.restart())
        assertEquals("/restart.ps3?soft", WebmanEndpoints.restart(WebmanEndpoints.RestartMode.SOFT))
        assertEquals("/shutdown.ps3", WebmanEndpoints.shutdown())
        assertEquals("/shutdown.ps3?off", WebmanEndpoints.shutdown(powerOff = true))
        assertEquals("/admin.ps3?enable&pwd=a%2Bb%26c", WebmanEndpoints.adminEnable("a+b&c"))
    }

    @Test
    fun popupEncoding() {
        assertEquals("/popup.ps3?Ol%C3%A1%20PS3%20%2B%201", WebmanEndpoints.popup("Olá PS3 + 1"))
    }

    @Test
    fun codecMatchesWebmanUrldec() {
        assertEquals("Gran Turismo 5 [x].iso", WebmanUrlCodec.decode("Gran+Turismo+5+[x].iso"))
        assertEquals("Olá + 1", WebmanUrlCodec.decode("Ol%C3%A1%20%2B%201"))
        assertEquals("100%", WebmanUrlCodec.decode("100%"))
        assertEquals("/dev_hdd0/tmp/A%20B%2BC.jpg", WebmanUrlCodec.encodeRawPath("/dev_hdd0/tmp/A B+C.jpg"))
        assertEquals("/a/Jogo%C3%A9.png", WebmanUrlCodec.encodeRawPath("/a/Jogoé.png"))
    }

    @Test
    fun packageFileFunctionsAndPs3MapiEndpoints() {
        assertEquals("/install_ps3/dev_hdd0/packages/Meu%20App.pkg", WebmanEndpoints.installPkgPreserve("/dev_hdd0/packages/Meu App.pkg"))
        assertEquals("/install_ps3?url=http%3A%2F%2F192.168.1.5%3A8080%2Fpkg.pkg", WebmanEndpoints.installPkgFromUrl("http://192.168.1.5:8080/pkg.pkg"))
        assertEquals("/pad.ps3?L1|cross", WebmanEndpoints.vpad("L1|cross"))
        assertEquals("/buzzer.ps3mapi?snd=3", WebmanEndpoints.buzzer(3))
        assertEquals("/led.ps3mapi?color=2&mode=3", WebmanEndpoints.led(2, 3))
        assertEquals("/mappath.ps3mapi?src=%2Fdev_hdd0%2Fa&to=%2Fdev_usb000%2Fb", WebmanEndpoints.mapiMapPath("/dev_hdd0/a", "/dev_usb000/b"))
        assertEquals("/copy.ps3/dev_hdd0/a.bin&to=/dev_usb000/a.bin", WebmanEndpoints.copy("/dev_hdd0/a.bin", "/dev_usb000/a.bin", overwrite = false))
        assertEquals("/copy_ps3/dev_hdd0/a.bin&to=/dev_usb000/a.bin", WebmanEndpoints.copy("/dev_hdd0/a.bin", "/dev_usb000/a.bin", overwrite = true))
        assertEquals("/dozip.ps3/dev_hdd0/pasta&to=/dev_hdd0", WebmanEndpoints.doZip("/dev_hdd0/pasta", "/dev_hdd0/backup.zip"))
        assertEquals("/setup.ps3?hdd0=1&ic=0", WebmanEndpoints.setupSubmit("hdd0=1&ic=0"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun setupSubmitRejectsEmptyOrMissingIcQueryToProtectConfigReset() {
        WebmanEndpoints.setupSubmit("")
    }

    @Test
    fun extendedWave3EndpointsPreserveServerContracts() {
        assertEquals(
            "/mount.ps3/dev_hdd0/PS2ISO/game.iso?random=0&offline=1&emu=ps2_netemu.self&to=/app_home",
            WebmanEndpoints.mountWithOptions(
                "/mount.ps3/dev_hdd0/PS2ISO/game.iso",
                autoPlay = false,
                offline = true,
                ps2Emu = "ps2_netemu.self",
                toAppHome = true,
            ),
        )
        assertEquals(
            "/download.ps3?to=/dev_hdd0/packages&url=http://192.168.1.2/app.pkg",
            WebmanEndpoints.downloadTo("http://192.168.1.2/app.pkg", "/dev_hdd0/packages"),
        )
        assertEquals(
            "/ps3mapi.ps3/dev_hdd0///^test*",
            WebmanEndpoints.searchRecursiveJson("/dev_hdd0", "test"),
        )
        assertEquals("/gpuclock.ps3?600", WebmanEndpoints.setGpuClock(600))
        assertEquals("/memclock.ps3?750", WebmanEndpoints.setVramClock(750))
        assertEquals("/memclock2.ps3?775", WebmanEndpoints.setVramClock2(775))
        assertEquals("/popup.ps3*Aviso&snd=2", WebmanEndpoints.popupCustom("Aviso", icon = 3, sound = 2, bottomBar = true))
        assertEquals("/popup.ps3?Aviso&icon=3&snd=2", WebmanEndpoints.popupCustom("Aviso", icon = 3, sound = 2, bottomBar = false))
    }

    @Test(expected = IllegalArgumentException::class)
    fun downloadToRejectsUrlsOver240Chars() {
        WebmanEndpoints.downloadTo("https://example.com/" + "a".repeat(230), "/dev_hdd0/packages")
    }
}
