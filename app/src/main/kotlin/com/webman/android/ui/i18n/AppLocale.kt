package com.webman.android.ui.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.model.AppLanguage
import com.webman.android.model.CatalogNodeType
import com.webman.android.model.ConnectionState
import com.webman.android.model.DashboardBlockId
import com.webman.android.model.FanMode
import com.webman.android.model.FileSortOption
import com.webman.android.model.GamePlatform
import com.webman.android.model.LibraryRefreshMode
import com.webman.android.model.LibraryTab
import com.webman.android.model.PackageAvailability
import com.webman.android.model.PackageOperationStatus
import com.webman.android.model.PackageSource
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.ThemeMode
import com.webman.android.model.TransferDirection
import com.webman.android.model.TransferStatus
import com.webman.android.model.VideoRecPreset
import com.webman.android.model.VisualResourceAction
import com.webman.android.model.VisualResourceType
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.WebmanEdition
import java.util.Locale

/**
 * Gerenciador leve de idioma da interface (pt-BR e en-US), com persistência síncrona
 * para aplicação no `attachBaseContext` e helper `tr(pt, en)` reutilizável na UI, ViewModels e serviços.
 */
object AppLocale {

    private const val PREFS_NAME = "mandroid_locale_sync"
    private const val KEY_LANGUAGE = "app_language"

    @Volatile
    var currentLanguage: AppLanguage = AppLanguage.SYSTEM

    fun resolveSystemLocale(): Locale = try {
        val list = Resources.getSystem().configuration.locales
        if (!list.isEmpty) list[0] else Locale.getDefault()
    } catch (_: Throwable) {
        Locale.getDefault()
    }

    fun resolveLocale(language: AppLanguage = currentLanguage): Locale = when (language) {
        AppLanguage.PT_BR -> Locale.forLanguageTag("pt-BR")
        AppLanguage.EN_US -> Locale.US
        AppLanguage.SYSTEM -> {
            val sys = resolveSystemLocale()
            if (sys.language.equals("pt", ignoreCase = true)) {
                sys
            } else {
                // App oferece pt-BR e en-US: qualquer idioma de sistema não-português usa en-US de modo uniforme.
                Locale.US
            }
        }
    }

    fun isEnglish(language: AppLanguage = currentLanguage): Boolean = when (language) {
        AppLanguage.PT_BR -> false
        AppLanguage.EN_US -> true
        AppLanguage.SYSTEM -> !resolveLocale(AppLanguage.SYSTEM).language.equals("pt", ignoreCase = true)
    }

    fun tr(pt: String, en: String): String = if (isEnglish()) en else pt

    fun readPersistedLanguage(context: Context): AppLanguage {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null)
        return raw?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.SYSTEM
    }

    fun writePersistedLanguage(context: Context, language: AppLanguage) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.name)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val persisted = readPersistedLanguage(base)
        currentLanguage = persisted
        val targetLocale = resolveLocale(persisted)
        Locale.setDefault(targetLocale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        return base.createConfigurationContext(config)
    }
}

fun AppLanguage.localizedOptionLabel(): String = when (this) {
    AppLanguage.SYSTEM -> AppLocale.tr("Seguir idioma do celular", "Follow device language")
    AppLanguage.PT_BR -> "Português (Brasil)"
    AppLanguage.EN_US -> "English (United States)"
}

fun DashboardBlockId.localizedTitle(): String = when (this) {
    DashboardBlockId.DEVICE -> AppLocale.tr("Dispositivo", "Device")
    DashboardBlockId.MOUNTED_GAME -> AppLocale.tr("Jogo montado", "Mounted game")
    DashboardBlockId.LAST_GAME -> AppLocale.tr("Voltar ao último jogo", "Back to last game")
    DashboardBlockId.HOME_APPS -> AppLocale.tr("Jogos e aplicativos", "Games & apps")
    DashboardBlockId.CAROUSEL -> AppLocale.tr("Carrossel experimental", "Experimental carousel")
    DashboardBlockId.PACKAGE_MANAGER -> AppLocale.tr("Gerenciador de pacotes", "Package manager")
    DashboardBlockId.TEMPERATURES_FAN -> AppLocale.tr("Temperaturas e ventilação", "Temperatures & fan")
    DashboardBlockId.STORAGE_MEMORY -> AppLocale.tr("Armazenamento e memória", "Storage & memory")
    DashboardBlockId.QUICK_ACTIONS -> AppLocale.tr("Ações rápidas", "Quick actions")
}

