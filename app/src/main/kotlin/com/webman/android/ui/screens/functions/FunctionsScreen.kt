package com.webman.android.ui.screens.functions

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.ConsoleSelectorChip
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.OfflineBanner
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion

private data class UsbRemapPreset(
    val title: String,
    val src: String,
    val dst: String,
)

private fun usbRemapPresets(): List<UsbRemapPreset> = listOf(
    UsbRemapPreset(AppLocale.tr("Pasta de usuários (home → /dev_usb000/home)", "User folder (home → /dev_usb000/home)"), "/dev_hdd0/home", "/dev_usb000/home"),
    UsbRemapPreset(AppLocale.tr("Conteúdo instalado (game → /dev_usb000/GAMEI)", "Installed content (game → /dev_usb000/GAMEI)"), "/dev_hdd0/game", "/dev_usb000/GAMEI"),
    UsbRemapPreset(AppLocale.tr("Estender HDD em GAMEI (game → //dev_usb000/GAMEI)", "Extend HDD to GAMEI (game → //dev_usb000/GAMEI)"), "/dev_hdd0/game", "//dev_usb000/GAMEI"),
    UsbRemapPreset(AppLocale.tr("Pacotes internos (USB000 → /dev_hdd0/packages)", "Internal packages (USB000 → /dev_hdd0/packages)"), "/dev_usb000", "/dev_hdd0/packages"),
    UsbRemapPreset(AppLocale.tr("Mídia montada (USB000 → /dev_bdvd)", "Mounted media (USB000 → /dev_bdvd)"), "/dev_usb000", "/dev_bdvd"),
)

