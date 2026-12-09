package com.webman.android.ui.screens.functions

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.ConnectionState
import com.webman.android.model.VshPluginSlot
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.ConfirmActionDialog
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.OfflineBanner
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.security.BiometricAuthHelper
import com.webman.android.ui.security.BiometricAuthHelper.DeviceSecurityStatus
import com.webman.android.ui.security.HideSensitiveOnBackgroundEffect
import com.webman.android.ui.security.SecureScreenFlagEffect
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Ps3MapiScreen(
    viewModel: FunctionsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileKey = uiState.activeProfile?.connectionKey()
    val canMapi = uiState.isOnline && !uiState.isLite

    var revealIdpsPsid by remember(profileKey) { mutableStateOf(false) }
    var revealKlic by remember(profileKey) { mutableStateOf(false) }
    var showNoScreenLockDialog by remember { mutableStateOf(false) }

    SecureScreenFlagEffect(enabled = revealIdpsPsid || revealKlic)
    HideSensitiveOnBackgroundEffect {
        revealIdpsPsid = false
        revealKlic = false
    }

    fun requestSensitiveAuth(
        title: String,
        subtitle: String,
        onAuthorized: () -> Unit,
    ) {
        if (BiometricAuthHelper.checkDeviceSecurity(context) == DeviceSecurityStatus.NO_SCREEN_LOCK) {
            showNoScreenLockDialog = true
            return
        }
        BiometricAuthHelper.authenticate(
            context = context,
            title = title,
            subtitle = subtitle,
            onSuccess = onAuthorized,
            onNoScreenLock = { showNoScreenLockDialog = true },
            onError = { errMsg ->
                if (errMsg.isNotBlank()) {
                    scope.launch { snackbarHostState.showSnackbar(errMsg) }
                }
            },
        )
    }

    LaunchedEffect(profileKey, uiState.isOnline, uiState.isLite) {
        if (canMapi) {
            viewModel.loadPs3MapiOverviewSequentially()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text("PS3MAPI") },
            )
        },
    ) { innerPadding ->
        val reducedMotion = rememberReducedMotion()
        val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
        val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()

        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                val conn = uiState.connectionState
                if (conn is ConnectionState.Offline) {
                    item(key = "mapi_offline") {
                        OfflineBanner(
                            reason = conn.reason,
                            onRetry = viewModel::loadPs3MapiOverviewSequentially,
                        )
                    }
                } else if (uiState.isLite) {
                    item(key = "mapi_lite_warn") {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                        ) {
                            Text(
                                text = AppLocale.tr(
                                    "O console está em edição Lite. Os recursos completos do PS3MAPI exigem a edição Full do webMAN MOD.",
                                    "The console is on Lite edition. Full PS3MAPI features require webMAN MOD Full edition."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                            )
                        }
                    }
                }

                item(key = "mapi_console_cmds") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiConsoleCmdsCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        isBusy = uiState.isBusy,
                        viewModel = viewModel,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_folder_map") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiFolderMapCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_processes") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiProcessesCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_vsh_plugins") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiVshPluginsCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_syscalls") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiSyscallsCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_idps_psid") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiIdpsCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        revealIdpsPsid = revealIdpsPsid,
                        onToggleReveal = {
                            if (revealIdpsPsid) {
                                revealIdpsPsid = false
                            } else {
                                requestSensitiveAuth(
                                    title = AppLocale.tr("Autenticar acesso ao IDPS / PSID", "Authenticate IDPS / PSID access"),
                                    subtitle = AppLocale.tr(
                                        "Confirme sua identidade para revelar os identificadores do console.",
                                        "Confirm your identity to reveal console identifiers.",
                                    ),
                                ) {
                                    revealIdpsPsid = true
                                }
                            }
                        },
                        onCopyBackup = { pair ->
                            requestSensitiveAuth(
                                title = AppLocale.tr("Autenticar cópia de IDPS / PSID", "Authenticate IDPS / PSID copy"),
                                subtitle = AppLocale.tr(
                                    "Confirme sua identidade para copiar os identificadores do console.",
                                    "Confirm your identity to copy console identifiers.",
                                ),
                            ) {
                                BiometricAuthHelper.copySensitiveToClipboard(
                                    context = context,
                                    label = AppLocale.tr("Backup IDPS/PSID", "Backup IDPS/PSID"),
                                    value = "IDPS=${pair.first}\nPSID=${pair.second}",
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        AppLocale.tr(
                                            "Backup IDPS/PSID copiado para a área de transferência.",
                                            "IDPS/PSID backup copied to clipboard.",
                                        ),
                                    )
                                }
                            }
                        },
                        onShowIdpsOnTv = {
                            requestSensitiveAuth(
                                title = AppLocale.tr("Autenticar exibição na TV", "Authenticate TV display"),
                                subtitle = AppLocale.tr(
                                    "Confirme sua identidade para exibir o IDPS na tela da TV.",
                                    "Confirm your identity to show IDPS on the TV screen.",
                                ),
                            ) {
                                viewModel.showIdpsOnTv()
                            }
                        },
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_artemis") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiArtemisCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_kernel_plugins") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiKernelPluginsCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_memory") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiMemoryCard(
                        profileKey = profileKey,
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }

                item(key = "mapi_klic") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Ps3MapiKlicCard(
                        canMapi = canMapi,
                        uiState = uiState,
                        viewModel = viewModel,
                        revealKlic = revealKlic,
                        onToggleRevealKlic = {
                            if (revealKlic) {
                                revealKlic = false
                            } else {
                                requestSensitiveAuth(
                                    title = AppLocale.tr("Autenticar acesso ao KLIC", "Authenticate KLIC access"),
                                    subtitle = AppLocale.tr(
                                        "Confirme sua identidade para revelar chaves e logs KLIC.",
                                        "Confirm your identity to reveal KLIC keys and logs.",
                                    ),
                                ) {
                                    revealKlic = true
                                }
                            }
                        },
                        onCopyKlic = { keyHex ->
                            requestSensitiveAuth(
                                title = AppLocale.tr("Autenticar cópia da chave KLIC", "Authenticate KLIC key copy"),
                                subtitle = AppLocale.tr(
                                    "Confirme sua identidade para copiar a chave KLIC.",
                                    "Confirm your identity to copy the KLIC key.",
                                ),
                            ) {
                                BiometricAuthHelper.copySensitiveToClipboard(
                                    context = context,
                                    label = "KLIC",
                                    value = keyHex,
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        AppLocale.tr(
                                            "Chave KLIC copiada para a área de transferência.",
                                            "KLIC key copied to clipboard.",
                                        ),
                                    )
                                }
                            }
                        },
                        onReadKlicLog = {
                            if (revealKlic) {
                                viewModel.readKlicLog()
                            } else {
                                requestSensitiveAuth(
                                    title = AppLocale.tr("Autenticar leitura do log KLIC", "Authenticate KLIC log reading"),
                                    subtitle = AppLocale.tr(
                                        "Confirme sua identidade para ler e exibir o log KLIC.",
                                        "Confirm your identity to read and display the KLIC log.",
                                    ),
                                ) {
                                    revealKlic = true
                                    viewModel.readKlicLog()
                                }
                            }
                        },
                        reducedMotion = reducedMotion,
                        sizeSpec = sizeSpec,
                        modifier = itemMod,
                    )
                }
            }
        }
    }

    if (showNoScreenLockDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Bloqueio de tela necessário", "Screen lock required"),
            message = AppLocale.tr(
                "Para proteger identificadores do console (IDPS/PSID) e chaves KLIC, configure um bloqueio de tela (PIN, padrão, senha ou biometria) nas configurações de segurança do Android. Os dados permanecem ocultos sem proteção ativa.",
                "To protect console identifiers (IDPS/PSID) and KLIC keys, set up a screen lock (PIN, pattern, password, or biometrics) in Android security settings. Sensitive data remains hidden without active protection.",
            ),
            confirmLabel = AppLocale.tr("Configurar bloqueio", "Set up lock"),
            dismissLabel = AppLocale.tr("Fechar", "Close"),
            icon = Icons.Rounded.Lock,
            onConfirm = {
                showNoScreenLockDialog = false
                BiometricAuthHelper.openSecuritySettings(context)
            },
            onDismiss = { showNoScreenLockDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiConsoleCmdsCard(
    profileKey: String?,
    canMapi: Boolean,
    isBusy: Boolean,
    viewModel: FunctionsViewModel,
    modifier: Modifier = Modifier,
) {
    var ledColor by remember(profileKey) { mutableIntStateOf(1) }
    var ledMode by remember(profileKey) { mutableIntStateOf(1) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Text(AppLocale.tr("Comandos do console", "Console commands"), style = MaterialTheme.typography.titleMedium)
            Text(AppLocale.tr("Teste o sinal sonoro (Buzzer) e a cor/modo do LED do aparelho.", "Test the buzzer sound and device LED color/mode."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(AppLocale.tr("Bipes rápidos (1–3)", "Quick beeps (1–3)"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                (1..3).forEach { idx ->
                    FilledTonalButton(
                        onClick = { viewModel.sendBeep(idx) },
                        enabled = canMapi && !isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Text(AppLocale.tr("$idx× Beep", "$idx× Beep"))
                    }
                }
            }
            Text(AppLocale.tr("Sinal sonoro (Buzzer 0–9)", "Buzzer signal (0–9)"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                (0..9).forEach { snd ->
                    FilledTonalButton(
                        onClick = { viewModel.testBuzzer(snd) },
                        enabled = canMapi && !isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        if (snd in 1..3) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text("$snd")
                    }
                }
            }
            HorizontalDivider()
            Text(AppLocale.tr("Cor do LED", "LED color"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf(
                    0 to AppLocale.tr("Vermelho", "Red"),
                    1 to AppLocale.tr("Verde", "Green"),
                    2 to AppLocale.tr("Amarelo", "Yellow")
                ).forEach { (c, name) ->
                    FilterChip(selected = ledColor == c, onClick = { ledColor = c }, label = { Text(name) })
                }
            }
            Text(AppLocale.tr("Modo do LED", "LED mode"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf(
                    0 to AppLocale.tr("Desligado", "Off"),
                    1 to AppLocale.tr("Ligado", "On"),
                    2 to AppLocale.tr("Piscar rápido", "Fast blink"),
                    3 to AppLocale.tr("Piscar lento", "Slow blink"),
                    4 to AppLocale.tr("Alt. modo 4", "Alt. mode 4"),
                    5 to AppLocale.tr("Alt. modo 5", "Alt. mode 5"),
                    6 to AppLocale.tr("Alt. modo 6", "Alt. mode 6"),
                ).forEach { (m, name) ->
                    FilterChip(selected = ledMode == m, onClick = { ledMode = m }, label = { Text(name) })
                }
            }
            Button(
                onClick = { viewModel.setLed(ledColor, ledMode) },
                enabled = canMapi && !isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Aplicar configuração do LED", "Apply LED configuration"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiFolderMapCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var mapSrc by remember(profileKey) { mutableStateOf("") }
    var mapDst by remember(profileKey) { mutableStateOf("") }
    var pendingMapConfirm by remember(profileKey) { mutableStateOf<Pair<String, String>?>(null) }
    var pendingUnmapConfirm by remember(profileKey) { mutableStateOf<String?>(null) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Text(AppLocale.tr("Mapeamento de pastas", "Folder mapping"), style = MaterialTheme.typography.titleMedium)
            Text(AppLocale.tr(
                "Redireciona uma pasta de origem para um destino. A origem e o destino serão mostrados para confirmação antes de aplicar.",
                "Redirects a source folder to a destination. Source and destination will be shown for confirmation before applying."
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = mapSrc,
                onValueChange = { mapSrc = it },
                label = { Text(AppLocale.tr("Caminho de origem (ex.: /dev_hdd0/pasta)", "Source path (e.g.: /dev_hdd0/folder)")) },
                singleLine = true,
                enabled = canMapi && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = mapDst,
                onValueChange = { mapDst = it },
                label = { Text(AppLocale.tr("Caminho de destino (vazio para desfazer)", "Destination path (empty to undo)")) },
                singleLine = true,
                enabled = canMapi && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                Button(
                    onClick = { pendingMapConfirm = mapSrc.trim() to mapDst.trim() },
                    enabled = canMapi && mapSrc.isNotBlank() && mapDst.isNotBlank() && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                ) { Text(AppLocale.tr("Aplicar mapeamento", "Apply mapping"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                OutlinedButton(
                    onClick = { pendingUnmapConfirm = mapSrc.trim() },
                    enabled = canMapi && mapSrc.isNotBlank() && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                ) { Text(AppLocale.tr("Desfazer", "Undo"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (uiState.sessionMappings.isNotEmpty()) {
                HorizontalDivider()
                Text(AppLocale.tr("Mapeamentos aplicados nesta sessão", "Mappings applied this session"), style = MaterialTheme.typography.labelLarge)
                uiState.sessionMappings.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${m.source} → ${m.destination}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        FilledTonalButton(
                            onClick = { pendingUnmapConfirm = m.source },
                            enabled = canMapi && !uiState.isBusy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                        ) { Text(AppLocale.tr("Desfazer", "Undo")) }
                    }
                }
            }
        }
    }

    pendingMapConfirm?.let { (src, dst) ->
        ConfirmActionDialog(
            title = AppLocale.tr("Confirmar mapeamento de pasta?", "Confirm folder mapping?"),
            message = AppLocale.tr(
                "Origem: $src\nDestino: $dst\n\nO acesso ao caminho original passará a apontar para o destino até que o mapeamento seja desfeito.",
                "Source: $src\nDestination: $dst\n\nAccess to the original path will point to the destination until the mapping is undone."
            ),
            confirmLabel = AppLocale.tr("Confirmar", "Confirm"),
            onConfirm = {
                pendingMapConfirm = null
                viewModel.mapFolderMapi(src, dst)
            },
            onDismiss = { pendingMapConfirm = null },
        )
    }

    pendingUnmapConfirm?.let { src ->
        ConfirmActionDialog(
            title = AppLocale.tr("Desfazer mapeamento?", "Undo mapping?"),
            message = AppLocale.tr(
                "Restaurar o caminho original: $src",
                "Restore original path: $src"
            ),
            confirmLabel = AppLocale.tr("Desfazer", "Undo"),
            onConfirm = {
                pendingUnmapConfirm = null
                viewModel.unmapFolderMapi(src)
            },
            onDismiss = { pendingUnmapConfirm = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiProcessesCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var moduleSlotDraft by remember(profileKey) { mutableIntStateOf(1) }
    var modulePathDraft by remember(profileKey) { mutableStateOf("") }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("Processos em execução", "Running processes"), style = MaterialTheme.typography.titleMedium)
                IconButton(
                    onClick = viewModel::loadRunningProcesses,
                    enabled = canMapi,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar processos", "Refresh processes"))
                }
            }
            Text(AppLocale.tr(
                "Consulta somente leitura de nome e identificador (PID) dos processos ativos no console.",
                "Read-only query of name and identifier (PID) of active processes on the console."
            ), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                uiState.isLoadingProcesses -> LoadingIndicator()
                uiState.processesError != null -> Text(uiState.processesError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                uiState.processes.isEmpty() -> Text(AppLocale.tr("Nenhum processo informado.", "No processes reported."), style = MaterialTheme.typography.bodySmall)
                else -> {
                    uiState.processes.forEach { proc ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proc.name, style = MaterialTheme.typography.bodyMedium)
                                Text(proc.pidHex, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            FilledTonalButton(
                                onClick = { viewModel.loadProcessModules(proc.pidHex) },
                                enabled = canMapi && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(AppLocale.tr("Módulos", "Modules"))
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.selectedProcessPid?.let { pidHex ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Módulos do processo $pidHex", "Process $pidHex modules"),
            confirmLabel = AppLocale.tr("Fechar", "Close"),
            dismissVisible = false,
            icon = Icons.Rounded.Extension,
            onConfirm = viewModel::clearSelectedProcessModules,
            onDismiss = viewModel::clearSelectedProcessModules,
        ) {
            if (uiState.isLoadingProcessModules) {
                LoadingIndicator()
            } else if (uiState.processModules.isEmpty()) {
                Text(AppLocale.tr("Nenhum módulo retornado para este processo.", "No modules returned for this process."), style = MaterialTheme.typography.bodySmall)
            } else {
                uiState.processModules.forEach { mod ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mod.name, style = MaterialTheme.typography.bodySmall)
                            if (mod.path.isNotBlank()) {
                                Text(mod.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (!mod.isSystemOrCore) {
                            TextButton(
                                onClick = { viewModel.unloadProcessModule(pidHex, mod.unloadSlotHex, mod.sysFlag) },
                                enabled = canMapi && !uiState.isBusy,
                            ) {
                                Text(AppLocale.tr("Descarregar", "Unload"))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Text(AppLocale.tr("Carregar .sprx no processo", "Load .sprx into process"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                (1..6).forEach { idx ->
                    FilterChip(
                        selected = moduleSlotDraft == idx,
                        onClick = { moduleSlotDraft = idx },
                        label = { Text(AppLocale.tr("Slot $idx", "Slot $idx")) },
                    )
                }
            }
            OutlinedTextField(
                value = modulePathDraft,
                onValueChange = { modulePathDraft = it },
                label = { Text(AppLocale.tr("Caminho .sprx", ".sprx path")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = { viewModel.loadProcessModule(pidHex, moduleSlotDraft, modulePathDraft) },
                enabled = modulePathDraft.isNotBlank() && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(AppLocale.tr("Carregar módulo no slot $moduleSlotDraft", "Load module in slot $moduleSlotDraft"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiVshPluginsCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var pendingUnloadSlot by remember(profileKey) { mutableStateOf<VshPluginSlot?>(null) }
    var newPluginSlot by remember(profileKey) { mutableIntStateOf(2) }
    var newPluginPath by remember(profileKey) { mutableStateOf("") }
    var showSaveBootDialog by remember(profileKey) { mutableStateOf(false) }
    var selectedBootSlotType by remember(profileKey) { mutableIntStateOf(0) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("Plugins VSH (slots 0–6)", "VSH plugins (slots 0–6)"), style = MaterialTheme.typography.titleMedium)
                IconButton(
                    onClick = viewModel::loadVshPlugins,
                    enabled = canMapi,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar plugins VSH", "Refresh VSH plugins"))
                }
            }
            Text(
                text = AppLocale.tr(
                    "Lista e controla módulos .sprx carregados nos slots VSH do console. Descarregar o slot principal do webMAN MOD encerra a conexão HTTP.",
                    "Lists and controls .sprx modules loaded in console VSH slots. Unloading the webMAN MOD main slot ends the HTTP connection."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                uiState.isLoadingVshPlugins -> LoadingIndicator()
                uiState.vshPluginsError != null -> Text(uiState.vshPluginsError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                uiState.vshPlugins.isEmpty() -> Text(AppLocale.tr("Nenhum slot ocupado retornado.", "No occupied slots returned."), style = MaterialTheme.typography.bodySmall)
                else -> {
                    uiState.vshPlugins.forEach { slot ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Slot ${slot.slot}: ${slot.name}" + if (slot.isWebmanCore) " (webMAN MOD)" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (slot.path.isNotBlank()) {
                                    Text(slot.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedButton(
                                onClick = { pendingUnloadSlot = slot },
                                enabled = canMapi && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(AppLocale.tr("Descarregar", "Unload"))
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Text(AppLocale.tr("Carregar módulo .sprx", "Load .sprx module"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                (0..6).forEach { idx ->
                    FilterChip(
                        selected = newPluginSlot == idx,
                        onClick = { newPluginSlot = idx },
                        enabled = canMapi && !uiState.isBusy,
                        label = { Text(AppLocale.tr("Slot $idx", "Slot $idx")) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            OutlinedTextField(
                value = newPluginPath,
                onValueChange = { newPluginPath = it },
                label = { Text(AppLocale.tr("Caminho .sprx (ex.: /dev_hdd0/plugins/modulo.sprx)", ".sprx path (e.g.: /dev_hdd0/plugins/module.sprx)")) },
                singleLine = true,
                enabled = canMapi && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { viewModel.loadVshPlugin(newPluginSlot, newPluginPath) },
                enabled = canMapi && newPluginPath.isNotBlank() && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Carregar plugin no slot $newPluginSlot", "Load plugin in slot $newPluginSlot"))
            }
            OutlinedButton(
                onClick = { showSaveBootDialog = true },
                enabled = canMapi && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Salvar lista de boot (boot_plugins.txt)", "Save boot list (boot_plugins.txt)"))
            }
        }
    }

    pendingUnloadSlot?.let { slot ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Descarregar plugin do Slot ${slot.slot}?", "Unload plugin from Slot ${slot.slot}?"),
            message = if (slot.isWebmanCore) {
                AppLocale.tr(
                    "Atenção: o módulo ${slot.name} pertence ao webMAN MOD. Descarregá-lo removerá o servidor da memória e encerrará a conexão com o aplicativo.",
                    "Warning: module ${slot.name} belongs to webMAN MOD. Unloading it will remove the server from memory and terminate the app connection."
                )
            } else {
                AppLocale.tr(
                    "Descarregar ${slot.name} (${slot.path.ifBlank { "Slot ${slot.slot}" }}) da memória VSH do console.",
                    "Unload ${slot.name} (${slot.path.ifBlank { "Slot ${slot.slot}" }}) from console VSH memory."
                )
            },
            confirmLabel = AppLocale.tr("Descarregar", "Unload"),
            icon = Icons.Rounded.PowerOff,
            isDestructive = true,
            onConfirm = {
                pendingUnloadSlot = null
                viewModel.unloadVshPlugin(slot.slot)
            },
            onDismiss = { pendingUnloadSlot = null },
        )
    }

    if (showSaveBootDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Salvar plugins de inicialização", "Save boot plugins"),
            message = AppLocale.tr(
                "Grava os plugins ativos em arquivo para carregamento automático ao ligar o console:",
                "Writes active plugins to file for automatic loading on console startup:"
            ),
            confirmLabel = AppLocale.tr("Salvar arquivo", "Save file"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Save,
            onConfirm = {
                showSaveBootDialog = false
                viewModel.saveVshPluginsBootFile(selectedBootSlotType)
            },
            onDismiss = { showSaveBootDialog = false },
        ) {
            listOf(
                0 to AppLocale.tr("boot_plugins.txt (padrão Cobra)", "boot_plugins.txt (Cobra default)"),
                4 to AppLocale.tr("boot_plugins_nocobra.txt (sem Cobra)", "boot_plugins_nocobra.txt (no Cobra)"),
            ).forEach { (slotType, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .selectable(
                            selected = selectedBootSlotType == slotType,
                            role = Role.RadioButton,
                            onClick = { selectedBootSlotType = slotType },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selectedBootSlotType == slotType, onClick = null)
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiSyscallsCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var showDisableAllSyscallsConfirm by remember(profileKey) { mutableStateOf(false) }
    var pendingSc8PermanentMode by remember(profileKey) { mutableStateOf<Int?>(null) }
    val selectedSyscallsDisable = remember(profileKey) { mutableStateMapOf<Int, Boolean>() }

    LaunchedEffect(uiState.syscallsState) {
        uiState.syscallsState?.entries?.forEach { entry ->
            selectedSyscallsDisable[entry.number] = !entry.enabled
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("Syscalls e Syscall 8", "Syscalls & Syscall 8"), style = MaterialTheme.typography.titleMedium)
                IconButton(
                    onClick = viewModel::loadSyscalls,
                    enabled = canMapi,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar syscalls", "Refresh syscalls"))
                }
            }
            uiState.syscallsError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            val syscalls = uiState.syscallsState
            when {
                uiState.isLoadingSyscalls && syscalls == null -> LoadingIndicator()
                syscalls == null && uiState.syscallsError == null -> Text(AppLocale.tr("Nenhum dado carregado.", "No data loaded."), style = MaterialTheme.typography.bodySmall)
                syscalls != null -> {
                    if (syscalls.entries.isNotEmpty()) {
                        Text(AppLocale.tr("Marque os códigos para desativar na sessão:", "Check codes to disable for this session:"), style = MaterialTheme.typography.labelLarge)
                        syscalls.entries.forEach { entry ->
                            val checked = selectedSyscallsDisable[entry.number] ?: !entry.enabled
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .toggleable(
                                        value = checked,
                                        enabled = canMapi && !uiState.isBusy,
                                        role = Role.Checkbox,
                                        onValueChange = { selectedSyscallsDisable[entry.number] = it },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, enabled = canMapi && !uiState.isBusy, onCheckedChange = null)
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(
                                    text = "Syscall ${entry.number} — ${entry.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            FilledTonalButton(
                                onClick = {
                                    val toDisable = selectedSyscallsDisable.filterValues { it }.keys.toList()
                                    viewModel.applySyscalls(disabledCodes = toDisable)
                                },
                                enabled = canMapi && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Aplicar seleção", "Apply selection"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            FilledTonalButton(
                                onClick = { viewModel.applySyscalls(emptyList(), enableAll = true) },
                                enabled = canMapi && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Habilitar todas", "Enable all"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        OutlinedButton(
                            onClick = { showDisableAllSyscallsConfirm = true },
                            enabled = canMapi && !uiState.isBusy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) { Text(AppLocale.tr("Desabilitar todas e limpar histórico", "Disable all & clear history")) }
                        HorizontalDivider()
                    }
                    Text(AppLocale.tr("Modo da Syscall 8 (COBRA / PS3MAPI)", "Syscall 8 mode (COBRA / PS3MAPI)"), style = MaterialTheme.typography.labelLarge)
                    val sc8Modes = remember(syscalls.cobraDisableSupported) {
                        buildList {
                            add(0 to AppLocale.tr("Totalmente habilitada", "Fully enabled"))
                            add(1 to AppLocale.tr("Parcial: manter COBRA/MAMBA/PS3MAPI", "Partial: keep COBRA/MAMBA/PS3MAPI"))
                            add(2 to AppLocale.tr("Parcial: manter apenas PS3MAPI", "Partial: keep PS3MAPI only"))
                            add(3 to AppLocale.tr("Simulada como desativada (reativável)", "Simulated as disabled (reactivatable)"))
                            if (syscalls.cobraDisableSupported) {
                                add(5 to AppLocale.tr("Desativar COBRA/MAMBA/PS3MAPI (mantém peek)", "Disable COBRA/MAMBA/PS3MAPI (keeps peek)"))
                            }
                            add(4 to AppLocale.tr("Totalmente desativada (não reativável)", "Fully disabled (non-reactivatable)"))
                        }
                    }
                    sc8Modes.forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .selectable(
                                    selected = syscalls.syscall8Mode == mode,
                                    enabled = canMapi && !uiState.isBusy,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (mode == 4) {
                                            pendingSc8PermanentMode = mode
                                        } else {
                                            viewModel.setSyscall8Mode(mode)
                                        }
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = syscalls.syscall8Mode == mode, enabled = canMapi && !uiState.isBusy, onClick = null)
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showDisableAllSyscallsConfirm) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Desabilitar todas as syscalls?", "Disable all syscalls?"),
            message = AppLocale.tr(
                "Desativa as syscalls CFW, bloqueia o acesso até o próximo reinício e limpa o histórico da sessão.",
                "Disables CFW syscalls, blocks access until next reboot and clears session history."
            ),
            confirmLabel = AppLocale.tr("Desabilitar todas", "Disable all"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Warning,
            isDestructive = true,
            onConfirm = {
                showDisableAllSyscallsConfirm = false
                viewModel.applySyscalls(emptyList(), disableAll = true)
            },
            onDismiss = { showDisableAllSyscallsConfirm = false },
        )
    }

    pendingSc8PermanentMode?.let { mode ->
        WebmanExpressiveDialog(
            title = AppLocale.tr("Desabilitar Syscall 8 permanentemente?", "Disable Syscall 8 permanently?"),
            message = AppLocale.tr(
                "Esta opção remove completamente a Syscall 8 na sessão atual e não pode ser reativada sem reiniciar o console.",
                "This option completely removes Syscall 8 in the current session and cannot be reactivated without restarting the console."
            ),
            confirmLabel = AppLocale.tr("Confirmar bloqueio", "Confirm block"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Lock,
            isDestructive = true,
            onConfirm = {
                pendingSc8PermanentMode = null
                viewModel.setSyscall8Mode(mode)
            },
            onDismiss = { pendingSc8PermanentMode = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiIdpsCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    revealIdpsPsid: Boolean,
    onToggleReveal: () -> Unit,
    onCopyBackup: (Pair<String, String>) -> Unit,
    onShowIdpsOnTv: () -> Unit,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var showSpoofIdpsDialog by remember(profileKey) { mutableStateOf(false) }
    var idps1Draft by remember(profileKey) { mutableStateOf("") }
    var idps2Draft by remember(profileKey) { mutableStateOf("") }
    var psid1Draft by remember(profileKey) { mutableStateOf("") }
    var psid2Draft by remember(profileKey) { mutableStateOf("") }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("IDPS / PSID da sessão", "Session IDPS / PSID"), style = MaterialTheme.typography.titleMedium)
                Row {
                    IconButton(
                        onClick = onToggleReveal,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(
                            imageVector = if (revealIdpsPsid) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealIdpsPsid)
                                AppLocale.tr("Ocultar identificadores", "Hide identifiers")
                            else
                                AppLocale.tr("Autenticar e revelar identificadores", "Authenticate and reveal identifiers"),
                        )
                    }
                    IconButton(
                        onClick = viewModel::loadIdpsPsid,
                        enabled = canMapi,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar IDPS/PSID", "Refresh IDPS/PSID"))
                    }
                }
            }
            Text(
                text = AppLocale.tr(
                    "Identificadores mantidos ocultos por segurança até autenticação no dispositivo.",
                    "Identifiers kept hidden for security until device authentication."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            uiState.idpsError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (uiState.isLoadingIdpsPsid && uiState.idpsPsid == null) {
                LoadingIndicator()
            } else {
                val pair = uiState.idpsPsid
                val idpsDisplay = if (pair == null) "—" else if (revealIdpsPsid) pair.first else "•••••••••••••••• ••••••••••••••••"
                val psidDisplay = if (pair == null) "—" else if (revealIdpsPsid) pair.second else "•••••••••••••••• ••••••••••••••••"
                Text("IDPS: $idpsDisplay", style = MaterialTheme.typography.bodySmall)
                Text("PSID: $psidDisplay", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    OutlinedButton(
                        onClick = { if (pair != null) onCopyBackup(pair) },
                        enabled = pair != null,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Copiar backup", "Copy backup"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showSpoofIdpsDialog = true },
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Alterar (Spoof)", "Change (Spoof)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    OutlinedButton(
                        onClick = viewModel::backupConsoleId,
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Backup no console", "Backup on console"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onShowIdpsOnTv,
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Exibir IDPS na TV", "Show IDPS on TV"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (showSpoofIdpsDialog) {
        val isHex16OrEmpty: (String) -> Boolean = { raw ->
            val trimmed = raw.trim()
            trimmed.isEmpty() || (trimmed.length == 16 && trimmed.all { ch ->
                ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
            })
        }
        val i1Valid = isHex16OrEmpty(idps1Draft)
        val i2Valid = isHex16OrEmpty(idps2Draft)
        val p1Valid = isHex16OrEmpty(psid1Draft)
        val p2Valid = isHex16OrEmpty(psid2Draft)
        val hasAnyHex = listOf(idps1Draft, idps2Draft, psid1Draft, psid2Draft).any { it.trim().isNotEmpty() }
        val allHexValid = i1Valid && i2Valid && p1Valid && p2Valid && hasAnyHex

        WebmanExpressiveDialog(
            title = AppLocale.tr("Alterar IDPS / PSID da sessão", "Change session IDPS / PSID"),
            message = AppLocale.tr(
                "Informe os pares hexadecimais (exatamente 16 dígitos hex por bloco preenchido) para aplicar em memória até o próximo reinício.",
                "Enter hex pairs (exactly 16 hex digits per filled block) to apply in memory until next reboot."
            ),
            confirmLabel = AppLocale.tr("Aplicar valores", "Apply values"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Security,
            confirmEnabled = allHexValid && canMapi && !uiState.isBusy,
            onConfirm = {
                showSpoofIdpsDialog = false
                viewModel.setIdpsPsid(
                    idps1 = idps1Draft.trim().ifBlank { null },
                    idps2 = idps2Draft.trim().ifBlank { null },
                    psid1 = psid1Draft.trim().ifBlank { null },
                    psid2 = psid2Draft.trim().ifBlank { null },
                )
            },
            onDismiss = { showSpoofIdpsDialog = false },
        ) {
            OutlinedTextField(
                value = idps1Draft,
                onValueChange = { if (it.length <= 16) idps1Draft = it },
                label = { Text(AppLocale.tr("IDPS bloco 1 (16 hex)", "IDPS block 1 (16 hex)")) },
                isError = !i1Valid,
                supportingText = if (!i1Valid) { { Text(AppLocale.tr("Digite exatamente 16 caracteres hexadecimais (0-9, A-F).", "Enter exactly 16 hexadecimal characters (0-9, A-F).")) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = idps2Draft,
                onValueChange = { if (it.length <= 16) idps2Draft = it },
                label = { Text(AppLocale.tr("IDPS bloco 2 (16 hex)", "IDPS block 2 (16 hex)")) },
                isError = !i2Valid,
                supportingText = if (!i2Valid) { { Text(AppLocale.tr("Digite exatamente 16 caracteres hexadecimais (0-9, A-F).", "Enter exactly 16 hexadecimal characters (0-9, A-F).")) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = psid1Draft,
                onValueChange = { if (it.length <= 16) psid1Draft = it },
                label = { Text(AppLocale.tr("PSID bloco 1 (16 hex)", "PSID block 1 (16 hex)")) },
                isError = !p1Valid,
                supportingText = if (!p1Valid) { { Text(AppLocale.tr("Digite exatamente 16 caracteres hexadecimais (0-9, A-F).", "Enter exactly 16 hexadecimal characters (0-9, A-F).")) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = psid2Draft,
                onValueChange = { if (it.length <= 16) psid2Draft = it },
                label = { Text(AppLocale.tr("PSID bloco 2 (16 hex)", "PSID block 2 (16 hex)")) },
                isError = !p2Valid,
                supportingText = if (!p2Valid) { { Text(AppLocale.tr("Digite exatamente 16 caracteres hexadecimais (0-9, A-F).", "Enter exactly 16 hexadecimal characters (0-9, A-F).")) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiArtemisCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var artemisPathDraft by remember(profileKey) { mutableStateOf("/dev_hdd0/tmp/art.txt") }
    var artemisCodesDraft by remember(profileKey) { mutableStateOf("") }
    var artemisNclPathDraft by remember(profileKey) { mutableStateOf("") }

    LaunchedEffect(uiState.artemisState) {
        uiState.artemisState?.let { art ->
            if (artemisCodesDraft.isEmpty() && art.codelistText.isNotEmpty()) {
                artemisCodesDraft = art.codelistText
            }
            if (art.codelistPath.isNotBlank()) {
                artemisPathDraft = art.codelistPath
            }
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("Artemis (códigos em tempo real)", "Artemis (real-time codes)"), style = MaterialTheme.typography.titleMedium)
                IconButton(
                    onClick = viewModel::loadArtemis,
                    enabled = canMapi,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar Artemis", "Refresh Artemis"))
                }
            }
            uiState.artemisError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (uiState.isLoadingArtemis && uiState.artemisState == null) {
                LoadingIndicator()
            } else {
                val art = uiState.artemisState
                Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                    Surface(
                        shape = CircleShape,
                        color = if (art?.running == true) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = AppLocale.tr(if (art?.running == true) "Motor ativo" else "Inativo", if (art?.running == true) "Engine active" else "Inactive"),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (art?.attached == true) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = AppLocale.tr(if (art?.attached == true) "Anexado" else "Desanexado", if (art?.attached == true) "Attached" else "Detached"),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    FilledTonalButton(
                        onClick = viewModel::artemisAttach,
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Anexar", "Attach"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = viewModel::artemisDetach,
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Desanexar", "Detach"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    FilledTonalButton(
                        onClick = { viewModel.loadArtemisSlot("L2") },
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Slot L2", "Slot L2"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    FilledTonalButton(
                        onClick = { viewModel.loadArtemisSlot("R2") },
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Slot R2", "Slot R2"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                OutlinedTextField(
                    value = artemisPathDraft,
                    onValueChange = { artemisPathDraft = it },
                    label = { Text(AppLocale.tr("Arquivo de lista", "List file")) },
                    singleLine = true,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artemisCodesDraft,
                    onValueChange = { artemisCodesDraft = it },
                    label = { Text(AppLocale.tr("Lista de códigos", "Code list")) },
                    minLines = 3,
                    maxLines = 8,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { viewModel.artemisSaveCodes(artemisPathDraft, artemisCodesDraft) },
                    enabled = canMapi && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Salvar códigos Artemis", "Save Artemis codes"))
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = artemisNclPathDraft,
                    onValueChange = { artemisNclPathDraft = it },
                    label = { Text(AppLocale.tr("Caminho de lista .ncl (opcional)", ".ncl list path (optional)")) },
                    singleLine = true,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                    FilledTonalButton(
                        onClick = { viewModel.loadArtemisNcl(artemisNclPathDraft) },
                        enabled = canMapi && artemisNclPathDraft.isNotBlank() && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Carregar .ncl", "Load .ncl"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = viewModel::readArtemisLog,
                        enabled = canMapi && !uiState.isLoadingArtemis && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("Ver log", "View log"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                uiState.artemisLog?.let { logText ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = logText.ifBlank { AppLocale.tr("(log vazio)", "(empty log)") },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(MdSpacing.sm),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiKernelPluginsCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var kernelSlotDraft by remember(profileKey) { mutableIntStateOf(1) }
    var kernelPathDraft by remember(profileKey) { mutableStateOf("") }
    var pendingUnloadKernelSlot by remember(profileKey) { mutableStateOf<Int?>(null) }
    var showKernelSaveBootDialog by remember(profileKey) { mutableStateOf(false) }
    var kernelBootNoCobra by remember(profileKey) { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(AppLocale.tr("Plugins de Kernel (LV2)", "Kernel plugins (LV2)"), style = MaterialTheme.typography.titleMedium)
                IconButton(
                    onClick = viewModel::loadKernelPlugins,
                    enabled = canMapi,
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar plugins de kernel", "Refresh kernel plugins"))
                }
            }
            uiState.kernelPluginsError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            val kp = uiState.kernelPlugins
            when {
                uiState.isLoadingKernelPlugins && kp == null -> LoadingIndicator()
                kp == null && uiState.kernelPluginsError == null -> {
                    Text(AppLocale.tr("Toque em atualizar para listar os plugins de kernel carregados.", "Tap refresh to list loaded kernel plugins."), style = MaterialTheme.typography.bodySmall)
                }
                kp != null -> {
                    if (kp.slots.isEmpty()) {
                        Text(AppLocale.tr("Nenhum plugin de kernel ativo.", "No active kernel plugins."), style = MaterialTheme.typography.bodySmall)
                    } else {
                        kp.slots.forEach { slot ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Slot ${slot.slot}: ${slot.name}", style = MaterialTheme.typography.bodyMedium)
                                    if (slot.residenceHex.isNotBlank()) {
                                        Text(AppLocale.tr("Residência: ${slot.residenceHex}", "Residence: ${slot.residenceHex}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (!slot.isFixed) {
                                    OutlinedButton(
                                        onClick = { pendingUnloadKernelSlot = slot.slot },
                                        enabled = canMapi && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) { Text(AppLocale.tr("Descarregar", "Unload")) }
                                }
                            }
                        }
                    }
                    if (kp.availableBins.isNotEmpty()) {
                        Text(AppLocale.tr("Arquivos disponíveis", "Available files"), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                            kp.availableBins.forEach { bin ->
                                FilterChip(
                                    selected = kernelPathDraft == bin,
                                    onClick = { kernelPathDraft = bin },
                                    enabled = canMapi && !uiState.isBusy,
                                    label = { Text(bin.substringAfterLast('/')) },
                                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                (1..6).forEach { idx ->
                    FilterChip(
                        selected = kernelSlotDraft == idx,
                        onClick = { kernelSlotDraft = idx },
                        enabled = canMapi && !uiState.isBusy,
                        label = { Text(AppLocale.tr("Slot $idx", "Slot $idx")) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            OutlinedTextField(
                value = kernelPathDraft,
                onValueChange = { kernelPathDraft = it },
                label = { Text(AppLocale.tr("Caminho .bin / payload de kernel", ".bin / kernel payload path")) },
                singleLine = true,
                enabled = canMapi && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { viewModel.loadKernelPlugin(kernelSlotDraft, kernelPathDraft) },
                enabled = canMapi && kernelPathDraft.isNotBlank() && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Carregar plugin de kernel", "Load kernel plugin"))
            }
            OutlinedButton(
                onClick = { showKernelSaveBootDialog = true },
                enabled = canMapi && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(MdSpacing.xs))
                Text(AppLocale.tr("Salvar boot de kernel", "Save kernel boot"))
            }
        }
    }

    pendingUnloadKernelSlot?.let { slot ->
        ConfirmActionDialog(
            title = AppLocale.tr("Descarregar plugin de kernel (Slot $slot)?", "Unload kernel plugin (Slot $slot)?"),
            message = AppLocale.tr(
                "Remove o módulo de kernel LV2 carregado no slot $slot. Só descarregue se tiver certeza de que o módulo não está em uso pelo sistema.",
                "Removes the LV2 kernel module loaded in slot $slot. Only unload if certain the module is not in use by the system."
            ),
            confirmLabel = AppLocale.tr("Descarregar", "Unload"),
            isDestructive = true,
            onConfirm = {
                pendingUnloadKernelSlot = null
                viewModel.unloadKernelPlugin(slot)
            },
            onDismiss = { pendingUnloadKernelSlot = null },
        )
    }

    if (showKernelSaveBootDialog) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Salvar plugins de kernel no boot", "Save kernel plugins to boot"),
            message = AppLocale.tr(
                "Grava os módulos de kernel ativos para carregamento na inicialização do console:",
                "Writes active kernel modules for loading on console startup:"
            ),
            confirmLabel = AppLocale.tr("Salvar", "Save"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Save,
            onConfirm = {
                showKernelSaveBootDialog = false
                viewModel.saveKernelPluginsBoot(kernelBootNoCobra)
            },
            onDismiss = { showKernelSaveBootDialog = false },
        ) {
            listOf(
                false to AppLocale.tr("Padrão Cobra", "Cobra default"),
                true to AppLocale.tr("Sem Cobra (No-Cobra)", "No Cobra (No-Cobra)")
            ).forEach { (noCobraOpt, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MdSpacing.minTouchTarget)
                        .selectable(
                            selected = kernelBootNoCobra == noCobraOpt,
                            role = Role.RadioButton,
                            onClick = { kernelBootNoCobra = noCobraOpt },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = kernelBootNoCobra == noCobraOpt, onClick = null)
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiMemoryCard(
    profileKey: String?,
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    var memMode by remember(profileKey) { mutableIntStateOf(0) }
    var memProcDraft by remember(profileKey) { mutableStateOf("") }
    var memAddrDraft by remember(profileKey) { mutableStateOf("10000") }
    var memLenDraft by remember(profileKey) { mutableStateOf("256") }
    var memPatternDraft by remember(profileKey) { mutableStateOf("") }
    var pendingDumpTarget by remember(profileKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.processes) {
        if (memProcDraft.isBlank()) {
            uiState.processes.firstOrNull()?.pidHex?.let { memProcDraft = it }
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Text(AppLocale.tr("Inspetor de memória (Somente leitura) e Dump", "Memory inspector (Read-only) & Dump"), style = MaterialTheme.typography.titleMedium)
            Text(
                text = AppLocale.tr(
                    "Consulta regiões de memória de processo ou kernel e gera dumps diretamente no armazenamento do console.",
                    "Queries process or kernel memory regions and generates dumps directly on console storage."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf(
                    0 to AppLocale.tr("Processo", "Process"),
                    1 to AppLocale.tr("LV1 Peek", "LV1 Peek"),
                    2 to AppLocale.tr("LV2 Peek", "LV2 Peek"),
                    3 to AppLocale.tr("LV1 Find", "LV1 Find"),
                    4 to AppLocale.tr("LV2 Find", "LV2 Find"),
                ).forEach { (m, label) ->
                    FilterChip(
                        selected = memMode == m,
                        onClick = { memMode = m },
                        enabled = canMapi && !uiState.isBusy,
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    )
                }
            }
            if (memMode == 0) {
                OutlinedTextField(
                    value = memProcDraft,
                    onValueChange = { memProcDraft = it },
                    label = { Text(AppLocale.tr("PID do processo (ex.: 0x01010100)", "Process PID (e.g.: 0x01010100)")) },
                    singleLine = true,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = memAddrDraft,
                onValueChange = { memAddrDraft = it },
                label = { Text(AppLocale.tr("Endereço hexadecimal", "Hexadecimal address")) },
                singleLine = true,
                enabled = canMapi && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            if (memMode == 0) {
                OutlinedTextField(
                    value = memLenDraft,
                    onValueChange = { if (it.all(Char::isDigit)) memLenDraft = it },
                    label = { Text(AppLocale.tr("Tamanho (16–2048 bytes)", "Size (16–2048 bytes)")) },
                    singleLine = true,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (memMode == 3 || memMode == 4) {
                OutlinedTextField(
                    value = memPatternDraft,
                    onValueChange = { memPatternDraft = it },
                    label = { Text(AppLocale.tr("Padrão hex ou texto para busca", "Hex or text pattern to search")) },
                    singleLine = true,
                    enabled = canMapi && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = {
                    when (memMode) {
                        0 -> viewModel.inspectMemoryHex(memProcDraft, memAddrDraft, memLenDraft.toIntOrNull() ?: 256)
                        1 -> viewModel.peekLvMemory(1, memAddrDraft)
                        2 -> viewModel.peekLvMemory(2, memAddrDraft)
                        3 -> viewModel.findLvMemory(1, memAddrDraft, memPatternDraft)
                        4 -> viewModel.findLvMemory(2, memAddrDraft, memPatternDraft)
                    }
                },
                enabled = canMapi && !uiState.isLoadingMemory && !uiState.isBusy &&
                    memAddrDraft.isNotBlank() &&
                    (memMode != 0 || memProcDraft.isNotBlank()) &&
                    ((memMode != 3 && memMode != 4) || memPatternDraft.isNotBlank()),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                if (uiState.isLoadingMemory) {
                    LoadingIndicator(modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                }
                Text(AppLocale.tr("Inspecionar", "Inspect"))
            }
            uiState.memoryError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            uiState.memoryHexResult?.let { res ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                        Text("${res.targetLabel} • ${res.addrHex}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (res.dumpText.isNotBlank()) {
                            Text(res.dumpText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        }
                        if (res.rawMessage.isNotBlank()) {
                            Text(res.rawMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            HorizontalDivider()
            Text(AppLocale.tr("Dump completo para arquivo no console", "Full dump to file on console"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                listOf(
                    "lv1" to AppLocale.tr("Dump LV1", "Dump LV1"),
                    "lv2" to AppLocale.tr("Dump LV2", "Dump LV2"),
                    "rsx" to AppLocale.tr("Dump RSX", "Dump RSX")
                ).forEach { (target, label) ->
                    OutlinedButton(
                        onClick = { pendingDumpTarget = target },
                        enabled = canMapi && !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(label)
                    }
                }
            }
        }
    }

    pendingDumpTarget?.let { target ->
        ConfirmActionDialog(
            title = AppLocale.tr("Confirmar dump de memória (${target.uppercase()})?", "Confirm memory dump (${target.uppercase()})?"),
            message = AppLocale.tr(
                "O console gravará o arquivo de dump completo de ${target.uppercase()} no armazenamento interno. Dependendo do tamanho da memória, o processo pode levar alguns segundos.",
                "The console will write the full ${target.uppercase()} dump file to internal storage. Depending on memory size, the process may take a few seconds."
            ),
            confirmLabel = AppLocale.tr("Executar dump", "Execute dump"),
            onConfirm = {
                pendingDumpTarget = null
                viewModel.dumpMemory(target)
            },
            onDismiss = { pendingDumpTarget = null },
        )
    }
}

private val KLIC_HEX_TOKEN_REGEX = Regex("""\b[0-9A-Fa-f]{32}\b""")

private fun maskKlicSummary(summary: String, knownKeyHex: String?): String {
    val maskedKnown = if (!knownKeyHex.isNullOrBlank()) {
        summary.replace(knownKeyHex, "••••••••••••••••••••••••••••••••", ignoreCase = true)
    } else {
        summary
    }
    return KLIC_HEX_TOKEN_REGEX.replace(maskedKnown, "••••••••••••••••••••••••••••••••")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Ps3MapiKlicCard(
    canMapi: Boolean,
    uiState: FunctionsUiState,
    viewModel: FunctionsViewModel,
    revealKlic: Boolean,
    onToggleRevealKlic: () -> Unit,
    onCopyKlic: (String) -> Unit,
    onReadKlicLog: () -> Unit,
    reducedMotion: Boolean,
    sizeSpec: FiniteAnimationSpec<IntSize>,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("KLIC Logger", style = MaterialTheme.typography.titleMedium)
                Row {
                    IconButton(
                        onClick = onToggleRevealKlic,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(
                            imageVector = if (revealKlic) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealKlic)
                                AppLocale.tr("Ocultar chaves KLIC", "Hide KLIC keys")
                            else
                                AppLocale.tr("Autenticar e revelar chaves KLIC", "Authenticate and reveal KLIC keys"),
                        )
                    }
                    IconButton(
                        onClick = viewModel::loadKlicState,
                        enabled = canMapi,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar KLIC", "Refresh KLIC"))
                    }
                }
            }
            Text(
                text = AppLocale.tr(
                    "Chaves KLIC e logs permanecem ocultos por segurança até autenticação no dispositivo.",
                    "KLIC keys and logs remain hidden for security until device authentication.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            uiState.klicError?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (uiState.isLoadingKlic && uiState.klicState == null) {
                LoadingIndicator()
            } else {
                uiState.klicState?.let { klic ->
                    Surface(
                        shape = CircleShape,
                        color = if (klic.autoLogEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = if (klic.autoLogEnabled) {
                                AppLocale.tr("Auto-log ativo", "Auto-log active")
                            } else {
                                AppLocale.tr("Inativo", "Inactive")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                        )
                    }
                    klic.latestKlicHex?.let { keyHex ->
                        val displayedKey = if (revealKlic) keyHex else "••••••••••••••••••••••••••••••••"
                        Text(
                            AppLocale.tr("Última chave: $displayedKey", "Latest key: $displayedKey"),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                        OutlinedButton(
                            onClick = { onCopyKlic(keyHex) },
                            enabled = !uiState.isBusy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Copiar chave KLIC", "Copy KLIC key"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (klic.summary.isNotBlank()) {
                        val safeSummary = if (revealKlic) klic.summary else maskKlicSummary(klic.summary, klic.latestKlicHex)
                        Text(safeSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                FilledTonalButton(
                    onClick = { viewModel.setKlicMode("auto") },
                    enabled = canMapi && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                ) { Text(AppLocale.tr("Automático", "Automatic")) }
                FilledTonalButton(
                    onClick = { viewModel.setKlicMode("log") },
                    enabled = canMapi && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                ) { Text(AppLocale.tr("Apenas log", "Log only")) }
                OutlinedButton(
                    onClick = { viewModel.setKlicMode("off") },
                    enabled = canMapi && !uiState.isBusy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                ) { Text(AppLocale.tr("Desligar", "Turn off")) }
            }
            OutlinedButton(
                onClick = onReadKlicLog,
                enabled = canMapi && !uiState.isLoadingKlic && !uiState.isBusy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) { Text(AppLocale.tr("Ler log KLIC", "Read KLIC log")) }
            uiState.klicLog?.let { logText ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (revealKlic) {
                            logText.ifBlank { AppLocale.tr("(log vazio)", "(empty log)") }
                        } else {
                            AppLocale.tr(
                                "Log KLIC oculto por segurança. Autentique-se para visualizar.",
                                "KLIC log hidden for security. Authenticate to view.",
                            )
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(MdSpacing.sm),
                    )
                }
            }
        }
    }
}
