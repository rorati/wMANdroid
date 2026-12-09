package com.webman.android.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.data.parser.SetupFormParser
import com.webman.android.model.ConnectionState
import com.webman.android.model.connectionKey
import com.webman.android.model.SetupFieldKind
import com.webman.android.model.SetupFormField
import com.webman.android.model.SetupSaveImpact
import com.webman.android.model.SetupSelectOption
import com.webman.android.model.SystemMetrics
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.WebmanEdition
import com.webman.android.ui.components.AppSettingsButton
import com.webman.android.ui.components.ConsoleSelectorChip
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedBody
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.i18n.localizedTitle
import com.webman.android.ui.security.BiometricAuthHelper
import com.webman.android.ui.security.HideSensitiveOnBackgroundEffect
import com.webman.android.ui.security.SecureScreenFlagEffect
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

private enum class SetupSectionGroup(
    private val titlePt: String,
    private val titleEn: String,
    private val chipPt: String,
    private val chipEn: String,
    val icon: ImageVector,
) {
    FAN_TEMP("Cooler e temperatura", "Fan & temperature", "Cooler", "Fan", Icons.Rounded.Thermostat),
    SCAN("Conteúdo e varredura", "Content & scanning", "Varredura", "Scanning", Icons.Rounded.Search),
    XMB_GAMES("Meus Jogos, capas e exibição", "My Games, covers & display", "Meus Jogos", "My Games", Icons.Rounded.SportsEsports),
    NETWORK("Rede, LAN, FTP e acesso remoto", "Network, LAN, FTP & remote access", "Rede", "Network", Icons.Rounded.Lan),
    STARTUP_USB("Inicialização e dispositivos USB", "Startup & USB timing", "Inicialização", "Startup", Icons.Rounded.Usb),
    COMBOS("Atalhos do controle (PAD)", "Controller shortcuts (PAD)", "Atalhos", "Shortcuts", Icons.Rounded.Gamepad),
    SYSTEM_OVERCLOCK("Sistema avançado, vídeo e overclock", "Advanced system, video & overclock", "Avançado", "Advanced", Icons.Rounded.Tune),
    IDPS_MEMORY("IDPS e PSID (identidade do console)", "IDPS & PSID (console identity)", "IDPS e PSID", "IDPS & PSID", Icons.Rounded.Memory),
    MAINTENANCE("Manutenção e scripts", "Maintenance & scripts", "Manutenção", "Maintenance", Icons.Rounded.Build),
    OTHER("Outras opções do servidor", "Other server options", "Outras", "Other", Icons.Rounded.Build),
    ;

    val title: String get() = AppLocale.tr(titlePt, titleEn)
    val chipLabel: String get() = AppLocale.tr(chipPt, chipEn)
}

private enum class SetupMaintenanceAction {
    RESET_CONFIG,
    WMRESET,
    CLEAR_WMTMP,
    CLEAR_HISTORY,
    REBUILD_DB,
    RECOVERY_MODE,
    TOGGLE_NOBD,
}

private enum class PendingDiscardAction {
    DISCARD_EDITS,
    REFRESH,
    BACK,
}

private val knownLabels = mapOf(
    // Procurar conteúdo
    "np" to ("Conteúdo interno (pasta de jogos)" to "Internal storage (games folder)"),
    "u0" to ("Porta USB 000" to "USB port 000"),
    "u1" to ("Porta USB 001" to "USB port 001"),
    "u2" to ("Porta USB 002" to "USB port 002"),
    "u3" to ("Porta USB 003" to "USB port 003"),
    "u6" to ("Porta USB 006" to "USB port 006"),
    "u7" to ("Porta USB 007" to "USB port 007"),
    "x0" to ("Cartão SD" to "SD card"),
    "x1" to ("Memory Stick" to "Memory Stick"),
    "x2" to ("CompactFlash" to "CompactFlash"),
    "xn" to ("Unidades NTFS" to "NTFS drives"),
    "ps3" to ("Jogos do console" to "Console games"),
    "ap" to ("Atalho de disco virtual (app_home)" to "Virtual disc shortcut (app_home)"),
    "gmi" to ("Buscar jogos em GAMEI" to "Scan for games in GAMEI"),
    "ps2" to ("Jogos do Clássico 2" to "Classic 2 games"),
    "p2l" to ("Exibir lançador Clássico 2" to "Show Classic 2 launcher"),
    "b2n" to ("Emulador de rede no Clássico 2" to "Use network emulator for Classic 2"),
    "cf2" to ("Configuração automática do Clássico 2" to "Configure Classic 2 automatically"),
    "ps1" to ("Jogos do Clássico 1" to "Classic 1 games"),
    "pse" to ("Emulador de rede no Clássico 1" to "Use network emulator for Classic 1"),
    "psr" to ("Usar BIOS dedicada no Clássico 1" to "Use a dedicated BIOS for Classic 1"),
    "psp" to ("Jogos de Portátil" to "Portable games"),
    "psl" to ("Exibir lançador Portátil" to "Show Portable launcher"),
    "blu" to ("Filmes Blu-ray" to "Blu-ray movies"),
    "rxv" to ("Exibir subpasta de Vídeo" to "Show Video subfolder"),
    "dvd" to ("DVD Vídeo" to "DVD video"),
    "rom" to ("ROMs" to "ROMs"),
    "igf" to ("Ativar lista de exclusão (wm_ignore.txt)" to "Enable exclusion list (wm_ignore.txt)"),
    // Rede LAN
    "nsd" to ("Escanear subpastas remotas em LAN" to "Scan remote LAN subfolders"),
    // Cooler e temperatura
    "fc" to ("Ativar controle dinâmico do cooler" to "Enable dynamic fan control"),
    "warn" to ("Desativar alertas de temperatura" to "Disable temperature warnings"),
    "temp" to ("Modo de controle do cooler" to "Fan control mode"),
    "step" to ("Temperatura-alvo automática (°C)" to "Automatic target temperature (°C)"),
    "mfan" to ("Velocidade mínima do cooler (%)" to "Minimum fan speed (%)"),
    "mfs" to ("Velocidade máxima do cooler (%)" to "Maximum fan speed (%)"),
    "manu" to ("Velocidade manual do cooler (%)" to "Manual fan speed (%)"),
    "mt" to ("Incremento de velocidade em jogo (%)" to "In-game fan speed increase (%)"),
    "fsp0" to ("Velocidade no emulador Clássico 2 (%)" to "Classic 2 emulator fan speed (%)"),
    "ct" to ("Registrar gráfico CPU / RSX / Fan" to "Record CPU, RSX and fan history"),
    // Configurações gerais do webMAN MOD
    "lp" to ("Carregar último jogo ao iniciar" to "Load last game on startup"),
    "nb" to ("Ativar bipe ao montar" to "Beep when mounting"),
    "sn" to ("Silenciar áudio de fundo (No SND0.AT3)" to "Mute background audio (SND0.AT3)"),
    "wp" to ("Usar proxy web (wm_proxy)" to "Use web proxy (wm_proxy)"),
    "ab" to ("Checar AUTOBOOT ao iniciar" to "Check AUTOBOOT on startup"),
    "autop" to ("Caminho do AUTOBOOT ao iniciar" to "AUTOBOOT path"),
    "dy" to ("Atrasar AUTOBOOT / último jogo na inicialização" to "Delay AUTOBOOT / last game on startup"),
    "bl" to ("Ativar escrita na flash (dev_blind) ao iniciar" to "Enable flash write access (dev_blind) on startup"),
    "bd" to ("Aplicar patch noBD ao iniciar" to "Apply noBD patch on startup"),
    "wn" to ("Desativar notificação do webMAN no início (XMB)" to "Disable webMAN startup notification (XMB)"),
    "mn" to ("Exibir ícone nas notificações" to "Show icon in notifications"),
    "ft" to ("Desativar serviço FTP" to "Disable FTP service"),
    "ff" to ("Porta do serviço FTP" to "FTP service port"),
    "tm" to ("Tempo limite do FTP (minutos, 0 = 20 s)" to "FTP timeout (minutes, 0 = 20 s)"),
    "pw" to ("Impedir desligamento automático em transferências" to "Prevent auto shutdown during transfers"),
    "nd" to ("Desativar servidor LAN" to "Disable LAN server"),
    "netp" to ("Porta do servidor LAN" to "LAN server port"),
    "bn" to ("Desativar acesso remoto FTP / Web" to "Restrict remote FTP / web access"),
    "aip" to ("IP remoto permitido (bloqueia outros)" to "IP allowed for remote access"),
    "pwd" to ("Senha Admin / FTP" to "Admin / FTP password"),
    "pl" to ("Desativar polling USB" to "Disable USB polling"),
    "bus" to ("Desativar reinicialização do barramento USB" to "Disable USB bus reset"),
    "nsp" to ("Desativar spoof automático de versão" to "Disable automatic version spoofing"),
    "lx" to ("PhotoGUI e monitoramento wm_request" to "PhotoGUI and wm_request monitoring"),
    "dx" to ("Desmontar e excluir ISO em cache (rede/NTFS)" to "Unmount and delete cached ISO (network/NTFS)"),
    "nss" to ("Ocultar ícone de karaokê no XMB" to "Hide karaoke icon in the XMB"),
    "ai" to ("Instalar pacotes PKG automaticamente" to "Install PKG files automatically"),
    "up" to ("Desbloquear dados salvos (savedata)" to "Unlock saved game data"),
    "pm" to ("Ativar monitor de sistema em tela" to "Enable on-screen system monitor"),
    "ac" to ("Ajustar relógio automaticamente (Auto Fix Clock)" to "Set clock automatically (Auto Fix Clock)"),
    "qr" to ("Exibir QR Code nas páginas web" to "Show QR code on web pages"),
    // Meus Jogos, capas, interface e overclock
    "rt" to ("Exibir pasta Meus Jogos no XMB" to "Show My Games folder in the XMB"),
    "rf" to ("Desativar escaneamento de conteúdo ao iniciar" to "Disable content scanning on startup"),
    "ng" to ("Desativar grupos de conteúdo em Meus Jogos" to "Disable grouping in My Games"),
    "lg" to ("Desativar agrupamento no LaunchPad" to "Disable grouping in LaunchPad"),
    "ns" to ("Ocultar Configurações em Meus Jogos" to "Hide Settings in My Games"),
    "nc" to ("Forçar apenas ícone do jogo (desativar capas externas)" to "Use game icons only (disable external covers)"),
    "ic" to ("Origem das capas dos jogos" to "Game cover source"),
    "l" to ("Idioma da interface do plugin" to "Plugin interface language"),
    "tid" to ("Incluir ID no título do jogo" to "Include ID in game title"),
    "sfo" to ("Usar título oficial de PARAM.SFO" to "Use official title from PARAM.SFO"),
    "xi" to ("Informações exibidas no título (Info)" to "Information in the title (Info)"),
    "mi" to ("Informações ao montar (Mount Info)" to "Information shown when mounting (Mount Info)"),
    "nf" to ("Desativar correção automática de jogos" to "Disable automatic game fixes"),
    "fm" to ("Modo de correção automática" to "Automatic game fix mode"),
    "apd" to ("Reprodução automática ao montar (Auto-Play)" to "Autoplay when mounting"),
    "ms" to ("Mídia automática ao iniciar no XMB" to "Media to play when the XMB starts"),
    "sm" to ("Ativar interface sMAN GUI" to "Enable sMAN GUI"),
    "pg" to ("Ativar compatibilidade ProDG" to "Enable ProDG compatibility"),
    "rx" to ("Método ao recarregar o XMB" to "XMB reload method"),
    "ar" to ("Ativar Artemis nos jogos" to "Enable Artemis in games"),
    "gc" to ("[XMB] Clock GPU Core (MHz)" to "[XMB] GPU core clock (MHz)"),
    "gv" to ("[XMB] Clock VRAM (MHz)" to "[XMB] VRAM clock (MHz)"),
    "g1" to ("[Em jogo] Clock GPU Core (MHz)" to "[In-game] GPU core clock (MHz)"),
    "g2" to ("[Em jogo] Clock VRAM (MHz)" to "[In-game] VRAM clock (MHz)"),
    // IDPS, memória e sistema
    "id1" to ("Substituir IDPS ao iniciar" to "Override IDPS on startup"),
    "vid1" to ("IDPS parte 1 (16 hex)" to "IDPS part 1 (16 hex digits)"),
    "vid2" to ("IDPS parte 2 (16 hex)" to "IDPS part 2 (16 hex digits)"),
    "id2" to ("Substituir PSID ao iniciar" to "Override PSID on startup"),
    "vps1" to ("PSID parte 1 (16 hex)" to "PSID part 1 (16 hex digits)"),
    "vps2" to ("PSID parte 2 (16 hex)" to "PSID part 2 (16 hex digits)"),
    "spp" to ("Desativar syscalls e limpar histórico ao iniciar" to "Disable syscalls and clear history on startup"),
    "shh" to ("Modo Offline automático" to "Automatic offline mode"),
    "usr" to ("Perfil de conteúdo ativo" to "Active content profile"),
    "uacc" to ("Conta padrão do sistema" to "Default system user"),
    "fp" to ("Uso de memória do plugin" to "Plugin memory usage"),
    "mc" to ("Contêiner de memória [MC]" to "Memory container [MC]"),
    "hm" to ("Exibir botão Início na barra web" to "Show Home button in the web toolbar"),
    "hurl" to ("URL / comando do botão Início" to "Home button URL / command"),
    "bdr" to ("Região de Blu-ray" to "Blu-ray region"),
    "dvr" to ("Região de DVD" to "DVD region"),
    "vif" to ("Formato de vídeo na gravação" to "Recording video format"),
    "auf" to ("Formato de áudio na gravação" to "Recording audio format"),
    // Atalhos do controle (PAD)
    "xp" to ("Desativar todos os atalhos do controle" to "Disable all controller shortcuts"),
    "vs" to ("Abrir menu VSH — SELECT" to "Open VSH menu — SELECT"),
    "gm" to ("Abrir menu de jogos — START / L2+R2" to "Open game menu — START / L2+R2"),
    "fps" to ("Contador de FPS — L3+R3" to "Show FPS counter — L3+R3"),
    "adm" to ("Modo Admin / Usuário — L2+R2+▲" to "Admin / User mode — L2+R2+▲"),
    "pfs" to ("Modo de segurança — SELECT+L3+L2+R2" to "Enter fail-safe mode — SELECT+L3+L2+R2"),
    "pss" to ("Mostrar temperaturas na TV — SELECT+START" to "Show temperatures on TV — SELECT+START"),
    "ppv" to ("Montar jogo anterior — SELECT+L1" to "Mount previous game — SELECT+L1"),
    "pnx" to ("Montar próximo jogo — SELECT+R1" to "Mount next game — SELECT+R1"),
    "umt" to ("Desmontar jogo atual — SELECT+O" to "Unmount current game — SELECT+O"),
    "pgd" to ("Alternar Game Data externo — SELECT+□" to "Toggle external Game Data — SELECT+□"),
    "pxr" to ("Atualizar XML de jogos — SELECT+L3" to "Refresh game XML — SELECT+L3"),
    "vrc" to ("Gravar vídeo em jogo — SELECT+R3" to "Record video in-game — SELECT+R3"),
    "pid" to ("Mostrar IDPS na TV — R2+O" to "Show IDPS on TV — R2+O"),
    "puw" to ("Descarregar webMAN MOD — L3+R2+R3" to "Unload webMAN MOD — L3+R2+R3"),
    "psd" to ("Desligar sistema — L3+R2+X" to "Shut down system — L3+R2+X"),
    "prs" to ("Reiniciar sistema — L3+R2+O" to "Restart system — L3+R2+O"),
    "psv" to ("Atalho personalizado — R2+□" to "Custom shortcut — R2+□"),
    "pdf" to ("Alternar cooler dinâmico — L3+R2+START" to "Toggle dynamic fan control — L3+R2+START"),
    "pf1" to ("Ajustar cooler manual — SELECT+↑/↓" to "Adjust manual fan speed — SELECT+↑/↓"),
    "pf2" to ("Ajustar cooler mínimo — SELECT+←/→" to "Adjust minimum fan speed — SELECT+←/→"),
    "psc" to ("Desativar syscalls CFW — R2+▲" to "Disable CFW syscalls — R2+▲"),
    "dsc" to ("Desativar syscalls ao detectar disco físico" to "Disable syscalls when a physical disc is detected"),
    "kcc" to ("Remover syscalls do CCAPI ao desativar CFW" to "Remove CCAPI syscalls when disabling CFW syscalls"),
    "sc8" to ("Estado PS3MAPI após limpar syscalls" to "PS3MAPI state after disabling syscalls"),
    "pn0" to ("Montar rede #1 — SELECT+R2+□" to "Mount network source #1 — SELECT+R2+□"),
    "pn1" to ("Montar rede #2 — SELECT+L2+□" to "Mount network source #2 — SELECT+L2+□"),
    "pdc" to ("Alternar modo Cobra — L3+L2+▲" to "Toggle Cobra mode — L3+L2+▲"),
    "pr0" to ("Alternar modo Rebug — L3+L2+□" to "Switch to Rebug mode — L3+L2+□"),
    "pr1" to ("Alternar modo Normal — L3+L2+O" to "Switch to Normal mode — L3+L2+O"),
    "pr2" to ("Alternar menu Debug — L3+L2+X" to "Toggle Debug menu — L3+L2+X"),
    "p2c" to ("Alternar emulador Clássico 2 — SELECT+L2+▲" to "Toggle Classic 2 emulator — SELECT+L2+▲"),
    "p2s" to ("Trocar modo Clássico 2 — SELECT+L2+R2" to "Switch Classic 2 mode — SELECT+L2+R2"),
    "pkg" to ("Instalar pacotes PKG — SELECT+R2+O" to "Install PKG files — SELECT+R2+O"),
    "hom" to ("Ir para pasta de jogos — L2+L3+R3" to "Go to games folder — L2+L3+R3"),
    "pld" to ("Reproduzir disco — L2+START" to "Play disc — L2+START"),
    "ccbo" to ("Comando executado no atalho R2+□" to "Command run by the R2+□ shortcut"),
    // Espera USB
    "b" to ("Aguardar dispositivos USB ao iniciar" to "Wait for USB devices on startup"),
    "s" to ("Tempo adicional de espera para USB" to "Additional USB wait time"),
    "bootd" to ("Aguardar dispositivos USB ao iniciar" to "Wait for USB devices on startup"),
    "boots" to ("Tempo adicional de espera para USB" to "Additional USB wait time"),
)

