package com.webman.android.data.parser

import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.model.ConsoleBackgroundTask
import com.webman.android.model.FanMode
import com.webman.android.model.MountedGame
import com.webman.android.model.RuntimeBreakdown
import com.webman.android.model.SystemStatus
import com.webman.android.model.WebmanEdition
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/**
 * Parser da página `/cpursx.ps3` (função `cpu_rsx_stats()` em `include/cpursx.h`)
 * e do texto curto de `/cpursx_ps3` (`include/cmd/cpursx_tempc.h`).
 *
 * Usa regex sobre o HTML bruto porque o webMAN gera HTML malformado
 * (ex.: `</span></h2></a></b>`), o que confunde a árvore DOM do Jsoup.
 * Rótulos traduzíveis (ex.: "FAN SPEED:") são evitados; ancoramos em `href`s e literais fixos.
 */
object StatusParser {

    /** Grau tolerante: UTF-8 `°`, entidades, ou byte Latin-1 mal decodificado. */
    private const val DEG = """(?:°|&deg;|&#176;|Â°|\uFFFD)?"""

    private val TEMP_C = Regex("""CPU:\s*(-?\d+)\s*$DEG\s*C\s*(.*?)<br>\s*RSX:\s*(-?\d+)\s*$DEG\s*C""", RegexOption.DOT_MATCHES_ALL)
    private val TEMP_F = Regex("""CPU:\s*(-?\d+)\s*$DEG\s*F\s*(.*?)<br>\s*RSX:\s*(-?\d+)\s*$DEG\s*F""", RegexOption.DOT_MATCHES_ALL)
    private val TEMP_SHORT = Regex("""CPU:\s*(-?\d+)\s*$DEG\s*C.*?RSX:\s*(-?\d+)\s*$DEG\s*C""", RegexOption.DOT_MATCHES_ALL)

