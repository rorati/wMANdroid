package com.webman.android.data.parser

import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.model.GameItem
import com.webman.android.model.GamePlatform
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Parsers das 3 fontes de biblioteca do webMAN MOD, em ordem de preferência:
 * 1. `slist.bin`  (`include/scan/games_slaunch.h`) – binário estruturado, exige admin.
 * 2. `gamelist.js` (`include/scan/games_html.h`, modo mobile) – `slides = [{...},...];`.
 * 3. `games.html` / `/index.ps3` (`div.gc`) – fallback universal.
 */
object GamesParser {

    /**
     * Struct `_slaunch` (packed, 524 bytes):
     * ```
     * [0]       u8   type      1=PS1 2=PS2 3=PS3 4=PSP 5=VID 6=ROM
     * [1..10]   char id[10]    Title ID (C-string)
     * [11]      u8   path_pos  offset do mount URL em name[]
     * [12..13]  u16  icon_pos  offset do ícone em name[]  (BIG-ENDIAN, PowerPC)
     * [14..15]  u16  padd
     * [16..523] char name[508] "título\0/mount_ps3<path>\0<icon>\0"
     * ```
     */
    const val SLIST_ENTRY_SIZE = 524
    private const val NAME_OFFSET = 16
    private const val NAME_SIZE = 508

    // Regexes compatíveis com o ICU do Android: todo `{ } [ ]` literal é escapado.
    private val TITLE_ID_SUFFIX = Regex("""\s*\[([A-Z0-9]{4}[-_]?\d{5}|[A-Z0-9_]{9})\]\s*$""")
    private val SLIDE = Regex(
        """\{img:"([^"]*)",width:\d+,height:\d+,desc:"([^"]*)",url:"([^"]*)"\}""",
    )

    /** Todas as regexes do parser (usado no teste de compatibilidade com ICU). */
    internal val allPatterns: List<Regex> get() = listOf(TITLE_ID_SUFFIX, SLIDE)

    fun parseSlistBin(bytes: ByteArray): List<GameItem> {
        if (bytes.size < SLIST_ENTRY_SIZE) return emptyList()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val items = LinkedHashMap<String, GameItem>()
        val count = bytes.size / SLIST_ENTRY_SIZE
        for (i in 0 until count) {
            val base = i * SLIST_ENTRY_SIZE
            val type = bytes[base].toInt() and 0xFF
            val titleId = cString(bytes, base + 1, 10)
            val pathPos = bytes[base + 11].toInt() and 0xFF
            val iconPos = buffer.getShort(base + 12).toInt() and 0xFFFF

            val nameBase = base + NAME_OFFSET
            val title = cString(bytes, nameBase, NAME_SIZE)
            val rawPath = if (pathPos in 1 until NAME_SIZE) cString(bytes, nameBase + pathPos, NAME_SIZE - pathPos) else ""
            val icon = if (iconPos in 1 until NAME_SIZE) cString(bytes, nameBase + iconPos, NAME_SIZE - iconPos) else ""
            if (title.isBlank() || rawPath.isBlank()) continue

            val encodedPath = WebmanEndpoints.stripMountPrefix(rawPath)
            val mountUrl = WebmanEndpoints.MOUNT_PREFIX + encodedPath
            val decodedPath = WebmanUrlCodec.decode(encodedPath)
            val item = GameItem(
                id = mountUrl,
                title = title.trim(),
                titleId = titleId.trim(),
                platform = GamePlatform.fromSlistType(type, decodedPath),
                mountUrl = mountUrl,
                path = decodedPath,
                iconPath = if (icon.isBlank()) "" else WebmanUrlCodec.encodeRawPath(icon),
            )
            items.putIfAbsent(item.id, item)
        }
        return items.values.toList()
    }

