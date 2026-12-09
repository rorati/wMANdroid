package com.webman.android.model

import com.webman.android.ui.i18n.AppLocale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SystemMetricsTest {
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
    fun computesStoragePercentageFromRealDataAndHandlesMissingTotals() {
        val fullStatus = SystemStatus(
            hddFreeBytes = 250_000_000_000L,
            hddTotalBytes = 1_000_000_000_000L,
            freeHddText = "232.8 GB free",
        )
        val summary = SystemMetrics.computeStorageUsage(fullStatus)
        assertEquals(750_000_000_000L, summary.usedBytes)
        assertEquals(250_000_000_000L, summary.freeBytes)
        assertEquals(1_000_000_000_000L, summary.totalBytes)
        assertEquals(75, summary.usedPercent)
        assertEquals(0.75f, summary.progressFraction!!, 0.001f)

        val partialStatus = SystemStatus(freeHddText = "120.5 GB free")
        val partialSummary = SystemMetrics.computeStorageUsage(partialStatus)
        assertNull(partialSummary.usedPercent)
        assertNull(partialSummary.progressFraction)
        assertEquals("120.5 GB free", partialSummary.freeFallbackText)
        assertTrue(partialSummary.hasAnyInfo)

        val invalidTotals = SystemStatus(hddFreeBytes = 600L, hddTotalBytes = 500L)
        assertNull(SystemMetrics.computeStorageUsage(invalidTotals).usedPercent)
    }

    @Test
    fun computesMemoryPercentageAndHandlesMissingTotal() {
        val withTotal = SystemStatus(freeRamKb = 50_000L, usedRamKb = 150_000L, totalRamKb = 200_000L)
        val mem = SystemMetrics.computeMemoryUsage(withTotal)
        assertEquals(75, mem.usedPercent)
        assertEquals(0.75f, mem.progressFraction!!, 0.001f)
        assertEquals(150_000L, mem.usedKb)

        val withoutTotal = SystemStatus(freeRamKb = 98_304L)
        val partialMem = SystemMetrics.computeMemoryUsage(withoutTotal)
        assertEquals(55, partialMem.usedPercent)
        assertEquals(218_112L, partialMem.totalKb)
        assertEquals(98_304L, partialMem.freeKb)
        assertTrue(partialMem.hasAnyInfo)

        val missingMem = SystemMetrics.computeMemoryUsage(SystemStatus())
        assertNull(missingMem.usedPercent)
        assertNull(missingMem.progressFraction)
    }

    @Test
    fun formatsDurationAndCountsInPortuguese() {
        assertEquals("1 h 23 min 45 s", SystemMetrics.formatDurationPtBr("01:23:45"))
        assertEquals("10 min", SystemMetrics.formatDurationPtBr("00:10:00"))
        assertEquals("1 dia, 2 h", SystemMetrics.formatDurationPtBr("1d 02:00:00"))
        assertEquals("12 dias, 3 h 4 min 5 s", SystemMetrics.formatDurationPtBr("12d 03:04:05"))
        assertEquals("1.234", SystemMetrics.formatCountPtBr(1234))
        assertNull(SystemMetrics.formatDurationPtBr("  "))
    }

    @Test
    fun formatsCompactDurationForRuntimeCard() {
        assertEquals("266d 13h", SystemMetrics.formatDurationCompact("266d 13:58:24"))
        assertEquals("1d", SystemMetrics.formatDurationCompact("1d 00:05:00"))
        assertEquals("1h 23m", SystemMetrics.formatDurationCompact("01:23:45"))
        assertEquals("10m 6s", SystemMetrics.formatDurationCompact("00:10:06"))
        assertEquals("45s", SystemMetrics.formatDurationCompact("00:00:45"))
        assertNull(SystemMetrics.formatDurationCompact("  "))
    }

    @Test
    fun groupsGamesByServerFoldersWithoutTrademarks() {
        val games = listOf(
            GameItem("1", "GT5", "BCES00569", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/Corrida/GT5.iso", "/dev_hdd0/PS3ISO/Corrida/GT5.iso"),
            GameItem("2", "Wipeout", "BCES00664", GamePlatform.PS3, "/mount.ps3/dev_hdd0/PS3ISO/Corrida/Wipeout.iso", "/dev_hdd0/PS3ISO/Corrida/Wipeout.iso"),
            GameItem("3", "GoW2", "SCES54206", GamePlatform.PS2, "/mount.ps3/dev_usb000/PS2ISO/GoW2.iso", "/dev_usb000/PS2ISO/GoW2.iso"),
            GameItem("4", "Mario", "", GamePlatform.ROM, "/mount.ps3/dev_hdd0/ROMS/snes/Mario.zip", "/dev_hdd0/ROMS/snes/Mario.zip"),
            GameItem("5", "ISO NTFS", "", GamePlatform.PS2, "/mount.ps3/dev_hdd0/tmp/wmtmp/Jogo.ntfs[PS2ISO]", "/dev_hdd0/tmp/wmtmp/Jogo.ntfs[PS2ISO]"),
        )

        val groups = SystemMetrics.groupGamesByFolder(games)
        assertEquals(4, groups.size)
        assertEquals("Armazenamento interno / Console / Corrida", groups[0].displayTitle)
        assertEquals(2, groups[0].games.size)
        assertEquals("USB 000 / Clássico 2", groups[1].displayTitle)
        assertEquals("Armazenamento interno / ROMs / snes", groups[2].displayTitle)
        assertEquals("Dispositivo NTFS / Clássico 2", groups[3].displayTitle)

        val forbidden = Regex("""PlayStation|DualShock|Sony|\bPS3\b|\bPS2\b|\bPS1\b|\bPSP\b""", RegexOption.IGNORE_CASE)
        groups.forEach { group ->
            assertFalse("Pasta expôs marca registrada: ${group.displayTitle}", forbidden.containsMatchIn(group.displayTitle))
        }
    }
}
