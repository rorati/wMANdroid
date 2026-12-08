package com.webman.android.data.parser

import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormField
import com.webman.android.model.SetupFormState
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.SetupSelectOption
import com.webman.android.model.WebmanEdition
import com.webman.android.ui.i18n.AppLocale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Parser e serializador round-trip completo do formulário `/setup.ps3`.
 *
 * Preserva todos os campos expostos pela edição conectada na ordem exata do DOM,
 * garantindo invariantes críticos de `webMAN-MOD/include/setup.h`:
 * - Checkboxes desmarcados nunca são enviados;
 * - `mt` sempre aparece antes de `umt`;
 * - `&ic=` sempre está presente e a query nunca é vazia (evita reset de `wm_config.bin`);
 * - Identificadores sensíveis (IDPS/PSID) nunca vão para logs ou mensagens de erro.
 */
object SetupFormParser {

    private val SENSITIVE_NAMES = setOf("vid1", "vid2", "vps1", "vps2", "id1", "id2", "pwd")

    /** Campos que exigem `&nome=` na query de `/setup.ps3` (`setup.h`), nunca na posição 0. */
    private val AMPERSAND_REQUIRED_NAMES = setOf(
        "ic", "autop", "ms", "gc", "gv", "g1", "g2", "b", "s", "xi", "mi", "temp", "usr", "l",
    )

    private val REBOOT_FIELD_NAMES = setOf(
        "b", "s", "bootd", "boots", "wn", "rf", "ms",
        "vid1", "vid2", "vps1", "vps2", "id1", "id2",
        "spp", "shh", "mc", "fp", "hm", "hurl",
        "bdr", "dvr", "usr", "uacc",
        "lp", "nb", "sn", "wp", "ab", "autop", "dy", "bd",
        "ft", "ff", "tm", "pw", "nd", "netp", "bn", "aip", "pwd",
        "pl", "bus", "nsp", "pm", "ac", "rt", "qr",
        "gc", "gv", "g1", "g2",
    )

    private val RELOAD_FIELD_NAMES = setOf(
        "np", "u0", "u1", "u2", "u3", "u6", "u7", "x0", "x1", "x2", "xn",
        "ps3", "ap", "gmi", "ps2", "p2l", "b2n", "cf2",
        "ps1", "pse", "psr", "psp", "psl", "blu", "rxv", "dvd", "rom", "igf",
        "nd0", "nd1", "nd2", "nd3", "nd4",
        "neth0", "neth1", "neth2", "neth3", "neth4",
        "netp0", "netp1", "netp2", "netp3", "netp4", "nsd",
        "ng", "lg", "ns", "nc", "ic", "l", "tid", "sfo", "xi", "mi",
        "nf", "fm", "apd", "sm", "pg", "rx", "ar", "nss", "lx",
    )

