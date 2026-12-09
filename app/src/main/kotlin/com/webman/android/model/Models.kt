package com.webman.android.model

import kotlinx.serialization.Serializable

/** Console PS3 salvo pelo usuário. Persistido em JSON via DataStore. */
@Serializable
data class Ps3Profile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = DEFAULT_PORT,
    val adminPassword: String = "",
    val isActive: Boolean = false,
) {
    /** URL base sem barra final, ex.: `http://192.168.1.100` ou `http://192.168.1.100:8080`. */
    val baseUrl: String
        get() = if (port == DEFAULT_PORT) "http://$host" else "http://$host:$port"

    /** Resolve um caminho relativo do PS3 (ex.: ícone `/dev_hdd0/.../ICON0.PNG`) em URL absoluta. */
    fun resolveUrl(path: String): String = when {
        path.isBlank() -> ""
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("/") -> baseUrl + path
        else -> "$baseUrl/$path"
    }

    companion object {
        const val DEFAULT_PORT = 80
    }
}

/** Chave única de conexão para detectar troca de console, endpoint ou credencial admin. */
fun Ps3Profile.connectionKey(): String = "$id|$baseUrl|$adminPassword"

/** Modos de ventoinha do webMAN MOD (`/cpursx.ps3?fan=` / `?mode=`). */
enum class FanMode {
    SYSCON,
    DYNAMIC,
    AUTO2,
    MANUAL,
    PS2,
}

/**
 * Plataforma/categoria real da biblioteca do webMAN MOD
 * (`slist.bin` type: 1=PS1, 2=PS2, 3=PS3, 4=PSP, 5=VID, 6=ROM).
 */
enum class GamePlatform {
    ALL,
    PS3,
    PS2,
    PS1,
    PSP,
    ROM,
    XMB,
    BLURAY,
    DVD,
    VIDEO;

    val isGameCategory: Boolean
        get() = this == PS3 || this == PS2 || this == PS1 || this == PSP || this == ROM || this == XMB

    val isMovieCategory: Boolean
        get() = this == BLURAY || this == DVD || this == VIDEO

    companion object {
        /** Converte o byte `type` do `slist.bin`, diferenciando Blu-ray/DVD/Vídeo pelo caminho. */
        fun fromSlistType(type: Int, path: String = ""): GamePlatform = when (type) {
            1 -> PS1
            2 -> PS2
            3 -> PS3
            4 -> PSP
            5 -> inferVideoPlatform(path)
            6 -> ROM
            else -> PS3
        }

        fun inferVideoPlatform(path: String): GamePlatform {
            val upper = path.uppercase()
            return when {
                upper.contains("/BDISO/") || upper.contains(".NTFS[BDISO]") -> BLURAY
                upper.contains("/DVDISO/") || upper.contains(".NTFS[DVDISO]") -> DVD
                else -> VIDEO
            }
        }
    }
}

/** Abas principais da Biblioteca (Todos, Jogos, Filmes). */
enum class LibraryTab {
    ALL,
    GAMES,
    MOVIES,
}

/** Edição do plugin webMAN MOD identificada a partir do rodapé HTTP. */
enum class WebmanEdition { FULL, LITE, UNKNOWN }

/** Detalhamento estruturado do histórico de uso (Runtime). */
data class RuntimeBreakdown(
    val totalDuration: String? = null,
    val powerOnCount: Int? = null,
    val powerOffCount: Int? = null,
    val unexpectedShutdownCount: Int? = null,
)

/** Organização da lista de jogos na Biblioteca. */
enum class LibraryOrganization { FULL_LIST, BY_FOLDER }

/** Grupo de jogos por pasta real informada pelo servidor. */
data class LibraryFolderGroup(
    val folderKey: String,
    val displayTitle: String,
    val games: List<GameItem>,
)

/** Idioma da interface do aplicativo. */
@Serializable
enum class AppLanguage {
    SYSTEM,
    PT_BR,
    EN_US,
}

/** Estado verificado de operação de pacote no console. */
enum class PackageOperationStatus {
    IN_PROGRESS,
    COMPLETED,
    UNCONFIRMED,
    FAILED,
}