fun DashboardBlockId.localizedDescription(): String = when (this) {
    DashboardBlockId.DEVICE -> AppLocale.tr(
        "Resumo do console conectado e acesso aos detalhes",
        "Connected console summary and access to details",
    )
    DashboardBlockId.MOUNTED_GAME -> AppLocale.tr(
        "Cartão do disco ou jogo atualmente montado",
        "Card for the currently mounted disc or game",
    )
    DashboardBlockId.LAST_GAME -> AppLocale.tr(
        "Atalho rápido para montar o último jogo usado",
        "Quick shortcut to mount the last used game",
    )
    DashboardBlockId.HOME_APPS -> AppLocale.tr(
        "Pasta Meus Jogos e títulos instalados no XMB",
        "My Games folder and XMB installed titles",
    )
    DashboardBlockId.CAROUSEL -> AppLocale.tr(
        "Seleção horizontal de jogos na Tela inicial",
        "Horizontal game picker on the Home screen",
    )
    DashboardBlockId.PACKAGE_MANAGER -> AppLocale.tr(
        "Instalar e gerenciar arquivos .pkg",
        "Install and manage .pkg files",
    )
    DashboardBlockId.TEMPERATURES_FAN -> AppLocale.tr(
        "Leitura de CPU, RSX e controle de fan",
        "CPU/RSX temperature readings and fan control",
    )
    DashboardBlockId.STORAGE_MEMORY -> AppLocale.tr(
        "Uso do disco interno e RAM disponível",
        "Internal drive usage and available RAM",
    )
    DashboardBlockId.QUICK_ACTIONS -> AppLocale.tr(
        "Atualizar jogos, reiniciar e desligar",
        "Refresh games, restart, and shut down",
    )
}

fun PackageSource.localizedTitle(): String = when (this) {
    PackageSource.NETWORK_CONTENT -> AppLocale.tr("Conteúdo da rede", "Network content")
    PackageSource.SYSTEM_STORAGE -> AppLocale.tr("Armazenamento do sistema", "System storage")
    PackageSource.PACKAGES_FOLDER -> AppLocale.tr("Pasta de pacotes", "Packages folder")
    PackageSource.STANDARD_FOLDER -> AppLocale.tr("Pasta padrão", "Standard folder")
    PackageSource.LAN_SERVER -> AppLocale.tr("Servidor LAN", "LAN server")
    PackageSource.THEMES -> AppLocale.tr("Temas (.p3t)", "Themes (.p3t)")
    PackageSource.LOCAL_WEB_SERVER -> AppLocale.tr("Servidor web local", "Local web server")
}

fun PackageSource.localizedSubtitle(): String = when (this) {
    PackageSource.NETWORK_CONTENT -> AppLocale.tr(
        "Itens já baixados pela rede do console",
        "Items already downloaded on the console network queue",
    )
    PackageSource.SYSTEM_STORAGE -> AppLocale.tr(
        "Pasta de pacotes no armazenamento interno",
        "Packages folder on internal storage",
    )
    PackageSource.PACKAGES_FOLDER -> AppLocale.tr(
        "Pasta packages nos dispositivos USB conectados",
        "Packages folder on connected USB drives",
    )
    PackageSource.STANDARD_FOLDER -> AppLocale.tr(
        "Raiz dos dispositivos USB e leitores externos conectados",
        "Root folder of connected USB drives and external readers",
    )
    PackageSource.LAN_SERVER -> AppLocale.tr(
        "Pacotes .pkg disponíveis via servidor de rede local",
        ".pkg files available via local network server",
    )
    PackageSource.THEMES -> AppLocale.tr(
        "Arquivos de tema encontrados no armazenamento e em USB",
        "Theme files found on internal storage and USB drives",
    )
    PackageSource.LOCAL_WEB_SERVER -> AppLocale.tr(
        "Selecionar arquivo .pkg deste celular e servir pela rede local",
        "Pick a .pkg file on this phone and serve it over the local network",
    )
}

fun PackageOperationStatus.localizedLabel(): String = when (this) {
    PackageOperationStatus.IN_PROGRESS -> AppLocale.tr("Em andamento", "In progress")
    PackageOperationStatus.COMPLETED -> AppLocale.tr("Concluído", "Completed")
    PackageOperationStatus.UNCONFIRMED -> AppLocale.tr("Não foi possível confirmar", "Could not confirm")
    PackageOperationStatus.FAILED -> AppLocale.tr("Falhou", "Failed")
}

fun FileSortOption.localizedLabel(): String = when (this) {
    FileSortOption.NAME -> AppLocale.tr("Nome", "Name")
    FileSortOption.SIZE -> AppLocale.tr("Tamanho", "Size")
    FileSortOption.DATE -> AppLocale.tr("Data", "Date")
}