    private val FAN_LINK = Regex("""href="/cpursx\.ps3\?mode"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val FAN_SPEED = Regex("""(\d+)\s*%\s*\(0x([0-9A-Fa-f]+)\)""")
    private val FAN_SLIDER = Regex("""<input type="range" value="(\d+)"""")

    private val MODE_DYNAMIC = Regex("""MAX:\s*(\d+)""")
    private val MODE_MANUAL = Regex("""\[FAN:\s*(\d+)\s*%""")
    private val MODE_PS2 = Regex("""PS2 Mode""", RegexOption.IGNORE_CASE)

    private val MEM = Regex("""MEM:\s*([\d.,'\s\u00A0]+?)\s*KB(\s*\(XMB\))?""")
    private val HDD = Regex("""href="/dev_hdd0"[^>]*>\s*HDD:\s*([^<]+)</a>""")
    private val USB = Regex("""<a href="(/dev_[^"]+)">USB([^:<]*):\s*([^<]+)</a>""")

    private val INGAME = Regex(
        """tpl/np/([A-Z0-9_]{9})/[^"]*"[^>]*>[^<]*</a>\s*<a href=[^>]*>([^<]*)</a>.*?<a href="([^"]*)"><img src="([^"]*)"""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val BDVD = Regex(""">/dev_bdvd</a>\s*-(?:>|&gt;)\s*(.*?)</font>""", RegexOption.DOT_MATCHES_ALL)

    private val PLAY_TIME = Regex("""<label title="Play">[^<]*</label>\s*([^<]+)<br>""")
    private val UPTIME = Regex("""<label title="Startup">.*?</label>\s*([^<]+)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val RUNTIME = Regex("""power\.png'[^>]*>\s*([^<]+)</a>""")
    private val FIRMWARE = Regex("""href="/setup\.ps3">([^<]*)<br>""")
    private val VERSION_FOOTER = Regex("""webMAN\s+([^<>]*?)\s+-\s+Simple Web Server""")
    private val VERSION_HEADER = Regex("""<b>webMAN\s+([^<]+)<br>""")
    private val EDITION_FOOTER = Regex("""Simple Web Server([^<\n]+)""")
    private val EDITION_FULL_TAG = Regex("""\[Full\]""", RegexOption.IGNORE_CASE)
    private val EDITION_LITE_TAG = Regex("""\[Lite\]""", RegexOption.IGNORE_CASE)
    private val RUNTIME_DETAIL = Regex(
        """^(.+?)\s*•\s*([\d.,'\s\u00A0]+)\s*ON\s*•\s*([\d.,'\s\u00A0]+)\s*OFF(?:\s*\((\d+)\))?""",
        RegexOption.IGNORE_CASE,
    )
    private val ROOT_HDD_TITLE = Regex(
        """href="(?:/mount\.ps3)?/dev_hdd0"[^>]*\btitle="[^"]*?\(([\d.,'\s\u00A0]+)\s*[^)]+\)\s*/\s*[^"]*?\(([\d.,'\s\u00A0]+)\s*[^)]+\)""",
        RegexOption.IGNORE_CASE,
    )
    private val PS3MAPI_HDD_JSON = Regex(""""response"\s*:\s*\[\s*(\d+)\s*,\s*(\d+)""")
    private val PS3MAPI_SCALAR_NUM_JSON = Regex(""""response"\s*:\s*"?(\d+)"?""")
    private val RAW_MEM_USAGE_KB = Regex("""\d+%\s*(\d+)\s+\S+\s*/\s*(\d+)\s+\S+""")

    private val TITLE_ID = Regex("""\[([A-Z0-9]{4}[-_]?\d{5}|[A-Z0-9_]{9})\]""")
    private val TRAILING_APP_VER = Regex("""\s+\d{2}\.\d{2}\s*$""")

    /** Title ID solto (ex.: `BLES01234`, `PS2U10000`, `IRISMAN00`) em caminhos/títulos. */
    val TITLE_ID_ANY = Regex("""\b([A-Z0-9]{4}[-_]?\d{5}|(?:BLES|BLUS|BCES|BCUS|BLAS|BCAS|BLJM|BCJS|NPUB|NPEB|NPJB|NPUA|NPEA|SCES|SCUS|SLES|SLUS|UCES|UCUS|PS2U|IRIS|MANA|RBGT)[A-Z0-9_]{4,5})\b""")

    private val SLASH_SPACES = Regex("""\s*/\s*""")
    private val MULTI_SPACE = Regex("""\s+""")
    private val EXT_NTFS = Regex("""\.ntfs\[[^\]]*\]$""", RegexOption.IGNORE_CASE)
    private val EXT_BIN_ENC = Regex("""\.BIN\.ENC$""", RegexOption.IGNORE_CASE)
    private val EXT_IMAGE = Regex(
        """\.(iso|bin|img|mdf|cue|ccd|chd|cso|zso|pbp|zip|7z|rar|mkv|mp4|avi)(\.\d+)?$""",
        RegexOption.IGNORE_CASE,
    )
    private val RSX_CLOCK_BANNER = Regex(
        """GPU:\s*(\d+)\s*Mhz</a>[^<]*<a[^>]*>VRAM:\s*(\d+)/(\d+)\s*Mhz""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val TASK_BANNER = Regex(
        """(?:^|>|Status:\s*)\s*(?:&#9746;?\s*)?(Copying|Copiando|Fixing|Corrigindo|Installing PKG|Instalando|Downloading file|FTP:\s*(?:Sending|Receiving))\b([^<\n]{0,120})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
    )
    private val USER_FOOTER_TAG = Regex("""Simple Web Server[^<\n]*\[USER\]""", RegexOption.IGNORE_CASE)
    private val SYSCALLS_REMOVED_H1 = Regex(
        """<h1>[^<]*(?:syscall|syscalls)[^<]*(?:disabled|desativ|removed|remov)[^<]*</h1>""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Todas as regexes do parser (teste de compatibilidade com o ICU do Android,
     * que rejeita `{ } [ ]` literais sem escape).
     */
    internal val allPatterns: List<Regex>
        get() = listOf(
            TEMP_C, TEMP_F, TEMP_SHORT, FAN_LINK, FAN_SPEED, FAN_SLIDER, MODE_DYNAMIC, MODE_MANUAL, MODE_PS2,
            MEM, HDD, USB, INGAME, BDVD, PLAY_TIME, UPTIME, RUNTIME, FIRMWARE, VERSION_FOOTER, VERSION_HEADER,
            EDITION_FOOTER, EDITION_FULL_TAG, EDITION_LITE_TAG, RUNTIME_DETAIL, ROOT_HDD_TITLE,
            PS3MAPI_HDD_JSON, PS3MAPI_SCALAR_NUM_JSON, RAW_MEM_USAGE_KB,
            TITLE_ID, TRAILING_APP_VER, TITLE_ID_ANY, SLASH_SPACES, MULTI_SPACE, EXT_NTFS, EXT_BIN_ENC, EXT_IMAGE,
            RSX_CLOCK_BANNER, TASK_BANNER, USER_FOOTER_TAG, SYSCALLS_REMOVED_H1,
        )

    /** Valida/extrai a resposta curta de `/cpursx_ps3`. Retorna (CPU °C, RSX °C) ou null. */
    fun parseQuickTemps(text: String): Pair<Int, Int>? {
        val m = TEMP_SHORT.find(text) ?: return null
        val cpu = m.groupValues[1].toIntOrNull() ?: return null
        val rsx = m.groupValues[2].toIntOrNull() ?: return null
        return cpu to rsx
    }

    /** `true` se o texto parece uma página do webMAN MOD. */
    fun looksLikeWebman(html: String): Boolean =
        TEMP_SHORT.containsMatchIn(html) || html.contains("webMAN", ignoreCase = true)

    /** Converte a página `/cpursx.ps3` em [SystemStatus]. Campos ausentes ficam nulos. */
    fun parseStatus(html: String): SystemStatus {
        val tempC = TEMP_C.find(html)
        val tempF = TEMP_F.find(html)

        var cpuC = tempC?.groupValues?.get(1)?.toIntOrNull()
        var rsxC = tempC?.groupValues?.get(3)?.toIntOrNull()
        if (cpuC == null || rsxC == null) {
            parseQuickTemps(html)?.let { (c, r) -> cpuC = cpuC ?: c; rsxC = rsxC ?: r }
        }
        val cpuF = tempF?.groupValues?.get(1)?.toIntOrNull() ?: cpuC?.let(::toFahrenheit)
        val rsxF = tempF?.groupValues?.get(3)?.toIntOrNull() ?: rsxC?.let(::toFahrenheit)

        // --- modo da fan (texto logo após "CPU: xx°C ") ---
        val modeText = tempC?.groupValues?.get(2).orEmpty()
        var dynamicMax: Int? = null
        var manualPercent: Int? = null
        val fanMode: FanMode? = when {
            MODE_PS2.containsMatchIn(modeText) -> FanMode.PS2
            modeText.contains("(AUTO)") -> FanMode.AUTO2
            MODE_DYNAMIC.containsMatchIn(modeText) -> {
                dynamicMax = MODE_DYNAMIC.find(modeText)?.groupValues?.get(1)?.toIntOrNull()
                FanMode.DYNAMIC
            }
            MODE_MANUAL.containsMatchIn(modeText) -> {
                manualPercent = MODE_MANUAL.find(modeText)?.groupValues?.get(1)?.toIntOrNull()
                FanMode.MANUAL
            }
            modeText.contains("SYSCON", ignoreCase = true) -> FanMode.SYSCON
            else -> null
        }
        if (manualPercent == null) {
            manualPercent = FAN_SLIDER.find(html)?.groupValues?.get(1)?.toIntOrNull()
        }

        // --- velocidade atual ---
        val fanLinkText = FAN_LINK.find(html)?.groupValues?.get(1).orEmpty()
        val fanMatch = FAN_SPEED.find(fanLinkText)
        val fanPercent = fanMatch?.groupValues?.get(1)?.toIntOrNull()
        val fanHex = fanMatch?.groupValues?.get(2)?.uppercase()?.let { "0x$it" }

        // --- memória / armazenamento ---
        val memMatch = MEM.find(html)
        val freeRamKb = memMatch?.groupValues?.get(1)?.filter { it.isDigit() }?.toLongOrNull()
        val freeHdd = HDD.find(html)?.groupValues?.get(1)?.let(::cleanText)
        val usbDrives = USB.findAll(html).map { m ->
            "USB${m.groupValues[2].trim()}: ${cleanText(m.groupValues[3])}"
        }.toList()

        // --- jogo ---
        val mounted = parseRunningGame(html) ?: parseBdvdGame(html)
        val isXmb = when {
            memMatch != null -> memMatch.groupValues[2].isNotBlank()
            mounted?.isRunning == true -> false
            else -> true
        }
        val canInsertDisc = isXmb && mounted == null &&
            !html.contains("\">/dev_bdvd</a>") &&
            !html.contains("href=\"/dev_bdvd\"")

        // --- tempos / sistema ---
        val playTime = PLAY_TIME.find(html)?.groupValues?.get(1)?.let(::cleanText)
        val uptime = UPTIME.find(html)?.groupValues?.get(1)?.let(::cleanText)
        val runtime = RUNTIME.find(html)?.groupValues?.get(1)?.let(::cleanText)
        val firmware = FIRMWARE.find(html)?.groupValues?.get(1)?.let(::parseFirmware)
        val version = (VERSION_FOOTER.find(html) ?: VERSION_HEADER.find(html))
            ?.groupValues?.get(1)?.let(::cleanText)
        val edition = parseEdition(html)
        val runtimeBreakdown = parseRuntimeBreakdown(runtime)
        val rsxMatch = RSX_CLOCK_BANNER.find(html)
        val rawCoreMhz = rsxMatch?.groupValues?.get(1)?.toIntOrNull()
        val rawVramMhz = rsxMatch?.groupValues?.get(2)?.toIntOrNull()
        val rawVram2Mhz = rsxMatch?.groupValues?.get(3)?.toIntOrNull()
        val ocSupported = rawCoreMhz != null && rawCoreMhz in 300..1200 &&
            rawVramMhz != null && rawVramMhz in 300..1200
        val taskMatch = TASK_BANNER.find(html)
        val activeTask = taskMatch?.let { tm ->
            val kind = tm.groupValues[1].trim()
            val desc = cleanText(tm.groupValues[1] + tm.groupValues[2]).take(120)
            ConsoleBackgroundTask(kind = kind, description = SetupFormParser.sanitizeServerText(desc))
        }
        val syscallsRemoved = SYSCALLS_REMOVED_H1.containsMatchIn(html)

        val hasFooter = html.contains("Simple Web Server", ignoreCase = true)
        val isUserFooter = if (hasFooter) USER_FOOTER_TAG.containsMatchIn(html) else html.contains("[USER]")

        return SystemStatus(
            cpuTempC = cpuC,
            rsxTempC = rsxC,
            cpuTempF = cpuF,
            rsxTempF = rsxF,
            fanSpeedPercent = fanPercent,
            fanHex = fanHex,
            fanMode = fanMode,
            dynamicMaxTempC = dynamicMaxTempCCompat(dynamicMax),
            manualFanPercent = manualPercent,
            freeRamKb = freeRamKb,
            isXmb = isXmb,
            freeHddText = freeHdd,
            usbDrives = usbDrives,
            mountedGame = mounted,
            playTime = playTime,
            uptime = uptime,
            totalRuntime = runtime,
            firmware = firmware?.takeIf { it.isNotBlank() },
            webmanVersion = version?.takeIf { it.isNotBlank() },
            // `[USER]` só aparece no rodapé quando o modo admin está habilitado e inativo.
            isAdmin = !isUserFooter,
            webmanEdition = edition,
            runtimeBreakdown = runtimeBreakdown,
            canInsertDisc = canInsertDisc,
            remoteOverheatAlert = null,
            remoteOverheatSupported = false,
            rsxCoreClockMhz = if (ocSupported) rawCoreMhz else null,
            rsxVramClockMhz = if (ocSupported) rawVramMhz else null,
            rsxVramClock2Mhz = if (ocSupported) rawVram2Mhz else null,
            overclockSupported = ocSupported,
            activeTask = activeTask,
            syscallsRemoved = syscallsRemoved,
            capturedAtMs = System.currentTimeMillis(),
        )
    }

    private fun dynamicMaxTempCCompat(dynamicMax: Int?): Int? = dynamicMax

    /** Identifica edição Full/Lite apenas quando o rodapé informar de forma inequívoca. */
    fun parseEdition(html: String): WebmanEdition {
        val tail = EDITION_FOOTER.find(html)?.groupValues?.get(1) ?: return WebmanEdition.UNKNOWN
        val hasFull = EDITION_FULL_TAG.containsMatchIn(tail)
        val hasLite = EDITION_LITE_TAG.containsMatchIn(tail)
        return when {
            hasFull && !hasLite -> WebmanEdition.FULL
            hasLite && !hasFull -> WebmanEdition.LITE
            else -> WebmanEdition.UNKNOWN
        }
    }

    /** Estrutura `12d 03:04:05 • 1,234 ON • 1,230 OFF (4)` em campos separados. */
    fun parseRuntimeBreakdown(runtime: String?): RuntimeBreakdown? {
        val clean = runtime?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = RUNTIME_DETAIL.find(clean) ?: return RuntimeBreakdown(totalDuration = clean)
        val duration = match.groupValues[1].trim().takeIf { it.isNotEmpty() }
        val onCount = match.groupValues[2].filter { it.isDigit() }.toIntOrNull()
        val offCount = match.groupValues[3].filter { it.isDigit() }.toIntOrNull()
        val unexpected = match.groupValues[4].toIntOrNull()
        return RuntimeBreakdown(
            totalDuration = duration,
            powerOnCount = onCount,
            powerOffCount = offCount,
            unexpectedShutdownCount = unexpected,
        )
    }

    /** Extrai `(freeBytes, totalBytes)` de `/dev_hdd0` na página raiz `/` (builds Full/não-Lite). */
    fun parseRootStorage(html: String): Pair<Long, Long>? {
        val match = ROOT_HDD_TITLE.find(html) ?: return null
        val freeBytes = match.groupValues[1].filter { it.isDigit() }.toLongOrNull() ?: return null
        val totalBytes = match.groupValues[2].filter { it.isDigit() }.toLongOrNull() ?: return null
        if (totalBytes <= 0L || freeBytes < 0L || freeBytes > totalBytes) return null
        return freeBytes to totalBytes
    }

    /** Extrai `(freeBytes, totalBytes)` da resposta JSON `/ps3mapi.ps3?PS3%20GETHDDINFO%20/dev_hdd0`. */
    fun parsePs3MapiHddInfo(json: String): Pair<Long, Long>? {
        val match = PS3MAPI_HDD_JSON.find(json) ?: return null
        val freeBytes = match.groupValues[1].toLongOrNull() ?: return null
        val totalBytes = match.groupValues[2].toLongOrNull() ?: return null
        if (totalBytes <= 0L || freeBytes < 0L || freeBytes > totalBytes) return null
        return freeBytes to totalBytes
    }

    /** Extrai bytes usados da resposta JSON `/ps3mapi.ps3?PS3%20GETSYSINFO%2017`. */
    fun parsePs3MapiUsedBytes(json: String): Long? {
        val match = PS3MAPI_SCALAR_NUM_JSON.find(json) ?: return null
        return match.groupValues[1].toLongOrNull()?.takeIf { it >= 0L }
    }

    /** Extrai `(usedKb, totalKb)` da resposta crua `/popup.ps3=@info7` (`<label>: 52% 114200 KB / 218112 KB`). */
    fun parseRawMemUsageKb(raw: String): Pair<Long, Long>? {
        val match = RAW_MEM_USAGE_KB.find(raw) ?: return null
        val usedKb = match.groupValues[1].toLongOrNull() ?: return null
        val totalKb = match.groupValues[2].toLongOrNull() ?: return null
        if (totalKb <= 0L || usedKb < 0L || usedKb > totalKb) return null
        return usedKb to totalKb
    }

    /** Jogo em execução (`IS_INGAME`): link NP, título + versão, pasta e `ICON0.PNG`. */
    private fun parseRunningGame(html: String): MountedGame? {
        val m = INGAME.find(html) ?: return null
        val titleId = m.groupValues[1]
        val title = cleanText(m.groupValues[2]).replace(TRAILING_APP_VER, "").trim()
        val path = m.groupValues[3]
        val icon = m.groupValues[4]
        return MountedGame(
            titleId = titleId,
            title = title.ifBlank { titleId },
            path = WebmanUrlCodec.decode(path).trimEnd('/').ifBlank { path },
            iconPath = WebmanUrlCodec.sanitizeEncodedPath(icon),
            isRunning = true,
        )
    }

    /** Disco/ISO montado em `/dev_bdvd` (no XMB): `/dev_bdvd -> <breadcrumb do caminho>`. */
    private fun parseBdvdGame(html: String): MountedGame? {
        val m = BDVD.find(html) ?: return null
        val text = Jsoup.parseBodyFragment(m.groupValues[1]).text()
            .replace(SLASH_SPACES, "/")
            .trim()
        if (text.isBlank()) return null
        val path = if (text.startsWith("/")) text else "/$text"
        val name = path.trimEnd('/').substringAfterLast('/')
        val titleId = TITLE_ID.find(name)?.groupValues?.get(1)
            ?: TITLE_ID.find(path)?.groupValues?.get(1).orEmpty()
        return MountedGame(
            titleId = titleId,
            title = displayNameFromFile(name),
            path = path,
            iconPath = "",
            isRunning = false,
        )
    }

    /** Remove extensões de imagem/cache para exibir o nome do jogo. */
    fun displayNameFromFile(fileName: String): String {
        var n = fileName
        n = n.replace(EXT_NTFS, "")
        n = n.replace(EXT_BIN_ENC, "")
        n = n.replace(EXT_IMAGE, "")
        n = n.replace(TITLE_ID, "").replace(MULTI_SPACE, " ").trim()
        return n.ifBlank { fileName }
    }

    /** `"NAND FW: 4.91 CEX Cobra 8.5"` → `"4.91 CEX Cobra 8.5"` (sanitizado sem marcas). */
    private fun parseFirmware(raw: String): String {
        var t = cleanText(raw)
        t = t.removePrefix("NAND").removePrefix("NOR").trim()
        val colon = t.indexOf(':')
        if (colon in 0..20) t = t.substring(colon + 1)
        return SetupFormParser.sanitizeServerText(t.trim())
    }

    private fun cleanText(s: String): String =
        Parser.unescapeEntities(s, false).replace('\u00A0', ' ').replace(MULTI_SPACE, " ").trim()

    private fun toFahrenheit(c: Int): Int = (1.8f * c + 32f).toInt()
}