/** Resultado detalhado com confirmação de estado para instalação/exclusão de pacotes. */
data class PackageOperationResult(
    val status: PackageOperationStatus,
    val detail: String,
    val installTargetPath: String? = null,
)

/** Preferências do plugin webMAN MOD lidas/aplicadas via `/setup.ps3`. */
data class WebmanPluginSettings(
    val disableStartupScan: Boolean? = null,
    val groupXmbContent: Boolean? = null,
    val showTitleId: Boolean? = null,
    val loadLastGame: Boolean? = null,
    val disableStartupNotify: Boolean? = null,
    val disableTempWarnings: Boolean? = null,
    val dynamicMaxTempC: Int? = null,
)

/** Jogo/disco atualmente montado ou em execução. Caminhos são relativos ao PS3 (iniciam com `/`). */
data class MountedGame(
    val titleId: String = "",
    val title: String = "",
    val path: String = "",
    val iconPath: String = "",
    val isRunning: Boolean = false,
)

/** Último jogo montado com sucesso em um console específico. */
@Serializable
data class LastMountedGame(
    val title: String,
    val titleId: String = "",
    val mountUrl: String,
    val path: String,
    val iconPath: String = "",
    val timestampMs: Long = 0L,
)

/** Alerta remoto de superaquecimento quando exposto pelo plugin webMAN MOD. */
data class RemoteOverheatAlert(
    val component: String? = null,
    val tempC: Int? = null,
    val message: String,
)

/** Snapshot completo de `/cpursx.ps3` (e métricas opcionais de armazenamento/memória). Campos ausentes ficam nulos/vazios. */
data class SystemStatus(
    val cpuTempC: Int? = null,
    val rsxTempC: Int? = null,
    val cpuTempF: Int? = null,
    val rsxTempF: Int? = null,
    val fanSpeedPercent: Int? = null,
    val fanHex: String? = null,
    val fanMode: FanMode? = null,
    val dynamicMaxTempC: Int? = null,
    val manualFanPercent: Int? = null,
    val freeRamKb: Long? = null,
    val isXmb: Boolean = true,
    val freeHddText: String? = null,
    val usbDrives: List<String> = emptyList(),
    val mountedGame: MountedGame? = null,
    val playTime: String? = null,
    val uptime: String? = null,
    val totalRuntime: String? = null,
    val firmware: String? = null,
    val webmanVersion: String? = null,
    val isAdmin: Boolean = false,
    val webmanEdition: WebmanEdition = WebmanEdition.UNKNOWN,
    val hddFreeBytes: Long? = null,
    val hddTotalBytes: Long? = null,
    val usedRamKb: Long? = null,
    val totalRamKb: Long? = null,
    val runtimeBreakdown: RuntimeBreakdown? = null,
    val canInsertDisc: Boolean = false,
    val remoteOverheatAlert: RemoteOverheatAlert? = null,
    val remoteOverheatSupported: Boolean = false,
    val rsxCoreClockMhz: Int? = null,
    val rsxVramClockMhz: Int? = null,
    val rsxVramClock2Mhz: Int? = null,
    val overclockSupported: Boolean = false,
    val activeTask: ConsoleBackgroundTask? = null,
    val syscallsRemoved: Boolean = false,
    val capturedAtMs: Long = 0L,
)