private data class FunctionGridItem(
    val id: String,
    val label: String,
    val description: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val disabledReason: String? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FunctionsScreen(
    viewModel: FunctionsViewModel,
    onOpenVpad: () -> Unit,
    onOpenDisplayControl: () -> Unit,
    onOpenNetworkContent: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenPs3Mapi: () -> Unit,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    isActiveTab: Boolean = true,
    onEditConsoleFile: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current

    // Diálogos do cartão Sistema (todos os itens abrem diálogo explicativo antes de agir)
    var showReloadXmbDialog by remember { mutableStateOf(false) }
    var pendingDevBlindTarget by remember { mutableStateOf<Boolean?>(null) }
    var showRestartDialog by remember { mutableStateOf(false) }
    var selectedRestartMode by remember { mutableStateOf<WebmanEndpoints.RestartMode?>(WebmanEndpoints.RestartMode.DEFAULT) }
    var restartWithScan by remember { mutableStateOf(false) }
    var showShutdownDialog by remember { mutableStateOf(false) }
    var shutdownPowerOff by remember { mutableStateOf(false) }
    var showFixClockDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showRebuildDbDialog by remember { mutableStateOf(false) }
    var showRecoveryModeDialog by remember { mutableStateOf(false) }
    var showToggleEditionDialog by remember { mutableStateOf(false) }

    // Diálogos de Rede, Armazenamento, Avançado e Plugin
    var showNetworkServicesDialog by remember { mutableStateOf(false) }
    var showBlockServersDialog by remember { mutableStateOf(false) }
    var showSyscallsDialog by remember { mutableStateOf(false) }
    var showUsbRemapDialog by remember { mutableStateOf(false) }
    var selectedPresetIdx by remember { mutableIntStateOf(0) }
    var showFixGameDialog by remember { mutableStateOf(false) }
    var showUnlockHddDialog by remember { mutableStateOf(false) }
    var unlockPercent by remember { mutableIntStateOf(8) }
    var unlockOptimize by remember { mutableStateOf(false) }
    var showClassic2Dialog by remember { mutableStateOf(false) }
    var showScriptsDialog by remember { mutableStateOf(false) }
    var showPs3MapiDialog by remember { mutableStateOf(false) }
    var showErrorLookupDialog by remember { mutableStateOf(false) }
    var errorCodeDraft by remember { mutableStateOf("") }
    var showUnloadDialog by remember { mutableStateOf(false) }
    var unloadFanMode by remember { mutableStateOf<Int?>(null) }
    var showUninstallDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.activeProfile?.connectionKey(), isActiveTab) {
        if (isActiveTab) viewModel.ensureLoaded()
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }

    val online = uiState.isOnline
    val fullOnly = online && !uiState.isLite
    val noProfileReason = AppLocale.tr("Selecione um console para usar esta função.", "Select a console to use this function.")
    val offlineReason = AppLocale.tr("Disponível quando o console estiver online.", "Available when console is online.")
    val liteReason = AppLocale.tr("Disponível apenas na edição Full do webMAN MOD.", "Only available in webMAN MOD Full edition.")

    fun baseDisabledReason(): String? = when {
        uiState.activeProfile == null -> noProfileReason
        !online -> offlineReason
        else -> null
    }

    fun fullDisabledReason(): String? = baseDisabledReason() ?: if (uiState.isLite) liteReason else null

    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = AppLocale.tr("Funções", "Functions"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    ConsoleSelectorChip(
                        profile = uiState.activeProfile,
                        connectionState = uiState.connectionState,
                        onClick = onOpenConsoleSwitcher,
                    )
                    AppSettingsButton(onClick = onOpenAppSettings)
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                val conn = uiState.connectionState
                if (conn is com.webman.android.model.ConnectionState.Offline) {
                    item(key = "offline_banner") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        OfflineBanner(reason = conn.reason, onRetry = viewModel::reconnect, modifier = itemMod)
                    }
                }

                // 1. Controle e exibição (VPAD, Contador de FPS, Abrir menu VSH, Controle de exibição)
                item(key = "sec_control") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val fullReason = fullDisabledReason()
                    val fpsSuffix = when (uiState.fpsEnabled) {
                        true -> AppLocale.tr(" Ativo no momento.", " Active now.")
                        false -> AppLocale.tr(" Inativo no momento.", " Inactive now.")
                        null -> ""
                    }
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Controle e exibição", "Control & display"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "vpad",
                                label = "VPAD",
                                description = AppLocale.tr("Abre o controle virtual pelo celular no menu do console.", "Opens virtual controller from phone on console menu."),
                                icon = Icons.Rounded.Gamepad,
                                enabled = fullOnly,
                                disabledReason = fullReason,
                                onClick = onOpenVpad,
                            ),
                            FunctionGridItem(
                                id = "fps",
                                label = AppLocale.tr("Contador de FPS", "FPS Counter"),
                                description = AppLocale.tr("Ativa ou oculta a taxa de quadros na tela.", "Shows or hides frame rate on screen.") + fpsSuffix,
                                icon = Icons.Rounded.Speed,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = viewModel::toggleFps,
                            ),
                            FunctionGridItem(
                                id = "vsh_menu",
                                label = AppLocale.tr("Abrir menu VSH", "Open VSH Menu"),
                                description = AppLocale.tr("Exibe o menu rápido webMAN na TV fora de jogos.", "Shows webMAN quick menu on TV outside games."),
                                icon = Icons.Rounded.Monitor,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseDisabledReason(),
                                onClick = viewModel::openVshMenu,
                            ),
                            FunctionGridItem(
                                id = "display_ctrl",
                                label = AppLocale.tr("Controle de exibição", "Display control"),
                                description = AppLocale.tr("Abre sLaunch, avisos na TV, captura do XMB e ações de vídeo.", "Opens sLaunch, TV popups, XMB capture and video actions."),
                                icon = Icons.Rounded.DisplaySettings,
                                enabled = online,
                                disabledReason = baseDisabledReason(),
                                onClick = onOpenDisplayControl,
                            ),
                        ),
                    )
                }

                // 2. Sistema (1ª linha: Recarregar XMB e Ativar dev_blind; TODOS abrem diálogo)
                item(key = "sec_system") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val baseReason = baseDisabledReason()
                    val fullReason = fullDisabledReason()
                    val nextDevBlind = uiState.devBlindEnabled != true
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Sistema", "System"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "reload_xmb",
                                label = AppLocale.tr("Recarregar XMB", "Reload XMB"),
                                description = AppLocale.tr("Recarrega o menu principal sem reiniciar o console.", "Reloads main menu without restarting console."),
                                icon = Icons.Rounded.Refresh,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { showReloadXmbDialog = true },
                            ),
                            FunctionGridItem(
                                id = "dev_blind",
                                label = if (nextDevBlind) AppLocale.tr("Ativar dev_blind", "Enable dev_blind") else AppLocale.tr("Desativar dev_blind", "Disable dev_blind"),
                                description = if (nextDevBlind) {
                                    AppLocale.tr("Habilita a escrita na área de sistema do console.", "Enables write access to console system area.")
                                } else {
                                    AppLocale.tr("Protege novamente a área de sistema contra escrita.", "Protects system area against writes again.")
                                },
                                icon = Icons.Rounded.Folder,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { pendingDevBlindTarget = nextDevBlind },
                            ),
                            FunctionGridItem(
                                id = "restart",
                                label = AppLocale.tr("Reiniciar console", "Restart console"),
                                description = AppLocale.tr("Reinicia o console (com escolha de modo) e encerra a sessão.", "Restarts console (with mode choice) and ends session."),
                                icon = Icons.Rounded.RestartAlt,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = {
                                    selectedRestartMode = WebmanEndpoints.RestartMode.DEFAULT
                                    restartWithScan = false
                                    showRestartDialog = true
                                },
                            ),
                            FunctionGridItem(
                                id = "shutdown",
                                label = AppLocale.tr("Desligar console", "Shutdown console"),
                                description = AppLocale.tr("Desliga o console e encerra a conexão com o app.", "Shuts down console and ends app connection."),
                                icon = Icons.Rounded.PowerSettingsNew,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = {
                                    shutdownPowerOff = false
                                    showShutdownDialog = true
                                },
                            ),
                            FunctionGridItem(
                                id = "fixclock",
                                label = AppLocale.tr("Sincronizar relógio", "Sync clock"),
                                description = AppLocale.tr("Ajusta data e hora internas do console via webMAN MOD.", "Adjusts console internal date/time via webMAN MOD."),
                                icon = Icons.Rounded.Schedule,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { showFixClockDialog = true },
                            ),
                            FunctionGridItem(
                                id = "clear_history",
                                label = AppLocale.tr("Limpar histórico", "Clear history"),
                                description = AppLocale.tr("Apaga registros de jogos executados e pastas vazias.", "Removes played games history and empty folders."),
                                icon = Icons.Rounded.DeleteSweep,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showClearHistoryDialog = true },
                            ),
                            FunctionGridItem(
                                id = "rebuild_db",
                                label = AppLocale.tr("Reconstruir banco", "Rebuild database"),
                                description = AppLocale.tr("Agenda reparo do banco de dados e reinicia o aparelho.", "Schedules database repair and restarts device."),
                                icon = Icons.Rounded.Build,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showRebuildDbDialog = true },
                            ),
                            FunctionGridItem(
                                id = "recovery_mode",
                                label = AppLocale.tr("Modo Recovery", "Recovery mode"),
                                description = AppLocale.tr("Reinicia no menu de recuperação (requer controle com cabo USB).", "Reboots into recovery menu (requires USB-connected controller)."),
                                icon = Icons.Rounded.ReportProblem,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showRecoveryModeDialog = true },
                            ),
                            FunctionGridItem(
                                id = "toggle_edition",
                                label = AppLocale.tr("Alternar Full / Lite", "Toggle Full / Lite"),
                                description = AppLocale.tr("Alterna entre edição completa e leve e reinicia o plugin.", "Switches between full and lite editions and reloads plugin."),
                                icon = Icons.Rounded.SwapHoriz,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { showToggleEditionDialog = true },
                            ),
                        ),
                    )
                }

                // 3. Rede
                item(key = "sec_network") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val baseReason = baseDisabledReason()
                    val fullReason = fullDisabledReason()
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Rede", "Network"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "net_content",
                                label = AppLocale.tr("Conteúdo na rede", "Network content"),
                                description = AppLocale.tr("Lista e monta compartilhamentos configurados na rede local.", "Lists and mounts configured shares on local network."),
                                icon = Icons.Rounded.Lan,
                                enabled = fullOnly,
                                disabledReason = fullReason,
                                onClick = onOpenNetworkContent,
                            ),
                            FunctionGridItem(
                                id = "net_services",
                                label = AppLocale.tr("Serviços de rede", "Network services"),
                                description = AppLocale.tr("Consulta e liga/desliga FTP, Servidor LAN, PS3MAPI e Artemis.", "Queries and toggles FTP, LAN Server, PS3MAPI and Artemis."),
                                icon = Icons.Rounded.Tune,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = {
                                    viewModel.loadNetworkServices()
                                    viewModel.loadConsoleNetworkEnabled()
                                    showNetworkServicesDialog = true
                                },
                            ),
                            FunctionGridItem(
                                id = "block_servers",
                                label = AppLocale.tr("Bloquear servidores", "Block servers"),
                                description = AppLocale.tr("Bloqueia ou restaura o acesso aos servidores online em CFW.", "Blocks or restores access to online servers on CFW."),
                                icon = Icons.Rounded.Block,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showBlockServersDialog = true },
                            ),
                            FunctionGridItem(
                                id = "syscalls",
                                label = AppLocale.tr("Syscalls do sistema", "System syscalls"),
                                description = AppLocale.tr("Desativa ou restaura chamadas de sistema até o próximo boot.", "Disables or restores system calls until next boot."),
                                icon = Icons.Rounded.Lock,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { showSyscallsDialog = true },
                            ),
                        ),
                    )
                }

                // 4. Armazenamento e jogos
                item(key = "sec_storage_games") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val baseReason = baseDisabledReason()
                    val fullReason = fullDisabledReason()
                    val extgdSuffix = when (uiState.extgdEnabled) {
                        true -> AppLocale.tr(" Ativo em USB.", " Active on USB.")
                        false -> AppLocale.tr(" Padrão no HDD.", " Default on HDD.")
                        null -> ""
                    }
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Armazenamento e jogos", "Storage & games"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "prep_ntfs",
                                label = AppLocale.tr("Escanear NTFS", "Scan NTFS"),
                                description = AppLocale.tr("Lê partições externas NTFS/exFAT para atualizar a biblioteca.", "Reads external NTFS/exFAT partitions to update library."),
                                icon = Icons.Rounded.Usb,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = viewModel::scanPrepNtfs,
                            ),
                            FunctionGridItem(
                                id = "refresh_xmb",
                                label = AppLocale.tr("Atualizar jogos e XMB", "Refresh games & XMB"),
                                description = AppLocale.tr("Reescaneia a biblioteca e recarrega o menu principal.", "Rescans library and reloads main menu."),
                                icon = Icons.Rounded.Sync,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { viewModel.refreshGames(reloadXmb = true) },
                            ),
                            FunctionGridItem(
                                id = "refresh_games",
                                label = AppLocale.tr("Atualizar jogos", "Refresh games"),
                                description = AppLocale.tr("Atualiza a lista de jogos e outros conteúdos sem reiniciar o XMB.", "Updates games list and other content without restarting XMB."),
                                icon = Icons.Rounded.Refresh,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = { viewModel.refreshGames(reloadXmb = false) },
                            ),
                            FunctionGridItem(
                                id = "extgd",
                                label = AppLocale.tr("Alternar Game Data", "Toggle Game Data"),
                                description = AppLocale.tr("Alterna dados de instalação entre HDD e USB.", "Switches install data between HDD and USB.") + extgdSuffix,
                                icon = Icons.Rounded.SdStorage,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = viewModel::toggleExtgd,
                            ),
                            FunctionGridItem(
                                id = "remap_usb0",
                                label = AppLocale.tr("Redirecionar USB000", "Remap USB000"),
                                description = AppLocale.tr("Aplica ou desfaz redirecionamento entre pastas e porta USB 000.", "Applies or undoes redirection between folders and USB port 000."),
                                icon = Icons.Rounded.SwapHoriz,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showUsbRemapDialog = true },
                            ),
                            FunctionGridItem(
                                id = "fixgame",
                                label = AppLocale.tr("Corrigir jogo montado", "Fix mounted game"),
                                description = AppLocale.tr("Verifica compatibilidade do PARAM.SFO no jogo atualmente montado.", "Checks PARAM.SFO compatibility in currently mounted game."),
                                icon = Icons.Rounded.Build,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showFixGameDialog = true },
                            ),
                            FunctionGridItem(
                                id = "unlock_hdd",
                                label = AppLocale.tr("Liberar espaço HDD", "Free HDD space"),
                                description = AppLocale.tr("Ajusta em memória a reserva do disco interno (1% a 8%) até reiniciar.", "Adjusts internal drive reserve in memory (1% to 8%) until reboot."),
                                icon = Icons.Rounded.Storage,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showUnlockHddDialog = true },
                            ),
                            FunctionGridItem(
                                id = "classic2_emu",
                                label = AppLocale.tr("Emulador Clássico 2", "Classic 2 emulator"),
                                description = AppLocale.tr("Alterna o emulador padrão/Net e modo de compatibilidade Clássico 2.", "Switches default/Net emulator and Classic 2 compatibility mode."),
                                icon = Icons.Rounded.SportsEsports,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showClassic2Dialog = true },
                            ),
                            FunctionGridItem(
                                id = "plugin_scripts",
                                label = AppLocale.tr("Scripts do plugin", "Plugin scripts"),
                                description = AppLocale.tr("Abre arquivos de inicialização e automação no editor integrado.", "Opens startup and automation files in built-in editor."),
                                icon = Icons.Rounded.Description,
                                enabled = online,
                                disabledReason = baseReason,
                                onClick = { showScriptsDialog = true },
                            ),
                        ),
                    )
                }

                // 5. Atualizações e ajuda
                item(key = "sec_updates_help") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Atualizações e ajuda", "Updates & help"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "updates",
                                label = AppLocale.tr("Atualizações do webMAN MOD", "webMAN MOD updates"),
                                description = AppLocale.tr("Abre o catálogo dinâmico de pacotes e complementos do console.", "Opens dynamic catalog of console packages and add-ons."),
                                icon = Icons.Rounded.CloudDownload,
                                enabled = online,
                                disabledReason = baseDisabledReason(),
                                onClick = onOpenUpdates,
                            ),
                            FunctionGridItem(
                                id = "help",
                                label = AppLocale.tr("Ajuda", "Help"),
                                description = AppLocale.tr("Explica requisitos de modo Admin, XMB, FTP e edições.", "Explains Admin mode, XMB, FTP and edition requirements."),
                                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                enabled = true,
                                onClick = onOpenHelp,
                            ),
                        ),
                    )
                }

                // 6. Ferramentas avançadas (PS3MAPI com diálogo explicativo antes de entrar)
                item(key = "sec_advanced") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val fullReason = fullDisabledReason()
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Ferramentas avançadas", "Advanced tools"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "ps3mapi",
                                label = "PS3MAPI",
                                description = AppLocale.tr("Gerencia Buzzer, LED, mapeamento de pastas, plugins e processos.", "Manages Buzzer, LED, folder mapping, plugins and processes."),
                                icon = Icons.Rounded.DeveloperBoard,
                                enabled = fullOnly,
                                disabledReason = fullReason,
                                onClick = { showPs3MapiDialog = true },
                            ),
                            FunctionGridItem(
                                id = "err_lookup",
                                label = AppLocale.tr("Código de erro", "Error code"),
                                description = AppLocale.tr("Consulta a descrição de códigos hexadecimais no servidor.", "Looks up hex error code descriptions on server."),
                                icon = Icons.Rounded.Security,
                                enabled = fullOnly,
                                disabledReason = fullReason,
                                onClick = {
                                    viewModel.clearErrorLookup()
                                    showErrorLookupDialog = true
                                },
                            ),
                        ),
                    )
                }

                // 7. Ações finais (ORDEM OBRIGATÓRIA: Descarregar webMAN MOD, depois Desinstalar webMAN MOD)
                item(key = "sec_plugin_footer") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    val baseReason = baseDisabledReason()
                    val fullReason = fullDisabledReason()
                    FunctionsGridSectionCard(
                        title = AppLocale.tr("Plugin no console", "Plugin on console"),
                        modifier = itemMod,
                        items = listOf(
                            FunctionGridItem(
                                id = "unload_wm",
                                label = AppLocale.tr("Descarregar webMAN MOD", "Unload webMAN MOD"),
                                description = AppLocale.tr("Encerra a execução do plugin e pode interromper a conexão até recarregar.", "Stops plugin execution and may interrupt connection until reloaded."),
                                icon = Icons.Rounded.PowerOff,
                                enabled = online && !uiState.isBusy,
                                disabledReason = baseReason,
                                onClick = {
                                    unloadFanMode = null
                                    showUnloadDialog = true
                                },
                            ),
                            FunctionGridItem(
                                id = "uninstall_wm",
                                label = AppLocale.tr("Desinstalar webMAN MOD", "Uninstall webMAN MOD"),
                                description = AppLocale.tr("Remove o plugin do console e reinicia automaticamente.", "Removes plugin from console and restarts automatically."),
                                icon = Icons.Rounded.DeleteForever,
                                enabled = fullOnly && !uiState.isBusy,
                                disabledReason = fullReason,
                                onClick = { showUninstallDialog = true },
                            ),
                            FunctionGridItem(
                                id = "webman_help",
                                label = AppLocale.tr("Ajuda do webMAN MOD", "webMAN MOD Help"),
                                description = if (uiState.isCheckingWebmanHelp) {
                                    AppLocale.tr(
                                        "Verificando ajuda do webMAN MOD no console...",
                                        "Checking webMAN MOD help on console...",
                                    )
                                } else {
                                    AppLocale.tr(
                                        "Verifica a disponibilidade no console e abre a documentação no navegador.",
                                        "Checks console availability and opens the documentation in your browser.",
                                    )
                                },
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                enabled = !uiState.isCheckingWebmanHelp,
                                onClick = {
                                    viewModel.requestOpenWebmanHelp { helpUrl ->
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(helpUrl)).apply {
                                                if (context !is Activity) {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            viewModel.reportWebmanHelpUnavailable(
                                                AppLocale.tr(
                                                    "Nenhum navegador disponível para abrir $helpUrl. Você pode consultar o guia local do app.",
                                                    "No browser app available to open $helpUrl. You can open the local app guide instead.",
                                                ),
                                            )
                                        }
                                    }
                                },
                            ),
                        ),
                    )
                }
            }
        }
    }

    // =========================================================================
    // DIÁLOGOS EXPLICATIVOS (Material 3 Expressive)
    // =========================================================================

    if (showReloadXmbDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Recarregar XMB", "Reload XMB"),
            message = AppLocale.tr(
                "Esta função recarrega o menu principal do console para aplicar atualizações na lista de jogos e configurações sem reiniciar o aparelho.",
                "This function reloads the console main menu to apply updates to the games list and settings without restarting the device."
            ),
            confirmLabel = AppLocale.tr("Recarregar XMB", "Reload XMB"),
            icon = Icons.Rounded.Refresh,
            onConfirm = {
                showReloadXmbDialog = false
                viewModel.reloadXmb()
            },
            onDismiss = { showReloadXmbDialog = false },
        )
    }

    pendingDevBlindTarget?.let { enable ->
        val actionLabel = if (enable)
            AppLocale.tr("Ativar dev_blind", "Enable dev_blind")
        else
            AppLocale.tr("Desativar dev_blind", "Disable dev_blind")
        WebmanExpressiveDialog(
            title = actionLabel,
            message = if (enable) {
                AppLocale.tr(
                    "Habilita a escrita na área de sistema (dev_blind) do console. Evite alterar arquivos internos sem necessidade.",
                    "Enables write access to console system area (dev_blind). Avoid modifying internal files unless necessary."
                )
            } else {
                AppLocale.tr(
                    "Desativa o acesso de escrita em dev_blind para manter os arquivos de sistema protegidos.",
                    "Disables write access to dev_blind to keep system files protected."
                )
            },
            confirmLabel = actionLabel,
            icon = Icons.Rounded.Folder,
            isDestructive = enable,
            confirmCountdownSeconds = if (enable) 5 else 0,
            onConfirm = {
                pendingDevBlindTarget = null
                viewModel.toggleDevBlind(enable)
            },
            onDismiss = { pendingDevBlindTarget = null },
        )
    }

    if (showRestartDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Reiniciar console", "Restart console"),
            message = AppLocale.tr(
                "Reinicia o console no modo escolhido abaixo e interrompe a sessão atual no aplicativo.",
                "Restarts console in the chosen mode below and interrupts current app session."
            ),
            confirmLabel = AppLocale.tr("Reiniciar console", "Restart console"),
            icon = Icons.Rounded.RestartAlt,
            isDestructive = true,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showRestartDialog = false
                if (restartWithScan) {
                    viewModel.restartWithScan()
                } else {
                    viewModel.restartConsole(selectedRestartMode ?: WebmanEndpoints.RestartMode.DEFAULT)
                }
            },
            onDismiss = { showRestartDialog = false },
        ) {
            val modes = listOf(
                WebmanEndpoints.RestartMode.DEFAULT to AppLocale.tr("Padrão (reinício normal)", "Default (normal restart)"),
                WebmanEndpoints.RestartMode.VSH to AppLocale.tr("VSH (reinicia apenas interface XMB)", "VSH (XMB interface restart only)"),
                WebmanEndpoints.RestartMode.SOFT to AppLocale.tr("Soft (reinício leve pelo LV2)", "Soft (light restart via LV2)"),
                WebmanEndpoints.RestartMode.HARD to AppLocale.tr("Hard (reinício completo de hardware)", "Hard (full hardware restart)"),
                WebmanEndpoints.RestartMode.QUICK to AppLocale.tr("Rápido (ignora verificação completa)", "Quick (skips full verification)"),
            )
            modes.forEach { (mode, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = !restartWithScan && selectedRestartMode == mode,
                            role = Role.RadioButton,
                            onClick = {
                                restartWithScan = false
                                selectedRestartMode = mode
                            },
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = !restartWithScan && selectedRestartMode == mode,
                        onClick = null,
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .clip(MaterialTheme.shapes.small)
                    .selectable(
                        selected = restartWithScan,
                        role = Role.RadioButton,
                        onClick = { restartWithScan = true },
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = restartWithScan, onClick = null)
                Text(
                    text = AppLocale.tr("Reiniciar e escanear jogos", "Restart and scan games"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showShutdownDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Desligar console", "Shutdown console"),
            message = AppLocale.tr(
                "Desliga o console e encerra a conexão com o aplicativo. Para religar será necessário usar o controle ou o botão físico.",
                "Shuts down console and ends app connection. To power on again, use controller or physical button."
            ),
            confirmLabel = AppLocale.tr("Desligar console", "Shutdown console"),
            icon = Icons.Rounded.PowerSettingsNew,
            isDestructive = true,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showShutdownDialog = false
                viewModel.shutdownConsole(shutdownPowerOff)
            },
            onDismiss = { showShutdownDialog = false },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .toggleable(
                        value = shutdownPowerOff,
                        role = Role.Switch,
                        onValueChange = { shutdownPowerOff = it },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AppLocale.tr("Desligamento direto de energia", "Direct power off"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = shutdownPowerOff,
                    onCheckedChange = null,
                )
            }
        }
    }

    if (showToggleEditionDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Alternar Full / Lite", "Toggle Full / Lite"),
            message = AppLocale.tr(
                "Alterna os arquivos internos entre a edição Full e a edição Lite do webMAN MOD e recarrega o plugin no console.",
                "Switches internal files between webMAN MOD Full and Lite editions and reloads plugin on console."
            ),
            confirmLabel = AppLocale.tr("Alternar edição", "Toggle edition"),
            icon = Icons.Rounded.SwapHoriz,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showToggleEditionDialog = false
                viewModel.toggleFullLiteEdition()
            },
            onDismiss = { showToggleEditionDialog = false },
        )
    }

    if (showFixClockDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Sincronizar relógio", "Sync clock"),
            message = AppLocale.tr(
                "Executa a sincronização automática de data e hora no console para corrigir falhas de relógio interno.",
                "Runs automatic date/time sync on console to fix internal clock issues."
            ),
            confirmLabel = AppLocale.tr("Sincronizar relógio", "Sync clock"),
            icon = Icons.Rounded.Schedule,
            onConfirm = {
                showFixClockDialog = false
                viewModel.fixClock()
            },
            onDismiss = { showFixClockDialog = false },
        )
    }

    if (showClearHistoryDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Limpar histórico", "Clear history"),
            message = AppLocale.tr(
                "Remove o histórico de jogos executados e pastas de jogos vazias registradas no console.",
                "Removes played games history and empty game folders registered on console."
            ),
            confirmLabel = AppLocale.tr("Limpar histórico", "Clear history"),
            icon = Icons.Rounded.DeleteSweep,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showClearHistoryDialog = false
                viewModel.clearHistory()
            },
            onDismiss = { showClearHistoryDialog = false },
        )
    }

    if (showRebuildDbDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Reconstruir banco", "Rebuild database"),
            message = AppLocale.tr(
                "Agenda a reconstrução do banco de dados do sistema e reinicia o console imediatamente para executar o reparo.",
                "Schedules system database rebuild and restarts console immediately to perform repair."
            ),
            confirmLabel = AppLocale.tr("Reconstruir banco", "Rebuild database"),
            icon = Icons.Rounded.Build,
            isDestructive = true,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showRebuildDbDialog = false
                viewModel.rebuildDatabase()
            },
            onDismiss = { showRebuildDbDialog = false },
        )
    }

    if (showRecoveryModeDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Modo Recovery", "Recovery mode"),
            message = AppLocale.tr(
                "Reinicia o console diretamente no Modo Recovery do sistema. É necessário ter um controle ligado pelo cabo USB para continuar na TV.",
                "Reboots console directly into system Recovery Mode. A USB-connected controller is required to continue on TV."
            ),
            confirmLabel = AppLocale.tr("Modo Recovery", "Recovery mode"),
            icon = Icons.Rounded.ReportProblem,
            isDestructive = true,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showRecoveryModeDialog = false
                viewModel.enterRecoveryMode()
            },
            onDismiss = { showRecoveryModeDialog = false },
        )
    }

    if (showNetworkServicesDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Serviços de rede", "Network services"),
            message = AppLocale.tr(
                "Ative, interrompa ou reinicie os módulos de rede executando no console.",
                "Start, stop or restart network modules running on console."
            ),
            confirmLabel = AppLocale.tr("Atualizar", "Refresh"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Tune,
            onConfirm = {
                viewModel.loadNetworkServices()
                viewModel.loadConsoleNetworkEnabled()
            },
            onDismiss = { showNetworkServicesDialog = false },
        ) {
            uiState.consoleNetworkEnabled?.let { netOn ->
                Text(
                    text = if (netOn)
                        AppLocale.tr("Rede do sistema: conectada", "System network: connected")
                    else
                        AppLocale.tr("Rede do sistema: desconectada / modo avião", "System network: disconnected / airplane mode"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                FilledTonalButton(
                    onClick = { viewModel.controlAllNetworkServices("start") },
                    enabled = !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppLocale.tr("Iniciar todos", "Start all")) }
                OutlinedButton(
                    onClick = { viewModel.controlAllNetworkServices("stop") },
                    enabled = !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppLocale.tr("Parar todos", "Stop all")) }
                OutlinedButton(
                    onClick = { viewModel.controlAllNetworkServices("restart") },
                    enabled = !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppLocale.tr("Reiniciar todos", "Restart all")) }
            }
            HorizontalDivider()
            uiState.networkServicesError?.let { netErr ->
                Text(netErr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            when {
                uiState.isLoadingNetworkServices -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LoadingIndicator(modifier = Modifier.size(22.dp))
                        Text(AppLocale.tr("Consultando serviços ativos...", "Querying active services..."), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                uiState.networkServices.isEmpty() -> {
                    Text(
                        text = AppLocale.tr("Nenhum status retornado pelo servidor.", "No status returned by server."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    uiState.networkServices.forEach { srv ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = srv.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { viewModel.resetNetworkService(srv.serviceId) },
                                enabled = !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(AppLocale.tr("Reiniciar", "Restart"))
                            }
                            Switch(
                                checked = srv.enabled,
                                enabled = !uiState.isBusy,
                                onCheckedChange = { next -> viewModel.toggleNetworkService(srv.serviceId, next) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBlockServersDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Bloquear ou restaurar servidores", "Block or restore servers"),
            message = AppLocale.tr(
                "Bloqueia ou restaura o acesso aos servidores online pelo webMAN MOD. Funciona em CFW compatíveis e é ignorado em HEN.",
                "Blocks or restores access to online servers via webMAN MOD. Works on compatible CFW and ignored on HEN."
            ),
            confirmLabel = AppLocale.tr("Bloquear servidores", "Block servers"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Block,
            onConfirm = {
                showBlockServersDialog = false
                viewModel.setBlockServers(true)
            },
            onDismiss = { showBlockServersDialog = false },
        ) {
            OutlinedButton(
                onClick = {
                    showBlockServersDialog = false
                    viewModel.setBlockServers(false)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Restaurar servidores", "Restore servers"))
            }
        }
    }

    if (showSyscallsDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Syscalls do sistema", "System syscalls"),
            message = AppLocale.tr(
                "Desativar as syscalls limpa o histórico temporário e reduz recursos avançados até reiniciar. Use Restaurar apenas se o modo atual permitir.",
                "Disabling syscalls clears temporary history and reduces advanced features until reboot. Use Restore only if current mode allows."
            ),
            confirmLabel = AppLocale.tr("Desativar syscalls", "Disable syscalls"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Lock,
            isDestructive = true,
            onConfirm = {
                showSyscallsDialog = false
                viewModel.setSyscallsDisabled(true)
            },
            onDismiss = { showSyscallsDialog = false },
        ) {
            OutlinedButton(
                onClick = {
                    showSyscallsDialog = false
                    viewModel.setSyscallsDisabled(false)
                },
                enabled = !uiState.isLite,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Restaurar syscalls", "Restore syscalls"))
            }
        }
    }

    if (showUsbRemapDialog) {
        val remapPresets = usbRemapPresets()
        WebmanExpressiveDialog(
            title = AppLocale.tr("Redirecionar USB000", "Remap USB000"),
            message = AppLocale.tr(
                "Escolha um redirecionamento temporário de pasta para a sessão atual:",
                "Choose a temporary folder redirection for current session:"
            ),
            confirmLabel = AppLocale.tr("Aplicar", "Apply"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.SwapHoriz,
            onConfirm = {
                val preset = remapPresets[selectedPresetIdx]
                showUsbRemapDialog = false
                viewModel.remapUsb000(preset.src, preset.dst)
            },
            onDismiss = { showUsbRemapDialog = false },
        ) {
            remapPresets.forEachIndexed { idx, preset ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selectedPresetIdx == idx, onClick = { selectedPresetIdx = idx })
                    Text(preset.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
            HorizontalDivider()
            OutlinedButton(
                onClick = {
                    val preset = remapPresets[selectedPresetIdx]
                    showUsbRemapDialog = false
                    viewModel.unmapPath(preset.src)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Desfazer apenas o selecionado", "Undo only selected"))
            }
            OutlinedButton(
                onClick = {
                    showUsbRemapDialog = false
                    viewModel.unmapUsb000All()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Desfazer redirecionamentos USB000", "Undo USB000 redirections"))
            }
        }
    }

    if (showFixGameDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Corrigir jogo montado?", "Fix mounted game?"),
            message = AppLocale.tr(
                "Verifica e ajusta a compatibilidade do PARAM.SFO no jogo atualmente montado. Em builds compiladas somente para firmware atual, o servidor pode indicar indisponibilidade (HTTP 501).",
                "Checks and adjusts PARAM.SFO compatibility in currently mounted game. In builds compiled for current firmware only, server may indicate unavailability (HTTP 501)."
            ),
            confirmLabel = AppLocale.tr("Executar", "Execute"),
            icon = Icons.Rounded.Build,
            onConfirm = {
                showFixGameDialog = false
                viewModel.fixMountedGame()
            },
            onDismiss = { showFixGameDialog = false },
        )
    }

    if (showUnlockHddDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Liberar espaço HDD", "Free HDD space"),
            message = AppLocale.tr(
                "Ajusta em RAM a reserva padrão do sistema de arquivos (1% a 8%) para liberar espaço extra no armazenamento interno até reiniciar o console.",
                "Adjusts filesystem default reserve in RAM (1% to 8%) to free extra space on internal storage until console reboot."
            ),
            confirmLabel = AppLocale.tr("Aplicar ($unlockPercent%)", "Apply ($unlockPercent%)"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Storage,
            onConfirm = {
                showUnlockHddDialog = false
                viewModel.setHddUnlockGranular(unlockPercent, unlockOptimize)
            },
            onDismiss = { showUnlockHddDialog = false },
        ) {
            Text(AppLocale.tr("Percentual liberado", "Freed percentage"), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                listOf(1, 2, 4, 6, 8).forEach { pct ->
                    FilterChip(
                        selected = unlockPercent == pct,
                        onClick = { unlockPercent = pct },
                        label = { Text("$pct%") },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MdSpacing.minTouchTarget)
                    .toggleable(
                        value = unlockOptimize,
                        role = Role.Switch,
                        onValueChange = { unlockOptimize = it },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(AppLocale.tr("Otimizar reserva ao aplicar", "Optimize reserve on apply"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = unlockOptimize, onCheckedChange = null)
            }
            OutlinedButton(
                onClick = {
                    showUnlockHddDialog = false
                    viewModel.setUnlockHdd(false)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Restaurar reserva padrão", "Restore default reserve"))
            }
        }
    }

    if (showClassic2Dialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Emulador e modo Clássico 2", "Emulator & Classic 2 mode"),
            message = AppLocale.tr(
                "Alterna o emulador usado em imagens Clássico 2 ou ativa o suporte clássico antes de montar.",
                "Switches emulator used for Classic 2 images or enables classic support before mounting."
            ),
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissVisible = false,
            icon = Icons.Rounded.SportsEsports,
            onConfirm = { showClassic2Dialog = false },
            onDismiss = { showClassic2Dialog = false },
        ) {
            FilledTonalButton(
                onClick = {
                    showClassic2Dialog = false
                    viewModel.togglePs2Emu(useNetEmu = true)
                },
                enabled = !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Usar emulador Net (netemu)", "Use Net emulator (netemu)"))
            }
            OutlinedButton(
                onClick = {
                    showClassic2Dialog = false
                    viewModel.togglePs2Emu(useNetEmu = false)
                },
                enabled = !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Usar emulador padrão", "Use default emulator"))
            }
            HorizontalDivider()
            FilledTonalButton(
                onClick = {
                    showClassic2Dialog = false
                    viewModel.setClassicPs2Mode(true)
                },
                enabled = !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Ativar modo Clássico 2", "Enable Classic 2 mode"))
            }
            OutlinedButton(
                onClick = {
                    showClassic2Dialog = false
                    viewModel.setClassicPs2Mode(false)
                },
                enabled = !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Desativar modo Clássico 2", "Disable Classic 2 mode"))
            }
        }
    }

    if (showScriptsDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Scripts e listas do plugin", "Plugin scripts & lists"),
            message = AppLocale.tr(
                "Escolha um arquivo de script ou lista do webMAN MOD para abrir no editor de texto.",
                "Choose a webMAN MOD script or list file to open in text editor."
            ),
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissVisible = false,
            icon = Icons.Rounded.Description,
            onConfirm = { showScriptsDialog = false },
            onDismiss = { showScriptsDialog = false },
        ) {
            val scripts = remember {
                listOf(
                    "autoexec.bat" to WebmanEndpoints.AUTOEXEC_BAT,
                    "boot_init.txt" to WebmanEndpoints.BOOT_INIT_TXT,
                    "onxmb.bat" to WebmanEndpoints.ONXMB_BAT,
                    "ingame.bat" to WebmanEndpoints.INGAME_BAT,
                    "wm_online_ids.txt" to WebmanEndpoints.WM_ONLINE_IDS_TXT,
                    "wm_offline_ids.txt" to WebmanEndpoints.WM_OFFLINE_IDS_TXT,
                    "roms_extensions.txt" to WebmanEndpoints.ROMS_EXTENSIONS_TXT,
                    "roms_paths.txt" to WebmanEndpoints.ROMS_PATHS_TXT,
                )
            }
            scripts.forEach { (title, path) ->
                OutlinedButton(
                    onClick = {
                        showScriptsDialog = false
                        onEditConsoleFile(path)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(title)
                }
            }
        }
    }

    if (showPs3MapiDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Ferramentas avançadas (PS3MAPI)", "Advanced tools (PS3MAPI)"),
            message = AppLocale.tr(
                "O PS3MAPI altera parâmetros em tempo real como LEDs, sinal sonoro, plugins VSH e mapeamentos de memória/pastas. Antes de gravar qualquer mapeamento ou plugin, o destino e os riscos são exibidos para confirmação.",
                "PS3MAPI changes real-time parameters like LEDs, buzzer, VSH plugins and memory/folder mappings. Before writing any mapping or plugin, destination and risks are shown for confirmation."
            ),
            confirmLabel = AppLocale.tr("Continuar", "Continue"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.DeveloperBoard,
            onConfirm = {
                showPs3MapiDialog = false
                onOpenPs3Mapi()
            },
            onDismiss = { showPs3MapiDialog = false },
        )
    }

    if (showErrorLookupDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Consultar código de erro", "Lookup error code"),
            message = AppLocale.tr(
                "Digite o código hexadecimal retornado pelo console (ex.: 80010002) para consultar a explicação no webMAN MOD.",
                "Enter hex code returned by console (e.g.: 80010002) to look up explanation in webMAN MOD."
            ),
            confirmLabel = AppLocale.tr("Consultar", "Lookup"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Security,
            confirmEnabled = errorCodeDraft.isNotBlank() && !uiState.isLookingUpError,
            onConfirm = { viewModel.lookupErrorCode(errorCodeDraft) },
            onDismiss = { showErrorLookupDialog = false },
        ) {
            OutlinedTextField(
                value = errorCodeDraft,
                onValueChange = { errorCodeDraft = it },
                label = { Text(AppLocale.tr("Código (ex.: 80010002)", "Code (e.g.: 80010002)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (uiState.isLookingUpError) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                    Text(AppLocale.tr("Consultando código...", "Looking up code..."), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                uiState.errorLookupResult?.let { result ->
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showUnloadDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Descarregar webMAN MOD?", "Unload webMAN MOD?"),
            message = AppLocale.tr(
                "Encerra a execução do plugin até que seja recarregado ou que o console reinicie. A conexão com o app será interrompida em seguida.",
                "Stops plugin execution until reloaded or console reboots. App connection will be interrupted."
            ),
            confirmLabel = AppLocale.tr("Descarregar webMAN MOD", "Unload webMAN MOD"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.PowerOff,
            isDestructive = true,
            onConfirm = {
                showUnloadDialog = false
                viewModel.unloadWebmanWithFanMode(unloadFanMode)
            },
            onDismiss = { showUnloadDialog = false },
        ) {
            Text(AppLocale.tr("Controle da ventoinha após descarregar", "Fan control after unload"), style = MaterialTheme.typography.labelLarge)
            listOf(
                null to AppLocale.tr("Manter configuração padrão", "Keep default setting"),
                0 to AppLocale.tr("Devolver para SYSCON", "Return to SYSCON"),
                1 to AppLocale.tr("Modo Clássico 2", "Classic 2 mode"),
            ).forEach { (modeVal, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = unloadFanMode == modeVal,
                            role = Role.RadioButton,
                            onClick = { unloadFanMode = modeVal },
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = unloadFanMode == modeVal, onClick = null)
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (showUninstallDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Desinstalar webMAN MOD?", "Uninstall webMAN MOD?"),
            message = AppLocale.tr(
                "Remove todos os arquivos de instalação do plugin no armazenamento do console e solicita reinicialização automática. Será necessário reinstalar pelo pacote oficial para voltar a conectar.",
                "Removes all plugin installation files from console storage and requests automatic reboot. Official package reinstall required to reconnect."
            ),
            confirmLabel = AppLocale.tr("Desinstalar webMAN MOD", "Uninstall webMAN MOD"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.DeleteForever,
            isDestructive = true,
            confirmEnabled = fullOnly && !uiState.isBusy,
            confirmCountdownSeconds = 5,
            onConfirm = {
                showUninstallDialog = false
                viewModel.uninstallWebman()
            },
            onDismiss = { showUninstallDialog = false },
        )
    }

    uiState.webmanHelpUnavailableReason?.let { reason ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Ajuda do webMAN MOD indisponível", "webMAN MOD Help unavailable"),
            message = reason,
            confirmLabel = AppLocale.tr("Abrir guia local", "Open local guide"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            onConfirm = {
                viewModel.dismissWebmanHelpDialog()
                onOpenHelp()
            },
            onDismiss = viewModel::dismissWebmanHelpDialog,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FunctionsGridSectionCard(
    title: String,
    items: List<FunctionGridItem>,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val density = LocalDensity.current

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MdSpacing.md),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val singleColumn = maxWidth < 290.dp || density.fontScale >= 1.3f
                val rows = if (singleColumn) items.map { listOf(it) } else items.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowItems.forEach { item ->
                                FunctionCapsuleCell(
                                    item = item,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (!singleColumn && rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FunctionCapsuleCell(
    item: FunctionGridItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalButton(
            onClick = item.onClick,
            enabled = item.enabled,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (!item.enabled && !item.disabledReason.isNullOrBlank()) {
            Text(
                text = item.disabledReason,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
