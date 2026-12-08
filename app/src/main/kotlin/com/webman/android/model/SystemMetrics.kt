package com.webman.android.model

import com.webman.android.ui.i18n.AppLocale
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private fun activeLocale(): Locale = AppLocale.resolveLocale()

/** Resumo de uso de armazenamento interno calculado a partir de dados reais do console. */
data class StorageUsageSummary(
    val usedBytes: Long?,
    val freeBytes: Long?,
    val totalBytes: Long?,
    val usedPercent: Int?,
    val progressFraction: Float?,
    val freeFallbackText: String?,
) {
    val hasAnyInfo: Boolean
        get() = freeBytes != null || !freeFallbackText.isNullOrBlank() || totalBytes != null
}

/** Resumo de uso de memória RAM calculado a partir de dados reais do console. */
data class MemoryUsageSummary(
    val usedKb: Long?,
    val freeKb: Long?,
    val totalKb: Long?,
    val usedPercent: Int?,
    val progressFraction: Float?,
) {
    val hasAnyInfo: Boolean
        get() = freeKb != null || totalKb != null
}

object SystemMetrics {

    private val DURATION_REGEX = Regex("""^(?:(\d+)d\s+)?(\d{1,2}):(\d{2}):(\d{2})$""")
    private val NTFS_TAG_REGEX = Regex("""\.ntfs\[([^\]]+)\]""", RegexOption.IGNORE_CASE)
    private val USB_ROOT_REGEX = Regex("""^dev_usb(\d+)$""", RegexOption.IGNORE_CASE)
    private val NET_ROOT_REGEX = Regex("""^net(\d+)$""", RegexOption.IGNORE_CASE)

    /** Todas as regexes deste módulo (validadas por `RegexIcuCompatibilityTest`). */
    internal val allPatterns: List<Regex>
        get() = listOf(DURATION_REGEX, NTFS_TAG_REGEX, USB_ROOT_REGEX, NET_ROOT_REGEX)