    private val VERSION_TEXT = Regex("""(?:webMAN|sMAN)\s+(?:MOD\s+)?([^\s<>]+(?:\s+MOD)?)""", RegexOption.IGNORE_CASE)
    private val JS_GET_BY_ID_NUM = Regex("""getElementById\("([A-Za-z0-9_]+)"\)\.value\s*=\s*(?:1\*"\s*([0-9]+)\s*"|([0-9]+))""")
    private val JS_GET_BY_ID_STR = Regex("""getElementById\("([A-Za-z0-9_]+)"\)\.value\s*=\s*"([^"]+)"""")
    private val JS_GET_BY_ID_XI = Regex("""getElementById\("xi"\)\.value\s*=\s*"0x"\+\("0"\+\(1\*"\s*([0-9]+)\s*"\)\.toString\(16\)\)\.slice\(-2\)""")
    private val JS_RADIO_BS = Regex("""id\s*=\s*1\*"\s*([0-9]+)\s*";\s*document\.getElementById\("([bs])_"\+id\)\.checked\s*=\s*true""")
    private val EID0_IDPS_FILL = Regex("""vID1\.value\s*=\s*'([0-9A-Fa-f]{16})'\s*;\s*vID2\.value\s*=\s*'([0-9A-Fa-f]{16})'""")
    private val EID0_PSID_FILL = Regex("""vPS1\.value\s*=\s*'([0-9A-Fa-f]{16})'\s*;\s*vPS2\.value\s*=\s*'([0-9A-Fa-f]{16})'""")
    private val SYSCALLS_DISABLED_BANNER = Regex("""<h1>[^<]*(?:syscalls?\s+already\s+disabled|syscalls?\s+desativ|cfw\s+syscalls)[^<]*</h1>""", RegexOption.IGNORE_CASE)
    private val COBRA_DISABLED_BANNER = Regex("""<h1>[^<]*cobra\s+disabled[^<]*</h1>""", RegexOption.IGNORE_CASE)
    private val HEX_16_REGEX = Regex("""^[0-9A-Fa-f]{16}$""")
    private val PS3MAPI_TOKEN = Regex("""PS3MAPI""", RegexOption.IGNORE_CASE)
    private const val PS3MAPI_SENTINEL = "__MAPI_TOKEN__"

    private val TM_PS3_FULL = Regex("""PLAYSTATION®?\s*3""", RegexOption.IGNORE_CASE)
    private val TM_PS2_FULL = Regex("""PLAYSTATION®?\s*2""", RegexOption.IGNORE_CASE)
    private val TM_PSP_FULL = Regex("""PLAYSTATION®?\s*PORTABLE""", RegexOption.IGNORE_CASE)
    private val TM_PS1_FULL = Regex("""PLAYSTATION®?""", RegexOption.IGNORE_CASE)
    private val TM_PS3HEN = Regex("""PS3HEN""", RegexOption.IGNORE_CASE)
    private val TM_PS3ISO = Regex("""(?<![A-Za-z0-9])PS3ISO(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PS2ISO = Regex("""(?<![A-Za-z0-9])PS2ISO(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PSXISO = Regex("""(?<![A-Za-z0-9])(?:PSXISO|PS1ISO)(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PSPISO = Regex("""(?<![A-Za-z0-9])PSPISO(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_SINGSTAR = Regex("""SingStar""", RegexOption.IGNORE_CASE)
    private val TM_LOCK_PSN = Regex("""Lock\s+PSN""", RegexOption.IGNORE_CASE)
    private val TM_PS3_WORD = Regex("""(?<![A-Za-z0-9])PS3(?![A-Za-z0-9])(?!MAPI)""", RegexOption.IGNORE_CASE)
    private val TM_PS2_WORD = Regex("""(?<![A-Za-z0-9])PS2(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PSP_WORD = Regex("""(?<![A-Za-z0-9])PSP(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PS1_WORD = Regex("""(?<![A-Za-z0-9])(?:PS1|PSX)(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PS3NETSRV = Regex("""PS3NETSRV""", RegexOption.IGNORE_CASE)
    private val TM_PS3MON = Regex("""PS3Mon""", RegexOption.IGNORE_CASE)
    private val TM_SONY = Regex("""(?<![A-Za-z0-9])Sony(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)
    private val TM_PSN = Regex("""(?<![A-Za-z0-9])PSN(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE)

    internal val allPatterns: List<Regex> get() = listOf(
        VERSION_TEXT,
        JS_GET_BY_ID_NUM,
        JS_GET_BY_ID_STR,
        JS_GET_BY_ID_XI,
        JS_RADIO_BS,
        EID0_IDPS_FILL,
        EID0_PSID_FILL,
        SYSCALLS_DISABLED_BANNER,
        COBRA_DISABLED_BANNER,
        HEX_16_REGEX,
        PS3MAPI_TOKEN,
        TM_PS3_FULL,
        TM_PS2_FULL,
        TM_PSP_FULL,
        TM_PS1_FULL,
        TM_PS3HEN,
        TM_PS3ISO,
        TM_PS2ISO,
        TM_PSXISO,
        TM_PSPISO,
        TM_SINGSTAR,
        TM_LOCK_PSN,
        TM_PS3_WORD,
        TM_PS2_WORD,
        TM_PSP_WORD,
        TM_PS1_WORD,
        TM_PS3NETSRV,
        TM_PS3MON,
        TM_SONY,
        TM_PSN,
    )

    const val MAX_SAFE_QUERY_BYTES = 1800

    fun parse(html: String): SetupFormState {
        if (html.isBlank()) return SetupFormState()
        val doc = Jsoup.parse(html)
        val form = doc.selectFirst("form[action*=/setup.ps3]") ?: doc.selectFirst("form")
            ?: return SetupFormState(
                version = StatusParser.parseStatus(html).webmanVersion
                    ?: VERSION_TEXT.find(html)?.groupValues?.get(1)?.trim(),
                edition = StatusParser.parseEdition(html),
            )

        val statusSnap = StatusParser.parseStatus(html)
        val version = statusSnap.webmanVersion ?: VERSION_TEXT.find(html)?.groupValues?.get(1)?.trim()
        val edition = statusSnap.webmanEdition.let { ed ->
            if (ed != WebmanEdition.UNKNOWN) ed
            else when {
                html.contains("[Lite]", ignoreCase = true) -> WebmanEdition.LITE
                html.contains("[Full]", ignoreCase = true) -> WebmanEdition.FULL
                else -> WebmanEdition.UNKNOWN
            }
        }

        val jsSelectValues = extractJsSelectValues(html)
        val jsRadioValues = extractJsRadioValues(html)
        val orderedFields = mutableListOf<SetupFormField>()
        val radioGroups = LinkedHashMap<String, MutableList<Pair<Element, Int>>>()
        var orderCounter = 0

        val controls = form.select("input, select")
        for (el in controls) {
            val tag = el.tagName().lowercase()
            val name = el.attr("name").trim()
            if (name.isEmpty()) continue

            if (tag == "select") {
                var options = el.select("option").map { opt ->
                    SetupSelectOption(
                        value = opt.attr("value").ifEmpty { opt.text().trim() },
                        label = sanitizeServerText(opt.text().trim(), localized = true),
                    )
                }
                if (options.size <= 1 && name.lowercase() in setOf("gc", "g1", "gv", "g2")) {
                    options = synthesizeOverclockOptions(name.lowercase())
                }
                val rawSelected = jsSelectValues[name.lowercase()]
                    ?: el.selectFirst("option[selected]")?.let {
                        it.attr("value").ifEmpty { it.text().trim() }
                    }
                    ?: options.firstOrNull()?.value.orEmpty()
                val selected = resolveMatchingOptionValue(rawSelected, options)

                orderedFields += SetupFormField(
                    name = name,
                    kind = SetupFieldKind.SELECT,
                    value = selected,
                    options = options,
                    label = sanitizeServerText(extractLabel(el), localized = true),
                    isSensitive = isSensitiveName(name),
                    orderIndex = orderCounter++,
                )
            } else {
                val type = el.attr("type").lowercase().ifBlank { "text" }
                when (type) {
                    "submit", "button", "reset", "image" -> Unit
                    "checkbox" -> {
                        val rawVal = el.attr("value").ifBlank { "1" }
                        orderedFields += SetupFormField(
                            name = name,
                            kind = SetupFieldKind.CHECKBOX,
                            value = rawVal,
                            checked = el.hasAttr("checked"),
                            label = sanitizeServerText(extractLabel(el), localized = true),
                            isSensitive = isSensitiveName(name),
                            orderIndex = orderCounter++,
                        )
                    }
                    "radio" -> {
                        val idx = orderCounter++
                        radioGroups.getOrPut(name) { mutableListOf() }.add(el to idx)
                    }
                    "number" -> {
                        orderedFields += SetupFormField(
                            name = name,
                            kind = SetupFieldKind.NUMBER,
                            value = el.attr("value"),
                            label = sanitizeServerText(extractLabel(el), localized = true),
                            isSensitive = isSensitiveName(name),
                            orderIndex = orderCounter++,
                        )
                    }
                    else -> {
                        orderedFields += SetupFormField(
                            name = name,
                            kind = SetupFieldKind.TEXT,
                            value = el.attr("value"),
                            label = sanitizeServerText(extractLabel(el), localized = true),
                            isSensitive = isSensitiveName(name) || type == "password",
                            orderIndex = orderCounter++,
                        )
                    }
                }
            }
        }

        for ((name, group) in radioGroups) {
            val firstIdx = group.minOf { it.second }
            val options = group.map { (el, _) ->
                SetupSelectOption(
                    value = el.attr("value"),
                    label = sanitizeServerText(extractLabel(el), localized = true).ifBlank { sanitizeServerText(el.attr("value"), localized = true) },
                )
            }
            val selected = jsRadioValues[name.lowercase()]?.let { jsVal ->
                resolveMatchingOptionValue(jsVal, options).takeIf { resolved ->
                    options.any { it.value == resolved }
                }
            } ?: group.lastOrNull { it.first.hasAttr("checked") }?.first?.attr("value")
                ?: options.firstOrNull()?.value.orEmpty()
            orderedFields += SetupFormField(
                name = name,
                kind = SetupFieldKind.RADIO,
                value = selected,
                options = options,
                label = options.firstOrNull()?.label.orEmpty(),
                isSensitive = isSensitiveName(name),
                orderIndex = firstIdx,
            )
        }

        val sorted = orderedFields.sortedBy { it.orderIndex }
        val customComboPresets = doc.select("datalist#cmds option")
            .mapNotNull { opt -> opt.attr("value").ifBlank { opt.text() }.trim().takeIf { it.isNotEmpty() } }
            .distinct()
        val eid0Idps = EID0_IDPS_FILL.find(html)
        val eid0Psid = EID0_PSID_FILL.find(html)
        return SetupFormState(
            version = version,
            edition = edition,
            fields = sorted,
            rawFieldCount = sorted.size,
            customComboPresets = customComboPresets,
            hasNoBdAction = html.contains("/nobd.ps3", ignoreCase = true),
            hasChartLink = html.contains("cpursx.html", ignoreCase = true),
            hardwareIdpsPart1 = eid0Idps?.groupValues?.get(1)?.uppercase(),
            hardwareIdpsPart2 = eid0Idps?.groupValues?.get(2)?.uppercase(),
            hardwarePsidPart1 = eid0Psid?.groupValues?.get(1)?.uppercase(),
            hardwarePsidPart2 = eid0Psid?.groupValues?.get(2)?.uppercase(),
            syscallsDisabled = SYSCALLS_DISABLED_BANNER.containsMatchIn(html),
            cobraDisabled = COBRA_DISABLED_BANNER.containsMatchIn(html),
        )
    }

    /** Garante consistência entre campos acoplados (`fc`/`temp`, `nc`/`ic`, `nf`/`fm`) na serialização. */
    fun synchronizeCoupledFields(fields: List<SetupFormField>): List<SetupFormField> {
        val mutable = fields.toMutableList()
        fun findIdx(name: String, kind: SetupFieldKind? = null): Int =
            mutable.indexOfFirst { it.name.equals(name, ignoreCase = true) && (kind == null || it.kind == kind) }

        val fcIdx = findIdx("fc", SetupFieldKind.CHECKBOX)
        val tempIdx = findIdx("temp", SetupFieldKind.RADIO)
        if (fcIdx >= 0 && tempIdx >= 0) {
            val fc = mutable[fcIdx]
            val temp = mutable[tempIdx]
            if (!fc.checked && temp.value != "2") {
                mutable[tempIdx] = temp.copy(value = "2")
            } else if (fc.checked && temp.value == "2") {
                mutable[tempIdx] = temp.copy(value = "0")
            }
        }

        val ncIdx = findIdx("nc", SetupFieldKind.CHECKBOX)
        val icIdx = findIdx("ic", SetupFieldKind.SELECT)
        if (ncIdx >= 0 && icIdx >= 0) {
            val nc = mutable[ncIdx]
            val ic = mutable[icIdx]
            if (nc.checked && ic.value != "1") {
                mutable[icIdx] = ic.copy(value = "1")
            } else if (!nc.checked && ic.value == "1") {
                mutable[icIdx] = ic.copy(value = "0")
            }
        }
        return mutable
    }

    /**
     * Serializa todo o formulário preservando ordem do DOM e omissões de checkboxes desmarcados.
     * Garante `&ic=` sempre precedido de `&`, `mt` antes de `umt` e primeiro item fora de `AMPERSAND_REQUIRED_NAMES`.
     */
    fun buildQueryString(fields: List<SetupFormField>): String {
        val synced = synchronizeCoupledFields(fields)
        val ordered = ensureMtBeforeUmt(synced.sortedBy { it.orderIndex })
        val params = ArrayList<Pair<String, String>>(ordered.size + 2)
        var hasIc = false

        for (field in ordered) {
            when (field.kind) {
                SetupFieldKind.CHECKBOX -> {
                    if (field.checked) {
                        val encVal = WebmanUrlCodec.encodeComponent(field.value.ifBlank { "1" })
                        params += field.name to "${encodeKey(field.name)}=$encVal"
                        if (field.name.equals("ic", ignoreCase = true)) hasIc = true
                    }
                }
                SetupFieldKind.RADIO -> {
                    if (field.value.isNotEmpty()) {
                        params += field.name to "${encodeKey(field.name)}=${WebmanUrlCodec.encodeComponent(field.value)}"
                        if (field.name.equals("ic", ignoreCase = true)) hasIc = true
                    }
                }
                SetupFieldKind.SELECT, SetupFieldKind.TEXT, SetupFieldKind.NUMBER -> {
                    params += field.name to "${encodeKey(field.name)}=${WebmanUrlCodec.encodeComponent(field.value)}"
                    if (field.name.equals("ic", ignoreCase = true)) hasIc = true
                }
            }
        }

        if (params.isEmpty() || params.first().first.lowercase() in AMPERSAND_REQUIRED_NAMES) {
            val safeIdx = params.indexOfFirst { (k, _) ->
                val lower = k.lowercase()
                lower !in AMPERSAND_REQUIRED_NAMES && lower != "umt"
            }
            if (safeIdx > 0) {
                val safe = params.removeAt(safeIdx)
                params.add(0, safe)
            } else {
                params.add(0, "w" to "w=1")
            }
        }

        if (!hasIc) {
            params += "ic" to "ic=0"
        }
        val pwdIdx = params.indexOfFirst { it.first.equals("pwd", ignoreCase = true) }
        if (pwdIdx >= 0 && pwdIdx != params.lastIndex) {
            val pwdPair = params.removeAt(pwdIdx)
            params.add(pwdPair)
        }
        return params.joinToString("&") { it.second }
    }

    /** Classifica se as alterações entram em vigor imediatamente, exigem recarregar XMB/jogos ou reiniciar console. */
    fun classifyImpact(original: List<SetupFormField>, updated: List<SetupFormField>): SetupSaveImpact {
        val origByKey = original.associateBy { "${it.kind}:${it.name}" }
        var maxImpact = SetupSaveImpact.IMMEDIATE

        for (field in updated) {
            val prev = origByKey["${field.kind}:${field.name}"]
            val changed = prev == null || prev.checked != field.checked || prev.value != field.value
            if (!changed) continue

            val lower = field.name.lowercase()
            if (lower in REBOOT_FIELD_NAMES) {
                return SetupSaveImpact.REBOOT_REQUIRED
            }
            if (lower in RELOAD_FIELD_NAMES || lower.startsWith("net") || lower.startsWith("nd")) {
                maxImpact = SetupSaveImpact.RELOAD_XMB_OR_REFRESH
            }
        }
        return maxImpact
    }

    /** Remove valores sensíveis (IDPS/PSID e senha de qualquer comprimento) de logs ou mensagens de erro. */
    fun sanitizeForLog(text: String, fields: List<SetupFormField>, extraSensitive: List<String> = emptyList()): String {
        var result = text
        for (field in fields) {
            val minLen = if (field.name.equals("pwd", ignoreCase = true)) 1 else 6
            if (field.isSensitive && field.value.length >= minLen) {
                result = result.replace(field.value, "********")
                val encoded = WebmanUrlCodec.encodeComponent(field.value)
                if (encoded.isNotBlank()) result = result.replace(encoded, "********")
            }
        }
        for (secret in extraSensitive) {
            if (secret.length >= 6) {
                result = result.replace(secret, "********", ignoreCase = true)
            }
        }
        return result
    }

    /** Valida faixas conhecidas antes do envio. Retorna mensagem no idioma do app ou `null` se válido. */
    fun validate(fields: List<SetupFormField>): String? {
        for (field in fields) {
            val lower = field.name.lowercase()
            if (field.kind in setOf(SetupFieldKind.TEXT, SetupFieldKind.NUMBER) &&
                lower != "ccbo" &&
                field.value.contains('&')
            ) {
                val display = if (lower == "pwd") {
                    AppLocale.tr("Senha Admin / FTP", "Admin / FTP password")
                } else {
                    sanitizeServerText(field.label, localized = true).ifBlank {
                        sanitizeServerText(field.name, localized = true)
                    }
                }
                return AppLocale.tr("O campo '$display' não pode conter '&'.", "The field '$display' cannot contain '&'.")
            }
        }

        fun rawVal(name: String): String? = fields.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.value?.trim()
        fun isChecked(name: String): Boolean = fields.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.checked == true

        val pwd = rawVal("pwd")
        if (pwd != null && pwd.length > 20) {
            return AppLocale.tr("A senha de administrador/FTP pode ter no máximo 20 caracteres.", "The Admin / FTP password can be up to 20 characters long.")
        }

        fun checkedInt(name: String, min: Int, max: Int, errorPt: String, errorEn: String): String? {
            val raw = rawVal(name) ?: return null
            if (raw.isEmpty()) return null
            val parsed = raw.toIntOrNull()
            return if (parsed == null || parsed !in min..max) AppLocale.tr(errorPt, errorEn) else null
        }

        checkedInt(
            "step", 40, 85,
            "A temperatura-alvo da ventoinha deve ficar entre 40°C e 85°C.",
            "The target fan temperature must be between 40°C and 85°C.",
        )?.let { return it }
        checkedInt(
            "manu", 20, 95,
            "A velocidade manual da ventoinha deve ficar entre 20% e 95%.",
            "Manual fan speed must be between 20% and 95%.",
        )?.let { return it }
        checkedInt(
            "mfan", 20, 95,
            "O limite mínimo da ventoinha deve ficar entre 20% e 95%.",
            "The minimum fan speed must be between 20% and 95%.",
        )?.let { return it }
        checkedInt(
            "mfs", 40, 95,
            "O limite máximo da ventoinha deve ficar entre 40% e 95%.",
            "The maximum fan speed must be between 40% and 95%.",
        )?.let { return it }
        checkedInt(
            "fsp0", 20, 95,
            "A velocidade da ventoinha no modo Clássico 2 deve ficar entre 20% e 95%.",
            "Fan speed in Classic 2 mode must be between 20% and 95%.",
        )?.let { return it }
        checkedInt(
            "mt", 0, 50,
            "O incremento em jogo da ventoinha deve ficar entre 0% e 50%.",
            "The in-game fan speed increase must be between 0% and 50%.",
        )?.let { return it }
        checkedInt(
            "ff", 1, 65535,
            "A porta do servidor FTP deve estar entre 1 e 65535.",
            "The FTP server port must be between 1 and 65535.",
        )?.let { return it }
        if (rawVal("ff")?.toIntOrNull() == 80) {
            return AppLocale.tr("A porta 80 é reservada ao servidor web do console. Escolha outra porta FTP.", "Port 80 is reserved for the console web server. Choose a different FTP port.")
        }
        checkedInt(
            "netp", 1, 65535,
            "A porta do servidor LAN deve estar entre 1 e 65535.",
            "The LAN server port must be between 1 and 65535.",
        )?.let { return it }
        checkedInt(
            "tm", 0, 255,
            "O tempo limite do FTP deve ficar entre 0 e 255 minutos.",
            "The FTP timeout must be between 0 and 255 minutes.",
        )?.let { return it }

        val minFan = rawVal("mfan")?.toIntOrNull()
        val maxFan = rawVal("mfs")?.toIntOrNull()
        if (minFan != null && maxFan != null && minFan > maxFan) {
            return AppLocale.tr("O limite mínimo da ventoinha ($minFan%) não pode ultrapassar o máximo ($maxFan%).", "The minimum fan speed ($minFan%) cannot exceed the maximum ($maxFan%).")
        }
        if (maxFan != null) {
            val manu = rawVal("manu")?.toIntOrNull()
            if (manu != null && manu > maxFan) {
                return AppLocale.tr("A velocidade manual ($manu%) não pode ultrapassar o máximo configurado ($maxFan%).", "Manual fan speed ($manu%) cannot exceed the configured maximum ($maxFan%).")
            }
            val ps2Fan = rawVal("fsp0")?.toIntOrNull()
            if (ps2Fan != null && ps2Fan > maxFan) {
                return AppLocale.tr("A ventoinha do modo Clássico 2 ($ps2Fan%) não pode ultrapassar o máximo ($maxFan%).", "Classic 2 fan speed ($ps2Fan%) cannot exceed the maximum ($maxFan%).")
            }
            val stepFan = rawVal("mt")?.toIntOrNull()
            if (stepFan != null && stepFan > maxFan) {
                return AppLocale.tr("O incremento em jogo ($stepFan%) não pode ultrapassar o máximo ($maxFan%).", "The in-game fan speed increase ($stepFan%) cannot exceed the maximum ($maxFan%).")
            }
        }

        if (isChecked("id1")) {
            val v1 = rawVal("vID1").orEmpty()
            val v2 = rawVal("vID2").orEmpty()
            if (!HEX_16_REGEX.matches(v1) || !HEX_16_REGEX.matches(v2)) {
                return AppLocale.tr("Os dois blocos de IDPS devem ter exatamente 16 dígitos hexadecimais cada.", "Both IDPS blocks must contain exactly 16 hexadecimal digits each.")
            }
        }
        if (isChecked("id2")) {
            val p1 = rawVal("vPS1").orEmpty()
            val p2 = rawVal("vPS2").orEmpty()
            if (!HEX_16_REGEX.matches(p1) || !HEX_16_REGEX.matches(p2)) {
                return AppLocale.tr("Os dois blocos de PSID devem ter exatamente 16 dígitos hexadecimais cada.", "Both PSID blocks must contain exactly 16 hexadecimal digits each.")
            }
        }

        val aip = rawVal("aip").orEmpty()
        if (aip.length > 16 || aip.any { it.isWhitespace() }) {
            return AppLocale.tr("O endereço IP permitido para acesso remoto deve ter no máximo 16 caracteres sem espaços.", "The IP address allowed for remote access can contain up to 16 characters, with no spaces.")
        }
        for (i in 0..4) {
            val host = rawVal("neth$i").orEmpty()
            if (host.length > 16 || host.any { it.isWhitespace() }) {
                return AppLocale.tr("O endereço do servidor de rede #${i + 1} deve ter no máximo 16 caracteres sem espaços.", "The address for network server #${i + 1} can contain up to 16 characters, with no spaces.")
            }
        }
        val autop = rawVal("autop").orEmpty()
        if (autop.isNotEmpty()) {
            if (autop.length > 255) {
                return AppLocale.tr("O caminho do item automático ao iniciar pode ter no máximo 255 caracteres.", "The path to the item loaded at startup can contain up to 255 characters.")
            }
            if (!autop.startsWith("/") && !autop.startsWith("http://", true) && !autop.startsWith("https://", true)) {
                return AppLocale.tr("O caminho de verificação ao iniciar deve começar com '/', 'http://' ou 'https://'.", "The startup path must begin with '/', 'http://', or 'https://'.")
            }
        }
        val hurl = rawVal("hurl").orEmpty()
        if (hurl.length > 255) {
            return AppLocale.tr("A URL da página inicial pode ter no máximo 255 caracteres.", "The home page URL can contain up to 255 characters.")
        }
        val ccbo = rawVal("ccbo").orEmpty()
        if (ccbo.length > 255) {
            return AppLocale.tr("O comando do combo personalizado pode ter no máximo 255 caracteres.", "The custom shortcut command can contain up to 255 characters.")
        }

        for (i in 0..4) {
            val portStr = rawVal("netp$i").orEmpty()
            if (portStr.isNotEmpty()) {
                val port = portStr.toIntOrNull()
                if (port == null || port !in 1..65535) {
                    return AppLocale.tr("A porta do servidor de rede #${i + 1} deve estar entre 1 e 65535.", "The port for network server #${i + 1} must be between 1 and 65535.")
                }
            }
        }
        val fieldsForQuery = fields.map { f ->
            if (f.name.equals("ccbo", ignoreCase = true) && f.value.contains('&')) f.copy(value = "") else f
        }
        val query = buildQueryString(fieldsForQuery)
        if (query.toByteArray(Charsets.UTF_8).size > MAX_SAFE_QUERY_BYTES) {
            return AppLocale.tr("O formulário excede o tamanho seguro de envio do servidor do console.", "The form exceeds the console server's safe submission size.")
        }
        return null
    }

    /** Remove marcas registradas do console de rótulos vindos do HTML do servidor, preservando PS3MAPI. */
    fun sanitizeServerText(raw: String, localized: Boolean = false): String {
        if (raw.isBlank()) return raw
        fun label(pt: String, en: String): String = if (localized) AppLocale.tr(pt, en) else pt
        return raw
            .replace(PS3MAPI_TOKEN, PS3MAPI_SENTINEL)
            .replace(TM_PS3NETSRV, label("Servidor LAN", "LAN server"))
            .replace(TM_PS3MON, label("Monitor do sistema", "System monitor"))
            .replace(TM_PS3HEN, "HEN")
            .replace(TM_PS3ISO, label("Jogos Console", "Console games"))
            .replace(TM_PS2ISO, label("Clássico 2", "Classic 2"))
            .replace(TM_PSXISO, label("Clássico 1", "Classic 1"))
            .replace(TM_PSPISO, label("Portátil", "Portable"))
            .replace(TM_SINGSTAR, label("Karaokê", "Karaoke"))
            .replace(TM_LOCK_PSN, label("Bloquear rede online", "Block online services"))
            .replace(TM_PS3_FULL, "Console")
            .replace(TM_PS2_FULL, label("Clássico 2", "Classic 2"))
            .replace(TM_PSP_FULL, label("Portátil", "Portable"))
            .replace(TM_PS1_FULL, label("Clássico 1", "Classic 1"))
            .replace(TM_PS3_WORD, "Console")
            .replace(TM_PS2_WORD, label("Clássico 2", "Classic 2"))
            .replace(TM_PSP_WORD, label("Portátil", "Portable"))
            .replace(TM_PS1_WORD, label("Clássico 1", "Classic 1"))
            .replace(TM_SONY, label("Sistema", "System"))
            .replace(TM_PSN, label("Rede online", "Online services"))
            .replace(PS3MAPI_SENTINEL, "PS3MAPI")
            .trim()
    }

    private fun extractJsSelectValues(html: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        JS_GET_BY_ID_NUM.findAll(html).forEach { m ->
            val id = m.groupValues[1].lowercase()
            val v = m.groupValues[2].ifEmpty { m.groupValues[3] }.trim()
            if (v.isNotEmpty()) map[id] = v
        }
        JS_GET_BY_ID_STR.findAll(html).forEach { m ->
            val id = m.groupValues[1].lowercase()
            val v = m.groupValues[2].trim()
            if (v.isNotEmpty()) map[id] = v
        }
        JS_GET_BY_ID_XI.find(html)?.let { m ->
            m.groupValues[1].trim().toIntOrNull()?.let { n ->
                map["xi"] = "0x" + n.toString(16).padStart(2, '0')
            }
        }
        return map
    }

    private fun extractJsRadioValues(html: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        JS_RADIO_BS.findAll(html).forEach { m ->
            val idVal = m.groupValues[1].trim()
            val radioName = m.groupValues[2].lowercase()
            if (idVal.isNotEmpty()) map[radioName] = idVal
        }
        return map
    }

    private fun resolveMatchingOptionValue(raw: String, options: List<SetupSelectOption>): String {
        val trimmed = raw.trim()
        options.firstOrNull { it.value.equals(trimmed, ignoreCase = true) }?.let { return it.value }
        val num = trimmed.toIntOrNull()
        if (num != null) {
            val padded = num.toString().padStart(4, '0')
            options.firstOrNull { it.value == padded }?.let { return it.value }
            options.firstOrNull { it.value.toIntOrNull() == num }?.let { return it.value }
        }
        return options.firstOrNull()?.value ?: trimmed
    }

    private fun synthesizeOverclockOptions(name: String): List<SetupSelectOption> {
        val list = mutableListOf(SetupSelectOption("0000", AppLocale.tr("Padrão", "Default")))
        if (name == "gc" || name == "g1") {
            for (mhz in 500..1200 step 50) {
                val code = mhz.toString().padStart(4, '0')
                list += SetupSelectOption(code, "$mhz MHz")
            }
            for (mhz in 450 downTo 300 step 50) {
                val code = mhz.toString().padStart(4, '0')
                list += SetupSelectOption(code, "$mhz MHz")
            }
        } else {
            for (mhz in 650..1200 step 25) {
                val code = mhz.toString().padStart(4, '0')
                list += SetupSelectOption(code, "$mhz MHz")
            }
            for (mhz in 625 downTo 300 step 25) {
                val code = mhz.toString().padStart(4, '0')
                list += SetupSelectOption(code, "$mhz MHz")
            }
        }
        return list
    }

    private fun ensureMtBeforeUmt(fields: List<SetupFormField>): List<SetupFormField> {
        val mtIdx = fields.indexOfFirst { it.name == "mt" }
        val umtIdx = fields.indexOfFirst { it.name == "umt" }
        if (mtIdx < 0 || umtIdx < 0 || mtIdx < umtIdx) return fields
        val mutable = fields.toMutableList()
        val umt = mutable[umtIdx]
        val mt = mutable[mtIdx]
        mutable[umtIdx] = mt
        mutable[mtIdx] = umt
        return mutable
    }

    private fun extractLabel(el: Element): String {
        val id = el.id()
        if (id.isNotBlank()) {
            el.ownerDocument()?.selectFirst("label[for=\"${id.replace("\"", "")}\"]")?.text()?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return el.parent()?.takeIf { it.tagName().equals("label", ignoreCase = true) }?.text()?.trim()
            ?: el.nextSibling()?.toString()?.let { Jsoup.parseBodyFragment(it).text().trim() }?.takeIf { it.length in 1..60 }
            ?: ""
    }

    private fun isSensitiveName(name: String): Boolean = name.lowercase() in SENSITIVE_NAMES

    private fun encodeKey(key: String): String = WebmanUrlCodec.encodeComponent(key)
}