fun LibraryRefreshMode.localizedLabel(): String = when (this) {
    LibraryRefreshMode.FULL_SCAN -> AppLocale.tr("Escanear jogos", "Scan games")
    LibraryRefreshMode.REFRESH_XMB -> AppLocale.tr("Escanear + Atualizar XMB", "Scan + Refresh XMB")
    LibraryRefreshMode.NTFS_REMOUNT -> AppLocale.tr("Remontar volumes NTFS", "Remount NTFS drives")
    LibraryRefreshMode.PREP_NTFS_PRESERVE -> AppLocale.tr(
        "PrepNTFS (preservar cache)",
        "PrepNTFS (preserve cache)",
    )
    LibraryRefreshMode.REBUILD_HTML -> AppLocale.tr("Reconstruir índice HTML", "Rebuild HTML index")
    LibraryRefreshMode.LAUNCHPAD -> AppLocale.tr("Atualizar LaunchPad XML", "Refresh LaunchPad XML")
    LibraryRefreshMode.COVER_ICON0 -> AppLocale.tr("Capas: ICON0", "Covers: ICON0")
    LibraryRefreshMode.COVER_MM -> AppLocale.tr("Capas: multiMAN", "Covers: multiMAN")
    LibraryRefreshMode.COVER_DISC -> AppLocale.tr("Capas: Ícones de disco", "Covers: Disc icons")
    LibraryRefreshMode.COVER_ONLINE -> AppLocale.tr("Capas: Online", "Covers: Online")
}

fun LibraryRefreshMode.localizedDescription(): String = when (this) {
    LibraryRefreshMode.FULL_SCAN -> AppLocale.tr(
        "Atualiza a lista de jogos e mídias em todos os armazenamentos",
        "Refreshes the game and media list across all storage devices",
    )
    LibraryRefreshMode.REFRESH_XMB -> AppLocale.tr(
        "Atualiza a lista e recarrega a coluna de jogos no menu do console",
        "Refreshes the list and reloads the games column in the console menu",
    )
    LibraryRefreshMode.NTFS_REMOUNT -> AppLocale.tr(
        "Redetecta unidades USB em formato NTFS",
        "Re-detects USB drives formatted as NTFS",
    )
    LibraryRefreshMode.PREP_NTFS_PRESERVE -> AppLocale.tr(
        "Escaneia unidades NTFS mantendo cache anterior",
        "Scans NTFS drives while keeping existing cache",
    )
    LibraryRefreshMode.REBUILD_HTML -> AppLocale.tr(
        "Regera a página em cache da biblioteca no console",
        "Rebuilds the cached HTML library page on the console",
    )
    LibraryRefreshMode.LAUNCHPAD -> AppLocale.tr(
        "Reconstroi o catálogo visual do LaunchPad",
        "Rebuilds the visual LaunchPad catalog",
    )
    LibraryRefreshMode.COVER_ICON0 -> AppLocale.tr(
        "Força escaneamento usando o ícone nativo de cada jogo",
        "Forces scan using each game's built-in icon",
    )
    LibraryRefreshMode.COVER_MM -> AppLocale.tr(
        "Força escaneamento usando capas locais do multiMAN",
        "Forces scan using local multiMAN covers",
    )
    LibraryRefreshMode.COVER_DISC -> AppLocale.tr(
        "Força escaneamento usando ícones de disco",
        "Forces scan using disc icons",
    )
    LibraryRefreshMode.COVER_ONLINE -> AppLocale.tr(
        "Força escaneamento permitindo busca de capas online",
        "Forces scan allowing online cover lookup",
    )
}

fun VisualResourceType.localizedLabel(): String = when (this) {
    VisualResourceType.GAMEBOOT -> AppLocale.tr("Abertura de jogo (Gameboot)", "Game intro (Gameboot)")
    VisualResourceType.WALLPAPER -> AppLocale.tr("Papel de parede (Wave)", "Wallpaper (Wave)")
    VisualResourceType.EARTH -> AppLocale.tr("Globo terrestre (Earth)", "Globe (Earth)")
    VisualResourceType.CANYON -> AppLocale.tr("Fundo Canyon", "Canyon background")
    VisualResourceType.LINES -> AppLocale.tr("Linhas do menu (Lines)", "Menu lines (Lines)")
    VisualResourceType.COLDBOOT -> AppLocale.tr("Tela de inicialização (Coldboot)", "Boot screen (Coldboot)")
    VisualResourceType.THEME -> AppLocale.tr("Tema visual aleatório", "Random visual theme")
    VisualResourceType.IMPOSE -> AppLocale.tr("Tela de menu rápido (Impose)", "Quick menu screen (Impose)")
    VisualResourceType.CLOCK -> AppLocale.tr("Indicador de relógio", "Clock indicator")
}