    fun computeStorageUsage(status: SystemStatus?): StorageUsageSummary {
        val freeBytes = status?.hddFreeBytes?.takeIf { it >= 0L }
        val totalBytes = status?.hddTotalBytes?.takeIf { it > 0L }
        val fallback = status?.freeHddText?.takeIf { it.isNotBlank() }

        if (totalBytes != null && freeBytes != null && freeBytes <= totalBytes) {
            val usedBytes = totalBytes - freeBytes
            val fraction = (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
            val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
            return StorageUsageSummary(
                usedBytes = usedBytes,
                freeBytes = freeBytes,
                totalBytes = totalBytes,
                usedPercent = percent,
                progressFraction = fraction,
                freeFallbackText = fallback,
            )
        }

        return StorageUsageSummary(
            usedBytes = null,
            freeBytes = freeBytes,
            totalBytes = null,
            usedPercent = null,
            progressFraction = null,
            freeFallbackText = fallback,
        )
    }

    fun computeMemoryUsage(status: SystemStatus?): MemoryUsageSummary {
        val freeKb = status?.freeRamKb?.takeIf { it >= 0L }
        val usedKb = status?.usedRamKb?.takeIf { it >= 0L }
        val totalKb = status?.totalRamKb?.takeIf { it > 0L }

        if (totalKb != null && usedKb != null && usedKb <= totalKb) {
            val fraction = (usedKb.toDouble() / totalKb.toDouble()).toFloat().coerceIn(0f, 1f)
            val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
            return MemoryUsageSummary(
                usedKb = usedKb,
                freeKb = freeKb ?: (totalKb - usedKb),
                totalKb = totalKb,
                usedPercent = percent,
                progressFraction = fraction,
            )
        }

        if (freeKb != null) {
            val inferredTotalKb = if (freeKb <= 218_112L) 218_112L else 262_144L
            val estimatedUsedKb = (inferredTotalKb - freeKb).coerceAtLeast(0L)
            val fraction = (estimatedUsedKb.toDouble() / inferredTotalKb.toDouble()).toFloat().coerceIn(0f, 1f)
            val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
            return MemoryUsageSummary(
                usedKb = estimatedUsedKb,
                freeKb = freeKb,
                totalKb = inferredTotalKb,
                usedPercent = percent,
                progressFraction = fraction,
            )
        }

        return MemoryUsageSummary(
            usedKb = null,
            freeKb = null,
            totalKb = null,
            usedPercent = null,
            progressFraction = null,
        )
    }

    fun formatStorageBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        val locale = activeLocale()
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(locale, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(locale, "%.1f MB", safe / (1024.0 * 1024.0))
            safe < 1024L * 1024L * 1024L * 1024L -> String.format(locale, "%.1f GB", safe / (1024.0 * 1024.0 * 1024.0))
            else -> String.format(locale, "%.2f TB", safe / (1024.0 * 1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatMemoryKb(kb: Long): String {
        val safe = kb.coerceAtLeast(0L)
        return if (safe >= 1024L) {
            String.format(activeLocale(), "%.1f MB", safe / 1024.0)
        } else {
            "$safe KB"
        }
    }

    fun formatDurationPtBr(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = DURATION_REGEX.matchEntire(trimmed) ?: return trimmed
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val minutes = match.groupValues[3].toIntOrNull() ?: 0
        val seconds = match.groupValues[4].toIntOrNull() ?: 0

        val timeParts = buildList {
            if (hours > 0) add("$hours h")
            if (minutes > 0) add("$minutes min")
            if (seconds > 0) add("$seconds s")
        }

        if (days > 0) {
            val dayLabel = if (days == 1) {
                AppLocale.tr("1 dia", "1 day")
            } else {
                AppLocale.tr("${formatCountPtBr(days)} dias", "${formatCountPtBr(days)} days")
            }
            return if (timeParts.isEmpty()) dayLabel else "$dayLabel, ${timeParts.joinToString(" ")}"
        }
        return if (timeParts.isEmpty()) "0 s" else timeParts.joinToString(" ")
    }

    fun formatDurationCompact(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = DURATION_REGEX.matchEntire(trimmed) ?: return trimmed
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val minutes = match.groupValues[3].toIntOrNull() ?: 0
        val seconds = match.groupValues[4].toIntOrNull() ?: 0

        return when {
            days > 0 -> if (hours > 0) "${formatCountPtBr(days)}d ${hours}h" else "${formatCountPtBr(days)}d"
            hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
            minutes > 0 -> if (seconds > 0) "${minutes}m ${seconds}s" else "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun formatCountPtBr(value: Int): String =
        NumberFormat.getIntegerInstance(activeLocale()).format(value)

    fun editionLabel(edition: WebmanEdition?): String = when (edition) {
        WebmanEdition.FULL -> "Full"
        WebmanEdition.LITE -> "Lite"
        WebmanEdition.UNKNOWN, null -> AppLocale.tr("Edição não identificada", "Edition unknown")
    }

    /**
     * Agrupa os jogos usando o diretório real fornecido em [GameItem.path].
     * Os rótulos usam apenas nomes seguros sem marcas registradas.
     */
    fun groupGamesByFolder(games: List<GameItem>): List<LibraryFolderGroup> {
        if (games.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<GameItem>>()
        val titles = LinkedHashMap<String, String>()

        for (game in games) {
            val (key, title) = folderKeyAndTitle(game.path)
            grouped.getOrPut(key) { mutableListOf() }.add(game)
            titles.putIfAbsent(key, title)
        }

        return grouped.entries.map { (key, list) ->
            LibraryFolderGroup(
                folderKey = key,
                displayTitle = titles.getValue(key),
                games = list,
            )
        }
    }

    private fun folderKeyAndTitle(rawPath: String): Pair<String, String> {
        val clean = rawPath.trim().trimEnd('/')
        if (clean.isEmpty()) {
            return "__empty__" to AppLocale.tr("Sem pasta informada", "No folder specified")
        }

        val ntfsMatch = NTFS_TAG_REGEX.find(clean)
        if (ntfsMatch != null) {
            val tag = ntfsMatch.groupValues[1].uppercase(Locale.ROOT)
            return "ntfs:$tag" to AppLocale.tr(
                "Dispositivo NTFS / ${mapFolderSegment(tag)}",
                "NTFS Drive / ${mapFolderSegment(tag)}",
            )
        }

        val parentDir = clean.substringBeforeLast('/', missingDelimiterValue = "")
        if (parentDir.isEmpty()) {
            return "/" to AppLocale.tr("Raiz do dispositivo", "Device root")
        }

        val segments = parentDir.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) {
            return "/" to AppLocale.tr("Raiz do dispositivo", "Device root")
        }

        val readableSegments = segments.mapIndexed { index, segment ->
            if (index == 0) mapRootSegment(segment) else mapFolderSegment(segment)
        }
        return parentDir to readableSegments.joinToString(" / ")
    }

    private fun mapRootSegment(segment: String): String {
        val lower = segment.lowercase(Locale.ROOT)
        USB_ROOT_REGEX.matchEntire(lower)?.let { m ->
            return "USB ${m.groupValues[1]}"
        }
        NET_ROOT_REGEX.matchEntire(lower)?.let { m ->
            return AppLocale.tr("Rede (net${m.groupValues[1]})", "Network (net${m.groupValues[1]})")
        }
        return when (lower) {
            "dev_hdd0" -> AppLocale.tr("Armazenamento interno", "Internal storage")
            "dev_bdvd" -> AppLocale.tr("Unidade de disco", "Optical drive")
            else -> segment
        }
    }

    private fun mapFolderSegment(segment: String): String = when (segment.uppercase(Locale.ROOT)) {
        "PS3ISO", "PS3" -> "Console"
        "GAMES", "GAMEZ", "GAMEI" -> AppLocale.tr("Jogos em pasta", "Folder games")
        "GAME" -> AppLocale.tr("Jogos instalados", "Installed games")
        "PS2ISO", "PS2" -> AppLocale.tr("Clássico 2", "Classic 2")
        "PSXISO", "PSXGAMES", "PSX", "PS1" -> AppLocale.tr("Clássico 1", "Classic 1")
        "PSPISO", "ISO", "PSP" -> AppLocale.tr("Portátil", "Handheld")
        "BDISO", "DVDISO", "BDFILE", "VIDEO" -> AppLocale.tr("Vídeos", "Videos")
        "ROMS" -> "ROMs"
        else -> segment
    }

    /** Formata caminhos do console para exibição segura sem marcas registradas. */
    fun formatSafeDisplayPath(rawPath: String): String {
        val clean = rawPath.trim()
        if (clean.isEmpty()) return ""
        val segments = clean.trim('/').split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return "/"
        return segments.mapIndexed { index, segment ->
            if (index == 0) mapRootSegment(segment) else mapFolderSegment(segment)
        }.joinToString(" / ")
    }
}