/** Item da biblioteca (Jogos, Discos, Filmes, ROMs). */
data class GameItem(
    val id: String,
    val title: String,
    val titleId: String = "",
    val platform: GamePlatform,
    val mountUrl: String,
    val path: String,
    val iconPath: String = "",
    val isXmbInstalled: Boolean = false,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Blocos personalizáveis da Tela inicial. */
@Serializable
enum class DashboardBlockId(val title: String, val description: String) {
    DEVICE("Dispositivo", "Resumo do console conectado e acesso aos detalhes"),
    MOUNTED_GAME("Jogo montado", "Cartão do disco ou jogo atualmente montado"),
    LAST_GAME("Voltar ao último jogo", "Atalho rápido para montar o último jogo usado"),
    HOME_APPS("Jogos e aplicativos", "Pasta Meus Jogos e títulos instalados no XMB"),
    CAROUSEL("Carrossel experimental", "Seleção horizontal de jogos na Tela inicial"),
    PACKAGE_MANAGER("Gerenciador de pacotes", "Instalar e gerenciar arquivos .pkg"),
    TEMPERATURES_FAN("Temperaturas e ventilação", "Leitura de CPU, RSX e controle de fan"),
    STORAGE_MEMORY("Armazenamento e memória", "Uso do disco interno e RAM disponível"),
    QUICK_ACTIONS("Ações rápidas", "Atualizar jogos, reiniciar e desligar"),
}

@Serializable
data class DashboardBlockConfig(
    val id: DashboardBlockId,
    val visible: Boolean = true,
)

fun defaultDashboardBlocks(): List<DashboardBlockConfig> = listOf(
    DashboardBlockConfig(DashboardBlockId.MOUNTED_GAME, visible = true),
    DashboardBlockConfig(DashboardBlockId.LAST_GAME, visible = true),
    DashboardBlockConfig(DashboardBlockId.HOME_APPS, visible = true),
    DashboardBlockConfig(DashboardBlockId.CAROUSEL, visible = true),
    DashboardBlockConfig(DashboardBlockId.PACKAGE_MANAGER, visible = true),
    DashboardBlockConfig(DashboardBlockId.TEMPERATURES_FAN, visible = true),
    DashboardBlockConfig(DashboardBlockId.STORAGE_MEMORY, visible = true),
    DashboardBlockConfig(DashboardBlockId.DEVICE, visible = true),
    DashboardBlockConfig(DashboardBlockId.QUICK_ACTIONS, visible = true),
)

/** Garante que blocos novos adicionados em versões futuras apareçam na lista salva. */
fun normalizeDashboardBlocks(saved: List<DashboardBlockConfig>): List<DashboardBlockConfig> {
    if (saved.isEmpty()) return defaultDashboardBlocks()
    val seen = HashSet<DashboardBlockId>()
    val result = saved.filter { seen.add(it.id) }.toMutableList()
    for (defaultBlock in defaultDashboardBlocks()) {
        if (seen.add(defaultBlock.id)) {
            result += defaultBlock
        }
    }
    return result
}

/** Origens do Gerenciador de Pacotes (.pkg). */
enum class PackageSource(val title: String, val subtitle: String) {
    NETWORK_CONTENT("Conteúdo da rede", "Itens já baixados pela rede do console"),
    SYSTEM_STORAGE("Armazenamento do sistema", "Pasta de pacotes no armazenamento interno"),
    PACKAGES_FOLDER("Pasta de pacotes", "Pasta packages nos dispositivos USB conectados"),
    STANDARD_FOLDER("Pasta padrão", "Raiz dos dispositivos USB e leitores externos conectados"),
    LAN_SERVER("Servidor LAN", "Pacotes .pkg disponíveis via servidor de rede local"),
    THEMES("Temas (.p3t)", "Arquivos de tema encontrados no armazenamento e em USB"),
    LOCAL_WEB_SERVER("Servidor web local", "Selecionar arquivo .pkg deste celular e servir pela rede local"),
}

/** Arquivo .pkg listado no Gerenciador de Pacotes. */
data class PackageFileItem(
    val name: String,
    val path: String,
    val sizeBytes: Long? = null,
    val sizeText: String? = null,
    val source: PackageSource,
    val originLabel: String,
)

/** Tipos de origem de armazenamento do console no explorador de Arquivos. */
enum class StorageRootType { INTERNAL, USB, NETWORK, DISC, SYSTEM }

/** Raiz de armazenamento exibida no nível inicial de Arquivos. */
data class StorageRoot(
    val label: String,
    val path: String,
    val type: StorageRootType,
    val freeText: String? = null,
    val isWritable: Boolean,
)

/** Entrada (pasta ou arquivo) retornada pelo gerenciador de arquivos do console. */
data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long? = null,
    val sizeText: String? = null,
    val modifiedDate: String? = null,
    val modifiedEpochMs: Long? = null,
    val isMountable: Boolean = false,
    val isWritableRoot: Boolean = true,
)