fun VisualResourceAction.localizedLabel(): String = when (this) {
    VisualResourceAction.PREV -> AppLocale.tr("Anterior", "Previous")
    VisualResourceAction.NEXT -> AppLocale.tr("Próximo", "Next")
    VisualResourceAction.RANDOM -> AppLocale.tr("Aleatório", "Random")
    VisualResourceAction.DISABLE -> AppLocale.tr("Desativar", "Disable")
}

fun PackageAvailability.localizedLabel(): String = when (this) {
    PackageAvailability.AVAILABLE -> AppLocale.tr("Disponível", "Available")
    PackageAvailability.CHECKING -> AppLocale.tr("Verificando...", "Checking...")
    PackageAvailability.CHECK_FAILED -> AppLocale.tr("Falha na verificação", "Check failed")
    PackageAvailability.REMOVED -> AppLocale.tr("Indisponível na origem", "Unavailable at source")
    PackageAvailability.UNKNOWN -> AppLocale.tr("Desconhecido", "Unknown")
}

fun VshPluginSlot.localizedName(): String = when (slot) {
    0 -> "Slot 0 (webMAN core)"
    else -> "Slot $slot"
}

fun CatalogNodeType.localizedLabel(): String = when (this) {
    CatalogNodeType.FOLDER -> AppLocale.tr("Pasta", "Folder")
    CatalogNodeType.PACKAGE -> AppLocale.tr("Pacote", "Package")
    CatalogNodeType.LINK -> AppLocale.tr("Link externo", "External link")
}

fun WebmanEndpoints.RestartMode.localizedLabel(): String = when (this) {
    WebmanEndpoints.RestartMode.DEFAULT -> AppLocale.tr("Padrão (reinício normal)", "Default (normal restart)")
    WebmanEndpoints.RestartMode.VSH -> AppLocale.tr("VSH (reinicia apenas interface XMB)", "VSH (XMB interface restart only)")
    WebmanEndpoints.RestartMode.SOFT -> AppLocale.tr("Soft (reinício leve pelo LV2)", "Soft (light restart via LV2)")
    WebmanEndpoints.RestartMode.HARD -> AppLocale.tr("Hard (reinício completo de hardware)", "Hard (full hardware restart)")
    WebmanEndpoints.RestartMode.QUICK -> AppLocale.tr("Rápido (ignora verificação completa)", "Quick (skips full verification)")
}

fun VideoRecPreset.localizedLabel(): String = when (id.lowercase()) {
    "mp4" -> AppLocale.tr("MP4 / AAC", "MP4 / AAC")
    "avc" -> AppLocale.tr("AVC", "AVC")
    "hd" -> AppLocale.tr("HD 720p", "HD 720p")
    "384" -> AppLocale.tr("384k", "384k")
    "1536" -> AppLocale.tr("1536k", "1536k")
    "pcm" -> AppLocale.tr("PCM", "PCM")
    "jpeg" -> AppLocale.tr("MJPEG", "MJPEG")
    else -> this.label
}

fun FanMode.localizedLabel(): String = when (this) {
    FanMode.SYSCON -> AppLocale.tr("SYSCON", "SYSCON")
    FanMode.DYNAMIC -> AppLocale.tr("Dinâmico", "Dynamic")
    FanMode.AUTO2 -> AppLocale.tr("Automático #2", "Auto #2")
    FanMode.MANUAL -> AppLocale.tr("Manual", "Manual")
    FanMode.PS2 -> AppLocale.tr("Modo Clássico", "Classic mode")
}

fun GamePlatform.localizedLabel(): String = when (this) {
    GamePlatform.ALL -> AppLocale.tr("Todos", "All")
    GamePlatform.PS3 -> AppLocale.tr("Console", "Console")
    GamePlatform.PS2 -> AppLocale.tr("Clássico 2", "Classic 2")
    GamePlatform.PS1 -> AppLocale.tr("Clássico 1", "Classic 1")
    GamePlatform.PSP -> AppLocale.tr("Portátil", "Portable")
    GamePlatform.ROM -> AppLocale.tr("ROMs", "ROMs")
    GamePlatform.XMB -> AppLocale.tr("Instalados no XMB", "XMB installed")
    GamePlatform.BLURAY -> AppLocale.tr("Blu-ray", "Blu-ray")
    GamePlatform.DVD -> AppLocale.tr("DVD", "DVD")
    GamePlatform.VIDEO -> AppLocale.tr("Vídeos", "Videos")
}

