package com.webman.android.parser

import com.webman.android.data.parser.FileManagerParser
import com.webman.android.model.AppLanguage
import com.webman.android.model.PackageSource
import com.webman.android.model.StorageRootType
import com.webman.android.ui.i18n.AppLocale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FileManagerParserTest {
    private var previousLanguage = AppLanguage.SYSTEM

    @Before
    fun setPortugueseLanguage() {
        previousLanguage = AppLocale.currentLanguage
        AppLocale.currentLanguage = AppLanguage.PT_BR
    }

    @After
    fun restoreLanguage() {
        AppLocale.currentLanguage = previousLanguage
    }

    @Test
    fun parsesRootsWithTabDivAndDetectsWritableFlags() {
        val rootHtml = """
            <html><body bgcolor="#101010"><table id="files">
            <tr><td><a class="d" href="/dev_hdd0">dev_hdd0</a></td><td><div class='bf'><div class='bu' style='width:73%'><	/div><div><a href="/mount.ps3/dev_hdd0" title="120.0 GB livre (128,849,018,880 bytes) / 465.7 GB">120.0 GB</a></div></div></td></tr>
            <tr><td><a class="d" href="/dev_usb000">dev_usb000</a></td><td><a href="/mount.ps3/dev_usb000">28.4 GB</a></td></tr>
            <tr><td><a class="d" href="/net0">net0</a></td><td><a href="/mount.ps3/net0/.">&lt;dir&gt;</a></td></tr>
            <tr><td><a class="d" href="/dev_bdvd">dev_bdvd</a></td><td><a href="/mount.ps3/dev_bdvd">&lt;dir&gt;</a></td></tr>
            </table></body></html>
        """.trimIndent()

        val roots = FileManagerParser.parseRoots(rootHtml)
        assertEquals(4, roots.size)
        assertEquals(StorageRootType.INTERNAL, roots[0].type)
        assertEquals("Armazenamento interno", roots[0].label)
        assertTrue(roots[0].isWritable)
        assertEquals(StorageRootType.USB, roots[1].type)
        assertTrue(roots[1].isWritable)
        assertEquals(StorageRootType.NETWORK, roots[2].type)
        assertFalse(roots[2].isWritable)
        assertEquals(StorageRootType.DISC, roots[3].type)
        assertFalse(roots[3].isWritable)
    }

    @Test
    fun parsesDirectoryEntriesIncludingParamSfoPkgSizesAndMountable() {
        val html = """
            <html><head><base href="http://192.168.1.7/dev_hdd0/packages/"></head><body>
            <table id="files">
            <tr><td><a class="d" href="/dev_hdd0">..</a></td><td>&lt;dir&gt;</td><td>01-Jan-2026 12:00</td></tr>
            <tr><td><a class="w" href="/dev_hdd0/packages/Saves">Saves</a></td><td>&lt;dir&gt;</td><td>05-Feb-2026 09:30</td></tr>
            <tr><td><a class="f" href="/dev_hdd0/packages/Meu+App.pkg">Meu App.pkg</a></td><td><a title="6,291,456 bytes">6.0 MB</a></td><td>10-Mar-2026 18:15</td></tr>
            <tr><td><a class="f" href="/dev_hdd0/packages/Jogo.iso">Jogo.iso</a></td><td><a title="1048576 bytes">1.0 MB</a></td><td>10-Mar-2026 18:20</td></tr>
            <tr><td><a href="/sfo.ps3/dev_hdd0/packages/PARAM.SFO"></a><a href="/dev_hdd0/packages/PARAM.SFO">PARAM.SFO</a></td><td><a title="512 bytes">512 B</a></td><td>10-Mar-2026 18:21</td></tr>
            </table></body></html>
        """.trimIndent()

        val entries = FileManagerParser.parseDirectory(html, "/dev_hdd0/packages")
        assertEquals(4, entries.size)
        assertTrue(entries[0].isDirectory)
        assertEquals("Saves", entries[0].name)

        val pkg = entries[1]
        assertFalse(pkg.isDirectory)
        assertEquals(6_291_456L, pkg.sizeBytes)
        assertFalse(pkg.isMountable)

        val iso = entries[2]
        assertTrue(iso.isMountable)

        val pkgsOnly = FileManagerParser.parsePkgEntries(html, "/dev_hdd0/packages", PackageSource.SYSTEM_STORAGE, "Armazenamento do sistema")
        assertEquals(1, pkgsOnly.size)
        assertEquals("Meu App.pkg", pkgsOnly[0].name)
        assertEquals(6_291_456L, pkgsOnly[0].sizeBytes)
        assertEquals("Armazenamento do sistema", pkgsOnly[0].originLabel)
    }

    @Test
    fun parsesStatResultAndMountablePaths() {
        assertEquals("1.45 GB (12 files)", FileManagerParser.parseStatResult("<pre>Size: 1.45 GB (12 files)</pre>"))
        assertTrue(FileManagerParser.isMountableItem("/dev_hdd0/PS3ISO/Test", isDirectory = true))
        assertFalse(FileManagerParser.isMountableItem("/dev_hdd0/packages", isDirectory = true))
        assertTrue(FileManagerParser.isWritablePath("/dev_usb000/packages"))
        assertFalse(FileManagerParser.isWritablePath("/net0/PS3ISO"))
    }

    @Test
    fun parsesRecursiveSearchJsonAndThemeEntries() {
        val json = """{"files":[{"path":"/dev_hdd0/PS3ISO/Test Game.iso","size":2048},{"path":"/dev_hdd0/theme/Custom.p3t","size":1024}]}"""
        val hits = FileManagerParser.parseRecursiveSearchJson(json)
        assertEquals(2, hits.size)
        assertEquals("Test Game.iso", hits[0].name)
        assertTrue(hits[0].isMountable)
        assertEquals(2048L, hits[0].sizeBytes)

        val dirHtml = """<table id="files"><tr><td><a class="f" href="/dev_hdd0/theme/Aero.p3t">Aero.p3t</a></td><td><a title="512,000 bytes">500 KB</a></td></tr></table>"""
        val themes = FileManagerParser.parseInstallableEntries(
            dirHtml,
            "/dev_hdd0/theme",
            PackageSource.THEMES,
            "Temas internos",
            extensions = setOf(".p3t"),
        )
        assertEquals(1, themes.size)
        assertEquals("Aero.p3t", themes[0].name)
        assertEquals(512_000L, themes[0].sizeBytes)
    }
}