private val knownDescriptions = mapOf(
    "adm" to ("Atenção: marcado faz o plugin iniciar em modo Usuário até receber a senha ou o combo no controle." to "When enabled, the plugin starts in User mode until you enter the password or use the controller shortcut."),
    "bn" to ("Cuidado: se ativado, bloqueia acessos externos caso o IP deste celular não esteja liberado abaixo." to "Remote access from this phone can be blocked if its IP address is not allowed below."),
    "pwd" to ("Protegida por máscara visual. Também usada para autenticar o modo Admin no app (máx. 20 caracteres, sem '&')." to "The password is masked. The app also uses it to authenticate Admin mode (up to 20 characters, no '&')."),
    "kcc" to ("Quando marcado, remove também as syscalls do CCAPI (comportamento invertido no servidor: desmarcado mantém o CCAPI ativo)." to "When enabled, CCAPI syscalls are removed too. Leave this off to keep CCAPI available."),
    "sc8" to ("Desativar syscalls com PS3MAPI desligado bloqueia funções avançadas até o próximo reinício." to "Disabling syscalls with PS3MAPI off blocks advanced functions until the console restarts."),
    "mt" to ("Percentual somado à velocidade manual quando um jogo é iniciado." to "Percentage added to manual fan speed when a game starts."),
    "mc" to ("Padrão recomendado no plugin: 4 - Segundo plano (3072 KB)." to "The plugin recommends container 4 (background, 3072 KB)."),
    "nc" to ("Quando ativo, força o uso do ícone interno do jogo em vez de capas externas." to "Uses the built-in icon for each game when enabled."),
)

private fun Pair<String, String>.localized(): String = AppLocale.tr(first, second)

private fun sanitizeSetupText(text: String): String = SetupFormParser.sanitizeServerText(text, localized = true)

private fun setupFieldLabel(field: SetupFormField): String {
    val name = field.name.lowercase()
    knownLabels[name]?.let { return it.localized() }
    if (name in NETWORK_SLOT_FIELD_NAMES) {
        val slot = name.last().digitToInt() + 1
        return when {
            name.startsWith("neth") -> AppLocale.tr("Endereço do servidor LAN #$slot", "LAN server #$slot address")
            name.startsWith("netp") -> AppLocale.tr("Porta do servidor LAN #$slot", "LAN server #$slot port")
            else -> AppLocale.tr("Servidor LAN #$slot", "LAN server #$slot")
        }
    }
    return sanitizeSetupText(field.label).ifBlank {
        val safeName = sanitizeSetupText(field.name)
        AppLocale.tr("Parâmetro $safeName", "Parameter $safeName")
    }
}

private fun matchesSetupField(field: SetupFormField, query: String): Boolean {
    val description = knownDescriptions[field.name.lowercase()]?.localized().orEmpty()
    return setupFieldLabel(field).contains(query, ignoreCase = true) ||
        field.name.contains(query, ignoreCase = true) ||
        description.contains(query, ignoreCase = true)
}

private val NUMBER_KEYBOARD_FIELDS = setOf(
    "ff", "tm", "netp", "netp0", "netp1", "netp2", "netp3", "netp4",
    "step", "mfan", "mfs", "manu", "mt", "fsp0",
)

private fun localizeRadioOption(fieldName: String, rawValue: String, rawLabel: String): String {
    val lower = fieldName.lowercase()
    return when (lower) {
        "temp" -> when (rawValue) {
            "0" -> AppLocale.tr("Automático na temperatura-alvo", "Automatic at target temperature")
            "1" -> AppLocale.tr("Manual (%)", "Manual (%)")
            "3" -> AppLocale.tr("Automático #2 (curva progressiva)", "Auto #2 (progressive curve)")
            "2" -> AppLocale.tr("SYSCON (controle original do console)", "SYSCON (built-in console control)")
            else -> sanitizeSetupText(rawLabel).ifBlank { sanitizeSetupText(rawValue) }
        }
        "b", "bootd" -> when (rawValue) {
            "9" -> "10 s"
            else -> "${sanitizeSetupText(rawValue)} s"
        }
        "s", "boots" -> "${sanitizeSetupText(rawValue)} s"
        else -> sanitizeSetupText(rawLabel).ifBlank { sanitizeSetupText(rawValue) }
    }
}