fun LibraryTab.localizedLabel(): String = when (this) {
    LibraryTab.ALL -> AppLocale.tr("Todos", "All")
    LibraryTab.GAMES -> AppLocale.tr("Jogos", "Games")
    LibraryTab.MOVIES -> AppLocale.tr("Filmes", "Movies")
}

fun ThemeMode.localizedLabel(): String = when (this) {
    ThemeMode.SYSTEM -> AppLocale.tr("Sistema", "System")
    ThemeMode.LIGHT -> AppLocale.tr("Claro", "Light")
    ThemeMode.DARK -> AppLocale.tr("Escuro", "Dark")
}

fun WebmanEdition.localizedLabel(): String = when (this) {
    WebmanEdition.FULL -> "Full"
    WebmanEdition.LITE -> "Lite"
    WebmanEdition.UNKNOWN -> AppLocale.tr("Edição não identificada", "Edition not identified")
}

fun TransferDirection.localizedLabel(): String = when (this) {
    TransferDirection.DOWNLOAD -> AppLocale.tr("Download", "Download")
    TransferDirection.UPLOAD -> AppLocale.tr("Upload", "Upload")
}

fun TransferStatus.localizedLabel(): String = when (this) {
    TransferStatus.IN_PROGRESS -> AppLocale.tr("Em andamento", "In progress")
    TransferStatus.COMPLETED -> AppLocale.tr("Concluído", "Completed")
    TransferStatus.FAILED -> AppLocale.tr("Falhou", "Failed")
    TransferStatus.CANCELLED -> AppLocale.tr("Cancelado", "Cancelled")
}

fun SetupFieldKind.localizedLabel(): String = when (this) {
    SetupFieldKind.CHECKBOX -> AppLocale.tr("Caixa de seleção", "Checkbox")
    SetupFieldKind.RADIO -> AppLocale.tr("Opção única", "Radio")
    SetupFieldKind.TEXT -> AppLocale.tr("Texto", "Text")
    SetupFieldKind.NUMBER -> AppLocale.tr("Número", "Number")
    SetupFieldKind.SELECT -> AppLocale.tr("Lista", "Select")
}

fun SetupSaveImpact.localizedTitle(): String = when (this) {
    SetupSaveImpact.IMMEDIATE -> AppLocale.tr("Configurações salvas", "Settings saved")
    SetupSaveImpact.RELOAD_XMB_OR_REFRESH -> AppLocale.tr("Recarregamento recomendado", "Reload recommended")
    SetupSaveImpact.REBOOT_REQUIRED -> AppLocale.tr("Reinicialização necessária", "Reboot required")
}

fun SetupSaveImpact.localizedBody(): String = when (this) {
    SetupSaveImpact.IMMEDIATE -> AppLocale.tr("As alterações foram confirmadas e aplicadas imediatamente.", "Changes confirmed and applied immediately.")
    SetupSaveImpact.RELOAD_XMB_OR_REFRESH -> AppLocale.tr("Mudanças de varredura, rede ou menu foram salvas. Recarregue o XMB ou a lista de jogos para aplicá-las.", "Scan, network or menu changes saved. Reload XMB or game list to apply.")
    SetupSaveImpact.REBOOT_REQUIRED -> AppLocale.tr("As opções salvas exigem reiniciar o console para passar a valer.", "Saved options require console restart to take effect.")
}

fun ConnectionState.localizedTitle(): String = when (this) {
    is ConnectionState.Disconnected -> AppLocale.tr("Desconectado", "Disconnected")
    is ConnectionState.Connecting -> AppLocale.tr("Conectando...", "Connecting...")
    is ConnectionState.Online -> AppLocale.tr("Conectado", "Connected")
    is ConnectionState.Offline -> AppLocale.tr("Offline", "Offline")
}

fun ConnectionState.localizedSubtitle(): String = when (this) {
    is ConnectionState.Disconnected -> AppLocale.tr("Toque para conectar", "Tap to connect")
    is ConnectionState.Connecting -> AppLocale.tr("Aguardando resposta do console...", "Waiting for console response...")
    is ConnectionState.Online -> status.let {
        AppLocale.tr(
            "Ativo: ${it.firmware ?: "?"} • webMAN MOD ${it.webmanVersion ?: "?"}",
            "Active: ${it.firmware ?: "?"} • webMAN MOD ${it.webmanVersion ?: "?"}",
        )
    }
    is ConnectionState.Offline -> this.reason
}
