package com.webman.android.data.parser

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.model.FileEntry
import com.webman.android.model.HexViewResult
import com.webman.android.model.PackageFileItem
import com.webman.android.model.PackageSource
import com.webman.android.model.StorageRoot
import com.webman.android.model.StorageRootType
import com.webman.android.ui.i18n.AppLocale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Parser das páginas do gerenciador de arquivos (`/` e `/<dir>`) e respostas de `/stat.ps3`.
 *
 * Lida com as peculiaridades reais de `webMAN-MOD/include/cmd/file_manager.h`:
 * - `<table id="files">` com células `</td>` omitidas e duplicidade `</a>` em `PARAM.SFO`;
 * - Links relativos resolvidos contra `<base href>` ou caminho atual;
 * - Tamanho exato em `title="... (123,456 bytes)"` ou `title="123 B"`;
 * - Barra de espaço livre na raiz com tab literal `<\t/div>` em `<div class='bf'>`.
 */
object FileManagerParser {

    private val BYTES_IN_TITLE = Regex("""([\d.,'\s\u00A0]+)\s*(?:bytes|b)\b""", RegexOption.IGNORE_CASE)
    private val SIMPLE_BYTES_SIZE = Regex("""^([\d.,]+)\s*(B|KB|MB|GB|TB)\b""", RegexOption.IGNORE_CASE)
    private val HUMAN_SIZE_REGEX = Regex("""^([\d.,]+)\s*(B|KB|MB|GB|TB)$""", RegexOption.IGNORE_CASE)
    private val USB_INDEX = Regex("""^/dev_usb(\d+)$""", RegexOption.IGNORE_CASE)
    private val NET_INDEX = Regex("""^/net(\d+)$""", RegexOption.IGNORE_CASE)
    private val STAT_EXTRACT = Regex("""Size:\s*([^<\n]+)|Total:\s*([^<\n]+)""", RegexOption.IGNORE_CASE)
    private val MOUNTABLE_EXT = Regex("""\.(iso|bin|img|mdf|cue|ccd|chd|cso|zso|pbp|bin\.enc)(\.\d+)?$""", RegexOption.IGNORE_CASE)
    private val RECURSIVE_JSON_ENTRY = Regex("""\{"path"\s*:\s*"([^"]+)"\s*,\s*"size"\s*:\s*(\d+)\}""")
    private val HEX_OFFSET_REGEX = Regex("""offset=([0-9A-Fa-f]+)""", RegexOption.IGNORE_CASE)

    internal val allPatterns: List<Regex>
        get() = listOf(BYTES_IN_TITLE, SIMPLE_BYTES_SIZE, HUMAN_SIZE_REGEX, USB_INDEX, NET_INDEX, STAT_EXTRACT, MOUNTABLE_EXT, RECURSIVE_JSON_ENTRY, HEX_OFFSET_REGEX)

