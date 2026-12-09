package com.webman.android.data.network

import com.webman.android.ui.i18n.AppLocale

/**
 * Builders puros de URL (caminhos relativos) para o servidor HTTP do webMAN MOD (porta 80).
 *
 * Extraídos do código-fonte do webMAN MOD `1.47.50`:
 * - `include/cpursx.h` / `include/www/www_client.h`
 * - `include/cmd/install.h`, `delete.h`, `mkdir_rmdir.h`, `cp_mv_rn.h`, `dozip_chmod.h`
 * - `include/cmd/pad_combo_play.h`, `extgd.h`, `fixgame.h`, `remap.h`, `dev_blind.h`
 * - `include/ps3mapi/ps3mapi_www.h`
 */
object WebmanEndpoints {

    // --- Saúde / status ---
    const val PING = "/cpursx_ps3"
    const val STATUS = "/cpursx.ps3"
    const val ROOT = "/"
    const val HELP_HTML = "/help.html"

    /** Consultas passivas via API JSON PS3MAPI (só usadas quando Admin já está ativo). */
    const val PS3MAPI_HDD_INFO = "/ps3mapi.ps3?PS3%20GETHDDINFO%20/dev_hdd0"
    const val PS3MAPI_MEM_USED = "/ps3mapi.ps3?PS3%20GETSYSINFO%2017"
    const val POPUP_RAW_MEM_USAGE = "/popup.ps3=@info7"

    // --- Disco / montagem ---
    const val EJECT = "/eject.ps3"
    const val INSERT = "/insert.ps3"
    const val UNMOUNT = "/mount.ps3/unmount"
    const val MOUNT_PREFIX = "/mount.ps3"
    const val MOUNT_AUTOPLAY_PREFIX = "/mount_ps3"
    const val PLAY = "/play.ps3"

    // --- Biblioteca ---
    const val REFRESH = "/refresh.ps3"
    const val REFRESH_XMB = "/refresh.ps3?xmb"
    const val RELOAD_XMB = "/reloadxmb.ps3"
    const val SETUP = "/setup.ps3"

    fun setupPatch(offset: Int, value: Int): String = "$SETUP@$offset=$value"

    /** Constrói URL de salvamento de configuração, exigindo query válida com parâmetros obrigatórios para evitar reset. */
    fun setupSubmit(queryString: String): String {
        val trimmed = queryString.trimStart('?').trim()
        require(trimmed.isNotEmpty() && trimmed.contains("&ic=")) {
            AppLocale.tr(
                "Configuração do webMAN MOD inválida para envio.",
                "Invalid webMAN MOD settings payload.",
            )
        }
        return "$SETUP?$trimmed"
    }

    const val SLIST_BIN = "/dev_hdd0/tmp/wmtmp/slist.bin"
    const val GAMELIST_JS = "/dev_hdd0/xmlhost/game_plugin/gamelist.js"
    const val GAMES_HTML_CACHE = "/dev_hdd0/tmp/wmtmp/games.html"
    const val INDEX = "/index.ps3"
    const val INDEX_REBUILD = "/index.ps3?html"
    const val INDEX_MOBILE = "/index.ps3?mobile"

    // --- Pacotes (.pkg) ---
    /** Preserva o `.pkg` no console após a instalação (`/install_ps3`, ao contrário de `/install.ps3` que apaga). */
    fun installPkgPreserve(path: String): String = "/install_ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    /** Instala e remove o `.pkg` do disco ao concluir (`/install.ps3<path>`). */
    fun installPkgDeleteAfter(path: String): String = "/install.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    /** Instalação condicional: instala apenas se o conteúdo ainda não existir no console (`/install.ps3<path>?`). */
    fun installPkgConditional(path: String): String = "/install.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path)) + "?"

