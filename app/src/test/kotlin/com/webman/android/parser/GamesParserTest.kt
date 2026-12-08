package com.webman.android.parser

import com.webman.android.data.parser.GamesParser
import com.webman.android.model.GamePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GamesParserTest {

    /** Monta um registro `_slaunch` (524 bytes, packed, Big-Endian) como `add_slaunch_entry()`. */
    private fun slaunch(type: Int, id: String, title: String, path: String, icon: String): ByteArray {
        val buf = ByteBuffer.allocate(GamesParser.SLIST_ENTRY_SIZE).order(ByteOrder.BIG_ENDIAN)
        val titleBytes = title.toByteArray(Charsets.UTF_8)
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        val iconBytes = icon.toByteArray(Charsets.UTF_8)
        val pathPos = titleBytes.size + 1
        val iconPos = pathPos + pathBytes.size + 1

        buf.put(0, type.toByte())
        id.toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> buf.put(1 + i, b) }
        buf.put(11, pathPos.toByte())
        buf.putShort(12, iconPos.toShort())
        titleBytes.forEachIndexed { i, b -> buf.put(16 + i, b) }
        pathBytes.forEachIndexed { i, b -> buf.put(16 + pathPos + i, b) }
        iconBytes.forEachIndexed { i, b -> buf.put(16 + iconPos + i, b) }
        return buf.array()
    }

    @Test
    fun parsesSlistBinBigEndian() {
        // Caminho longo → icon_pos > 255, só funciona lendo u16 em Big-Endian.
        val longFolder = "/dev_usb000/PS3ISO/" + "A".repeat(250)
        val bytes = slaunch(3, "BCES00569", "Gran Turismo 5", "/mount_ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso",
            "/dev_hdd0/tmp/wmtmp/Gran Turismo 5.jpg") +
            slaunch(2, "SCUS97399", "God of War", "/mount.ps3/dev_hdd0/PS2ISO/God+of+War.BIN.ENC",
                "/dev_hdd0/tmp/wm_icons/icon_wm_ps2.png") +
            slaunch(3, "BLUS30001", "Long", "/mount_ps3$longFolder/Long.iso", "/dev_usb000/PS3ISO/Long.PNG") +
            slaunch(1, "SLUS00001", "Crash", "/mount_ps3/dev_hdd0/PSXISO/Crash.bin", "") +
            slaunch(4, "", "Patapon", "/mount_ps3/dev_hdd0/PSPISO/Patapon.iso", "") +
            slaunch(5, "", "Filme", "/mount_ps3/dev_hdd0/BDISO/Filme.iso", "") +
            slaunch(6, "", "Mario", "/mount_ps3/dev_hdd0/ROMS/snes/Mario.zip", "") +
            ByteArray(GamesParser.SLIST_ENTRY_SIZE) // registro vazio é ignorado

        val games = GamesParser.parseSlistBin(bytes)
        assertEquals(7, games.size)

        val gt = games[0]
        assertEquals("Gran Turismo 5", gt.title)
        assertEquals("BCES00569", gt.titleId)
        assertEquals(GamePlatform.PS3, gt.platform)
        assertEquals("/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", gt.mountUrl)
        assertEquals("/dev_hdd0/PS3ISO/Gran Turismo 5.iso", gt.path)
        assertEquals("/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg", gt.iconPath)
        assertEquals(gt.mountUrl, gt.id)

        assertEquals(GamePlatform.PS2, games[1].platform)
        assertEquals("/mount.ps3/dev_hdd0/PS2ISO/God+of+War.BIN.ENC", games[1].mountUrl)

        val long = games[2]
        assertTrue(long.path.length > 200)
        assertEquals("/dev_usb000/PS3ISO/Long.PNG", long.iconPath)

        assertEquals(GamePlatform.PS1, games[3].platform)
        assertEquals("", games[3].iconPath)
        assertEquals(GamePlatform.PSP, games[4].platform)
        assertEquals(GamePlatform.BLURAY, games[5].platform)
        assertEquals(GamePlatform.ROM, games[6].platform)
    }

    @Test
    fun emptyOrTruncatedSlistReturnsEmpty() {
        assertTrue(GamesParser.parseSlistBin(ByteArray(0)).isEmpty())
        assertTrue(GamesParser.parseSlistBin(ByteArray(100)).isEmpty())
    }

    @Test
    fun parsesGamelistJs() {
        val js = "slides = [" +
            "{img:\"/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg\",width:260,height:300,desc:\"Gran Turismo 5 [BCES00569]\",url:\"/dev_hdd0/PS3ISO/Gran+Turismo+5.iso\"}," +
            "{img:\"/dev_hdd0/game/BLES00001/ICON0.PNG\",width:320,height:176,desc:\"Demon's Souls\",url:\"/dev_hdd0/GAMES/BLES00001\"}," +
            "{img:\"/dev_hdd0/tmp/wm_icons/icon_wm_psx.png\",width:280,height:280,desc:\"Crash\",url:\"/net0/PSXISO/Crash.bin\"}," +
            "{img:\"/x.png\",width:260,height:300,desc:\"Jogo NTFS\",url:\"/dev_hdd0/tmp/wmtmp/Jogo.ntfs[PS2ISO]\"}," +
            "];"
        val games = GamesParser.parseGamelistJs(js)
        assertEquals(4, games.size)
        assertEquals("Gran Turismo 5", games[0].title)
        assertEquals("BCES00569", games[0].titleId)
        assertEquals("/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", games[0].mountUrl)
        assertEquals("/dev_hdd0/PS3ISO/Gran Turismo 5.iso", games[0].path)
        assertEquals(GamePlatform.PS3, games[0].platform)
        assertEquals("/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg", games[0].iconPath)
        assertEquals(GamePlatform.PS3, games[1].platform)
        assertEquals(GamePlatform.PS1, games[2].platform)
        assertEquals("/mount.ps3/net0/PSXISO/Crash.bin", games[2].mountUrl)
        assertEquals(GamePlatform.PS2, games[3].platform)
    }

    @Test
    fun parsesGamesHtml() {
        val html = "<div id=\"wmsg\"><H1>. . .</H1></div><a href=\"javascript:_find();\"> &nbsp; Games: 2 &#x1F50D;</a></font><HR><span style=\"white-space:normal;\">" +
            "<div class=\"gc\"><div class=\"ic\"><a href=\"/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso\">" +
            "<img id=\"im0\" src=\"/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg\" onerror=\"this.src='/dev_hdd0/tmp/wm_icons/icon_wm_ps3.png';\" class=\"gi\"></a></div>" +
            "<div class=\"gn\"><a href=\"/dev_hdd0/PS3ISO/Gran+Turismo+5.iso\">Gran Turismo 5 [BCES00569]</a></div></div>" +
            "<div class=\"gc\"><div class=\"ic\"><a href=\"/mount.ps3/dev_usb000/PSPISO/Patapon.iso\">" +
            "<img id=\"im1\" src=\"/dev_hdd0/tmp/wm_icons/icon_wm_psp.png\" class=\"gi\"></a></div>" +
            "<div class=\"gn\"><a href=\"/dev_usb000/PSPISO/Patapon.iso\">Patapon &amp; Cia</a></div></div>"
        val games = GamesParser.parseGamesHtml(html)
        assertEquals(2, games.size)
        assertEquals("Gran Turismo 5", games[0].title)
        assertEquals("BCES00569", games[0].titleId)
        assertEquals("/mount.ps3/dev_hdd0/PS3ISO/Gran+Turismo+5.iso", games[0].mountUrl)
        assertEquals("/dev_hdd0/tmp/wmtmp/Gran%20Turismo%205.jpg", games[0].iconPath)
        assertEquals("Patapon & Cia", games[1].title)
        assertEquals(GamePlatform.PSP, games[1].platform)
    }

    @Test
    fun platformInference() {
        assertEquals(GamePlatform.PS3, GamesParser.platformForPath("/dev_hdd0/GAMES/BLES00001"))
        assertEquals(GamePlatform.PS3, GamesParser.platformForPath("/dev_hdd0/PS3ISO/x.iso"))
        assertEquals(GamePlatform.PS2, GamesParser.platformForPath("/dev_usb000/PS2ISO/x.iso"))
        assertEquals(GamePlatform.PS1, GamesParser.platformForPath("/dev_hdd0/PSXGAMES/x.bin"))
        assertEquals(GamePlatform.PSP, GamesParser.platformForPath("/dev_hdd0/ISO/x.iso"))
        assertEquals(GamePlatform.BLURAY, GamesParser.platformForPath("/dev_hdd0/BDISO/x.iso"))
        assertEquals(GamePlatform.DVD, GamesParser.platformForPath("/dev_hdd0/DVDISO/x.iso"))
        assertEquals(GamePlatform.VIDEO, GamesParser.platformForPath("/dev_hdd0/video/x.mkv"))
        assertEquals(GamePlatform.ROM, GamesParser.platformForPath("/dev_hdd0/ROMS/nes/x.zip"))
    }
}