private fun localizeSelectOption(fieldName: String, option: SetupSelectOption): String {
    val lower = fieldName.lowercase()
    val v = option.value.trim()
    val translated = when (lower) {
        "ic" -> when (v) {
            "0" -> AppLocale.tr("Capas multiMAN", "multiMAN covers")
            "1" -> AppLocale.tr("Ícone do jogo (ICON0)", "Game icon (ICON0)")
            "2" -> AppLocale.tr("Ícones de disco", "Disc icons")
            "3" -> AppLocale.tr("Capas online", "Online covers")
            else -> null
        }
        "xi" -> when (v.lowercase()) {
            "0x03", "3" -> AppLocale.tr("Nenhum", "None")
            "0x13", "19" -> "Tags"
            "0x02", "2" -> "ID"
            "0x12", "18" -> "ID + Tags"
            "0x22", "34" -> AppLocale.tr("ID + Versão", "ID + Version")
            "0x32", "50" -> AppLocale.tr("ID + Versão + Tags", "ID + Version + Tags")
            "0x00", "0" -> AppLocale.tr("Caminho", "Path")
            "0x10", "16" -> AppLocale.tr("Caminho + Tags", "Path + Tags")
            "0x01", "1" -> AppLocale.tr("Caminho + ID", "Path + ID")
            "0x11", "17" -> AppLocale.tr("Caminho + ID + Tags", "Path + ID + Tags")
            "0x21", "33" -> AppLocale.tr("Caminho + ID + Versão", "Path + ID + Version")
            "0x31", "49" -> AppLocale.tr("Caminho + ID + Versão + Tags", "Path + ID + Version + Tags")
            else -> null
        }
        "mi" -> when (v) {
            "3" -> AppLocale.tr("Nenhum", "None")
            "2" -> "Info 1"
            "1" -> "Info 2"
            "0" -> "Info 1 + 2"
            else -> null
        }
        "fm" -> when (v) {
            "0" -> AppLocale.tr("Automático", "Auto")
            "1" -> AppLocale.tr("Rápido", "Quick")
            "2" -> AppLocale.tr("Forçado", "Forced")
            else -> null
        }
        "ms" -> when (v) {
            "0" -> AppLocale.tr("Desativado", "Disabled")
            "1" -> AppLocale.tr("Música", "Music")
            "2" -> AppLocale.tr("Vídeo", "Video")
            "3" -> AppLocale.tr("Descarregar", "Unload")
            else -> null
        }
        "rx" -> when (v) {
            "0" -> AppLocale.tr("Padrão", "Default")
            "1" -> AppLocale.tr("Sair da sessão + focar webMAN", "Sign out and focus webMAN")
            "2" -> "RELOADXMB"
            else -> null
        }
        "shh" -> when (v) {
            "0" -> AppLocale.tr("Desativado", "Disabled")
            "1" -> AppLocale.tr("Bloquear rede online", "Block online services")
            "2" -> AppLocale.tr("Apenas em jogos", "In-game only")
            else -> null
        }
        "usr" -> when (v) {
            "0" -> AppLocale.tr("Padrão", "Default")
            "1", "2", "3", "4" -> AppLocale.tr("Perfil $v", "Profile $v")
            "5" -> AppLocale.tr("Todos (*)", "All (*)")
            else -> null
        }
        "fp" -> when (v) {
            "0" -> AppLocale.tr("Padrão (896 KB)", "Default (896 KB)")
            "1" -> AppLocale.tr("Mínimo (320 KB)", "Minimum (320 KB)")
            "3" -> AppLocale.tr("Mínimo+ (512 KB)", "Minimum+ (512 KB)")
            "2" -> AppLocale.tr("Máximo (1280 KB)", "Maximum (1280 KB)")
            "4" -> AppLocale.tr("Máximo Console+ (1088 KB)", "Maximum Console+ (1088 KB)")
            "5" -> AppLocale.tr("Máximo Clássico 1+ (368 KB + 768 KB)", "Maximum Classic 1+ (368 KB + 768 KB)")
            "6" -> AppLocale.tr("Máximo Blu-ray+ (368 KB + 768 KB)", "Maximum Blu-ray+ (368 KB + 768 KB)")
            "7" -> AppLocale.tr("Máximo Portátil+ (368 KB + 768 KB)", "Maximum Portable+ (368 KB + 768 KB)")
            "8" -> AppLocale.tr("Máximo Clássico 2+ (368 KB + 768 KB)", "Maximum Classic 2+ (368 KB + 768 KB)")
            else -> null
        }
        "mc" -> when (v) {
            "0" -> AppLocale.tr("Padrão", "Default")
            "4" -> AppLocale.tr("4 - Segundo plano", "4 - Background")
            "3" -> AppLocale.tr("3 - Primeiro plano", "3 - Foreground")
            "2" -> AppLocale.tr("2 - Depuração", "2 - Debug")
            "1" -> AppLocale.tr("1 - Aplicativo", "1 - Application")
            else -> null
        }
        "bdr" -> when (v) {
            "0" -> AppLocale.tr("Padrão", "Default")
            "1" -> AppLocale.tr("A - América", "A - Americas")
            "2" -> AppLocale.tr("B - Europa", "B - Europe")
            "4" -> AppLocale.tr("C - Ásia", "C - Asia")
            else -> null
        }
        "dvr" -> when (v) {
            "0" -> AppLocale.tr("Padrão", "Default")
            "1" -> AppLocale.tr("1 - EUA/Canadá", "1 - US/Canada")
            "2" -> AppLocale.tr("2 - Europa/Japão", "2 - Europe/Japan")
            "4" -> AppLocale.tr("3 - Coreia/Hong Kong", "3 - Korea/Hong Kong")
            "8" -> AppLocale.tr("4 - América Latina/Austrália", "4 - Latin America/Australia")
            "16" -> AppLocale.tr("5 - Ásia", "5 - Asia")
            "32" -> AppLocale.tr("6 - China", "6 - China")
            else -> null
        }
        "sc8" -> when (v) {
            "1" -> AppLocale.tr("Ativado", "Enabled")
            "0" -> AppLocale.tr("Desativado", "Disabled")
            else -> null
        }
        "gc", "gv", "g1", "g2" -> if (v == "0000" || v == "0") AppLocale.tr("Padrão", "Default") else null
        "l" -> when (v) {
            "0" -> AppLocale.tr("Inglês", "English")
            "1" -> AppLocale.tr("Francês", "French")
            "2" -> AppLocale.tr("Italiano", "Italian")
            "3" -> AppLocale.tr("Espanhol", "Spanish")
            "4" -> AppLocale.tr("Alemão", "German")
            "5" -> AppLocale.tr("Holandês", "Dutch")
            "6" -> AppLocale.tr("Português", "Portuguese")
            "7" -> AppLocale.tr("Russo", "Russian")
            "8" -> AppLocale.tr("Húngaro", "Hungarian")
            "9" -> AppLocale.tr("Polonês", "Polish")
            "10" -> AppLocale.tr("Grego", "Greek")
            "11" -> AppLocale.tr("Croata", "Croatian")
            "12" -> AppLocale.tr("Búlgaro", "Bulgarian")
            "14" -> AppLocale.tr("Turco", "Turkish")
            "15" -> AppLocale.tr("Árabe", "Arabic")
            "16" -> AppLocale.tr("Chinês simplificado", "Simplified Chinese")
            "17" -> AppLocale.tr("Coreano", "Korean")
            "18" -> AppLocale.tr("Japonês", "Japanese")
            "19" -> AppLocale.tr("Chinês tradicional", "Traditional Chinese")
            "20" -> AppLocale.tr("Dinamarquês", "Danish")
            "21" -> AppLocale.tr("Tcheco", "Czech")
            "22" -> AppLocale.tr("Eslovaco", "Slovak")
            "99" -> AppLocale.tr("Personalizado", "Custom")
            else -> null
        }
        else -> null
    }
    return translated ?: sanitizeSetupText(option.label).ifBlank { sanitizeSetupText(option.value) }
}

private fun localizePresetLabel(preset: String): String {
    val clean = preset.trim()
    return when {
        clean.contains("block_servers", ignoreCase = true) -> AppLocale.tr("Bloquear servidores", "Block online servers")
        clean.contains("disable_syscalls", ignoreCase = true) -> AppLocale.tr("Desativar syscalls (manter CCAPI)", "Disable syscalls (keep CCAPI)")
        clean.contains("screenshot", ignoreCase = true) -> AppLocale.tr("Captura de tela", "Take screenshot")
        clean.endsWith("\$video", ignoreCase = true) -> AppLocale.tr("Gravar vídeo", "Record video")
        clean.endsWith("\$music", ignoreCase = true) -> AppLocale.tr("Música no XMB", "Play music in the XMB")
        clean.contains("/cpursx.ps3?mode", ignoreCase = true) -> AppLocale.tr("Alternar modo do cooler", "Switch fan mode")
        clean.contains("/klic.ps3?log", ignoreCase = true) -> AppLocale.tr("Log de KLIC", "KLIC log")
        clean.contains("/refresh.ps3?xmb", ignoreCase = true) -> AppLocale.tr("Atualizar XMB", "Refresh XMB")
        clean.contains("remoteplay", ignoreCase = true) -> AppLocale.tr("Modo remoto", "Remote mode")
        clean.contains("/install", ignoreCase = true) && !clean.contains("move.ps3", ignoreCase = true) ->
            AppLocale.tr("Instalar pacotes da pasta", "Install packages from folder")
        clean.contains("move.ps3", ignoreCase = true) && clean.contains("pkg", ignoreCase = true) ->
            AppLocale.tr("Mover pacotes baixados", "Move downloaded packages")
        else -> {
            val friendly = SystemMetrics.formatSafeDisplayPath(
                sanitizeSetupText(clean.substringAfterLast('/').replace(".ps3", "", ignoreCase = true)),
            )
            friendly.ifBlank { AppLocale.tr("Comando personalizado", "Custom command") }
        }
    }
}