    /** Instala `.pkg` remoto via URL HTTP/HTTPS (máx. 234 caracteres na URL decodificada), preservando o `.pkg`. */
    fun installPkgFromUrl(url: String): String {
        val cleanUrl = url.trim()
        require(
            cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true),
        ) {
            AppLocale.tr(
                "A URL deve começar com http:// ou https://.",
                "The URL must start with http:// or https://.",
            )
        }
        require(cleanUrl.none { it.isWhitespace() || it.code < 32 }) {
            AppLocale.tr(
                "A URL contém espaços ou caracteres inválidos.",
                "The URL contains spaces or invalid characters.",
            )
        }
        require(cleanUrl.length <= MAX_PKG_URL_LEN) {
            AppLocale.tr(
                "A URL excede o limite de $MAX_PKG_URL_LEN caracteres suportado pelo console.",
                "The URL exceeds the $MAX_PKG_URL_LEN-character limit supported by the console.",
            )
        }
        return "/install_ps3?url=" + WebmanUrlCodec.encodeComponent(cleanUrl)
    }

    const val VSH_TASK_DIR = "/dev_hdd0/vsh/task"
    const val HDD_PACKAGES_DIR = "/dev_hdd0/packages"
    const val MAX_PKG_URL_LEN = 234

    // --- Gerenciador de arquivos ---
    fun browseDir(path: String): String =
        if (path.isBlank() || path == "/") ROOT else WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun mkdir(path: String): String = "/mkdir.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun deletePath(path: String): String = "/delete.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun rename(src: String, dst: String): String =
        "/rename.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(src)) + "&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dst))

    fun move(src: String, dst: String): String =
        "/move.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(src)) + "&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dst))

    /** `/copy_ps3` força sobrescrita; `/copy.ps3` evita sobrescrita acidental. */
    fun copy(src: String, dst: String, overwrite: Boolean = false): String =
        (if (overwrite) "/copy_ps3" else "/copy.ps3") +
            WebmanUrlCodec.encodeRawPath(normalizePath(src)) +
            "&to=" +
            WebmanUrlCodec.encodeRawPath(normalizePath(dst))

    fun chmod(path: String): String = "/chmod.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun stat(path: String): String = "/stat.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun doZip(srcDir: String, dstDir: String? = null): String {
        val base = "/dozip.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(srcDir))
        val cleanDst = dstDir?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            ?.let { d ->
                if (d.endsWith(".zip", ignoreCase = true)) {
                    d.substringBeforeLast('/', "").ifBlank { null }
                } else {
                    d
                }
            }
        return if (cleanDst.isNullOrBlank()) base else "$base&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(cleanDst))
    }

    fun unzip(zipPath: String, dstDir: String? = null): String {
        val base = "/unzip.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(zipPath))
        return if (dstDir.isNullOrBlank()) base else "$base&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dstDir))
    }

    fun md5(path: String): String = "/md5.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun viewParamSfo(path: String): String = "/view.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    const val ABORT_COPY = "/copy.ps3\$abort"
    const val MKDIR_DEFAULTS = "/mkdir.ps3"

    fun ripBdvd(dstDir: String = "/dev_hdd0/PS3ISO"): String =
        "/copy.ps3/dev_bdvd&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dstDir))

    fun editRead(path: String): String = "/edit.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun editSave(path: String, text: String): String =
        "/edit.ps3?f=" + WebmanUrlCodec.encodeComponent(normalizePath(path)) +
            "&t=" + WebmanUrlCodec.encodeComponent(text)

    fun searchInDir(dirPath: String, query: String): String =
        browseDir(dirPath) + "?" + WebmanUrlCodec.encodeComponent(query.trim())

    /** Busca recursiva em JSON gerada em FILE_LIST_TXT (`/ps3mapi.ps3/<dir>///^<query>*`). */
    fun searchRecursiveJson(dirPath: String, query: String): String {
        val cleanDir = normalizePath(dirPath).trimEnd('/').ifEmpty { "/dev_hdd0" }
        val encodedDir = WebmanUrlCodec.encodeRawPath(cleanDir)
        val safeQuery = query.trim().replace("/", " ").replace("\\", " ").trim()
        val cleanQuery = WebmanUrlCodec.encodeComponent(safeQuery)
        return "/ps3mapi.ps3$encodedDir///^$cleanQuery*"
    }

    const val INSTALL_PKG_ALL_HDD = "/install_ps3\$all"

    /**
     * Em `include/cmd/install.h`, apenas `/install_ps3$all` suporta remoção automática após instalar
     * em lote (restrito à pasta interna padrão de pacotes). Outras pastas sempre preservam via `/install_ps3`.
     */
    fun installPkgBatch(dirPath: String, deleteAfter: Boolean = false): String {
        val cleanDir = normalizePath(dirPath).trimEnd('/')
        if (deleteAfter && cleanDir == HDD_PACKAGES_DIR) {
            return INSTALL_PKG_ALL_HDD
        }
        return "/install_ps3" + WebmanUrlCodec.encodeRawPath(cleanDir.ifEmpty { HDD_PACKAGES_DIR })
    }

    /**
     * Envia URL remota HTTP/HTTPS para o gerenciador de downloads do console (`include/cmd/download.h`).
     * Invariante C: aceita somente `http://`/`https://`, `to=` antes de `url=`, e URL sem encoding de `:` e `/`.
     */
    fun downloadTo(url: String, toDir: String? = null): String {
        val cleanUrl = url.trim().replace(" ", "%20")
        require(
            cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true),
        ) {
            AppLocale.tr(
                "A URL deve começar com http:// ou https://.",
                "The URL must start with http:// or https://.",
            )
        }
        require(cleanUrl.none { it.isWhitespace() || it.code < 32 }) {
            AppLocale.tr(
                "A URL contém caracteres inválidos.",
                "The URL contains invalid characters.",
            )
        }
        val cleanDir = toDir?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizePath)
        val built = if (cleanDir != null) {
            "/download.ps3?to=$cleanDir&url=$cleanUrl"
        } else {
            "/download.ps3?url=$cleanUrl"
        }
        require(built.length <= MAX_DOWNLOAD_CMD_LEN) {
            AppLocale.tr(
                "A URL excede o limite de $MAX_DOWNLOAD_CMD_LEN caracteres do webMAN MOD.",
                "The URL exceeds webMAN MOD's $MAX_DOWNLOAD_CMD_LEN-character limit.",
            )
        }
        return built
    }

    const val MAX_DOWNLOAD_CMD_LEN = 240
    const val MAX_EDIT_URL_BYTES = 1350

    const val NETSTATUS_FTP = "/netstatus.ps3?ftp"
    const val NETSTATUS_START_FTP = "/netstatus.ps3?start-ftp"

    // --- Funções do webMAN MOD ---
    private val VPAD_SAFE_CHARS = Regex("""^[A-Za-z0-9_|+=.\-]+$""")

    /**
     * Envia botões virtuais para `/pad.ps3?<raw>`.
     * Importante: `www_client.h` NÃO aplica `urldec()` em `/pad.ps3`; `|`, `_` e `+` devem ir crus.
     */
    fun vpad(buttonsRaw: String): String {
        val trimmed = buttonsRaw.trim()
        require(trimmed.isNotEmpty() && VPAD_SAFE_CHARS.matches(trimmed)) {
            AppLocale.tr("Comando VPAD inválido: $buttonsRaw", "Invalid VPAD command: $buttonsRaw")
        }
        return "/pad.ps3?$trimmed"
    }

    const val FPS_TOGGLE = "/fps.ps3"
    const val VSH_PLUGINS_MAPI = "/vshplugin.ps3mapi"
    const val OPEN_VSH_MENU = "/xmb.ps3\$vsh_menu"
    const val OPEN_SLAUNCH = "/xmb.ps3\$slaunch"
    const val DEV_BLIND_STATUS = "/dev_blind?"

    const val XMB_SCREENSHOT_FAST = "/xmb.ps3\$screenshot?show?fast"
    const val XMB_SCREENSHOT_FULL = "/xmb.ps3\$screenshot?show"
    const val ENABLE_INGAME_SCREENSHOT = "/xmb.ps3\$ingame_screenshot"
    const val VIDEO_REC_TOGGLE = "/videorec.ps3"
    const val EXIT_GAME = "/xmb.ps3\$exit"
    const val RELOAD_GAME = "/xmb.ps3\$reloadgame"
    const val RSX_PAUSE = "/xmb.ps3\$rsx_pause"
    const val RSX_CONTINUE = "/xmb.ps3\$rsx_continue"

    fun combo(buttonsRaw: String): String {
        val trimmed = buttonsRaw.trim()
        require(trimmed.isNotEmpty() && VPAD_SAFE_CHARS.matches(trimmed)) {
            AppLocale.tr("Combo inválido: $buttonsRaw", "Invalid combo: $buttonsRaw")
        }
        return "/combo.ps3?$trimmed"
    }

    fun devBlind(enable: Boolean): String = if (enable) "/dev_blind?1" else "/dev_blind?0"

    const val BLOCK_SERVERS = "/xmb.ps3\$block_servers"
    const val RESTORE_SERVERS = "/xmb.ps3\$restore_servers"
    const val DISABLE_SYSCALLS = "/xmb.ps3\$disable_syscalls"
    const val RESTORE_SYSCALLS = "/xmb.ps3\$restore_syscalls"
    const val REFRESH_PREP_NTFS = "/refresh.ps3?prepntfs"

    fun unlockHdd(enable: Boolean): String = if (enable) "/unlockhdd.ps3?enable" else "/unlockhdd.ps3?disable"

    const val FIX_CLOCK = "/fixclock.ps3"
    const val PS3MAPI_CLOCK_INFO = "/ps3mapi.ps3?PS3%20GETCLOCKINFO"
    const val DELETE_WMCONFIG = "/delete.ps3?wmconfig"
    const val DELETE_WMTMP = "/delete.ps3?wmtmp"
    const val DELETE_HISTORY = "/delete.ps3?history"
    const val REBUILD_DB = "/rebuild.ps3"
    const val RECOVERY_MODE = "/recovery.ps3"
    const val NOBD_TOGGLE = "/nobd.ps3"
    const val NOBD_STATUS = "/nobd.ps3?"
    const val MIN_VERSION = "/minver.ps3"
    const val BD_INFO = "/bdinfo.ps3"
    const val CPU_RSX_CHART_HTML = "/dev_hdd0/xmlhost/game_plugin/cpursx.html"
    const val RELOAD_PRX = "/reloadprx.ps3"

    fun loadPrx(path: String): String = "/loadprx.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))
    fun loadPrxNoToggle(path: String): String = "/loadprx_ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))
    fun unloadPrxById(id: String): String = "/unloadprx.ps3?id=" + WebmanUrlCodec.encodeComponent(id.trim())

    const val RSX_CLOCK_PAGE = "/gpuclock.ps3"
    const val PS3MAPI_GET_RSX_CLOCK = "/ps3mapi.ps3?PS3%20GETRSXCLOCK"

    fun setGpuClock(mhz: Int): String = "/gpuclock.ps3?${mhz.coerceIn(300, 1200)}"
    fun setVramClock(mhz: Int): String = "/memclock.ps3?${mhz.coerceIn(300, 1200)}"
    fun setVramClock2(mhz: Int): String = "/memclock2.ps3?${mhz.coerceIn(300, 1200)}"

    fun setRsxClocksAtomic(coreMhz: Int, vramMhz: Int, vram2Mhz: Int? = null): String {
        val c = coreMhz.coerceIn(300, 1200)
        val v1 = vramMhz.coerceIn(300, 1200)
        return if (vram2Mhz != null) {
            val v2 = vram2Mhz.coerceIn(300, 1200)
            "/gpuclock.ps3?$c|$v1|$v2"
        } else {
            "/gpuclock.ps3?$c|$v1"
        }
    }

    /** Calcula ticks RTC UTC em `0x<HEX>` aceito por `/fixclock.ps3` mesmo com console offline. */
    fun fixClockTicks(epochSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val rtc1970 = 0x00DCBFFEFF2BC000L
        val ticks = rtc1970 + epochSeconds.coerceAtLeast(0L) * 1_000_000L
        return "/fixclock.ps3?0x${ticks.toString(16).lowercase()}"
    }

    fun errorLookup(code: String): String {
        val trimmed = code.trim()
        val hexCandidate = trimmed.removePrefix("0x").removePrefix("0X")
        val normalized = if (hexCandidate.length in 4..8 && hexCandidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } &&
            (trimmed.startsWith("0x", ignoreCase = true) || hexCandidate.length == 8 || hexCandidate.any { it in 'a'..'f' || it in 'A'..'F' })
        ) {
            "0x${hexCandidate.lowercase()}"
        } else {
            trimmed
        }
        return "/err.ps3?" + WebmanUrlCodec.encodeComponent(normalized)
    }

    fun netServiceStatus(service: String): String = "/netstatus.ps3?" + WebmanUrlCodec.encodeComponent(service.trim())

    fun netServiceControl(service: String, start: Boolean): String =
        "/netstatus.ps3?${if (start) "start" else "stop"}-" + WebmanUrlCodec.encodeComponent(service.trim())

    fun netServiceReset(service: String): String =
        "/netstatus.ps3?reset-" + WebmanUrlCodec.encodeComponent(service.trim())

    fun remap(src: String, dst: String): String =
        "/remap.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(src)) + "&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dst))

    fun unmap(src: String): String = "/unmap.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(src))

    const val UNMAP_USB000_ALL = "/unmap.ps3/dev_hdd0/game;/unmap.ps3/dev_hdd0/home;/unmap.ps3/dev_usb000"

    const val EXTGD_STATUS = "/extgd.ps3?status"

    fun extgd(enable: Boolean? = null): String = when (enable) {
        true -> "/extgd.ps3?1"
        false -> "/extgd.ps3?0"
        null -> "/extgd.ps3"
    }

    fun fixGame(path: String = "/dev_bdvd"): String = "/fixgame.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    const val WM_APPS_XML = "/dev_hdd0/game/XMBMANPLS/USRDIR/FEATURES/wm_apps.xml"
    const val WEBMAN_PT_XML = "/dev_hdd0/game/XMBMANPLS/USRDIR/FEATURES/webMAN_PT.xml"
    const val WEBMAN_XML = "/dev_hdd0/game/XMBMANPLS/USRDIR/FEATURES/webMAN.xml"
    const val WM_IGNORE_TXT = "/dev_hdd0/tmp/wm_res/wm_ignore.txt"
    const val WM_CUSTOM_COMBO_FILE = "/dev_hdd0/tmp/wm_combo/wm_custom_r2_square"

    fun writeFile(path: String, text: String): String =
        "/write.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path)) + "&t=" + WebmanUrlCodec.encodeComponent(text)

    // --- PS3MAPI ---
    fun buzzer(soundId: Int): String = "/buzzer.ps3mapi?snd=${soundId.coerceIn(0, 9)}"

    /** `color`: 0=Vermelho, 1=Verde, 2=Amarelo. `mode`: 0=Desligado, 1=Ligado, 2=Piscando rápido, 3=Piscando lento... */
    fun led(color: Int, mode: Int): String =
        "/led.ps3mapi?color=${color.coerceIn(0, 2)}&mode=${mode.coerceIn(0, 6)}"

    fun mapiMapPath(src: String, dst: String): String =
        "/mappath.ps3mapi?src=" + WebmanUrlCodec.encodeComponent(normalizePath(src)) +
            "&to=" + WebmanUrlCodec.encodeComponent(if (dst.isBlank()) "" else normalizePath(dst))

    const val GAME_PLUGINS_MAPI = "/gameplugin.ps3mapi"
    const val SYSCALLS_MAPI = "/syscall.ps3mapi"
    const val SYSCALL8_MAPI = "/syscall8.ps3mapi"
    const val SET_IDPS_MAPI = "/setidps.ps3mapi"
    const val SAVE_VSH_PLUGINS_BOOT = "/vshplugin.ps3mapi?s=0"

    fun vshPluginLoad(slot: Int, prxPath: String): String =
        "/vshplugin.ps3mapi?load_slot=${slot.coerceIn(0, 6)}&prx=" +
            WebmanUrlCodec.encodeComponent(normalizePath(prxPath))

    fun vshPluginUnload(slot: Int): String =
        "/vshplugin.ps3mapi?unload_slot=${slot.coerceIn(1, 6)}"

    fun saveVshPluginsFile(slotType: Int): String = "/vshplugin.ps3mapi?s=${slotType.coerceIn(0, 4)}"

    fun setSyscall8Mode(mode: Int): String = "/syscall8.ps3mapi?mode=${mode.coerceIn(0, 5)}"

    fun submitSyscalls(disabledCodes: List<Int>, enableAll: Boolean = false, disableAll: Boolean = false): String {
        val parts = mutableListOf<String>()
        for (sc in disabledCodes.distinct()) parts += "sc$sc=1"
        if (enableAll) parts += "sce=1"
        if (disableAll) parts += "scd=1"
        val q = parts.joinToString("&").ifEmpty { "sce=0" }
        return "/syscall.ps3mapi?$q"
    }

    fun setIdpsPsid(idps1: String?, idps2: String?, psid1: String?, psid2: String?): String {
        val parts = mutableListOf<String>()
        if (!idps1.isNullOrBlank() && !idps2.isNullOrBlank()) {
            parts += "idps1=${WebmanUrlCodec.encodeComponent(idps1.trim().uppercase())}"
            parts += "idps2=${WebmanUrlCodec.encodeComponent(idps2.trim().uppercase())}"
        }
        if (!psid1.isNullOrBlank() && !psid2.isNullOrBlank()) {
            parts += "psid1=${WebmanUrlCodec.encodeComponent(psid1.trim().uppercase())}"
            parts += "psid2=${WebmanUrlCodec.encodeComponent(psid2.trim().uppercase())}"
        }
        return if (parts.isEmpty()) SET_IDPS_MAPI else "$SET_IDPS_MAPI?${parts.joinToString("&")}"
    }

    fun gamePluginsForProcess(pidHex: String): String =
        "/gameplugin.ps3mapi?proc=${WebmanUrlCodec.encodeComponent(pidHex.trim())}"

    fun gamePluginLoad(pidHex: String, slot: Int, prxPath: String): String =
        "/gameplugin.ps3mapi?proc=${WebmanUrlCodec.encodeComponent(pidHex.trim())}&load_slot=$slot&prx=" +
            WebmanUrlCodec.encodeComponent(normalizePath(prxPath))

    fun gamePluginUnload(pidHex: String, moduleSlotHex: String, sysFlag: Int = 0): String =
        "/gameplugin.ps3mapi?proc=${WebmanUrlCodec.encodeComponent(pidHex.trim())}&unload_slot=" +
            WebmanUrlCodec.encodeComponent(moduleSlotHex.trim()) +
            "&sys=${sysFlag.coerceIn(0, 2)}"

    const val ARTEMIS_HOME = "/artemis.ps3"
    const val ARTEMIS_ATTACH = "/artemis.ps3?attach"
    const val ARTEMIS_DETACH = "/artemis.ps3?detach"
    const val ARTEMIS_CODELIST_FILE = "/dev_hdd0/tmp/art.txt"
    const val ARTEMIS_SLOT_L2_URL = "/artemis.ps3/dev_hdd0/tmp/art_l2.txt"
    const val ARTEMIS_SLOT_R2_URL = "/artemis.ps3/dev_hdd0/tmp/art_r2.txt"
    const val ARTEMIS_SLOT_L2_FILE = "/dev_hdd0/tmp/art_l2.txt"
    const val ARTEMIS_SLOT_R2_FILE = "/dev_hdd0/tmp/art_r2.txt"
    const val ARTEMIS_LOG_FILE = "/dev_hdd0/tmp/art.log"

    fun artemisLoadNcl(nclPath: String): String =
        "/artemis.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(nclPath))

    /** Nota: `artemis.h` descarta `?f=&t=`; gravação deve passar por `/edit.ps3?f=...&t=...`. */
    fun artemisSave(path: String, code: String): String = editSave(path, code)

    // --- Diagnóstico, Kernel Plugins, Memória, KLIC e Identidade (1.47.50 Full) ---
    const val PS3MAPI_CORE_VERSION = "/ps3mapi.ps3?CORE%20GETVERSION"
    const val PS3MAPI_SERVER_VERSION = "/ps3mapi.ps3?SERVER%20GETVERSION"
    const val PS3MAPI_FW_VERSION = "/ps3mapi.ps3?PS3%20GETFWVERSION"
    const val PS3MAPI_FW_TYPE = "/ps3mapi.ps3?PS3%20GETFWTYPE"
    fun ps3mapiSysInfo(code: Int): String = "/ps3mapi.ps3?PS3%20GETSYSINFO%20$code"

    const val KERNEL_PLUGINS_MAPI = "/kernelplugin.ps3mapi"
    fun kernelPluginLoad(slot: Int, binPath: String): String =
        "/kernelplugin.ps3mapi?load_slot=${slot.coerceIn(0, 1)}&prx=" +
            WebmanUrlCodec.encodeComponent(normalizePath(binPath))

    fun kernelPluginUnload(slot: Int = 1): String =
        "/kernelplugin.ps3mapi?unload_slot=${slot.coerceIn(1, 1)}"

    fun saveKernelPluginsBoot(noCobra: Boolean = false): String =
        "/kernelplugin.ps3mapi?s=${if (noCobra) 1 else 0}"

    fun getMemHex(proc: String, addrHex: String, len: Int = 256): String =
        "/getmem.ps3mapi?proc=${WebmanUrlCodec.encodeComponent(proc.trim())}" +
            "&addr=${WebmanUrlCodec.encodeComponent(addrHex.trim().removePrefix("0x").removePrefix("0X"))}" +
            "&len=${len.coerceIn(1, 256)}"

    fun peekLv(level: Int, addrHex: String): String {
        val clean = addrHex.trim().removePrefix("0x").removePrefix("0X")
        return (if (level <= 1) "/peek.lv1?" else "/peek.lv2?") + WebmanUrlCodec.encodeComponent(clean)
    }

    fun findLv(level: Int, addrHex: String, pattern: String): String {
        val clean = addrHex.trim().removePrefix("0x").removePrefix("0X")
        return (if (level <= 1) "/find.lv1?" else "/find.lv2?") +
            WebmanUrlCodec.encodeComponent(clean) +
            "&" + WebmanUrlCodec.encodeComponent(pattern.trim())
    }

    fun dumpMemory(target: String): String = when (target.lowercase()) {
        "lv1" -> "/dump.ps3?lv1"
        "lv2" -> "/dump.ps3?lv2"
        "rsx" -> "/dump.ps3?rsx"
        else -> "/dump.ps3?lv2"
    }

    const val KLIC_STATUS = "/klic.ps3"
    const val KLIC_LOG_NOW = "/klic.ps3?log"
    const val KLIC_AUTO = "/klic.ps3?auto"
    const val KLIC_OFF = "/klic.ps3?off"
    const val KLIC_LOG_FILE = "/dev_hdd0/klic.log"

    const val BACKUP_CONSOLE_ID = "/consoleid.ps3"
    const val BACKUP_IDPS = "/idps.ps3"
    const val BACKUP_PSID = "/psid.ps3"
    const val SHOW_IDPS_TV = "/xmb.ps3\$show_idps"

    fun beep(index: Int): String = "/beep.ps3?${index.coerceIn(1, 9)}"
    fun playRcoSound(soundName: String): String = "/play.ps3?" + WebmanUrlCodec.encodeComponent(soundName.trim())

    // --- Rodapé Funções ---
    const val QUIT_WEBMAN = "/quit.ps3"
    const val UNINSTALL_WEBMAN = "/delete.ps3?uninstall"

    // --- Energia ---
    const val RESTART = "/restart.ps3"
    const val SHUTDOWN = "/shutdown.ps3"

    // --- Nome do console (exigem admin) ---
    const val XREGISTRY_SYS = "/dev_flash2/etc/xRegistry.sys"
    const val XREGISTRY_NICKNAME = "/xmb.ps3\$xregistry(/setting/system/nickname)"

    // --- Limites aplicados pelo próprio webMAN ---
    const val MIN_MANUAL_FAN = 20
    const val MAX_MANUAL_FAN = 95
    const val MIN_DYNAMIC_TEMP = 40
    const val MAX_DYNAMIC_TEMP = 85

    // --- Fan (todas respondem com a página /cpursx.ps3 atualizada) ---
    fun fanSyscon(): String = "$STATUS?fan=0"
    fun fanAuto2(): String = "$STATUS?fan=2"
    fun fanModeDynamic(): String = "$STATUS?mode=dynamic"
    fun fanModeManual(): String = "$STATUS?mode=manual"

    fun fanManual(percent: Int): String =
        "$STATUS?fan=${percent.coerceIn(MIN_MANUAL_FAN, MAX_MANUAL_FAN)}"

    fun fanMaxTemp(tempC: Int): String =
        "$STATUS?max=${tempC.coerceIn(MIN_DYNAMIC_TEMP, MAX_DYNAMIC_TEMP)}"

    fun fanStep(up: Boolean): String = if (up) "$STATUS?up" else "$STATUS?dn"

    // --- Montagem ---
    fun stripMountPrefix(mountUrlOrPath: String): String {
        var p = mountUrlOrPath.trim()
        val prefixes = listOf("/mount.ps3", "/mount_ps3", "/mount.ps2", "/mount_ps2", "/play.ps3")
        for (prefix in prefixes) {
            if (p.startsWith(prefix, ignoreCase = true)) {
                p = p.substring(prefix.length)
                break
            }
        }
        if (p.isNotEmpty() && !p.startsWith("/")) p = "/$p"
        return WebmanUrlCodec.sanitizeEncodedPath(p)
    }

    fun mount(mountUrlOrPath: String): String = MOUNT_PREFIX + stripMountPrefix(mountUrlOrPath)

    fun mountRawPath(path: String): String = MOUNT_PREFIX + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    /** Montagem avançada (`/mount.ps3<path>?random=0&...`): `?random=0` vem sempre antes das flags. */
    fun mountWithOptions(
        mountUrlOrPath: String,
        autoPlay: Boolean = false,
        offline: Boolean = false,
        ps2Emu: String? = null,
        toAppHome: Boolean = false,
    ): String {
        val base = stripMountPrefix(mountUrlOrPath)
        val hasExtra = offline || !ps2Emu.isNullOrBlank() || toAppHome
        if (autoPlay && !hasExtra) return mountAndPlay(mountUrlOrPath)
        if (!hasExtra) return MOUNT_PREFIX + base
        return buildString {
            append(if (autoPlay) MOUNT_AUTOPLAY_PREFIX else MOUNT_PREFIX)
            append(base)
            append("?random=0")
            if (offline) append("&offline=1")
            if (!ps2Emu.isNullOrBlank()) append("&emu=").append(WebmanUrlCodec.encodeComponent(ps2Emu.trim()))
            if (toAppHome) append("&to=/app_home")
        }
    }

    fun mountAndPlay(mountUrlOrPath: String): String {
        val path = stripMountPrefix(mountUrlOrPath)
        return if (path.startsWith("/net")) MOUNT_AUTOPLAY_PREFIX + path else PLAY + path
    }

    private val PLAY_TITLE_ID_REGEX = Regex("""^(?:[A-Za-z0-9]{4}[-_]?\d{5}|[A-Za-z0-9_]{9})$""")
    private val PLAY_ALIASES = setOf("movian", "remoteplay", "retro", "multiman", "rebug")

    fun playTitleOrSearch(query: String): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return PLAY
        if (trimmed.startsWith("/")) return PLAY + WebmanUrlCodec.encodeRawPath(trimmed)
        val lower = trimmed.lowercase()
        return when {
            lower in PLAY_ALIASES || lower.startsWith("snd_") || lower.contains("col=") ->
                "/play.ps3?" + WebmanUrlCodec.encodeComponent(trimmed)
            PLAY_TITLE_ID_REGEX.matches(trimmed) ->
                "/play.ps3?" + WebmanUrlCodec.encodeComponent(trimmed.uppercase())
            else ->
                "/play.ps3/" + WebmanUrlCodec.encodeComponent(trimmed)
        }
    }

    fun mountSearch(query: String): String = "/mount.ps3?" + WebmanUrlCodec.encodeComponent(query.trim())

    // --- Biblioteca & Mídia avançada (1.47.50 Full) ---
    fun refresh(reloadXmb: Boolean): String = if (reloadXmb) REFRESH_XMB else REFRESH
    fun refreshProfile(profile: Int): String = "/refresh.ps3?${profile.coerceIn(0, 5)}"
    const val REFRESH_NTFS = "/refresh.ps3?ntfs"
    const val REFRESH_PREP_NTFS_PRESERVE = "/refresh.ps3?prepntfs(0)"
    fun refreshCoverMode(mode: String): String = "/refresh.ps3?cover=" + WebmanUrlCodec.encodeComponent(mode.trim().lowercase())
    const val REFRESH_LAUNCHPAD = "/index.ps3?launchpad"

    fun mountPs2DiscSwap(isoPath: String): String =
        "/mount.ps2" + WebmanUrlCodec.encodeRawPath(normalizePath(isoPath))

    fun bdInfoForPath(path: String): String =
        "/bdinfo.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    // --- Arquivos avançados (1.47.50 Full) ---
    fun hexView(path: String, offsetHex: String = "0", find: String? = null): String {
        val cleanOffset = offsetHex.trim().removePrefix("0x").removePrefix("0X").ifBlank { "0" }
        val base = "/hexview.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path)) + "&offset=" + cleanOffset
        val q = find?.trim()?.takeIf { it.isNotEmpty() } ?: return base
        return "$base&find=" + WebmanUrlCodec.encodeComponent(q)
    }

    fun patchParamSfo(path: String, key: String, operator: String = "=", value: String): String {
        val allowedOp = when (operator.trim()) {
            "=", "|=", "&=", "^=", "+=", "-=" -> operator.trim()
            else -> "="
        }
        return "/view.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path)) +
            "?" + WebmanUrlCodec.encodeComponent(key.trim().uppercase()) +
            allowedOp +
            WebmanUrlCodec.encodeComponent(value.trim())
    }

    fun rmdir(path: String): String = "/rmdir.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    fun swapFiles(src: String, dst: String): String =
        "/swap.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(src)) + "&to=" + WebmanUrlCodec.encodeRawPath(normalizePath(dst))

    fun chmodWithMode(path: String, octalMode: String): String {
        val clean = octalMode.trim().filter { it in '0'..'7' }.ifBlank { "777" }
        return "/chmod.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(path)) + "&mode=$clean"
    }

    // --- Notificações ---
    const val POPUP_INFO_ONCE = "/popup.ps3"
    const val POPUP_INFO_PERSIST_ON = "/popup.ps3\$"
    const val POPUP_INFO_PERSIST_OFF = "/popup.ps3*"
    const val POPUP_VERSION = "/popup.ps3?"
    const val POPUP_OVERLAY_OFF = "/popup.ps3@"

    fun popup(message: String): String = "/popup.ps3?" + WebmanUrlCodec.encodeComponent(message.trim())

    fun popupOverlay(message: String): String = "/popup.ps3@" + WebmanUrlCodec.encodeComponent(message.trim())

    fun popupCustom(
        message: String,
        icon: Int? = null,
        sound: Int? = null,
        bottomBar: Boolean = false,
    ): String {
        val encoded = WebmanUrlCodec.encodeComponent(message.trim())
        return buildString {
            append(if (bottomBar) "/popup.ps3*" else "/popup.ps3?")
            append(encoded)
            if (!bottomBar && icon != null) {
                append("&icon=").append(icon.coerceIn(0, 50))
            }
            if (sound != null) {
                append("&snd=").append(sound.coerceIn(0, 9))
            }
        }
    }

    fun popupPersistent(message: String): String = "/popup.ps3$" + WebmanUrlCodec.encodeComponent(message.trim())

    // --- Navegador, XMB, BGM, Visuais e gravação ---
    fun openConsoleBrowser(url: String, useWebkit: Boolean = false): String {
        val escaped = url.trim()
            .replace("%", "%25")
            .replace("+", "%2B")
            .replace(" ", "%20")
        return (if (useWebkit) "/webkit.ps3?" else "/browser.ps3?") + escaped
    }

    fun openSilkBrowser(url: String): String {
        val escaped = url.trim()
            .replace("%", "%25")
            .replace("+", "%2B")
            .replace(" ", "%20")
        return "/silk.ps3?$escaped"
    }

    fun saveScreenshotToDisk(path: String): String =
        "/xmb.ps3\$screenshot" + WebmanUrlCodec.encodeRawPath(normalizePath(path))

    const val ENTER_BUTTON_CROSS = "/pad.ps3?cross=enter"
    const val ENTER_BUTTON_CIRCLE = "/pad.ps3?circle=enter"
    const val ENTER_BUTTON_SWAP = "/pad.ps3?cross=swap"

    fun visualResource(type: String, action: String): String {
        val safeType = when (type.lowercase()) {
            "gameboot", "wallpaper", "earth", "canyon", "lines",
            "coldboot", "theme", "impose", "clock" -> type.lowercase()
            else -> "wallpaper"
        }
        return "/$safeType.ps3?" + WebmanUrlCodec.encodeComponent(action.trim().lowercase())
    }

    const val RESTART_WITH_SCAN = "/restart.ps3?0"
    const val QUIT_WEBMAN_SYSCON = "/quit.ps3?0"
    const val QUIT_WEBMAN_CLASSIC2 = "/quit.ps3?1"
    const val DELETE_WMRESET = "/delete.ps3?wmreset"

    fun unlockHddGranular(percent: Int, optimize: Boolean = false): String =
        "/unlockhdd.ps3?${percent.coerceIn(1, 9)}&opt=${if (optimize) 1 else 0}"

    const val TOGGLE_PS2_EMU = "/xmb.ps3\$ps2emu"
    const val TOGGLE_PS2_NETEMU = "/xmb.ps3\$ps2_netemu"
    const val CLASSIC_PS2_ENABLE = "/xmb.ps3\$enable_classic_ps2_mode"
    const val CLASSIC_PS2_DISABLE = "/xmb.ps3\$disable_classic_ps2_mode"

    fun usbFakeEject(usbPath: String): String = "/xmb.ps3\$eject" + WebmanUrlCodec.encodeRawPath(normalizePath(usbPath))
    fun usbFakeInsert(usbPath: String): String = "/xmb.ps3\$insert" + WebmanUrlCodec.encodeRawPath(normalizePath(usbPath))
    fun runScript(scriptPath: String): String = "/play.ps3" + WebmanUrlCodec.encodeRawPath(normalizePath(scriptPath))

    const val NETSTATUS_ALL_START = "/netstatus.ps3?start"
    const val NETSTATUS_ALL_STOP = "/netstatus.ps3?stop"
    const val NETSTATUS_ALL_RESET = "/netstatus.ps3?reset"
    const val NETSTATUS_NETWORK = "/netstatus.ps3?"

    const val AUTOEXEC_BAT = "/dev_hdd0/autoexec.bat"
    const val BOOT_INIT_TXT = "/dev_hdd0/boot_init.txt"
    const val ONXMB_BAT = "/dev_hdd0/onxmb.bat"
    const val INGAME_BAT = "/dev_hdd0/ingame.bat"
    const val LOG_TXT = "/dev_hdd0/tmp/log.txt"
    const val WM_ONLINE_IDS_TXT = "/dev_hdd0/tmp/wm_res/wm_online_ids.txt"
    const val WM_OFFLINE_IDS_TXT = "/dev_hdd0/tmp/wm_res/wm_offline_ids.txt"
    const val ROMS_EXTENSIONS_TXT = "/dev_hdd0/tmp/wm_res/roms_extensions.txt"
    const val ROMS_PATHS_TXT = "/dev_hdd0/tmp/wm_res/roms_paths.txt"

    const val XMB_HOME = "/xmb.ps3\$home"
    const val XMB_HOME_REFRESH = "/xmb.ps3\$home*"
    const val XMB_EJECT = "/xmb.ps3\$eject"
    const val XMB_INSERT = "/xmb.ps3\$insert"
    const val XMB_MUSIC = "/xmb.ps3\$music"
    const val XMB_VIDEO = "/xmb.ps3\$video"

    const val SYS_BGM_STATUS = "/sysbgm.ps3?status"

    fun setSysBgm(enable: Boolean?): String = when (enable) {
        true -> "/sysbgm.ps3?enable"
        false -> "/sysbgm.ps3?disable"
        null -> "/sysbgm.ps3"
    }

    fun videoRec(presetQuery: String? = null): String =
        if (presetQuery.isNullOrBlank()) VIDEO_REC_TOGGLE else "/videorec.ps3?${presetQuery.trim().trimStart('?')}"

    // --- Energia ---
    enum class RestartMode(val query: String) { DEFAULT(""), VSH("?vsh"), SOFT("?soft"), HARD("?hard"), QUICK("?quick") }

    fun restart(mode: RestartMode = RestartMode.DEFAULT): String = RESTART + mode.query

    fun shutdown(powerOff: Boolean = false): String = if (powerOff) "$SHUTDOWN?off" else SHUTDOWN

    // --- Admin ---
    const val ADMIN_STATUS = "/admin.ps3?"
    const val ADMIN_DISABLE = "/admin.ps3?0"
    fun adminEnable(password: String): String = "/admin.ps3?enable&pwd=" + WebmanUrlCodec.encodeComponent(password)

    private fun normalizePath(path: String): String {
        val trimmed = path.trim()
        return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    }

    internal val allPatterns: List<Regex> get() = listOf(VPAD_SAFE_CHARS, PLAY_TITLE_ID_REGEX)
}

