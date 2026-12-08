package com.webman.android.data.parser

import com.webman.android.model.ArtemisState
import com.webman.android.model.KernelPluginSlot
import com.webman.android.model.KernelPluginsState
import com.webman.android.model.KlicState
import com.webman.android.model.MemoryHexResult
import com.webman.android.model.ProcessModuleInfo
import com.webman.android.model.Ps3ProcessInfo
import com.webman.android.model.RsxClockState
import com.webman.android.model.SyscallEntry
import com.webman.android.model.SyscallsState
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.VideoRecResult
import com.webman.android.model.VshPluginSlot
import com.webman.android.ui.i18n.AppLocale
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/**
 * Parsers auxiliares de PS3MAPI e endpoints de Funções:
 * - `/gameplugin.ps3mapi` (`<select name="proc">`) — evita o JSON malformado de `PROCESS GETALLPID`;
 * - `/vshplugin.ps3mapi` — verifica estado do contador de FPS (`VshFpsCounter`) e lista slots 1–6;
 * - `/extgd.ps3?status`, `/dev_blind?`, `/netstatus.ps3`, `/ps3mapi.ps3?PS3%20GETCLOCKINFO`.
 */
object Ps3MapiParser {

    private val ON_STATE = Regex("""\b(enabled|ativado|activado|activé|aktiviert|abilitato|mounted|montado|started|running|true|有効|вкл)\b""", RegexOption.IGNORE_CASE)
    private val OFF_STATE = Regex("""\b(disabled|desativado|desactivado|désactivé|deaktiviert|disabilitato|unmounted|desmontado|stopped|off|false|無効|выкл)\b""", RegexOption.IGNORE_CASE)
    private val FPS_PLUGIN = Regex("""VshFpsCounter|fpscounter|fps_counter""", RegexOption.IGNORE_CASE)
    private val VSH_SLOT_NUM = Regex("""^\s*([1-6])\s*$""")
    private val SPRX_PATH = Regex("""(/[^\n<>"]*?\.(?:sprx|prx))""", RegexOption.IGNORE_CASE)
    private val BIN_PATH = Regex("""(/[^\n<>"]*?\.bin)""", RegexOption.IGNORE_CASE)
    private val KERNEL_RESIDENCE = Regex("""0x[0-9A-Fa-f]{6,}""")
    private val KLIC_HEX_REGEX = Regex("""([0-9A-Fa-f]{32})""")
    private val VIDEO_REC_FILE = Regex("""(/dev_[^\s<>"]+\.(?:mp4|mpg|avi|webm))""", RegexOption.IGNORE_CASE)
    private val CLOCK_JSON_RESPONSE = Regex(""""response"\s*:\s*"([^"]+)"""")
    private val THERMAL_CHART_ENTRY = Regex(
        """(\d{2}:\d{2}:\d{2})\s+CPU:\s*(-?\d+)\s*(?:°|&deg;|&#176;)?\s*C\s+RSX:\s*(-?\d+)\s*(?:°|&deg;|&#176;)?\s*C\s+FAN:\s*(\d+)%""",
        RegexOption.IGNORE_CASE,
    )
    private val RSX_CLOCK_PIPE = Regex("""(\d+)\|(\d+)\|(\d+)""")
    private val RSX_CLOCK_JSON_ARRAY = Regex("""\[(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\]""")
    private val RSX_CLOCK_HTML = Regex(
        """GPU:\s*(\d+)\s*Mhz.*?VRAM:\s*(\d+)/(\d+)\s*Mhz""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val SYSCALL_LABEL_NUM = Regex("""^\s*\[(\d+)\]\s*(.+)$""")
    private val NOBD_LINE = Regex("""noBD\s*:\s*(Enabled|Disabled|Ativado|Desativado|Activado|Desactivado|Activé|Désactivé|Aktiviert|Deaktiviert|Abilitato|Disabilitato|Error)""", RegexOption.IGNORE_CASE)
    private val WEBMAN_BANNER_PREFIX = Regex("""webMAN\s+[\d.]+\w*\s+MOD(?:\s*\([^)]*\))?(?:\s*\[[^\]]*\])*\s*""", RegexOption.IGNORE_CASE)
    private val MINVER_LABEL_PREFIX = Regex("""^(?:Minimum\s+Downgrade|MinVer|Vers[ãa]o\s+m[íi]nima)\s*:\s*""", RegexOption.IGNORE_CASE)
    private val BDINFO_LABEL_PREFIX = Regex("""^BD\s*info\s*:\s*""", RegexOption.IGNORE_CASE)

    internal val allPatterns: List<Regex> get() = listOf(
        ON_STATE,
        OFF_STATE,
        FPS_PLUGIN,
        VSH_SLOT_NUM,
        SPRX_PATH,
        BIN_PATH,
        KERNEL_RESIDENCE,
        KLIC_HEX_REGEX,
        VIDEO_REC_FILE,
        CLOCK_JSON_RESPONSE,
        THERMAL_CHART_ENTRY,
        RSX_CLOCK_PIPE,
        RSX_CLOCK_JSON_ARRAY,
        RSX_CLOCK_HTML,
        SYSCALL_LABEL_NUM,
        NOBD_LINE,
        WEBMAN_BANNER_PREFIX,
        MINVER_LABEL_PREFIX,
        BDINFO_LABEL_PREFIX,
    )

    /** Extrai processos em execução de `GET /gameplugin.ps3mapi`. */
    fun parseRunningProcesses(html: String): List<Ps3ProcessInfo> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        val select = doc.selectFirst("select[name=proc]") ?: return emptyList()
        return select.select("option").mapNotNull { opt ->
            val pid = opt.attr("value").trim()
            val name = opt.text().trim()
            if (pid.isBlank() || name.isBlank()) null else Ps3ProcessInfo(pidHex = pid, name = name)
        }
    }

    /** Verifica se `VshFpsCounter` está carregado nos slots VSH de `GET /vshplugin.ps3mapi`. */
    fun parseFpsEnabled(html: String): Boolean? {
        if (html.isBlank()) return null
        if (!html.contains("vshplugin", ignoreCase = true) &&
            !html.contains("vsh plugins", ignoreCase = true) &&
            !html.contains("slot", ignoreCase = true)
        ) {
            return null
        }
        val slots = parseVshPluginSlots(html)
        return slots.any { FPS_PLUGIN.containsMatchIn(it.name) || FPS_PLUGIN.containsMatchIn(it.path) }
    }

    /** Verifica estado retornado por `GET /extgd.ps3?status`. */
    fun parseExtgdEnabled(html: String): Boolean? = parseBooleanStatusBody(extractCleanStatusBody(html))

    /** Verifica estado retornado por `GET /dev_blind?`. */
    fun parseDevBlindEnabled(html: String): Boolean? = parseBooleanStatusBody(extractCleanStatusBody(html))

    /** Verifica estado retornado por `GET /netstatus.ps3?<serviço>`. */
    fun parseNetworkServiceEnabled(html: String): Boolean? = parseBooleanStatusBody(extractCleanStatusBody(html))

    private fun parseBooleanStatusBody(text: String): Boolean? {
        if (text.isBlank()) return null
        val tail = if (text.contains(':')) text.substringAfter(':').trim() else text
        return when {
            OFF_STATE.containsMatchIn(tail) -> false
            ON_STATE.containsMatchIn(tail) -> true
            tail.equals("on", ignoreCase = true) -> true
            else -> null
        }
    }

    /** Verifica estado de `/nobd.ps3?`. */
    fun parseNoBdEnabled(html: String): Boolean? {
        val text = extractCleanStatusBody(html)
        val match = NOBD_LINE.find(text)?.groupValues?.get(1)?.lowercase() ?: return null
        return when (match) {
            "enabled", "ativado", "activado", "activé", "aktiviert", "abilitato" -> true
            "disabled", "desativado", "desactivado", "désactivé", "deaktiviert", "disabilitato" -> false
            else -> null
        }
    }

    /** Lista os slots 1–6 de plugins VSH carregados retornados por `GET /vshplugin.ps3mapi`. */
    fun parseVshPluginSlots(html: String): List<VshPluginSlot> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        // Ignora <datalist id="plugins"> onde VshFpsCounter.sprx aparece sempre como sugestão
        doc.select("datalist, script, style").remove()
        val slots = LinkedHashMap<Int, VshPluginSlot>()
        for (row in doc.select("tr")) {
            val cells = row.select("td")
            if (cells.isEmpty()) continue
            val slotNum = VSH_SLOT_NUM.find(cells[0].text())?.groupValues?.get(1)?.toIntOrNull()
                ?: row.selectFirst("input[name=unload_slot]")?.attr("value")?.trim()?.toIntOrNull()?.takeIf { it in 1..6 }
                ?: row.selectFirst("a[href*=unload_slot=]")?.attr("href")
                    ?.substringAfter("unload_slot=", "")?.take(1)?.toIntOrNull()?.takeIf { it in 1..6 }
                ?: continue
            val rawName = cells.getOrNull(1)?.text()?.trim().orEmpty()
            val rowText = row.text()
            val sprxPath = SPRX_PATH.find(rowText)?.groupValues?.get(1) ?: ""
            val cleanName = rawName.takeUnless {
                it.isBlank() || it.equals("NULL", ignoreCase = true) || it.equals("none", ignoreCase = true)
            } ?: sprxPath.substringAfterLast('/')
            if (sprxPath.isBlank() && cleanName.isBlank()) continue
            val isWebman = cleanName.contains("webftp", ignoreCase = true) ||
                cleanName.contains("webman", ignoreCase = true) ||
                cleanName.equals("WWWD", ignoreCase = true) ||
                sprxPath.contains("webftp", ignoreCase = true)
            slots[slotNum] = VshPluginSlot(
                slot = slotNum,
                name = cleanName.ifBlank { sprxPath.substringAfterLast('/') },
                path = sprxPath,
                isWebmanCore = isWebman,
            )
        }
        return slots.values.sortedBy { it.slot }
    }

    /** Limpa HTML curto de resposta (`minver`, `bdinfo`, `err`, `md5`, `view`, `unlockhdd`) preservando quebras de linha. */
    fun parseSimpleHtmlResult(html: String): String {
        if (html.isBlank()) return ""
        val withNewlines = html
            .replace("<br>", "\n", ignoreCase = true)
            .replace("<br/>", "\n", ignoreCase = true)
            .replace("<br />", "\n", ignoreCase = true)
            .replace("</p>", "\n", ignoreCase = true)
            .replace("</pre>", "\n", ignoreCase = true)
        val doc = Jsoup.parse(withNewlines)
        doc.select("noscript, script, style, nav, hr").remove()
        val whole = Parser.unescapeEntities(doc.body()?.wholeText().orEmpty(), false)
        return whole.lineSequence()
            .map { line ->
                val noBanner = line.replace(WEBMAN_BANNER_PREFIX, "")
                    .substringBefore(" - Simple Web Server")
                SetupFormParser.sanitizeServerText(noBanner.replace('\u00A0', ' ').trim())
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /** Limpa a resposta de `/minver.ps3`, mantendo apenas a versão (ex.: `4.20`). */
    fun parseMinVersionResult(html: String): String {
        val clean = parseSimpleHtmlResult(html)
        if (clean.isBlank()) return ""
        return clean.lineSequence()
            .map { it.replace(MINVER_LABEL_PREFIX, "").trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    }

    /** Limpa a resposta de `/bdinfo.ps3`, removendo o prefixo `BD info:`. */
    fun parseBdInfoResult(html: String): String {
        val clean = parseSimpleHtmlResult(html)
        if (clean.isBlank()) return ""
        return clean.lineSequence()
            .map { it.replace(BDINFO_LABEL_PREFIX, "").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /** Extrai string `"response"` do JSON retornado por `/ps3mapi.ps3?PS3%20GETCLOCKINFO`. */
    fun parseClockJson(json: String): String? {
        if (json.isBlank()) return null
        return CLOCK_JSON_RESPONSE.find(json)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Extrai pontos históricos CPU/RSX/Fan do arquivo `cpursx.html`. */
    fun parseThermalChartHtml(html: String): List<ThermalChartPoint> {
        if (html.isBlank()) return emptyList()
        val plain = Parser.unescapeEntities(html, false)
        return THERMAL_CHART_ENTRY.findAll(plain).mapNotNull { m ->
            val ts = m.groupValues[1]
            val cpu = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            val rsx = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
            val fan = m.groupValues[4].toIntOrNull() ?: return@mapNotNull null
            ThermalChartPoint(ts, cpu, rsx, fan)
        }.toList()
    }

    /** Extrai clocks do RSX de JSON `PS3 GETRSXCLOCK` (`[500,650,650]` / `500|650|650`) ou HTML `/gpuclock.ps3`. */
    fun parseRsxClockResponse(raw: String): RsxClockState {
        if (raw.isBlank()) return RsxClockState()
        val jsonStr = CLOCK_JSON_RESPONSE.find(raw)?.groupValues?.get(1) ?: raw
        val match = RSX_CLOCK_JSON_ARRAY.find(raw)
            ?: RSX_CLOCK_PIPE.find(jsonStr)
            ?: RSX_CLOCK_HTML.find(raw)
        match?.let { m ->
            val core = m.groupValues[1].toIntOrNull() ?: 0
            val vram = m.groupValues[2].toIntOrNull() ?: 0
            val vram2 = m.groupValues[3].toIntOrNull() ?: 0
            val valid = core in 300..1200 && vram in 300..1200
            return if (valid) RsxClockState(core, vram, vram2, supported = true) else RsxClockState(supported = false)
        }
        return RsxClockState(supported = false)
    }

    /** Extrai estado de syscalls individuais e syscall 8 de `/syscall.ps3mapi` deduplicado por número. */
    fun parseSyscallsPage(html: String): SyscallsState {
        if (html.isBlank()) return SyscallsState()
        val doc = Jsoup.parse(html)
        val entriesByNum = LinkedHashMap<Int, SyscallEntry>()
        for (input in doc.select("input[type=checkbox]")) {
            val name = input.attr("name").trim()
            if (!name.startsWith("sc", ignoreCase = true) || name in setOf("sce", "scd")) continue
            val labelText = input.parent()?.text()?.trim().orEmpty()
            val match = SYSCALL_LABEL_NUM.find(labelText)
            val num = name.removePrefix("sc").toIntOrNull() ?: match?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val cleanLabel = SetupFormParser.sanitizeServerText((match?.groupValues?.get(2) ?: labelText).trim())
            val disabledAttr = input.hasAttr("disabled")
            // No HTML do ps3mapi.h, `!disabled` => add_check_box(..., (!disabled)), logo marcado significa syscall ATIVA
            val isEnabled = !disabledAttr && input.hasAttr("checked")
            entriesByNum.putIfAbsent(num, SyscallEntry(number = num, label = cleanLabel, enabled = isEnabled))
        }
        val modeRadio = doc.select("input[type=radio][name=mode][checked]").lastOrNull()
        val mode = modeRadio?.attr("value")?.trim()?.toIntOrNull()
        val cobraSupported = doc.select("input[type=radio][name=mode][value=5]").isNotEmpty()
        return SyscallsState(
            entries = entriesByNum.values.toList(),
            syscall8Mode = mode,
            cobraDisableSupported = cobraSupported,
        )
    }

    /** Extrai IDPS (32 hex) e PSID (32 hex) de `/setidps.ps3mapi`. */
    fun parseIdpsPsidPage(html: String): Pair<String, String> {
        if (html.isBlank()) return "" to ""
        val doc = Jsoup.parse(html)
        val idps1 = doc.selectFirst("input[name=idps1]")?.attr("value")?.trim().orEmpty()
        val idps2 = doc.selectFirst("input[name=idps2]")?.attr("value")?.trim().orEmpty()
        val psid1 = doc.selectFirst("input[name=psid1]")?.attr("value")?.trim().orEmpty()
        val psid2 = doc.selectFirst("input[name=psid2]")?.attr("value")?.trim().orEmpty()
        return (idps1 + idps2).uppercase() to (psid1 + psid2).uppercase()
    }

    /** Lista módulos PRX carregados dentro de um processo em `/gameplugin.ps3mapi?proc=...`. */
    fun parseProcessModules(html: String): List<ProcessModuleInfo> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        doc.select("datalist, script, style").remove()
        val list = mutableListOf<ProcessModuleInfo>()
        for (row in doc.select("tr")) {
            val form = row.selectFirst("form") ?: continue
            val unloadSlot = form.selectFirst("input[name=unload_slot]")?.attr("value")?.trim().orEmpty()
            if (unloadSlot.isBlank()) continue
            val cells = row.select("td")
            val slotIndex = cells.getOrNull(0)?.text()?.trim()?.toIntOrNull() ?: list.size
            val name = cells.getOrNull(1)?.text()?.trim().orEmpty()
            val path = SPRX_PATH.find(row.text())?.groupValues?.get(1) ?: ""
            val sysFlag = form.selectFirst("input[name=sys]")?.attr("value")?.trim()?.toIntOrNull() ?: 0
            list += ProcessModuleInfo(
                slotIndex = slotIndex,
                unloadSlotHex = unloadSlot,
                name = name.ifBlank { path.substringAfterLast('/') },
                path = path,
                isSystemOrCore = sysFlag != 0 || name.equals("WWWD", ignoreCase = true) || path.startsWith("/dev_flash"),
                sysFlag = sysFlag,
            )
        }
        return list
    }

    /** Extrai estado e texto do motor Artemis (`/artemis.ps3`). */
    fun parseArtemisState(html: String): ArtemisState {
        if (html.isBlank()) return ArtemisState()
        val doc = Jsoup.parse(html)
        val bodyText = doc.body()?.text().orEmpty()
        val running = !bodyText.contains("NOT RUNNING", ignoreCase = true) &&
            bodyText.contains("RUNNING", ignoreCase = true)
        val attached = bodyText.contains("ATTACHED", ignoreCase = true)
        val path = doc.selectFirst("input[name=f]")?.attr("value")?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "/dev_hdd0/tmp/art.txt"
        val codeText = doc.selectFirst("textarea[name=t]")?.wholeText().orEmpty()
        return ArtemisState(
            running = running,
            attached = attached,
            codelistPath = path,
            codelistText = codeText,
        )
    }

    /** Extrai texto editável de `<textarea name="t">` de `/edit.ps3<arquivo>`. */
    fun parseEditText(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parse(html)
        return doc.selectFirst("textarea[name=t]")?.wholeText() ?: parseSimpleHtmlResult(html)
    }

    /** Extrai resposta string curta de `/ps3mapi.ps3?...` (`"200 ..."` ou JSON `{"response": "..."}`). */
    fun parsePs3MapiPlainResponse(raw: String): String? {
        if (raw.isBlank()) return null
        parseClockJson(raw)?.let { return SetupFormParser.sanitizeServerText(it) }
        val clean = parseSimpleHtmlResult(raw).trim()
        return clean.takeIf { it.isNotBlank() && !it.startsWith("400", ignoreCase = true) }
            ?.let(SetupFormParser::sanitizeServerText)
    }

    /** Lista slots de plugins de kernel (0 FIXED, 1 DYNAMIC) e `.bin` disponíveis em `/kernelplugin.ps3mapi`. */
    fun parseKernelPluginsPage(html: String): KernelPluginsState {
        if (html.isBlank()) return KernelPluginsState()
        val doc = Jsoup.parse(html)
        val bins = doc.select("datalist#plugins option")
            .mapNotNull { it.attr("value").ifBlank { it.text() }.trim().takeIf { v -> v.startsWith("/") } }
            .distinct()
        doc.select("datalist, script, style").remove()
        val slots = mutableListOf<KernelPluginSlot>()
        for (row in doc.select("tr")) {
            val cells = row.select("td")
            if (cells.isEmpty()) continue
            val slot = cells[0].text().trim().toIntOrNull()?.takeIf { it in 0..1 }
                ?: row.selectFirst("input[name=unload_slot]")?.attr("value")?.trim()?.toIntOrNull()?.takeIf { it in 0..1 }
                ?: continue
            val rowText = row.text()
            val residence = KERNEL_RESIDENCE.find(rowText)?.value.orEmpty()
            val name = cells.getOrNull(1)?.text()?.trim()?.takeUnless {
                it.isBlank() || it.equals("NULL", true) || it.equals("none", true)
            } ?: BIN_PATH.find(rowText)?.groupValues?.get(1)?.substringAfterLast('/')
            ?: continue
            val canUnload = row.selectFirst("input[name=unload_slot], a[href*=unload_slot=]") != null
            slots += KernelPluginSlot(
                slot = slot,
                name = SetupFormParser.sanitizeServerText(name),
                residenceHex = residence,
                isFixed = slot == 0 || !canUnload,
            )
        }
        return KernelPluginsState(slots = slots.distinctBy { it.slot }.sortedBy { it.slot }, availableBins = bins)
    }

    /** Extrai dump hex+ASCII de `/getmem.ps3mapi`, `/peek.lv1/.lv2`, `/find.lv1/.lv2`. */
    fun parseMemoryHexPage(html: String, targetLabel: String, addrHex: String): MemoryHexResult {
        if (html.isBlank()) return MemoryHexResult(targetLabel, addrHex, "")
        val doc = Jsoup.parse(html)
        doc.select("script, style, nav").remove()
        val dump = doc.selectFirst("textarea, pre")?.wholeText()?.trim().orEmpty()
        val simple = parseSimpleHtmlResult(html)
        return MemoryHexResult(
            targetLabel = targetLabel,
            addrHex = addrHex,
            dumpText = dump.ifBlank { simple },
            rawMessage = simple,
        )
    }

    /** Extrai último KLIC e estado do logger de `/klic.ps3`. */
    fun parseKlicPage(html: String): KlicState {
        if (html.isBlank()) return KlicState()
        val clean = parseSimpleHtmlResult(html)
        val hex = KLIC_HEX_REGEX.find(html)?.groupValues?.get(1)?.uppercase()
        val autoEnabled = parseBooleanStatusBody(clean) == true || clean.contains("auto", ignoreCase = true) && !clean.contains("off", ignoreCase = true) && !clean.contains("disabled", ignoreCase = true)
        return KlicState(
            autoLogEnabled = autoEnabled && !clean.contains("off", ignoreCase = true) && !clean.contains("disabled", ignoreCase = true),
            latestKlicHex = hex,
            summary = clean,
        )
    }

    /** Extrai estado e arquivo salvo de `/videorec.ps3`. */
    fun parseVideoRecResult(html: String): VideoRecResult {
        if (html.isBlank()) return VideoRecResult(message = AppLocale.tr("Comando de gravação enviado.", "Recording command sent."))
        val clean = parseSimpleHtmlResult(html)
        val enabled = parseBooleanStatusBody(clean)
        val filePath = VIDEO_REC_FILE.find(html)?.groupValues?.get(1)
            ?: VIDEO_REC_FILE.find(clean)?.groupValues?.get(1)
        val message = when {
            enabled == true -> AppLocale.tr("Gravação de vídeo iniciada no console.", "Video recording started on the console.")
            enabled == false && filePath != null -> AppLocale.tr("Gravação encerrada. Salvo em: $filePath", "Recording stopped. Saved to $filePath.")
            enabled == false -> AppLocale.tr("Gravação de vídeo encerrada no console.", "Video recording stopped on the console.")
            clean.isNotBlank() -> clean
            else -> AppLocale.tr("Comando de gravação enviado (disponível apenas em jogo).", "Recording command sent (available only in-game).")
        }
        return VideoRecResult(isRecording = enabled, recordedFilePath = filePath, message = message)
    }

    private fun extractCleanStatusBody(html: String): String {
        val doc = Jsoup.parse(html)
        doc.select("noscript, script, style, nav, hr").remove()
        val raw = doc.body()?.text()?.trim().orEmpty()
        // Remove assinatura de rodapé ("webMAN 1.47.50 ...") que contém dígitos enganosos
        return raw.substringBefore("webMAN ").trim()
    }
}
