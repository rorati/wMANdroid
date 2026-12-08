package com.webman.android.ui.screens.functions

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.model.VideoRecPreset
import com.webman.android.model.VisualResourceAction
import com.webman.android.model.VisualResourceType
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedLabel
import com.webman.android.ui.theme.MdSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DisplayControlScreen(
    viewModel: FunctionsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current

    var customMessage by remember { mutableStateOf("") }
    var useBottomBarPopup by remember { mutableStateOf(false) }
    var selectedIcon by remember { mutableStateOf<Int?>(null) }
    var selectedSound by remember { mutableStateOf<Int?>(null) }
    var screenshotSavePath by remember { mutableStateOf("/dev_hdd0/tmp/screenshot.bmp") }
    var videoRecQuery by remember { mutableStateOf("") }
    var selectedVisualType by remember { mutableStateOf(VisualResourceType.WALLPAPER) }
    var overlayMessage by remember { mutableStateOf("") }
    var browserUrl by remember { mutableStateOf("https://") }
    var browserUseWebkit by remember { mutableStateOf(false) }
    var showExitGameConfirm by remember { mutableStateOf(false) }
    var showReloadGameConfirm by remember { mutableStateOf(false) }

    val decodedScreenshot by produceState<ImageBitmap?>(initialValue = null, uiState.screenshotPreview) {
        val bytes = uiState.screenshotPreview?.bytes
        value = if (bytes == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }

    val online = uiState.isOnline
    val fullOnly = online && !uiState.isLite

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(AppLocale.tr("Controle de exibição", "Display control")) },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                // Menus e sobreposições na TV
                item(key = "disp_overlays") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Menus e sobreposições na TV", "TV menus & overlays"), style = MaterialTheme.typography.titleMedium)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = viewModel::openVshMenu,
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(AppLocale.tr("Menu VSH", "VSH Menu"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = viewModel::openSlaunch,
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.DisplaySettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(AppLocale.tr("Abrir sLaunch", "Open sLaunch"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = viewModel::toggleFps,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (uiState.fpsEnabled == true)
                                            AppLocale.tr("FPS: Ativo", "FPS: Active")
                                        else
                                            AppLocale.tr("Contador FPS", "FPS Counter"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = viewModel::showInfoPopupOnTv,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(AppLocale.tr("Info na TV (1x)", "TV Info (1x)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                OutlinedButton(
                                    onClick = viewModel::showWebmanVersionOnTv,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(AppLocale.tr("Versão na TV", "Version on TV"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = viewModel::togglePersistentTvInfo,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        if (uiState.persistentTvInfoEnabled)
                                            AppLocale.tr("Ocultar info fixa", "Hide fixed info")
                                        else
                                            AppLocale.tr("Fixar info na TV", "Pin info on TV"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Enviar mensagem / notificação personalizada na TV
                item(key = "disp_popup") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Notificações na TV", "TV notifications"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = AppLocale.tr(
                                    "Envia um aviso na tela da TV (requer edição Full do webMAN MOD).",
                                    "Sends a popup on TV screen (requires webMAN MOD Full edition)."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = customMessage,
                                onValueChange = { if (it.length <= 180) customMessage = it },
                                label = { Text(AppLocale.tr("Mensagem para exibir na TV", "Message to show on TV")) },
                                singleLine = true,
                                enabled = fullOnly && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(AppLocale.tr("Usar barra inferior na navegação", "Use bottom bar in navigation"), style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = useBottomBarPopup,
                                    onCheckedChange = { useBottomBarPopup = it },
                                    enabled = fullOnly,
                                )
                            }
                            Text(AppLocale.tr("Ícone opcional (desativado no modo barra inferior)", "Optional icon (disabled in bottom bar mode)"), style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                FilterChip(
                                    selected = selectedIcon == null,
                                    enabled = !useBottomBarPopup,
                                    onClick = { selectedIcon = null },
                                    label = { Text(AppLocale.tr("Padrão", "Default")) },
                                )
                                listOf(0, 1, 2, 5, 10, 22, 50).forEach { ic ->
                                    FilterChip(
                                        selected = selectedIcon == ic,
                                        enabled = !useBottomBarPopup,
                                        onClick = { selectedIcon = ic },
                                        label = { Text("#$ic") },
                                    )
                                }
                            }
                            Text(AppLocale.tr("Som opcional (RCO)", "Optional sound (RCO)"), style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                FilterChip(
                                    selected = selectedSound == null,
                                    enabled = !useBottomBarPopup,
                                    onClick = { selectedSound = null },
                                    label = { Text(AppLocale.tr("Padrão", "Default")) },
                                )
                                (0..9).forEach { snd ->
                                    FilterChip(
                                        selected = selectedSound == snd,
                                        enabled = !useBottomBarPopup,
                                        onClick = { selectedSound = snd },
                                        label = { Text("$snd") },
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    viewModel.sendCustomTvMessage(
                                        message = customMessage,
                                        icon = if (useBottomBarPopup) null else selectedIcon,
                                        sound = if (useBottomBarPopup) null else selectedSound,
                                        bottomBar = useBottomBarPopup,
                                    )
                                },
                                enabled = fullOnly && customMessage.isNotBlank() && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Enviar mensagem na TV", "Send message to TV"))
                            }
                            OutlinedButton(
                                onClick = { viewModel.sendPersistentPopup(customMessage) },
                                enabled = fullOnly && customMessage.isNotBlank() && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Aviso persistente na TV", "Persistent popup on TV"))
                            }
                        }
                    }
                }

                // Captura de tela do XMB e gravação de vídeo
                item(key = "disp_capture") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Captura de tela e gravação", "Screenshot & video recording"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = AppLocale.tr(
                                    "A captura ao vivo funciona quando o console está no menu principal (XMB). A gravação de vídeo opera durante jogos compatíveis.",
                                    "Live capture works when the console is on the main menu (XMB). Video recording operates during compatible games."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { viewModel.captureXmbScreenshot(fast = true) },
                                enabled = fullOnly && !uiState.isCapturingScreenshot,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                if (uiState.isCapturingScreenshot) {
                                    LoadingIndicator(modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                    Text(AppLocale.tr("Capturando tela...", "Capturing screen..."))
                                } else {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                    Text(AppLocale.tr("Capturar tela do XMB", "Capture XMB screen"))
                                }
                            }
                            decodedScreenshot?.let { bitmap ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                                ) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = AppLocale.tr("Captura de tela do XMB do console", "Console XMB screenshot"),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            uiState.screenshotError?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = viewModel::enableIngameScreenshot,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(AppLocale.tr("Captura em jogo", "In-game capture"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = viewModel::toggleVideoRecording,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Gravar vídeo", "Record video"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            uiState.videoRecordingStatus?.let { recMsg ->
                                Text(recMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(AppLocale.tr("Predefinições rápidas de gravação", "Quick recording presets"), style = MaterialTheme.typography.labelMedium)
                            val videoPresets = remember {
                                listOf(
                                    VideoRecPreset("mp4", AppLocale.tr("MP4 / AAC", "MP4 / AAC"), "mp4"),
                                    VideoRecPreset("avc", AppLocale.tr("AVC", "AVC"), "avc"),
                                    VideoRecPreset("hd", AppLocale.tr("HD 720p", "HD 720p"), "hd"),
                                    VideoRecPreset("384", AppLocale.tr("384k", "384k"), "384"),
                                    VideoRecPreset("1536", AppLocale.tr("1536k", "1536k"), "1536"),
                                    VideoRecPreset("pcm", AppLocale.tr("PCM", "PCM"), "pcm"),
                                    VideoRecPreset("jpeg", AppLocale.tr("MJPEG", "MJPEG"), "jpeg"),
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                videoPresets.forEach { preset ->
                                    FilterChip(
                                        selected = false,
                                        enabled = fullOnly && !uiState.isBusy,
                                        onClick = { viewModel.toggleVideoRecPreset(preset) },
                                        label = { Text(preset.localizedLabel()) },
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    )
                                }
                            }
                            HorizontalDivider()
                            OutlinedTextField(
                                value = screenshotSavePath,
                                onValueChange = { screenshotSavePath = it },
                                label = { Text(AppLocale.tr("Salvar captura no console (.bmp)", "Save capture on console (.bmp)")) },
                                singleLine = true,
                                enabled = fullOnly && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { viewModel.saveScreenshotToDisk(screenshotSavePath) },
                                enabled = fullOnly && screenshotSavePath.isNotBlank() && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Salvar captura no armazenamento", "Save capture to storage"))
                            }
                            OutlinedTextField(
                                value = videoRecQuery,
                                onValueChange = { videoRecQuery = it },
                                label = { Text(AppLocale.tr("Parâmetros/caminho de gravação (opcional)", "Recording parameters/path (optional)")) },
                                singleLine = true,
                                enabled = fullOnly && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FilledTonalButton(
                                onClick = { viewModel.toggleVideoRecordingWithQuery(videoRecQuery.trim().ifBlank { null }) },
                                enabled = fullOnly && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Gravar vídeo com parâmetros", "Record video with parameters"))
                            }
                        }
                    }
                }

                // Sobreposição permanente na tela da TV (Overlay)
                item(key = "disp_overlay_text") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Sobreposição fixa na TV (Overlay)", "Fixed TV overlay"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = AppLocale.tr(
                                    "Mantém um aviso visível na tela até que você clique em Ocultar.",
                                    "Keeps a notice visible on screen until you click Hide."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = overlayMessage,
                                onValueChange = { if (it.length <= 160) overlayMessage = it },
                                label = { Text(AppLocale.tr("Texto da sobreposição", "Overlay text")) },
                                singleLine = true,
                                enabled = fullOnly && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Button(
                                    onClick = { viewModel.showOverlayMessage(overlayMessage) },
                                    enabled = fullOnly && overlayMessage.isNotBlank() && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Text(AppLocale.tr("Exibir overlay", "Show overlay"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = viewModel::hideOverlayMessage,
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Text(AppLocale.tr("Ocultar", "Hide"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Navegador na TV
                item(key = "disp_browser") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Navegador na TV", "TV browser"), style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = browserUrl,
                                onValueChange = { browserUrl = it },
                                label = { Text(AppLocale.tr("URL para abrir no console", "URL to open on console")) },
                                singleLine = true,
                                enabled = online && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MdSpacing.minTouchTarget)
                                    .toggleable(
                                        value = browserUseWebkit,
                                        enabled = online && !uiState.isBusy,
                                        role = Role.Switch,
                                        onValueChange = { browserUseWebkit = it },
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(AppLocale.tr("Usar modo WebKit alternativo", "Use alternative WebKit mode"), style = MaterialTheme.typography.bodySmall)
                                Switch(checked = browserUseWebkit, enabled = online && !uiState.isBusy, onCheckedChange = null)
                            }
                            Button(
                                onClick = { viewModel.openConsoleBrowser(browserUrl, browserUseWebkit) },
                                enabled = online && browserUrl.isNotBlank() && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.Web, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Abrir página no console", "Open page on console"))
                            }
                            OutlinedButton(
                                onClick = { viewModel.openSilkBrowser(browserUrl) },
                                enabled = online && browserUrl.isNotBlank() && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(MdSpacing.xs))
                                Text(AppLocale.tr("Abrir no Silk Browser", "Open in Silk Browser"))
                            }
                        }
                    }
                }

                // Atalhos rápidos da interface XMB e Música em segundo plano
                item(key = "disp_xmb_sysbgm") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Atalhos do menu XMB", "XMB menu shortcuts"), style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                listOf(
                                    AppLocale.tr("Início XMB", "XMB Home") to WebmanEndpoints.XMB_HOME,
                                    AppLocale.tr("Atualizar XMB", "Refresh XMB") to WebmanEndpoints.XMB_HOME_REFRESH,
                                    AppLocale.tr("Música", "Music") to WebmanEndpoints.XMB_MUSIC,
                                    AppLocale.tr("Vídeos", "Video") to WebmanEndpoints.XMB_VIDEO,
                                    AppLocale.tr("Inserir disco", "Insert disc") to WebmanEndpoints.XMB_INSERT,
                                    AppLocale.tr("Ejetar disco", "Eject disc") to WebmanEndpoints.XMB_EJECT,
                                ).forEach { (label, endpoint) ->
                                    FilledTonalButton(
                                        onClick = { viewModel.runXmbShortcut(endpoint, label) },
                                        enabled = online && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) {
                                        Text(label)
                                    }
                                }
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(AppLocale.tr("Música em segundo plano (SysBGM)", "Background music (SysBGM)"), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when (uiState.sysBgmEnabled) {
                                        true -> AppLocale.tr("Ativa", "Active")
                                        false -> AppLocale.tr("Desativada", "Disabled")
                                        null -> "—"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = { viewModel.setSysBgm(true) },
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Ativar", "Enable"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                OutlinedButton(
                                    onClick = { viewModel.setSysBgm(false) },
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Desativar", "Disable"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                FilledTonalButton(
                                    onClick = { viewModel.setSysBgm(null) },
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Alternar", "Toggle"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            OutlinedButton(
                                onClick = viewModel::loadSysBgmStatus,
                                enabled = fullOnly && !uiState.isLoadingSysBgm && !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                if (uiState.isLoadingSysBgm) {
                                    LoadingIndicator(modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                                }
                                Text(AppLocale.tr("Consultar status do SysBGM", "Check SysBGM status"))
                            }
                        }
                    }
                }

                // Jogo em execução e saída de vídeo
                item(key = "disp_game") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Jogo em execução e saída de vídeo", "Running game & video output"), style = MaterialTheme.typography.titleMedium)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = { viewModel.setRsxPaused(true) },
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Pausar vídeo", "Pause video"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.setRsxPaused(false) },
                                    enabled = fullOnly && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Retomar vídeo", "Resume video"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                OutlinedButton(
                                    onClick = { showReloadGameConfirm = true },
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Recarregar jogo", "Reload game"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showExitGameConfirm = true },
                                    enabled = online && !uiState.isBusy,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(AppLocale.tr("Sair do jogo", "Exit game"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Customizadores Visuais (VSH)
                item(key = "disp_visualizers") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Customizadores visuais (VSH)", "Visual customizers (VSH)"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = AppLocale.tr(
                                    "Alterna ou restaura elementos visuais instalados no console (requer edição Full).",
                                    "Toggles or restores visual elements installed on the console (requires Full edition)."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                VisualResourceType.entries.forEach { resType ->
                                    FilterChip(
                                        selected = selectedVisualType == resType,
                                        onClick = { selectedVisualType = resType },
                                        enabled = fullOnly && !uiState.isBusy,
                                        label = { Text(resType.localizedLabel()) },
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                VisualResourceAction.entries.forEach { act ->
                                    FilledTonalButton(
                                        onClick = { viewModel.setVisualResource(selectedVisualType, act.query) },
                                        enabled = fullOnly && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) {
                                        Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(act.localizedLabel())
                                    }
                                }
                            }
                        }
                    }
                }

                // Sons do sistema (RCO)
                item(key = "disp_rco_sounds") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Text(AppLocale.tr("Sons do sistema (RCO)", "System sounds (RCO)"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = AppLocale.tr(
                                    "Reproduz efeitos sonoros nativos do menu principal diretamente no console (requer edição Full).",
                                    "Plays native main menu sound effects directly on the console (requires Full edition)."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                            ) {
                                listOf(
                                    "snd_trophy" to AppLocale.tr("Troféu", "Trophy"),
                                    "snd_cursor" to AppLocale.tr("Cursor", "Cursor"),
                                    "snd_decide" to AppLocale.tr("Confirmar", "Confirm"),
                                    "snd_cancel" to AppLocale.tr("Cancelar", "Cancel"),
                                    "snd_system_ok" to AppLocale.tr("Sistema OK", "System OK"),
                                    "snd_system_ng" to AppLocale.tr("Erro", "Error"),
                                ).forEach { (sndId, label) ->
                                    FilledTonalButton(
                                        onClick = { viewModel.playSystemSound(sndId) },
                                        enabled = fullOnly && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(label)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReloadGameConfirm) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Recarregar jogo atual?", "Reload current game?"),
            message = AppLocale.tr(
                "Reinicia o jogo em execução no console. Qualquer progresso não salvo será perdido.",
                "Restarts the running game on the console. Any unsaved progress will be lost."
            ),
            confirmLabel = AppLocale.tr("Recarregar jogo", "Reload game"),
            icon = Icons.Rounded.Refresh,
            isDestructive = true,
            onConfirm = {
                showReloadGameConfirm = false
                viewModel.reloadRunningGame()
            },
            onDismiss = { showReloadGameConfirm = false },
        )
    }

    if (showExitGameConfirm) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Sair para o XMB?", "Exit to XMB?"),
            message = AppLocale.tr(
                "Encerra o jogo em execução e retorna ao menu principal do console.",
                "Ends the running game and returns to the console main menu."
            ),
            confirmLabel = AppLocale.tr("Sair do jogo", "Exit game"),
            icon = Icons.AutoMirrored.Rounded.ExitToApp,
            isDestructive = true,
            onConfirm = {
                showExitGameConfirm = false
                viewModel.exitRunningGame()
            },
            onDismiss = { showExitGameConfirm = false },
        )
    }
}