@Composable
internal fun rememberAuthenticateSensitiveAction(
    owner: Any,
    subtitle: String,
    profileKey: String? = null,
    onError: (String) -> Unit,
): (() -> Unit) -> Unit {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnError by rememberUpdatedState(onError)
    var showScreenLockDialog by remember(owner, profileKey) { mutableStateOf(false) }
    val screenIsActive = remember(owner, profileKey, lifecycle) { mutableStateOf(true) }
    val authenticationPending = remember(owner, profileKey, lifecycle) { mutableStateOf(false) }
    DisposableEffect(screenIsActive) {
        screenIsActive.value = true
        onDispose { screenIsActive.value = false }
    }
    if (showScreenLockDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Configure um bloqueio de tela", "Set up a screen lock"),
            message = AppLocale.tr(
                "Para acessar dados sensíveis, configure um PIN, padrão ou senha no Android e tente novamente.",
                "To access sensitive information, set up an Android PIN, pattern, or password and try again.",
            ),
            confirmLabel = AppLocale.tr("Abrir configurações", "Open settings"),
            onConfirm = {
                showScreenLockDialog = false
                BiometricAuthHelper.openSecuritySettings(context)
            },
            onDismiss = { showScreenLockDialog = false },
        )
    }
    return authenticate@{ onAuthenticated ->
        if (authenticationPending.value) return@authenticate
        authenticationPending.value = true
        BiometricAuthHelper.authenticate(
            context = context,
            title = AppLocale.tr("Confirme sua identidade", "Confirm your identity"),
            subtitle = subtitle,
            onSuccess = {
                authenticationPending.value = false
                if (screenIsActive.value && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    onAuthenticated()
                }
            },
            onNoScreenLock = {
                authenticationPending.value = false
                if (screenIsActive.value) showScreenLockDialog = true
            },
            onError = { message ->
                authenticationPending.value = false
                if (screenIsActive.value) currentOnError(message)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WebmanSettingsScreen(
    viewModel: WebmanSettingsViewModel,
    onEditActiveConsole: () -> Unit,
    onOpenConsoleSwitcher: () -> Unit,
    onOpenAppSettings: () -> Unit,
    isActiveTab: Boolean = true,
    onEditConsoleFile: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current
    val profileKey = uiState.activeProfile?.connectionKey()
    val coroutineScope = rememberCoroutineScope()
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val authenticate = rememberAuthenticateSensitiveAction(
        owner = viewModel,
        profileKey = profileKey,
        subtitle = AppLocale.tr("Confirme sua identidade para acessar os dados do console.", "Confirm your identity to access console data."),
        onError = { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } },
    )

    SecureScreenFlagEffect(uiState.showSensitiveIds || uiState.showPassword)
    HideSensitiveOnBackgroundEffect { viewModel.hideSensitiveFields() }

    fun authenticateForCurrentProfile(action: () -> Unit) {
        authenticate {
            if (viewModel.uiState.value.activeProfile?.connectionKey() == profileKey) action()
        }
    }

    fun copyAfterAuthentication(label: String, fieldNames: List<String>) {
        authenticateForCurrentProfile {
            val fields = viewModel.uiState.value.editedForm?.fields.orEmpty()
            val value = fieldNames.joinToString("") { name ->
                fields.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value.orEmpty()
            }
            if (value.isNotBlank()) {
                BiometricAuthHelper.copySensitiveToClipboard(context, label, value)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        AppLocale.tr("Copiado para a área de transferência.", "Copied to the clipboard."),
                    )
                }
            }
        }
    }

    var expandedGroupNames by rememberSaveable {
        mutableStateOf(
            listOf(
                SetupSectionGroup.SCAN.name,
                SetupSectionGroup.FAN_TEMP.name,
            ),
        )
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGroup by rememberSaveable { mutableStateOf<SetupSectionGroup?>(null) }
    val trimmedQuery = searchQuery.trim()
    var collapsedSearchGroups by remember(trimmedQuery) { mutableStateOf(emptySet<SetupSectionGroup>()) }
    var pendingMaintenance by remember(profileKey) { mutableStateOf<SetupMaintenanceAction?>(null) }
    var pendingDiscardConfirm by remember(profileKey) { mutableStateOf<PendingDiscardAction?>(null) }
    var pendingSaveConfirm by remember(profileKey) { mutableStateOf<String?>(null) }
    var navigateBackAfterDiscard by remember { mutableStateOf(false) }

    LaunchedEffect(profileKey, isActiveTab) {
        if (isActiveTab) viewModel.ensureLoaded()
    }
    LaunchedEffect(isActiveTab) {
        if (!isActiveTab) viewModel.onScreenLeft()
    }
    DisposableEffect(viewModel) {
        onDispose(viewModel::onScreenLeft)
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(navigateBackAfterDiscard, uiState.hasAnyUnsavedChanges) {
        if (navigateBackAfterDiscard && !uiState.hasAnyUnsavedChanges) {
            navigateBackAfterDiscard = false
            backDispatcher?.onBackPressed()
        }
    }

    BackHandler(enabled = uiState.hasAnyUnsavedChanges && pendingDiscardConfirm == null && isActiveTab) {
        pendingDiscardConfirm = PendingDiscardAction.BACK
    }

    fun dispatchSaveWithGuards(skipBindCheck: Boolean = false, skipAdminCheck: Boolean = false) {
        val form = uiState.editedForm
        val orig = uiState.originalForm
        val editedBn = form?.fields?.firstOrNull { it.name.equals("bn", ignoreCase = true) }
        val origBn = orig?.fields?.firstOrNull { it.name.equals("bn", ignoreCase = true) }
        val editedAip = form?.fields?.firstOrNull { it.name.equals("aip", ignoreCase = true) }?.value?.trim().orEmpty()
        val origAip = orig?.fields?.firstOrNull { it.name.equals("aip", ignoreCase = true) }?.value?.trim().orEmpty()
        val needsBindConfirm = editedBn?.checked == true &&
            (origBn?.checked == false || editedAip != origAip || editedAip.isBlank())

        if (!skipBindCheck && needsBindConfirm) {
            pendingSaveConfirm = "BIND"
            return
        }
        val editedAdm = form?.fields?.firstOrNull { it.name.equals("adm", ignoreCase = true) }
        val origAdm = orig?.fields?.firstOrNull { it.name.equals("adm", ignoreCase = true) }
        val needsAdminConfirm = editedAdm?.checked == true && origAdm?.checked == false
        if (!skipAdminCheck && needsAdminConfirm) {
            pendingSaveConfirm = "ADMIN"
            return
        }
        viewModel.saveFullSetup()
    }

    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    val chipConnectionState = when {
        uiState.activeProfile == null -> ConnectionState.Disconnected
        uiState.isOnline && uiState.status != null -> uiState.status?.let { ConnectionState.Online(it) } ?: ConnectionState.Connecting
        uiState.isLoading -> ConnectionState.Connecting
        else -> ConnectionState.Offline(uiState.settingsError.orEmpty())
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("webMAN MOD", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = AppLocale.tr("Configurações do plugin", "Plugin settings"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                actions = {
                    ConsoleSelectorChip(
                        profile = uiState.activeProfile,
                        connectionState = chipConnectionState,
                        onClick = onOpenConsoleSwitcher,
                        isReconnecting = uiState.isLoading,
                    )
                    AppSettingsButton(onClick = onOpenAppSettings)
                },
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = uiState.isOnline && uiState.editedForm != null,
                enter = if (reducedMotion) {
                    fadeIn(tween(80))
                } else {
                    slideInVertically(
                        animationSpec = tween(260, easing = WebmanMotion.EmphasizedDecelerate),
                        initialOffsetY = { it },
                    ) + fadeIn(tween(200))
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(80))
                } else {
                    slideOutVertically(
                        animationSpec = tween(180, easing = WebmanMotion.EmphasizedAccelerate),
                        targetOffsetY = { it },
                    ) + fadeOut(tween(140))
                },
            ) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    ) {
                        uiState.validationError?.let { valErr ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = valErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 6.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uiState.hasAnyUnsavedChanges) {
                                OutlinedButton(
                                    onClick = { pendingDiscardConfirm = PendingDiscardAction.DISCARD_EDITS },
                                    enabled = !uiState.isSaving,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Text(AppLocale.tr("Descartar", "Discard"))
                                }
                            }
                            Button(
                                onClick = { dispatchSaveWithGuards() },
                                enabled = !uiState.isSaving && uiState.hasAnyUnsavedChanges && uiState.validationError == null,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                if (uiState.isSaving) {
                                    LoadingIndicator(modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                    Text(AppLocale.tr("Salvando...", "Saving..."))
                                } else {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                    val label = if (uiState.changedFieldCount > 0) {
                                        AppLocale.tr("Salvar configurações (${uiState.changedFieldCount})", "Save settings (${uiState.changedFieldCount})")
                                    } else {
                                        AppLocale.tr("Salvar configurações", "Save settings")
                                    }
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = {
                if (uiState.hasAnyUnsavedChanges) {
                    pendingDiscardConfirm = PendingDiscardAction.REFRESH
                } else {
                    viewModel.refresh()
                }
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                    contentPadding = PaddingValues(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                ) {
                    item(key = "plugin_header") {
                        PluginHeaderCard(
                            version = uiState.displayVersion,
                            editionLabel = uiState.displayEdition.localizedLabel(),
                            isOnline = uiState.isOnline,
                            isLoading = uiState.isLoading,
                            canRefresh = uiState.activeProfile != null && !uiState.isLoading,
                            hasUnsavedChanges = uiState.hasAnyUnsavedChanges,
                            changedFieldCount = uiState.changedFieldCount,
                            fieldCount = uiState.editedForm?.rawFieldCount ?: 0,
                            onRefresh = {
                                if (uiState.hasAnyUnsavedChanges) {
                                    pendingDiscardConfirm = PendingDiscardAction.REFRESH
                                } else {
                                    viewModel.refresh()
                                }
                            },
                        )
                    }

                    uiState.lastSaveImpact?.let { impact ->
                        item(key = "save_impact") {
                            SaveImpactBanner(
                                impact = impact,
                                onReloadXmb = viewModel::reloadXmb,
                                onRefreshGames = viewModel::refreshGamesNow,
                                onRestartConsole = { pendingSaveConfirm = "RESTART" },
                                onDismiss = viewModel::dismissSaveImpact,
                            )
                        }
                    }

                    when {
                        uiState.activeProfile == null -> {
                            item(key = "no_profile") {
                                ErrorCard(AppLocale.tr("Nenhum console selecionado", "No console selected"), AppLocale.tr("Selecione um console para visualizar as configurações do plugin.", "Select a console to view its plugin settings."))
                            }
                        }

                        uiState.isLoading && uiState.editedForm == null -> {
                            item(key = "loading_setup") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.lg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    WmandroidLogoLoadingIndicator()
                                }
                            }
                        }

                        !uiState.isOnline && uiState.editedForm == null -> {
                            item(key = "offline_setup") {
                                OfflineSetupCard(
                                    reason = uiState.settingsError ?: AppLocale.tr("Console offline ou inacessível", "Console offline or unreachable"),
                                    onRetry = viewModel::refresh,
                                )
                            }
                        }

                        uiState.isAdminError -> {
                            item(key = "admin_required") {
                                AdminRequiredCard(
                                    hasPassword = !uiState.activeProfile?.adminPassword.isNullOrBlank(),
                                    isSaving = uiState.isSaving,
                                    onActivateAdmin = viewModel::enableAdminMode,
                                    onEditConsole = onEditActiveConsole,
                                )
                            }
                        }

                        else -> {
                            if (uiState.settingsError != null) {
                                item(key = "setup_error") {
                                    ErrorCard(
                                        title = AppLocale.tr("Aviso ao consultar configurações", "Could not read settings"),
                                        message = uiState.settingsError.orEmpty(),
                                    )
                                }
                            }

                            val form = uiState.editedForm
                            if (form != null) {
                                if (form.syscallsDisabled) {
                                    item(key = "syscalls_disabled_banner") {
                                        SetupWarningBanner(
                                            title = AppLocale.tr("Syscalls CFW desativadas nesta sessão", "CFW syscalls disabled for this session"),
                                            message = AppLocale.tr("Algumas funções avançadas ficam bloqueadas até o próximo reinício do console.", "Some advanced features are unavailable until the console restarts."),
                                        )
                                    }
                                }
                                if (form.cobraDisabled) {
                                    item(key = "cobra_disabled_banner") {
                                        SetupWarningBanner(
                                            title = AppLocale.tr("Recursos Cobra desativados nesta sessão", "Cobra features disabled for this session"),
                                            message = AppLocale.tr("Montagem de imagens e recursos estendidos podem exigir reativação ou reinício.", "Mounting images and using extended features may require re-enabling Cobra or restarting the console."),
                                        )
                                    }
                                }

                                item(key = "setup_search") {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text(AppLocale.tr("Filtrar opções por nome ou parâmetro", "Filter by option or parameter name")) },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = AppLocale.tr("Limpar filtro", "Clear search"))
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                val grouped = groupSetupFields(form.fields)
                                val fcEnabled = form.fields.firstOrNull { it.name.equals("fc", ignoreCase = true) }?.checked ?: true
                                val tempMode = form.fields.firstOrNull { it.name.equals("temp", ignoreCase = true) }?.value ?: "0"
                                val nfChecked = form.fields.firstOrNull { it.name.equals("nf", ignoreCase = true) }?.checked == true
                                val showCustomComboEditor = form.customComboEditable || form.customComboPresets.isNotEmpty()
                                val hasHardwareIds = form.hardwareIdpsPart1 != null || form.hardwarePsidPart1 != null
                                val hasMaintenance = uiState.displayEdition != WebmanEdition.LITE
                                val availableGroups = SetupSectionGroup.entries.filter { group ->
                                    grouped[group].orEmpty().isNotEmpty() || when (group) {
                                        SetupSectionGroup.FAN_TEMP -> form.hasChartLink || uiState.thermalSamples.isNotEmpty()
                                        SetupSectionGroup.SCAN -> form.ignoreListEditable
                                        SetupSectionGroup.COMBOS -> showCustomComboEditor
                                        SetupSectionGroup.IDPS_MEMORY -> hasHardwareIds
                                        SetupSectionGroup.MAINTENANCE -> hasMaintenance
                                        else -> false
                                    }
                                }
                                val focusedGroup = selectedGroup?.takeIf { it in availableGroups }
                                if (availableGroups.isNotEmpty()) {
                                    item(key = "setup_section_filters") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                        ) {
                                            FilterChip(
                                                selected = focusedGroup == null,
                                                onClick = { selectedGroup = null },
                                                label = { Text(AppLocale.tr("Todas", "All")) },
                                            )
                                            availableGroups.forEach { group ->
                                                FilterChip(
                                                    selected = focusedGroup == group,
                                                    onClick = {
                                                        selectedGroup = group.takeUnless { focusedGroup == it }
                                                        if (selectedGroup != null && group.name !in expandedGroupNames) {
                                                            expandedGroupNames = expandedGroupNames + group.name
                                                        }
                                                        collapsedSearchGroups = collapsedSearchGroups - group
                                                    },
                                                    label = { Text(group.chipLabel, maxLines = 1) },
                                                )
                                            }
                                        }
                                    }
                                }

                                var matchedGroupCount = 0
                                availableGroups.forEach groupLoop@{ group ->
                                    if (focusedGroup != null && focusedGroup != group) return@groupLoop
                                    val rawGroupFields = grouped[group].orEmpty()
                                    val showWholeGroup = trimmedQuery.isBlank() ||
                                        group.title.contains(trimmedQuery, ignoreCase = true) ||
                                        group.chipLabel.contains(trimmedQuery, ignoreCase = true)
                                    val groupFields = if (showWholeGroup) rawGroupFields else rawGroupFields.filter { field ->
                                        matchesSetupField(field, trimmedQuery)
                                    }
                                    val showChart = group == SetupSectionGroup.FAN_TEMP &&
                                        (showWholeGroup || AppLocale.tr("gráfico histórico térmico CPU RSX ventoinha", "thermal chart history CPU RSX fan")
                                            .contains(trimmedQuery, ignoreCase = true))
                                    val showIgnoreList = group == SetupSectionGroup.SCAN && form.ignoreListEditable &&
                                        (showWholeGroup || groupFields.any { it.name.equals("igf", true) } ||
                                            AppLocale.tr("lista de exclusão wm_ignore.txt", "exclusion list wm_ignore.txt")
                                                .contains(trimmedQuery, ignoreCase = true))
                                    val showCombo = group == SetupSectionGroup.COMBOS && showCustomComboEditor &&
                                        (showWholeGroup || groupFields.any { it.name.equals("ccbo", true) || it.name.equals("psv", true) } ||
                                            AppLocale.tr("editor do atalho personalizado R2 + □", "custom shortcut editor R2 + □")
                                                .contains(trimmedQuery, ignoreCase = true) ||
                                            form.customComboPresets.any { localizePresetLabel(it).contains(trimmedQuery, ignoreCase = true) })
                                    val showMaintenance = group == SetupSectionGroup.MAINTENANCE && hasMaintenance &&
                                        (showWholeGroup || matchesMaintenance(trimmedQuery, form.hasNoBdAction))
                                    if (groupFields.isEmpty() && !(showWholeGroup || showChart || showIgnoreList || showCombo || showMaintenance)) {
                                        return@groupLoop
                                    }
                                    matchedGroupCount++

                                    item(key = "group_${group.name}") {
                                        val isExpanded = if (trimmedQuery.isNotEmpty()) {
                                            group !in collapsedSearchGroups
                                        } else {
                                            group.name in expandedGroupNames
                                        }
                                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                        CollapsibleSetupSection(
                                            group = group,
                                            fieldCount = groupFields.size,
                                            expanded = isExpanded,
                                            onToggleExpand = {
                                                if (trimmedQuery.isNotEmpty()) {
                                                    collapsedSearchGroups = if (isExpanded) {
                                                        collapsedSearchGroups + group
                                                    } else {
                                                        collapsedSearchGroups - group
                                                    }
                                                } else {
                                                    expandedGroupNames = if (isExpanded) {
                                                        expandedGroupNames - group.name
                                                    } else {
                                                        expandedGroupNames + group.name
                                                    }
                                                }
                                            },
                                            modifier = itemMod,
                                        ) {
                                            when (group) {
                                                SetupSectionGroup.FAN_TEMP -> if (showChart) {
                                                    ThermalChartBlock(
                                                        chartPoints = uiState.thermalChartPoints,
                                                        samples = uiState.thermalSamples,
                                                        isLoading = uiState.isLoadingChart,
                                                        onRefreshChart = viewModel::loadThermalChart,
                                                    )
                                                    HorizontalDivider()
                                                }

                                                SetupSectionGroup.IDPS_MEMORY -> {
                                                    val hasSensitiveIds = groupFields.any {
                                                        it.name.lowercase() in IDPS_MEMORY_FIELD_NAMES
                                                    } || form.hardwareIdpsPart1 != null || form.hardwarePsidPart1 != null
                                                    if (hasSensitiveIds) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Text(
                                                                text = AppLocale.tr("Identificadores protegidos (nunca enviados para logs ou erros)", "Protected identifiers are kept out of logs and error messages"),
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                            IconButton(
                                                                onClick = {
                                                                    if (uiState.showSensitiveIds) viewModel.toggleShowSensitiveIds()
                                                                    else authenticateForCurrentProfile(viewModel::toggleShowSensitiveIds)
                                                                },
                                                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (uiState.showSensitiveIds) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                                    contentDescription = if (uiState.showSensitiveIds) AppLocale.tr("Ocultar dados sensíveis", "Hide sensitive values") else AppLocale.tr("Mostrar dados sensíveis", "Show sensitive values"),
                                                                )
                                                            }
                                                        }
                                                        FlowRow(
                                                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                                        ) {
                                                            if (form.hardwareIdpsPart1 != null && form.hardwareIdpsPart2 != null) {
                                                                OutlinedButton(
                                                                    onClick = { authenticateForCurrentProfile(viewModel::fillHardwareIdps) },
                                                                    enabled = !uiState.isSaving,
                                                                    shapes = ButtonDefaults.shapes(),
                                                                ) {
                                                                    Text(AppLocale.tr("Preencher IDPS EID0", "Use EID0 IDPS"))
                                                                }
                                                            }
                                                            if (form.fields.any { it.name.lowercase() in IDPS_VALUE_FIELD_NAMES && it.value.isNotBlank() }) {
                                                                OutlinedButton(
                                                                    onClick = { copyAfterAuthentication("IDPS", IDPS_VALUE_FIELD_NAMES) },
                                                                    shapes = ButtonDefaults.shapes(),
                                                                ) {
                                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text(AppLocale.tr("Copiar IDPS", "Copy IDPS"))
                                                                }
                                                            }
                                                            if (form.hardwarePsidPart1 != null && form.hardwarePsidPart2 != null) {
                                                                OutlinedButton(
                                                                    onClick = { authenticateForCurrentProfile(viewModel::fillHardwarePsid) },
                                                                    enabled = !uiState.isSaving,
                                                                    shapes = ButtonDefaults.shapes(),
                                                                ) {
                                                                    Text(AppLocale.tr("Preencher PSID", "Use hardware PSID"))
                                                                }
                                                            }
                                                            if (form.fields.any { it.name.lowercase() in PSID_VALUE_FIELD_NAMES && it.value.isNotBlank() }) {
                                                                OutlinedButton(
                                                                    onClick = { copyAfterAuthentication("PSID", PSID_VALUE_FIELD_NAMES) },
                                                                    shapes = ButtonDefaults.shapes(),
                                                                ) {
                                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text(AppLocale.tr("Copiar PSID", "Copy PSID"))
                                                                }
                                                            }
                                                        }
                                                        HorizontalDivider()
                                                    }
                                                }

                                                SetupSectionGroup.NETWORK -> {
                                                    val passwordField = groupFields.firstOrNull { it.name.equals("pwd", ignoreCase = true) }
                                                    if (passwordField != null) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Text(
                                                                text = AppLocale.tr("A senha Admin/FTP fica mascarada por segurança.", "The Admin / FTP password is masked."),
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                            if (passwordField.value.isNotBlank()) {
                                                                IconButton(
                                                                    onClick = {
                                                                        copyAfterAuthentication(
                                                                            AppLocale.tr("Senha Admin", "Admin password"), listOf("pwd"),
                                                                        )
                                                                    },
                                                                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                                                                ) {
                                                                    Icon(
                                                                        Icons.Rounded.ContentCopy,
                                                                        contentDescription = AppLocale.tr("Copiar senha", "Copy password"),
                                                                    )
                                                                }
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    if (uiState.showPassword) viewModel.toggleShowPassword()
                                                                    else authenticateForCurrentProfile(viewModel::toggleShowPassword)
                                                                },
                                                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (uiState.showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                                    contentDescription = if (uiState.showPassword) AppLocale.tr("Ocultar senha", "Hide password") else AppLocale.tr("Mostrar senha", "Show password"),
                                                                )
                                                            }
                                                        }
                                                        HorizontalDivider()
                                                    }
                                                }

                                                SetupSectionGroup.COMBOS -> {
                                                    FilledTonalButton(
                                                        onClick = viewModel::disableAllPadShortcuts,
                                                        enabled = !uiState.isSaving,
                                                        shapes = ButtonDefaults.shapes(),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        Text(AppLocale.tr("Desativar todos os atalhos do controle", "Disable all controller shortcuts"))
                                                    }
                                                    HorizontalDivider()
                                                }

                                                else -> Unit
                                            }

                                            val clockFields = if (group == SetupSectionGroup.SYSTEM_OVERCLOCK) {
                                                groupFields.filter { it.name.lowercase() in OVERCLOCK_FIELD_NAMES }
                                            } else {
                                                emptyList()
                                            }
                                            val networkSlots = if (group == SetupSectionGroup.NETWORK) {
                                                networkSlotsFor(groupFields)
                                            } else {
                                                emptyList()
                                            }
                                            if (networkSlots.isNotEmpty()) {
                                                NetworkSlotsFieldsBlock(
                                                    slots = networkSlots,
                                                    enabled = !uiState.isSaving,
                                                    onCheckedChange = viewModel::updateFieldChecked,
                                                    onValueChange = viewModel::updateFieldValue,
                                                )
                                            }
                                            val networkSlotFields = networkSlots.flatMap { listOfNotNull(it.enabled, it.host, it.port) }
                                            val dedicatedFields = (clockFields + networkSlotFields).toSet()
                                            (groupFields - dedicatedFields).forEach { field ->
                                                val lower = field.name.lowercase()
                                                if (showCombo && form.customComboEditable &&
                                                    lower == "ccbo" && field.kind == SetupFieldKind.TEXT
                                                ) {
                                                    return@forEach
                                                }
                                                val isFieldAttenuated = when (lower) {
                                                    "step", "mfan", "mfs" -> !fcEnabled || tempMode != "0"
                                                    "manu", "mt" -> !fcEnabled || tempMode != "1"
                                                    "fm" -> nfChecked
                                                    else -> false
                                                }
                                                val revealSensitive = when (lower) {
                                                    "pwd" -> uiState.showPassword
                                                    in IDPS_MEMORY_FIELD_NAMES -> uiState.showSensitiveIds
                                                    else -> false
                                                }
                                                key(field.name, field.kind, field.orderIndex) {
                                                    SetupFieldControl(
                                                        field = field,
                                                        showSensitive = revealSensitive,
                                                        enabled = !uiState.isSaving,
                                                        attenuated = isFieldAttenuated,
                                                        onCheckedChange = { viewModel.updateFieldChecked(field.name, it) },
                                                        onValueChange = { viewModel.updateFieldValue(field.name, field.kind, it) },
                                                    )
                                                }
                                            }

                                            if (clockFields.isNotEmpty()) {
                                                HorizontalDivider()
                                                Text(
                                                    text = AppLocale.tr("Overclock de vídeo (RSX)", "Video overclock (RSX)"),
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                Text(
                                                    text = AppLocale.tr(
                                                        "Use somente com CFW compatível. Frequências extremas podem congelar o console até reiniciar.",
                                                        "Use only with compatible CFW. Extreme clock speeds can freeze the console until restart.",
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                                val hasNonDefaultClocks = rawGroupFields.any {
                                                    it.name.lowercase() in OVERCLOCK_FIELD_NAMES &&
                                                        it.value.isNotBlank() && it.value.toIntOrNull() != 0
                                                }
                                                OutlinedButton(
                                                    onClick = viewModel::restoreDefaultClocks,
                                                    enabled = !uiState.isSaving && hasNonDefaultClocks,
                                                    shapes = ButtonDefaults.shapes(),
                                                ) {
                                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(AppLocale.tr("Restaurar clocks padrão", "Restore default clock speeds"))
                                                }
                                                clockFields.forEach { field ->
                                                    SetupFieldControl(
                                                        field = field,
                                                        showSensitive = false,
                                                        enabled = !uiState.isSaving,
                                                        attenuated = false,
                                                        onCheckedChange = { viewModel.updateFieldChecked(field.name, it) },
                                                        onValueChange = { viewModel.updateFieldValue(field.name, field.kind, it) },
                                                    )
                                                }
                                            }

                                            if (showIgnoreList) {
                                                HorizontalDivider()
                                                IgnoreListEditor(
                                                    content = uiState.ignoreListDraft,
                                                    dirty = uiState.ignoreListDirty,
                                                    enabled = !uiState.isSaving,
                                                    onContentChange = viewModel::updateIgnoreListDraft,
                                                    onSave = viewModel::saveIgnoreList,
                                                )
                                            }

                                            if (showCombo) {
                                                HorizontalDivider()
                                                CustomComboEditor(
                                                    command = uiState.customComboDraft,
                                                    dirty = uiState.customComboDirty,
                                                    presets = form.customComboPresets,
                                                    editableFile = form.customComboEditable,
                                                    enabled = !uiState.isSaving,
                                                    onCommandChange = viewModel::updateCustomComboDraft,
                                                    onSelectPreset = viewModel::applyCustomComboPreset,
                                                    onSaveFile = viewModel::saveCustomCombo,
                                                )
                                            }

                                            if (showMaintenance) {
                                                SetupMaintenanceBlock(
                                                    hasNoBdAction = form.hasNoBdAction,
                                                    enabled = !uiState.isSaving,
                                                    onActionClick = { pendingMaintenance = it },
                                                    onEditConsoleFile = onEditConsoleFile,
                                                )
                                            }
                                        }
                                    }
                                }

                                if (trimmedQuery.isNotEmpty() && matchedGroupCount == 0) {
                                    item(key = "no_search_match") {
                                        Card(
                                            shape = MaterialTheme.shapes.medium,
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (focusedGroup == null) {
                                                    AppLocale.tr("Nenhuma opção corresponde à busca.", "No settings match your search.")
                                                } else {
                                                    AppLocale.tr(
                                                        "Nenhuma opção nesta seção. Selecione Todas para buscar em outras seções.",
                                                        "No settings match here. Select All to search other sections.",
                                                    )
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(MdSpacing.md),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (pendingSaveConfirm) {
        "BIND" -> {
            val editedAip = uiState.editedForm?.fields?.firstOrNull { it.name.equals("aip", true) }?.value?.trim().orEmpty()
            val msg = if (editedAip.isBlank()) {
                AppLocale.tr("Você ativou o bloqueio de acesso remoto (FTP/Web), mas deixou o campo de IP permitido em branco. Isso pode bloquear o acesso deste celular ao plugin até desativar via controle ou FTP/USB. Deseja salvar mesmo assim?", "Remote FTP and web access is restricted and the allowed IP field is blank. This phone may lose access until you change the restriction using the controller or via FTP or USB. Save these settings?")
            } else {
                val displayIp = sanitizeSetupText(editedAip)
                AppLocale.tr(
                    "O acesso remoto ficará restrito a \"$displayIp\". Confirme que este dispositivo usa esse endereço antes de salvar.",
                    "Remote access will be restricted to \"$displayIp\". Make sure this device uses that address before saving.",
                )
            }
            WebmanExpressiveDialog(
                title = AppLocale.tr("Confirmar restrição de acesso remoto?", "Restrict remote access?"),
                message = msg,
                confirmLabel = AppLocale.tr("Continuar e salvar", "Continue and save"),
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                icon = Icons.Rounded.Warning,
                isDestructive = true,
                onConfirm = {
                    pendingSaveConfirm = null
                    dispatchSaveWithGuards(skipBindCheck = true)
                },
                onDismiss = { pendingSaveConfirm = null },
            )
        }

        "ADMIN" -> {
            WebmanExpressiveDialog(
                title = AppLocale.tr("Ativar bloqueio do modo Usuário?", "Restrict access to User mode?"),
                message = AppLocale.tr("Você marcou a opção de atalho Admin/Usuário. Ao salvar, o webMAN MOD entrará em modo restrito e exigirá senha ou combinação no controle para futuras alterações.", "You enabled the Admin / User shortcut. After saving, webMAN MOD will enter User mode. Further changes will require a password or the controller shortcut."),
                confirmLabel = AppLocale.tr("Salvar mesmo assim", "Save anyway"),
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                icon = Icons.Rounded.Warning,
                isDestructive = true,
                onConfirm = {
                    pendingSaveConfirm = null
                    dispatchSaveWithGuards(skipBindCheck = true, skipAdminCheck = true)
                },
                onDismiss = { pendingSaveConfirm = null },
            )
        }

        "RESTART" -> {
            WebmanExpressiveDialog(
                title = AppLocale.tr("Reiniciar console?", "Restart the console?"),
                message = AppLocale.tr("Algumas alterações das configurações só entram em vigor após reiniciar o console.", "Some settings take effect after the console restarts."),
                confirmLabel = AppLocale.tr("Reiniciar console", "Restart console"),
                dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
                icon = Icons.Rounded.RestartAlt,
                onConfirm = {
                    pendingSaveConfirm = null
                    viewModel.restartConsole()
                },
                onDismiss = { pendingSaveConfirm = null },
            )
        }
    }

    pendingDiscardConfirm?.let { discardAction ->
        val (title, msg, confirmText) = when (discardAction) {
            PendingDiscardAction.DISCARD_EDITS -> Triple(
                AppLocale.tr("Descartar alterações?", "Discard changes?"),
                AppLocale.tr("Existem alterações não salvas (${uiState.changedFieldCount}). Deseja descartá-las e restaurar os valores recebidos do console?", "You have unsaved changes (${uiState.changedFieldCount}). Discard them and restore the settings loaded from the console?"),
                AppLocale.tr("Descartar", "Discard"),
            )
            PendingDiscardAction.REFRESH -> Triple(
                AppLocale.tr("Recarregar e descartar alterações?", "Reload and discard changes?"),
                AppLocale.tr("Recarregar as configurações do console irá sobrescrever as alterações pendentes neste formulário.", "Reloading settings from the console will overwrite the changes in this form."),
                AppLocale.tr("Recarregar", "Reload"),
            )
            PendingDiscardAction.BACK -> Triple(
                AppLocale.tr("Sair sem salvar alterações?", "Leave without saving?"),
                AppLocale.tr("Você fez alterações que ainda não foram enviadas ao console. Deseja descartá-las e voltar?", "Some changes have yet to be sent to the console. Discard them and go back?"),
                AppLocale.tr("Descartar e sair", "Discard and leave"),
            )
        }
        WebmanExpressiveDialog(
            title = title,
            message = msg,
            confirmLabel = confirmText,
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Warning,
            isDestructive = true,
            onConfirm = {
                pendingDiscardConfirm = null
                when (discardAction) {
                    PendingDiscardAction.DISCARD_EDITS -> viewModel.discardFormEdits()
                    PendingDiscardAction.REFRESH -> viewModel.refresh()
                    PendingDiscardAction.BACK -> {
                        viewModel.discardFormEdits()
                        navigateBackAfterDiscard = true
                    }
                }
            },
            onDismiss = { pendingDiscardConfirm = null },
        )
    }

    pendingMaintenance?.let { action ->
        val (title, message, confirmLabel, isDestructive) = when (action) {
            SetupMaintenanceAction.RESET_CONFIG -> listOf(
                AppLocale.tr("Redefinir configurações?", "Reset settings?"),
                AppLocale.tr("Apaga o arquivo wm_config.bin e restaura todas as configurações do webMAN MOD para os valores padrão.", "Deletes wm_config.bin and restores all webMAN MOD settings to their defaults."),
                AppLocale.tr("Redefinir configurações", "Reset settings"),
                "true",
            )
            SetupMaintenanceAction.WMRESET -> listOf(
                AppLocale.tr("Reset completo (config + cache)?", "Reset settings and cache?"),
                AppLocale.tr("Apaga as configurações e os caches internos salvos pelo webMAN MOD. Recomenda-se reiniciar o console em seguida.", "Deletes saved webMAN MOD settings and internal caches. Restart the console afterward."),
                AppLocale.tr("Reset completo", "Full reset"),
                "true",
            )
            SetupMaintenanceAction.CLEAR_WMTMP -> listOf(
                AppLocale.tr("Limpar cache temporário (wmtmp)?", "Clear temporary cache (wmtmp)?"),
                AppLocale.tr("Desmonta o jogo atual e remove os arquivos temporários de lista e capas em wmtmp. Será preciso atualizar os jogos novamente.", "Unmounts the current game and removes temporary game list and cover files in wmtmp. Refresh the game list afterward."),
                AppLocale.tr("Limpar wmtmp", "Clear wmtmp"),
                "true",
            )
            SetupMaintenanceAction.CLEAR_HISTORY -> listOf(
                AppLocale.tr("Limpar histórico?", "Clear history?"),
                AppLocale.tr("Remove o histórico de execução e pastas de jogos vazias registradas no sistema.", "Removes game launch history and empty game folders recorded by the system."),
                AppLocale.tr("Limpar histórico", "Clear history"),
                "false",
            )
            SetupMaintenanceAction.REBUILD_DB -> listOf(
                AppLocale.tr("Reconstruir banco de dados?", "Rebuild database?"),
                AppLocale.tr("Solicita a reconstrução do banco de dados do sistema e reinicia o console imediatamente.", "Starts a system database rebuild and immediately restarts the console."),
                AppLocale.tr("Reconstruir banco", "Rebuild database"),
                "true",
            )
            SetupMaintenanceAction.RECOVERY_MODE -> listOf(
                AppLocale.tr("Entrar no Modo Recovery?", "Enter Recovery Mode?"),
                AppLocale.tr("Reinicia o console diretamente no Modo Recovery. Você precisará conectar um controle pelo cabo USB para operar o console.", "Restarts the console in Recovery Mode. Connect a controller with a USB cable to use the console."),
                AppLocale.tr("Modo Recovery", "Recovery Mode"),
                "true",
            )
            SetupMaintenanceAction.TOGGLE_NOBD -> listOf(
                AppLocale.tr("Alternar patch noBD?", "Toggle the noBD patch?"),
                AppLocale.tr("Alterna o modo noBD para consoles sem leitor óptico conectado ou com leitor defeituoso.", "Toggles noBD mode for consoles with a disconnected or faulty optical drive."),
                AppLocale.tr("Alternar noBD", "Toggle noBD"),
                "false",
            )
        }
        WebmanExpressiveDialog(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Warning,
            isDestructive = isDestructive == "true",
            onConfirm = {
                pendingMaintenance = null
                when (action) {
                    SetupMaintenanceAction.RESET_CONFIG -> viewModel.resetWebmanConfig()
                    SetupMaintenanceAction.WMRESET -> viewModel.resetWebmanConfigAndCache()
                    SetupMaintenanceAction.CLEAR_WMTMP -> viewModel.clearWmtmpCache()
                    SetupMaintenanceAction.CLEAR_HISTORY -> viewModel.clearHistory()
                    SetupMaintenanceAction.REBUILD_DB -> viewModel.rebuildDatabase()
                    SetupMaintenanceAction.RECOVERY_MODE -> viewModel.enterRecoveryMode()
                    SetupMaintenanceAction.TOGGLE_NOBD -> viewModel.toggleNoBdPatch()
                }
            },
            onDismiss = { pendingMaintenance = null },
        )
    }
}

@Composable
private fun SetupWarningBanner(title: String, message: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(MdSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(message, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PluginHeaderCard(
    version: String?,
    editionLabel: String,
    isOnline: Boolean,
    isLoading: Boolean,
    canRefresh: Boolean,
    hasUnsavedChanges: Boolean,
    changedFieldCount: Int,
    fieldCount: Int,
    onRefresh: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = version?.let { "webMAN MOD ${sanitizeSetupText(it)}" } ?: "webMAN MOD",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = editionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 4.dp),
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = canRefresh,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        if (isLoading) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Recarregar configurações", "Reload settings"))
                        }
                    }
                }
            }
            Text(
                text = when {
                    hasUnsavedChanges && changedFieldCount > 0 ->
                        AppLocale.tr("$changedFieldCount alteração(ões) pendente(s) em $fieldCount parâmetros. Toque em Salvar para enviar.", "Pending changes ($changedFieldCount) across $fieldCount parameters. Tap Save to send them.")
                    hasUnsavedChanges ->
                        AppLocale.tr("Existem alterações pendentes em rascunho. Toque em Salvar para enviar.", "There are unsaved changes. Tap Save to send them.")
                    isOnline && fieldCount > 0 -> AppLocale.tr("$fieldCount parâmetros carregados em tempo real para este console.", "$fieldCount parameters loaded from this console.")
                    isOnline -> AppLocale.tr("Conectado ao plugin e pronto para carregar as configurações.", "Connected to the plugin and ready to load settings.")
                    else -> AppLocale.tr("Conecte o console para carregar todas as configurações do plugin.", "Connect the console to load the plugin settings.")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SaveImpactBanner(
    impact: SetupSaveImpact,
    onReloadXmb: () -> Unit,
    onRefreshGames: () -> Unit,
    onRestartConsole: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    impact.localizedTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = AppLocale.tr("Fechar aviso", "Dismiss notice"),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(impact.localizedBody(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                if (impact == SetupSaveImpact.RELOAD_XMB_OR_REFRESH) {
                    FilledTonalButton(onClick = onReloadXmb, shapes = ButtonDefaults.shapes()) { Text(AppLocale.tr("Recarregar XMB", "Reload XMB")) }
                    OutlinedButton(
                        onClick = onRefreshGames,
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimaryContainer),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    ) { Text(AppLocale.tr("Atualizar jogos", "Refresh game list")) }
                } else if (impact == SetupSaveImpact.REBOOT_REQUIRED) {
                    Button(onClick = onRestartConsole, shapes = ButtonDefaults.shapes()) { Text(AppLocale.tr("Reiniciar console", "Restart console")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsibleSetupSection(
    group: SetupSectionGroup,
    fieldCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "setupChevronRotation",
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onToggleExpand)
                    .padding(MdSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Icon(group.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    if (fieldCount > 0) {
                        Text(
                            text = if (fieldCount == 1) {
                                AppLocale.tr("1 opção", "1 option")
                            } else {
                                AppLocale.tr("$fieldCount opções", "$fieldCount options")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) AppLocale.tr("Recolher", "Collapse") else AppLocale.tr("Expandir", "Expand"),
                    modifier = Modifier.graphicsLayer {
                        rotationZ = if (reducedMotion) {
                            if (expanded) 180f else 0f
                        } else {
                            chevronRotation
                        }
                    },
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) fadeIn(tween(80)) else expandVertically(animationSpec = sizeSpec) + fadeIn(tween(200)),
                exit = if (reducedMotion) fadeOut(tween(80)) else shrinkVertically(animationSpec = sizeSpec) + fadeOut(tween(150)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MdSpacing.md).padding(bottom = MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    content()
                }
            }
        }
    }
}

private data class NetworkSlotFields(
    val index: Int,
    val enabled: SetupFormField?,
    val host: SetupFormField?,
    val port: SetupFormField?,
)

private fun networkSlotsFor(fields: List<SetupFormField>): List<NetworkSlotFields> =
    (0..4).mapNotNull { slot ->
        val enabled = fields.firstOrNull {
            it.name.equals("nd$slot", ignoreCase = true) && it.kind == SetupFieldKind.CHECKBOX
        }
        val host = fields.firstOrNull {
            it.name.equals("neth$slot", ignoreCase = true) && !it.isSensitive && it.kind == SetupFieldKind.TEXT
        }
        val port = fields.firstOrNull {
            it.name.equals("netp$slot", ignoreCase = true) && !it.isSensitive &&
                (it.kind == SetupFieldKind.TEXT || it.kind == SetupFieldKind.NUMBER)
        }
        if (enabled == null && host == null && port == null) null else NetworkSlotFields(slot, enabled, host, port)
    }

@Composable
private fun NetworkSlotsFieldsBlock(
    slots: List<NetworkSlotFields>,
    enabled: Boolean,
    onCheckedChange: (String, Boolean) -> Unit,
    onValueChange: (String, SetupFieldKind, String) -> Unit,
) {
    for ((slot, nd, host, port) in slots) {
        key(slot) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                    if (nd != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .clip(MaterialTheme.shapes.small)
                                .toggleable(
                                    value = nd.checked,
                                    enabled = enabled,
                                    role = Role.Switch,
                                    onValueChange = { onCheckedChange(nd.name, it) },
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(AppLocale.tr("Servidor LAN #${slot + 1}", "LAN server #${slot + 1}"), style = MaterialTheme.typography.titleSmall)
                            Switch(checked = nd.checked, onCheckedChange = null, enabled = enabled)
                        }
                    } else {
                        Text(AppLocale.tr("Servidor LAN #${slot + 1}", "LAN server #${slot + 1}"), style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                        if (host != null) {
                            OutlinedTextField(
                                value = host.value,
                                onValueChange = { onValueChange(host.name, host.kind, it) },
                                label = { Text(AppLocale.tr("IP ou host", "IP or host")) },
                                enabled = enabled,
                                singleLine = true,
                                modifier = Modifier.weight(2f),
                            )
                        }
                        if (port != null) {
                            OutlinedTextField(
                                value = port.value,
                                onValueChange = { onValueChange(port.name, port.kind, it) },
                                label = { Text(AppLocale.tr("Porta", "Port")) },
                                enabled = enabled,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupFieldControl(
    field: SetupFormField,
    showSensitive: Boolean,
    enabled: Boolean,
    attenuated: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
) {
    val lower = field.name.lowercase()
    val labelText = setupFieldLabel(field)
    val helperText = knownDescriptions[lower]?.localized()
    val containerMod = if (attenuated) Modifier.alpha(0.58f) else Modifier
    val requiresAuthentication = lower == "pwd" || lower in IDPS_MEMORY_FIELD_NAMES
    val hidden = requiresAuthentication && !showSensitive
    if (hidden && field.kind != SetupFieldKind.TEXT && field.kind != SetupFieldKind.NUMBER) return

    when (field.kind) {
        SetupFieldKind.CHECKBOX -> {
            Column(modifier = containerMod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .clip(MaterialTheme.shapes.small)
                        .toggleable(
                            value = field.checked,
                            enabled = enabled,
                            role = Role.Switch,
                            onValueChange = onCheckedChange,
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = MdSpacing.sm),
                    )
                    Switch(checked = field.checked, onCheckedChange = null, enabled = enabled)
                }
                if (helperText != null) {
                    Text(
                        text = helperText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SetupFieldKind.RADIO -> {
            Column(modifier = containerMod, verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(labelText, style = MaterialTheme.typography.titleSmall)
                field.options.forEach { opt ->
                    val optionText = localizeRadioOption(lower, opt.value, opt.label)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MdSpacing.minTouchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .selectable(
                                selected = field.value == opt.value,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onValueChange(opt.value) },
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = field.value == opt.value, onClick = null, enabled = enabled)
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(optionText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        SetupFieldKind.SELECT -> {
            var expanded by remember { mutableStateOf(false) }
            val currentOption = field.options.firstOrNull { it.value == field.value }
            val currentLabel = currentOption?.let { localizeSelectOption(field.name, it) }
                ?: sanitizeSetupText(field.value)

            Column(modifier = containerMod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded && enabled,
                    onExpandedChange = { if (enabled) expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = currentLabel,
                        onValueChange = {},
                        readOnly = true,
                        enabled = enabled,
                        label = { Text(labelText) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded && enabled,
                        onDismissRequest = { expanded = false },
                    ) {
                        field.options.forEach { opt ->
                            val cleanOpt = localizeSelectOption(field.name, opt)
                            DropdownMenuItem(
                                text = { Text(cleanOpt) },
                                onClick = {
                                    expanded = false
                                    onValueChange(opt.value)
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                    }
                }
                if (helperText != null) {
                    Text(
                        text = helperText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SetupFieldKind.TEXT, SetupFieldKind.NUMBER -> {
            val sensitive = field.isSensitive || requiresAuthentication
            val displayedInput = when {
                !hidden -> field.value
                field.value.isNotEmpty() -> "••••••••"
                else -> ""
            }
            val useNumberKeyboard = field.kind == SetupFieldKind.NUMBER || lower in NUMBER_KEYBOARD_FIELDS
            OutlinedTextField(
                value = displayedInput,
                onValueChange = { if (!hidden) onValueChange(it) },
                label = { Text(labelText) },
                supportingText = when {
                    requiresAuthentication && showSensitive && field.value.isNotEmpty() -> {
                        { Text(field.value) }
                    }
                    helperText != null -> { { Text(helperText) } }
                    else -> null
                },
                enabled = enabled,
                readOnly = hidden,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when {
                        sensitive -> KeyboardType.Password
                        useNumberKeyboard -> KeyboardType.Number
                        else -> KeyboardType.Text
                    },
                ),
                visualTransformation = if (sensitive) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = containerMod.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThermalChartBlock(
    chartPoints: List<ThermalChartPoint>,
    samples: List<ThermalSample>,
    isLoading: Boolean,
    onRefreshChart: () -> Unit,
) {
    val cpuColor = MaterialTheme.colorScheme.error
    val rsxColor = MaterialTheme.colorScheme.primary
    val fanColor = MaterialTheme.colorScheme.tertiary

    val displayPoints = remember(chartPoints, samples) {
        if (chartPoints.isNotEmpty()) {
            chartPoints
        } else {
            samples.mapIndexed { idx, s ->
                ThermalChartPoint(
                    timestampLabel = "#${idx + 1}",
                    cpuTempC = s.cpuTempC,
                    rsxTempC = s.rsxTempC,
                    fanPercent = s.fanPercent,
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (chartPoints.isNotEmpty()) AppLocale.tr("Histórico térmico do servidor", "Server thermal history") else AppLocale.tr("Gráfico recente (CPU / RSX / Ventoinha)", "Recent chart (CPU / RSX / Fan)"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRefreshChart,
                enabled = !isLoading,
                shapes = ButtonDefaults.shapes(),
            ) {
                if (isLoading) {
                    LoadingIndicator(modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(AppLocale.tr("Atualizar", "Refresh"))
            }
        }
        val latest = displayPoints.lastOrNull()
        if (latest != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                Text("CPU ${latest.cpuTempC}°C", style = MaterialTheme.typography.labelSmall, color = cpuColor)
                Text("RSX ${latest.rsxTempC}°C", style = MaterialTheme.typography.labelSmall, color = rsxColor)
                Text(AppLocale.tr("Ventoinha ${latest.fanPercent}%", "Fan ${latest.fanPercent}%"), style = MaterialTheme.typography.labelSmall, color = fanColor)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().height(120.dp),
            ) {
                Row(modifier = Modifier.fillMaxSize().padding(MdSpacing.sm)) {
                    Column(
                        modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("100°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("60°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("20°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = AppLocale.tr("Gráfico térmico com ${displayPoints.size} amostras. A última leitura mostrou CPU a ${latest.cpuTempC}°C, RSX ${latest.rsxTempC}°C, ventoinha ${latest.fanPercent}%.", "Thermal chart with ${displayPoints.size} samples. Latest reading shows CPU at ${latest.cpuTempC}°C, RSX at ${latest.rsxTempC}°C and fan speed at ${latest.fanPercent}%.")
                            },
                    ) {
                        val n = displayPoints.size
                        fun drawSeries(color: Color, extractor: (ThermalChartPoint) -> Int) {
                            if (n == 1) {
                                val y = size.height * (1f - (extractor(displayPoints[0]).coerceIn(20, 100) - 20) / 80f)
                                drawCircle(color = color, radius = 6f, center = Offset(size.width / 2f, y))
                                return
                            }
                            val path = Path()
                            displayPoints.forEachIndexed { idx, s ->
                                val x = size.width * (idx.toFloat() / (n - 1).toFloat())
                                val norm = ((extractor(s).coerceIn(20, 100) - 20f) / 80f)
                                val y = size.height * (1f - norm)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = color, style = Stroke(width = 4f, cap = StrokeCap.Round))
                        }
                        drawSeries(cpuColor) { it.cpuTempC }
                        drawSeries(rsxColor) { it.rsxTempC }
                        drawSeries(fanColor) { it.fanPercent }
                    }
                }
            }
        } else {
            Text(
                text = AppLocale.tr("Nenhuma amostra carregada ainda. Toque em Atualizar para consultar o histórico do servidor.", "No readings loaded yet. Tap Refresh to load server history."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IgnoreListEditor(
    content: String,
    dirty: Boolean,
    enabled: Boolean,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
        Text(AppLocale.tr("Lista de exclusão da varredura (wm_ignore.txt)", "Scan exclusion list (wm_ignore.txt)"), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = content,
            onValueChange = onContentChange,
            label = { Text(AppLocale.tr("Um caminho por linha para ignorar", "One path to ignore per line")) },
            enabled = enabled,
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
            onClick = onSave,
            enabled = enabled && dirty,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(AppLocale.tr("Salvar lista de exclusão", "Save exclusion list"))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CustomComboEditor(
    command: String,
    dirty: Boolean,
    presets: List<String>,
    editableFile: Boolean,
    enabled: Boolean,
    onCommandChange: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSaveFile: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
        Text(AppLocale.tr("Editor do atalho personalizado (R2 + □)", "Custom shortcut editor (R2 + □)"), style = MaterialTheme.typography.titleSmall)
        if (presets.isNotEmpty()) {
            Text(
                text = AppLocale.tr("Comandos sugeridos", "Suggested commands"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                presets.forEach { preset ->
                    SuggestionChip(
                        onClick = { onSelectPreset(preset) },
                        enabled = enabled,
                        label = {
                            Text(
                                text = localizePresetLabel(preset),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
        if (editableFile) {
            OutlinedTextField(
                value = command,
                onValueChange = onCommandChange,
                label = { Text(AppLocale.tr("Comando webMAN para R2 + □", "webMAN command for R2 + □")) },
                enabled = enabled,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = onSaveFile,
                enabled = enabled && dirty,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Salvar arquivo de atalho personalizado", "Save custom shortcut file"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SetupMaintenanceBlock(
    hasNoBdAction: Boolean,
    enabled: Boolean,
    onActionClick: (SetupMaintenanceAction) -> Unit,
    onEditConsoleFile: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            FilledTonalButton(
                onClick = { onActionClick(SetupMaintenanceAction.CLEAR_WMTMP) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(AppLocale.tr("Limpar wmtmp", "Clear wmtmp"))
            }
            FilledTonalButton(
                onClick = { onActionClick(SetupMaintenanceAction.CLEAR_HISTORY) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(AppLocale.tr("Limpar histórico", "Clear history"))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            OutlinedButton(
                onClick = { onActionClick(SetupMaintenanceAction.RESET_CONFIG) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(AppLocale.tr("Redefinir config", "Reset settings"))
            }
            OutlinedButton(
                onClick = { onActionClick(SetupMaintenanceAction.WMRESET) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(AppLocale.tr("Reset completo", "Full reset"))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            OutlinedButton(
                onClick = { onActionClick(SetupMaintenanceAction.REBUILD_DB) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(AppLocale.tr("Reconstruir banco", "Rebuild database"))
            }
            OutlinedButton(
                onClick = { onActionClick(SetupMaintenanceAction.RECOVERY_MODE) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f),
            ) {
                Text(AppLocale.tr("Modo Recovery", "Recovery Mode"))
            }
        }
        if (hasNoBdAction) {
            FilledTonalButton(
                onClick = { onActionClick(SetupMaintenanceAction.TOGGLE_NOBD) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(AppLocale.tr("Alternar patch noBD", "Toggle noBD patch"))
            }
        }

        HorizontalDivider()
        Text(AppLocale.tr("Scripts e listas do plugin", "Plugin scripts and lists"), style = MaterialTheme.typography.labelLarge)
        Text(
            text = AppLocale.tr("Toque para editar diretamente no editor integrado do app.", "Select a file to open it in the built-in editor."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val scriptFiles = remember {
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
        ) {
            scriptFiles.forEach { (title, path) ->
                OutlinedButton(
                    onClick = { onEditConsoleFile(path) },
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(title)
                }
            }
        }
    }
}

private val SCAN_FIELD_NAMES = setOf(
    "np", "u0", "u1", "u2", "u3", "u6", "u7", "x0", "x1", "x2", "xn",
    "ps3", "ap", "gmi", "ps2", "p2l", "b2n", "cf2",
    "ps1", "pse", "psr", "psp", "psl", "blu", "rxv", "dvd", "rom", "igf",
)

private val FAN_TEMP_FIELD_NAMES = setOf(
    "fc", "warn", "temp", "step", "mfan", "mfs", "manu", "mt", "fsp0", "ct",
)

private val NETWORK_SLOT_FIELD_NAMES = (0..4).flatMap { slot ->
    listOf("nd$slot", "neth$slot", "netp$slot")
}.toSet()

private val NETWORK_FIELD_NAMES = NETWORK_SLOT_FIELD_NAMES + setOf(
    "nsd", "ft", "ff", "tm", "pw", "nd", "netp", "bn", "aip", "pwd",
)

private val STARTUP_USB_FIELD_NAMES = setOf(
    "lp", "ab", "autop", "dy", "b", "s", "pl", "bus", "bl", "bd", "ac", "ai", "dx", "wn", "mn", "nb", "sn",
    "bootd", "boots",
)

private val XMB_GAMES_FIELD_NAMES = setOf(
    "rt", "rf", "ng", "lg", "ns", "nc", "ic", "l", "tid", "sfo", "xi", "mi",
    "nf", "fm", "apd", "ms", "sm", "pg", "rx", "ar",
)

private val OVERCLOCK_FIELD_NAMES = setOf("gc", "gv", "g1", "g2")

private val SYSTEM_FIELD_NAMES = OVERCLOCK_FIELD_NAMES + setOf(
    "fp", "mc", "usr", "uacc", "spp", "shh", "bdr", "dvr", "vif", "auf", "hm", "hurl", "pm", "up", "qr", "wp", "lx", "nss", "nsp",
)

private val IDPS_VALUE_FIELD_NAMES = listOf("vid1", "vid2")
private val PSID_VALUE_FIELD_NAMES = listOf("vps1", "vps2")
private val IDPS_MEMORY_FIELD_NAMES = setOf("id1", "id2") + IDPS_VALUE_FIELD_NAMES + PSID_VALUE_FIELD_NAMES

private val COMBO_FIELD_NAMES = setOf(
    "xp", "vs", "gm", "fps", "adm", "pfs", "pss", "ppv", "pnx", "umt", "pgd", "pxr", "vrc",
    "pid", "puw", "psd", "prs", "psv", "pdf", "pf1", "pf2", "psc", "dsc", "kcc", "sc8",
    "pn0", "pn1", "pdc", "pr0", "pr1", "pr2", "p2c", "p2s", "pkg", "hom", "pld", "ccbo",
)

private fun matchesMaintenance(query: String, hasNoBdAction: Boolean): Boolean {
    val labels = listOf(
        AppLocale.tr("Limpar cache temporário wmtmp", "Clear temporary cache wmtmp"),
        AppLocale.tr("Limpar histórico", "Clear history"),
        AppLocale.tr("Redefinir configurações wmconfig", "Reset settings wmconfig"),
        AppLocale.tr("Reset completo wmreset", "Full reset wmreset"),
        AppLocale.tr("Reconstruir banco de dados", "Rebuild database"),
        AppLocale.tr("Modo Recovery", "Recovery Mode"),
        "autoexec.bat boot_init.txt onxmb.bat ingame.bat wm_online_ids.txt wm_offline_ids.txt roms_extensions.txt roms_paths.txt",
        if (hasNoBdAction) AppLocale.tr("Alternar patch noBD", "Toggle noBD patch") else "",
    )
    return labels.any { it.contains(query, ignoreCase = true) }
}

private fun groupSetupFields(fields: List<SetupFormField>): Map<SetupSectionGroup, List<SetupFormField>> {
    return fields.groupBy { field ->
        when (field.name.lowercase()) {
            in FAN_TEMP_FIELD_NAMES -> SetupSectionGroup.FAN_TEMP
            in SCAN_FIELD_NAMES -> SetupSectionGroup.SCAN
            in XMB_GAMES_FIELD_NAMES -> SetupSectionGroup.XMB_GAMES
            in NETWORK_FIELD_NAMES -> SetupSectionGroup.NETWORK
            in STARTUP_USB_FIELD_NAMES -> SetupSectionGroup.STARTUP_USB
            in COMBO_FIELD_NAMES -> SetupSectionGroup.COMBOS
            in SYSTEM_FIELD_NAMES -> SetupSectionGroup.SYSTEM_OVERCLOCK
            in IDPS_MEMORY_FIELD_NAMES -> SetupSectionGroup.IDPS_MEMORY
            else -> SetupSectionGroup.OTHER
        }
    }
}

@Composable
private fun ErrorCard(title: String, message: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineSetupCard(reason: String, onRetry: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Text(AppLocale.tr("Console offline", "Console offline"), style = MaterialTheme.typography.titleMedium)
            Text(reason, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = onRetry,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(AppLocale.tr("Tentar reconectar", "Reconnect"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AdminRequiredCard(
    hasPassword: Boolean,
    isSaving: Boolean,
    onActivateAdmin: () -> Unit,
    onEditConsole: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Text(AppLocale.tr("Modo Admin desativado no console", "Admin mode is off on the console"), style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (hasPassword) AppLocale.tr("Ative o modo Admin para ler e salvar as configurações completas do plugin.", "Enable Admin mode to read and save the full plugin settings.")
                else AppLocale.tr("Cadastre a senha admin deste console para liberar as configurações do webMAN MOD.", "Add this console's Admin password to access the webMAN MOD settings."),
                style = MaterialTheme.typography.bodySmall,
            )
            if (hasPassword) {
                Button(
                    onClick = onActivateAdmin,
                    enabled = !isSaving,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Ativar modo Admin", "Enable Admin mode"))
                }
            } else {
                OutlinedButton(
                    onClick = onEditConsole,
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Informar senha do console", "Add console password"))
                }
            }
        }
    }
}