    private val DATE_FORMAT: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd-MMM-yyyy HH:mm", Locale.US)
    }

    /** Lista as origens reais na raiz (`/`) do webMAN MOD. */
    fun parseRoots(html: String): List<StorageRoot> {
        if (html.isBlank()) return emptyList()
        val sanitized = html.replace("<\t/div>", "</div>").replace("\t/div>", "</div>")
        val doc = Jsoup.parse(sanitized)
        val roots = LinkedHashMap<String, StorageRoot>()

        val anchors = doc.select("table#files a[href], a.d[href]")
        for (a in anchors) {
            val href = a.attr("href").trim()
            if (!href.startsWith("/")) continue
            val cleanPath = WebmanUrlCodec.decode(WebmanEndpoints.stripMountPrefix(href)).trimEnd('/')
            if (cleanPath.isEmpty() || cleanPath.count { it == '/' } != 1) continue
            val lower = cleanPath.lowercase(Locale.ROOT)
            if (lower == "/" || !isKnownRootPath(lower)) continue

            val type = rootTypeForPath(lower)
            val label = rootLabelForPath(cleanPath, type)
            val writable = isWritablePath(lower)
            val freeText = extractFreeSpaceNearRow(a)

            roots.putIfAbsent(
                cleanPath,
                StorageRoot(
                    label = label,
                    path = cleanPath,
                    type = type,
                    freeText = freeText,
                    isWritable = writable,
                ),
            )
        }
        return roots.values.toList()
    }

    /** Lista pastas e arquivos de uma pasta aberta do gerenciador de arquivos. */
    fun parseDirectory(html: String, currentPath: String): List<FileEntry> {
        if (html.isBlank()) return emptyList()
        val sanitized = html.replace("<\t/div>", "</div>")
        val doc = Jsoup.parse(sanitized)
        val rawBaseHref = doc.selectFirst("base[href]")?.attr("href")
        val baseDir = if (!rawBaseHref.isNullOrBlank()) {
            normalizeEncodedDir(rawBaseHref)
        } else {
            normalizeRawPath(currentPath)
        }
        val entries = LinkedHashMap<String, FileEntry>()
        val writableRoot = isWritablePath(currentPath)

        val rows = doc.select("table#files tr")
        for (row in rows) {
            val cells = row.select("td")
            val nameCell = cells.firstOrNull() ?: continue
            val anchor = nameCell.selectFirst("a[href]") ?: continue
            val rawHref = anchor.attr("href").trim()
            if (rawHref.isBlank() || rawHref == "../" || rawHref == "..") continue
            val linkText = anchor.text().trim()
            if (linkText == ".." || linkText == ".") continue

            val isDirectory = anchor.hasClass("d") ||
                row.selectFirst("a.d") != null ||
                cells.getOrNull(1)?.text()?.contains("<dir>", ignoreCase = true) == true

            val resolvedPath = resolveChildPath(baseDir, rawHref, linkText) ?: continue
            if (resolvedPath == "/" || resolvedPath.trimEnd('/') == baseDir.trimEnd('/')) continue

            val sizeCell = cells.getOrNull(1)
            val titleEl = sizeCell?.selectFirst("a[title], label[title]")
            val sizeAnchor = sizeCell?.selectFirst("a")
            val rawTitle = titleEl?.attr("title").orEmpty()
            val rawSizeText = sizeAnchor?.text()?.trim()?.takeUnless {
                it.equals("<dir>", ignoreCase = true) || it.isBlank()
            } ?: sizeCell?.text()?.trim()?.takeUnless {
                it.equals("<dir>", ignoreCase = true) || it.isBlank()
            }
            val sizeBytes = if (isDirectory) null else parseBytesSize(rawTitle, rawSizeText)

            val dateText = cells.getOrNull(2)?.text()?.trim()?.takeIf { it.isNotBlank() }
            val modifiedEpoch = dateText?.let { runCatching { DATE_FORMAT.get()?.parse(it)?.time }.getOrNull() }

            val name = linkText.ifBlank { resolvedPath.substringAfterLast('/') }
            val cleanEntryPath = resolvedPath.trimEnd('/').ifEmpty { "/" }

            entries.putIfAbsent(
                cleanEntryPath,
                FileEntry(
                    name = name,
                    path = cleanEntryPath,
                    isDirectory = isDirectory,
                    sizeBytes = sizeBytes,
                    sizeText = if (isDirectory) null else rawSizeText ?: sizeBytes?.let(::formatCompactBytes),
                    modifiedDate = dateText,
                    modifiedEpochMs = modifiedEpoch,
                    isMountable = isMountableItem(cleanEntryPath, isDirectory),
                    isWritableRoot = writableRoot,
                ),
            )
        }
        return entries.values.toList()
    }

    /** Analisa saída JSON de busca recursiva `/ps3mapi.ps3/<dir>///^<query>*`. */
    fun parseRecursiveSearchJson(raw: String): List<FileEntry> {
        if (raw.isBlank()) return emptyList()
        val entries = LinkedHashMap<String, FileEntry>()
        for (m in RECURSIVE_JSON_ENTRY.findAll(raw)) {
            val cleanPath = normalizeRawPath(m.groupValues[1])
            val size = m.groupValues[2].toLongOrNull() ?: 0L
            val isDir = size == 0L && !cleanPath.substringAfterLast('/').contains('.')
            val name = cleanPath.substringAfterLast('/').ifBlank { cleanPath }
            entries.putIfAbsent(
                cleanPath,
                FileEntry(
                    name = name,
                    path = cleanPath,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) null else size,
                    sizeText = if (isDir) null else formatCompactBytes(size),
                    isMountable = isMountableItem(cleanPath, isDir),
                    isWritableRoot = isWritablePath(cleanPath),
                ),
            )
        }
        return entries.values.toList()
    }

    /** Extrai dump hexadecimal e offsets de navegação de `/hexview.ps3`. */
    fun parseHexViewPage(html: String, path: String, offsetHex: String): HexViewResult {
        if (html.isBlank()) return HexViewResult(path = path, offsetHex = offsetHex, dumpText = "")
        val doc = Jsoup.parse(html)
        doc.select("script, style, nav").remove()
        val preText = doc.selectFirst("pre, textarea")?.wholeText()
            ?: Parser.unescapeEntities(doc.body()?.wholeText().orEmpty(), false)
        val cleanDump = preText.lineSequence()
            .map { it.trimEnd() }
            .filter { it.isNotBlank() && !it.contains("Simple Web Server", ignoreCase = true) }
            .joinToString("\n")
        var prevOff: String? = null
        var nextOff: String? = null
        val curLong = offsetHex.trim().removePrefix("0x").removePrefix("0X").toLongOrNull(16)
        for (a in doc.select("a[href*=hexview.ps3]")) {
            val off = HEX_OFFSET_REGEX.find(a.attr("href"))?.groupValues?.get(1) ?: continue
            val offLong = off.toLongOrNull(16)
            val txt = a.text().trim()
            when {
                txt.contains("<<") || txt.contains("<") || (curLong != null && offLong != null && offLong < curLong) ->
                    prevOff = off
                txt.contains(">>") || txt.contains(">") || (curLong != null && offLong != null && offLong > curLong) ->
                    nextOff = off
            }
        }
        return HexViewResult(
            path = path,
            offsetHex = offsetHex.removePrefix("0x").removePrefix("0X").ifBlank { "0" },
            dumpText = cleanDump,
            nextOffsetHex = nextOff,
            prevOffsetHex = prevOff,
        )
    }

    /** Filtra apenas `.pkg` da listagem HTML e anota a origem exibida no Gerenciador de pacotes. */
    fun parsePkgEntries(
        html: String,
        directoryPath: String,
        source: PackageSource,
        originLabel: String,
    ): List<PackageFileItem> = parseInstallableEntries(
        html = html,
        directoryPath = directoryPath,
        source = source,
        originLabel = originLabel,
        extensions = setOf(".pkg"),
    )

    /** Filtra arquivos instaláveis (`.pkg`, `.p3t`) da listagem HTML. */
    fun parseInstallableEntries(
        html: String,
        directoryPath: String,
        source: PackageSource,
        originLabel: String,
        extensions: Set<String> = setOf(".pkg"),
    ): List<PackageFileItem> = parseDirectory(html, directoryPath)
        .filter { entry ->
            !entry.isDirectory && extensions.any { ext -> entry.name.endsWith(ext, ignoreCase = true) }
        }
        .map { entry ->
            PackageFileItem(
                name = entry.name,
                path = entry.path,
                sizeBytes = entry.sizeBytes,
                sizeText = entry.sizeText,
                source = source,
                originLabel = originLabel,
            )
        }

    /** Extrai resumo retornado por `/stat.ps3<path>`. */
    fun parseStatResult(html: String): String {
        val text = Jsoup.parse(html).text().trim()
        STAT_EXTRACT.find(text)?.let { match ->
            val candidate = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }
            if (!candidate.isNullOrBlank()) return candidate.trim()
        }
        return text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.contains("B") || it.contains("file", ignoreCase = true) || it.contains("arq", ignoreCase = true) }
            ?: "Tamanho consultado no console."
    }

    fun isWritablePath(path: String): Boolean {
        val lower = path.lowercase(Locale.ROOT).trimStart('/')
        val root = "/" + lower.substringBefore('/')
        return root == "/dev_hdd0" ||
            root.startsWith("/dev_usb") ||
            root.startsWith("/dev_ntfs") ||
            root == "/dev_blind" ||
            root == "/dev_sd" ||
            root == "/dev_ms" ||
            root == "/dev_cf"
    }

    fun isMountableItem(path: String, isDirectory: Boolean): Boolean {
        val upper = path.uppercase(Locale.ROOT)
        if (!isDirectory) {
            return MOUNTABLE_EXT.containsMatchIn(upper) || upper.contains(".NTFS[")
        }
        return upper.contains("/GAMES/") ||
            upper.contains("/GAMEZ/") ||
            upper.contains("/PS3ISO/") ||
            upper.contains("/PS2ISO/") ||
            upper.contains("/PSXISO/") ||
            upper.contains("/PSXGAMES/") ||
            upper.contains("/PSPISO/") ||
            upper.contains("/BDISO/") ||
            upper.contains("/DVDISO/") ||
            upper.contains("/ROMS/")
    }

    private fun extractFreeSpaceNearRow(anchor: Element): String? {
        val row = anchor.closest("tr") ?: return null
        val cells = row.select("td")
        val second = cells.getOrNull(1) ?: return null
        val link = second.selectFirst("a")
        val title = link?.attr("title")?.trim()
        val text = link?.text()?.replace('\u00A0', ' ')?.trim() ?: second.text().replace('\u00A0', ' ').trim()
        val cleanedText = text.takeUnless {
            it.isBlank() ||
                it.equals("<dir>", ignoreCase = true) ||
                it.equals("<Play>", ignoreCase = true) ||
                it.equals("<BDV>", ignoreCase = true) ||
                it.equals("<DVD>", ignoreCase = true)
        }
        return when {
            !cleanedText.isNullOrBlank() -> cleanedText
            !title.isNullOrBlank() -> title
            else -> null
        }
    }

    private fun resolveChildPath(baseDir: String, rawHref: String, linkText: String): String? {
        val trimmedHref = rawHref.trim()
        if (trimmedHref.isEmpty() || trimmedHref.startsWith("http://") || trimmedHref.startsWith("https://")) return null
        val noPrefix = if (trimmedHref.startsWith("/")) {
            WebmanEndpoints.stripMountPrefix(trimmedHref)
        } else {
            trimmedHref
        }
        val href = noPrefix.substringBefore('?').trim()
        if (href.isEmpty()) return null
        val decoded = WebmanUrlCodec.decode(href)
        val combined = if (decoded.startsWith("/")) {
            decoded
        } else {
            val cleanBase = baseDir.trimEnd('/')
            if (cleanBase.isEmpty()) "/$decoded" else "$cleanBase/$decoded"
        }
        val finalPath = if (combined.endsWith("/") && linkText.isNotBlank() && !combined.trimEnd('/').endsWith(linkText)) {
            combined.trimEnd('/') + "/" + linkText
        } else {
            combined
        }
        var collapsed = finalPath
        while (collapsed.contains("//")) collapsed = collapsed.replace("//", "/")
        return collapsed
    }

    private fun parseBytesSize(titleAttr: String, displaySize: String?): Long? {
        BYTES_IN_TITLE.find(titleAttr)?.let { m ->
            val digits = m.groupValues[1].filter { it.isDigit() }
            digits.toLongOrNull()?.let { return it }
        }
        val candidate = displaySize ?: titleAttr
        val m = SIMPLE_BYTES_SIZE.find(candidate.trim()) ?: HUMAN_SIZE_REGEX.find(candidate.trim()) ?: return null
        val num = parseLocaleDecimal(m.groupValues[1]) ?: return null
        val mult = when (m.groupValues[2].uppercase(Locale.ROOT)) {
            "B" -> 1.0
            "KB" -> 1024.0
            "MB" -> 1024.0 * 1024.0
            "GB" -> 1024.0 * 1024.0 * 1024.0
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            else -> 1.0
        }
        return (num * mult).toLong()
    }

    private fun parseLocaleDecimal(raw: String): Double? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        // Ex.: "1,234" (milhar US do webMAN) vs "12,5" (decimal pt-BR)
        if (clean.contains('.')) {
            return clean.replace(",", "").toDoubleOrNull()
        }
        val commaCount = clean.count { it == ',' }
        if (commaCount > 1) {
            return clean.replace(",", "").toDoubleOrNull()
        }
        if (commaCount == 1) {
            val afterComma = clean.substringAfter(',')
            return if (afterComma.length == 3 && afterComma.all { it.isDigit() }) {
                clean.replace(",", "").toDoubleOrNull()
            } else {
                clean.replace(',', '.').toDoubleOrNull()
            }
        }
        return clean.toDoubleOrNull()
    }

    private fun formatCompactBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    private fun normalizeEncodedDir(path: String): String {
        val clean = WebmanUrlCodec.decode(path).trim().trimEnd('/')
        return if (clean.isEmpty()) "/" else if (clean.startsWith("/")) clean else "/$clean"
    }

    private fun normalizeRawPath(path: String): String {
        val clean = path.trim().trimEnd('/')
        return if (clean.isEmpty()) "/" else if (clean.startsWith("/")) clean else "/$clean"
    }

    private fun isKnownRootPath(lower: String): Boolean =
        lower == "/dev_hdd0" ||
            lower.startsWith("/dev_usb") ||
            lower.startsWith("/dev_ntfs") ||
            lower.startsWith("/net") ||
            lower == "/dev_bdvd" ||
            lower == "/dev_blind" ||
            lower == "/dev_sd" ||
            lower == "/dev_ms" ||
            lower == "/dev_cf" ||
            lower == "/dev_flash"

    private fun rootTypeForPath(lower: String): StorageRootType = when {
        lower == "/dev_hdd0" -> StorageRootType.INTERNAL
        lower.startsWith("/dev_usb") || lower.startsWith("/dev_ntfs") || lower == "/dev_sd" || lower == "/dev_ms" || lower == "/dev_cf" -> StorageRootType.USB
        lower.startsWith("/net") -> StorageRootType.NETWORK
        lower == "/dev_bdvd" -> StorageRootType.DISC
        else -> StorageRootType.SYSTEM
    }

    private fun rootLabelForPath(path: String, type: StorageRootType): String {
        USB_INDEX.matchEntire(path)?.let { return "USB ${it.groupValues[1]}" }
        NET_INDEX.matchEntire(path)?.let {
            return AppLocale.tr("Rede ${it.groupValues[1]}", "Network ${it.groupValues[1]}")
        }
        return when {
            path.equals("/dev_hdd0", ignoreCase = true) -> AppLocale.tr("Armazenamento interno", "Internal storage")
            path.equals("/dev_bdvd", ignoreCase = true) -> AppLocale.tr("Unidade de disco", "Disc drive")
            path.equals("/dev_blind", ignoreCase = true) -> AppLocale.tr("Área do sistema (dev_blind)", "System area (dev_blind)")
            type == StorageRootType.USB -> path.removePrefix("/")
            else -> path.removePrefix("/")
        }
    }
}