    /** `slides = [{img:"...",width:260,height:300,desc:"Título",url:"/dev_hdd0/PS3ISO/x.iso"},...];` */
    fun parseGamelistJs(js: String): List<GameItem> {
        val items = LinkedHashMap<String, GameItem>()
        for (m in SLIDE.findAll(js)) {
            val img = m.groupValues[1]
            val (title, titleId) = splitTitleId(Parser.unescapeEntities(m.groupValues[2], false))
            val url = m.groupValues[3]
            if (url.isBlank()) continue
            val encodedPath = WebmanEndpoints.stripMountPrefix(url)
            val mountUrl = WebmanEndpoints.MOUNT_PREFIX + encodedPath
            val path = WebmanUrlCodec.decode(encodedPath)
            val item = GameItem(
                id = mountUrl,
                title = title.ifBlank { StatusParser.displayNameFromFile(path.substringAfterLast('/')) },
                titleId = titleId,
                platform = platformForPath(path),
                mountUrl = mountUrl,
                path = path,
                iconPath = WebmanUrlCodec.sanitizeEncodedPath(img),
            )
            items.putIfAbsent(item.id, item)
        }
        return items.values.toList()
    }

    /**
     * `<div class="gc"><div class="ic"><a href="/mount.ps3<path>"><img id="imN" src="<icon>" ... class="gi"></a></div>
     *  <div class="gn"><a href="<path>">Título [BLES01234]</a></div></div>`
     */
    fun parseGamesHtml(html: String): List<GameItem> {
        val doc = Jsoup.parse(html)
        val items = LinkedHashMap<String, GameItem>()
        for (gc in doc.select("div.gc")) {
            val link = gc.selectFirst("div.ic a[href]") ?: gc.selectFirst("a[href]") ?: continue
            val href = link.attr("href")
            if (href.isBlank()) continue
            val encodedPath = WebmanEndpoints.stripMountPrefix(href)
            val mountUrl = WebmanEndpoints.MOUNT_PREFIX + encodedPath
            val path = WebmanUrlCodec.decode(encodedPath)
            val icon = link.selectFirst("img")?.attr("src").orEmpty()
            val rawTitle = gc.selectFirst("div.gn a")?.text()?.trim().orEmpty()
            val (title, titleId) = splitTitleId(rawTitle)
            val item = GameItem(
                id = mountUrl,
                title = title.ifBlank { StatusParser.displayNameFromFile(path.substringAfterLast('/')) },
                titleId = titleId,
                platform = platformForPath(path),
                mountUrl = mountUrl,
                path = path,
                iconPath = WebmanUrlCodec.sanitizeEncodedPath(icon),
            )
            items.putIfAbsent(item.id, item)
        }
        return items.values.toList()
    }

    /** Infere a plataforma pela pasta padrão do webMAN (`paths[]` em games_html.h) ou cache NTFS. */
    fun platformForPath(path: String): GamePlatform {
        val p = path.uppercase()
        fun has(folder: String) = p.contains("/$folder/") || p.contains(".NTFS[$folder]")
        return when {
            has("PS3ISO") || has("GAMES") || has("GAMEZ") || has("GAMEI") -> GamePlatform.PS3
            has("PS2ISO") -> GamePlatform.PS2
            has("PSXISO") || has("PSXGAMES") -> GamePlatform.PS1
            has("PSPISO") -> GamePlatform.PSP
            has("BDISO") -> GamePlatform.BLURAY
            has("DVDISO") -> GamePlatform.DVD
            has("BDFILE") || p.contains("/VIDEO/") -> GamePlatform.VIDEO
            has("ROMS") -> GamePlatform.ROM
            p.contains("/ISO/") -> GamePlatform.PSP
            else -> GamePlatform.PS3
        }
    }

    /** `"Jogo [BLES01234]"` → (`"Jogo"`, `"BLES01234"`). */
    private fun splitTitleId(raw: String): Pair<String, String> {
        val m = TITLE_ID_SUFFIX.find(raw) ?: return raw.trim() to ""
        return raw.substring(0, m.range.first).trim() to m.groupValues[1]
    }

    private fun cString(bytes: ByteArray, offset: Int, maxLen: Int): String {
        val end = (offset + maxLen).coerceAtMost(bytes.size)
        var i = offset
        while (i < end && bytes[i] != 0.toByte()) i++
        return String(bytes, offset, i - offset, Charsets.UTF_8)
    }
}