/** Codificação compatível com `urldec()`/`urlenc_ex()` do webMAN MOD. */
object WebmanUrlCodec {

    private const val HEX = "0123456789ABCDEF"

    private fun isUnreserved(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_' || c == '.' || c == '~'

    fun encodeComponent(value: String): String = buildString {
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val c = (b.toInt() and 0xFF).toChar()
            if (b >= 0 && isUnreserved(c)) append(c) else appendHex(b)
        }
    }

    fun encodeRawPath(path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        return buildString {
            for (b in path.toByteArray(Charsets.UTF_8)) {
                val i = b.toInt() and 0xFF
                val c = i.toChar()
                val safe = b >= 0 && i > 0x20 && i != 0x7F && c !in "%+#?&\"'<>\\^`{|}"
                if (safe) append(c) else appendHex(b)
            }
        }
    }

    fun sanitizeEncodedPath(path: String): String = buildString {
        for (c in path) {
            when (c) {
                ' ' -> append("%20")
                '#' -> append("%23")
                '"' -> append("%22")
                else -> append(c)
            }
        }
    }

    fun decode(value: String): String {
        if (!value.contains('%') && !value.contains('+')) return value
        val out = java.io.ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '+' -> { out.write(' '.code); i++ }
                c == '%' && i + 2 < value.length &&
                    hexVal(value[i + 1]) >= 0 && hexVal(value[i + 2]) >= 0 -> {
                    out.write(hexVal(value[i + 1]) * 16 + hexVal(value[i + 2]))
                    i += 3
                }
                else -> {
                    val bytes = c.toString().toByteArray(Charsets.UTF_8)
                    out.write(bytes, 0, bytes.size)
                    i++
                }
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun hexVal(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    private fun StringBuilder.appendHex(b: Byte) {
        val i = b.toInt() and 0xFF
        append('%').append(HEX[i shr 4]).append(HEX[i and 0x0F])
    }
}