/** Ordenação na lista de Arquivos. */
enum class FileSortOption(val label: String) {
    NAME("Nome"),
    SIZE("Tamanho"),
    DATE("Data"),
}

@Serializable
enum class TransferDirection { DOWNLOAD, UPLOAD }

@Serializable
enum class TransferStatus { IN_PROGRESS, COMPLETED, FAILED, CANCELLED }

/** Registro de transferência (download HTTP ou upload FTP). */
@Serializable
data class TransferRecord(
    val id: String,
    val fileName: String,
    val consoleId: String,
    val consoleName: String,
    val remotePath: String,
    val localUri: String? = null,
    val direction: TransferDirection,
    val status: TransferStatus,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

/** Nó do catálogo dinâmico carregado de `wm_apps.xml`. */
enum class CatalogNodeType { FOLDER, PACKAGE, LINK }

/** Estado da verificação prévia de disponibilidade de um `.pkg` remoto. */
enum class PackageAvailability { UNKNOWN, CHECKING, AVAILABLE, REMOVED, CHECK_FAILED }

data class CatalogNode(
    val id: String,
    val title: String,
    val info: String = "",
    val version: String? = null,
    val sizeText: String? = null,
    val iconUrl: String = "",
    val type: CatalogNodeType,
    val pkgUrl: String? = null,
    val linkUrl: String? = null,
    val children: List<CatalogNode> = emptyList(),
    val isWebmanCore: Boolean = false,
)

/** Processo em execução retornado por `/gameplugin.ps3mapi`. */
data class Ps3ProcessInfo(
    val pidHex: String,
    val name: String,
)

/** Mapeamento de pastas de sessão PS3MAPI. */
data class FolderMappingEntry(
    val source: String,
    val destination: String,
)

/** Slot de plugin VSH retornado por `/vshplugin.ps3mapi`. */
data class VshPluginSlot(
    val slot: Int,
    val name: String,
    val path: String,
    val isWebmanCore: Boolean = false,
)

/** Estado individual de um serviço de rede em `/netstatus.ps3`. */
data class NetworkServiceStatus(
    val serviceId: String,
    val label: String,
    val enabled: Boolean,
)

/** Diagnóstico somente leitura do console (`minver`, `bdinfo`, `clock`). */
data class ConsoleDiagnostics(
    val minFirmwareVersion: String? = null,
    val bdDriveInfo: String? = null,
    val clockInfo: String? = null,
)

/** Tarefa ativa em segundo plano reportada pelo status do console. */
data class ConsoleBackgroundTask(
    val kind: String,
    val description: String,
)

/** Ponto temporal coletado do gráfico térmico salvo pelo webMAN MOD (`cpursx.html`). */
data class ThermalChartPoint(
    val timestampLabel: String,
    val cpuTempC: Int,
    val rsxTempC: Int,
    val fanPercent: Int,
)

/** Frequências atuais do RSX em MHz retornadas por `/gpuclock.ps3` / PS3MAPI. */
data class RsxClockState(
    val coreMhz: Int = 0,
    val vramMhz: Int = 0,
    val vram2Mhz: Int = 0,
    val supported: Boolean = false,
)

/** Entrada individual de syscall do sistema em `/syscall.ps3mapi`. */
data class SyscallEntry(
    val number: Int,
    val label: String,
    val enabled: Boolean,
)

/** Estado completo da tela de syscalls CFW / syscall 8. */
data class SyscallsState(
    val entries: List<SyscallEntry> = emptyList(),
    val syscall8Mode: Int? = null,
    val cobraDisableSupported: Boolean = false,
)

/** Módulo PRX carregado dentro de um processo selecionado no PS3MAPI. */
data class ProcessModuleInfo(
    val slotIndex: Int,
    val unloadSlotHex: String,
    val name: String,
    val path: String,
    val isSystemOrCore: Boolean = false,
    val sysFlag: Int = 0,
)

/** Estado do motor de códigos Artemis e lista ativa no editor rápido. */
data class ArtemisState(
    val running: Boolean = false,
    val attached: Boolean = false,
    val codelistPath: String = "/dev_hdd0/tmp/art.txt",
    val codelistText: String = "",
)

/** Predefinição de gravação de vídeo in-game (`/videorec.ps3`). */
data class VideoRecPreset(
    val id: String,
    val label: String,
    val queryParams: String,
)

/** Tipo de controle HTML do formulário `/setup.ps3`. */
enum class SetupFieldKind { CHECKBOX, RADIO, TEXT, NUMBER, SELECT }

data class SetupSelectOption(
    val value: String,
    val label: String,
)

/** Campo individual do formulário `/setup.ps3` preservando ordem exata no DOM. */
data class SetupFormField(
    val name: String,
    val kind: SetupFieldKind,
    val value: String,
    val checked: Boolean = false,
    val radioValue: String? = null,
    val options: List<SetupSelectOption> = emptyList(),
    val label: String = "",
    val isSensitive: Boolean = false,
    val orderIndex: Int = 0,
)

/** Estado completo do formulário `/setup.ps3` lido do console. */
data class SetupFormState(
    val version: String? = null,
    val edition: WebmanEdition = WebmanEdition.UNKNOWN,
    val fields: List<SetupFormField> = emptyList(),
    val rawFieldCount: Int = 0,
    val ignoreListContent: String? = null,
    val ignoreListEditable: Boolean = false,
    val customComboContent: String? = null,
    val customComboEditable: Boolean = false,
    val customComboPresets: List<String> = emptyList(),
    val hasNoBdAction: Boolean = false,
    val hasChartLink: Boolean = false,
    val hardwareIdpsPart1: String? = null,
    val hardwareIdpsPart2: String? = null,
    val hardwarePsidPart1: String? = null,
    val hardwarePsidPart2: String? = null,
    val syscallsDisabled: Boolean = false,
    val cobraDisabled: Boolean = false,
)

/** Informações estendidas de hardware/firmware/rede via PS3MAPI `GETSYSINFO`. */
data class ExtendedSystemInfo(
    val coreVersion: String? = null,
    val serverVersion: String? = null,
    val fwVersion: String? = null,
    val fwType: String? = null,
    val flashType: String? = null,
    val cobraVersion: String? = null,
    val activeUserHome: String? = null,
    val lanMac: String? = null,
    val wlanMac: String? = null,
)

/** Resumo somente leitura das principais chaves de `xRegistry.sys`. */
data class XRegistrySummary(
    val nickname: String? = null,
    val languageCode: Int? = null,
    val enterButtonCross: Boolean? = null,
    val tvSystem: Int? = null,
    val audioOutput: Int? = null,
    val netInterface: Int? = null,
)

/** Slot de plugin de kernel LV2 (`/kernelplugin.ps3mapi`). */
data class KernelPluginSlot(
    val slot: Int,
    val name: String,
    val residenceHex: String = "",
    val isFixed: Boolean = false,
)

data class KernelPluginsState(
    val slots: List<KernelPluginSlot> = emptyList(),
    val availableBins: List<String> = emptyList(),
)

/** Resultado de leitura hexadecimal de memória (`/getmem.ps3mapi`, `/peek.lv1/.lv2`, `/find.lv1/.lv2`). */
data class MemoryHexResult(
    val targetLabel: String,
    val addrHex: String,
    val dumpText: String,
    val rawMessage: String = "",
)

/** Estado do logger de KLIC (`/klic.ps3`). */
data class KlicState(
    val autoLogEnabled: Boolean = false,
    val latestKlicHex: String? = null,
    val summary: String = "",
)

/** Resultado do visualizador hexadecimal de arquivo (`/hexview.ps3`). */
data class HexViewResult(
    val path: String,
    val offsetHex: String,
    val dumpText: String,
    val nextOffsetHex: String? = null,
    val prevOffsetHex: String? = null,
)

/** Resultado da alternância de gravação de vídeo (`/videorec.ps3`). */
data class VideoRecResult(
    val isRecording: Boolean? = null,
    val recordedFilePath: String? = null,
    val message: String = "",
)

/** Tipos de customização visual VSH (`VISUALIZERS` + `PATCH_GAMEBOOT`). */
enum class VisualResourceType(val endpointKey: String, val label: String) {
    GAMEBOOT("gameboot", "Abertura de jogo (Gameboot)"),
    WALLPAPER("wallpaper", "Papel de parede (Wave)"),
    EARTH("earth", "Globo terrestre (Earth)"),
    CANYON("canyon", "Fundo Canyon"),
    LINES("lines", "Linhas do menu (Lines)"),
    COLDBOOT("coldboot", "Tela de inicialização (Coldboot)"),
    THEME("theme", "Tema visual aleatório"),
    IMPOSE("impose", "Tela de menu rápido (Impose)"),
    CLOCK("clock", "Indicador de relógio"),
}

enum class VisualResourceAction(val query: String, val label: String) {
    PREV("prev", "Anterior"),
    NEXT("next", "Próximo"),
    RANDOM("random", "Aleatório"),
    DISABLE("disable", "Desativar"),
}

/** Modos avançados de atualização/construção da biblioteca (`/refresh.ps3`, `/index.ps3`). */
enum class LibraryRefreshMode(val label: String, val description: String) {
    FULL_SCAN("Escanear jogos", "Atualiza a lista de jogos e mídias em todos os armazenamentos"),
    REFRESH_XMB("Escanear + Atualizar XMB", "Atualiza a lista e recarrega a coluna de jogos no menu do console"),
    NTFS_REMOUNT("Remontar volumes NTFS", "Redetecta unidades USB em formato NTFS"),
    PREP_NTFS_PRESERVE("PrepNTFS (preservar cache)", "Escaneia unidades NTFS mantendo cache anterior"),
    REBUILD_HTML("Reconstruir índice HTML", "Regera a página em cache da biblioteca no console"),
    LAUNCHPAD("Atualizar LaunchPad XML", "Reconstroi o catálogo visual do LaunchPad"),
    COVER_ICON0("Capas: ICON0", "Força escaneamento usando o ícone nativo de cada jogo"),
    COVER_MM("Capas: multiMAN", "Força escaneamento usando capas locais do multiMAN"),
    COVER_DISC("Capas: Ícones de disco", "Força escaneamento usando ícones de disco"),
    COVER_ONLINE("Capas: Online", "Força escaneamento permitindo busca de capas online"),
}

/** Efeito necessário após salvar configurações em `/setup.ps3`. */
enum class SetupSaveImpact {
    IMMEDIATE,
    RELOAD_XMB_OR_REFRESH,
    REBOOT_REQUIRED,
}

/** Preferências globais do app. */
data class AppPreferences(
    val consoles: List<Ps3Profile> = emptyList(),
    val activeConsoleId: String? = null,
    val startupConsoleId: String? = null,
    val dynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val experimentalCarouselEnabled: Boolean = false,
    val showHomePowerButtons: Boolean = true,
    val libraryOrganization: LibraryOrganization = LibraryOrganization.FULL_LIST,
    val libraryGridView: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val dashboardBlocks: List<DashboardBlockConfig> = defaultDashboardBlocks(),
    val lastMountedGames: Map<String, LastMountedGame> = emptyMap(),
    val backgroundNotificationEnabled: Boolean = true,
    val overheatNotificationEnabled: Boolean = false,
    val notifyConsoleOnConnect: Boolean = true,
    val defaultDownloadTreeUri: String? = null,
    val transferHistory: List<TransferRecord> = emptyList(),
    val autoCheckAppUpdates: Boolean = true,
) {
    val activeConsole: Ps3Profile?
        get() = consoles.firstOrNull { it.id == activeConsoleId } ?: consoles.firstOrNull { it.isActive }
}

/** Estado de conexão com o console ativo. */
sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Connecting : ConnectionState
    data class Online(val status: SystemStatus) : ConnectionState
    data class Offline(val reason: String) : ConnectionState
}
