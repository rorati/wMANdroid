package com.webman.android.ui.screens.functions

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.CatalogNode
import com.webman.android.model.CatalogNodeType
import com.webman.android.model.ConnectionState
import com.webman.android.model.PackageAvailability
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.OfflineBanner
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.WebmanMotion
import com.webman.android.ui.theme.expressivePressScale
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VpadScreen(
    viewModel: FunctionsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }

    val screenshotFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        scope.launch {
            viewModel.beginFullScreenshotCapture()
            val captureResult = viewModel.captureFullXmbScreenshotBytes()
            val bmpBytes = captureResult.getOrElse { err ->
                viewModel.failFullScreenshotSave(
                    err.message ?: AppLocale.tr(
                        "Não foi possível capturar a tela do XMB.",
                        "Could not capture the XMB screen.",
                    ),
                )
                return@launch
            }
            viewModel.updateFullScreenshotProgress(
                AppLocale.tr("Gravando imagem BMP na pasta escolhida...", "Saving BMP image to selected folder..."),
            )
            val writeResult = withContext(Dispatchers.IO) {
                writeBmpToTree(context, treeUri, bmpBytes)
            }
            writeResult.fold(
                onSuccess = { saved ->
                    viewModel.completeFullScreenshotSave(
                        AppLocale.tr(
                            "Captura salva como ${saved.fileName} em ${saved.folderLabel}.",
                            "Screenshot saved as ${saved.fileName} in ${saved.folderLabel}.",
                        ),
                    )
                },
                onFailure = { err ->
                    viewModel.failFullScreenshotSave(
                        err.message ?: AppLocale.tr(
                            "Falha ao gravar a captura de tela na pasta selecionada.",
                            "Failed to write screenshot to the selected folder.",
                        ),
                    )
                },
            )
        }
    }

    val livePreviewBitmap by produceState<ImageBitmap?>(initialValue = null, uiState.screenshotPreview, uiState.xmbLivePreviewEnabled) {
        val bytes = if (uiState.xmbLivePreviewEnabled) uiState.screenshotPreview?.bytes else null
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

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(AppLocale.tr("VPAD — Controle virtual", "VPAD — Virtual controller")) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MdSpacing.maxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                Text(
                    text = AppLocale.tr(
                        "Toque nos botões para enviar comandos virtuais ao console. Compatível com edições Full e Lite.",
                        "Tap buttons to send virtual commands to console. Compatible with Full and Lite editions."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Controles do VPAD Pro: Segurar, Soltar e Prévia ao vivo
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            TonalToggleButton(
                                checked = uiState.vpadHoldMode,
                                onCheckedChange = { viewModel.toggleVpadHoldMode() },
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(
                                    text = if (uiState.vpadHoldMode)
                                        AppLocale.tr("Segurar: Ativo", "Hold: Active")
                                    else
                                        AppLocale.tr("Modo segurar", "Hold mode"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.sendVpadWithPreview("release") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) {
                                Text(AppLocale.tr("Soltar tudo", "Release all"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .toggleable(
                                    value = uiState.xmbLivePreviewEnabled,
                                    role = Role.Switch,
                                    onValueChange = viewModel::setXmbLivePreview,
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = MdSpacing.sm)) {
                                Text(AppLocale.tr("Prévia ao vivo do XMB", "XMB live preview"), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = AppLocale.tr(
                                        "Captura uma imagem após cada comando (sequencial, edição Full).",
                                        "Captures an image after each command (sequential, Full edition)."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = uiState.xmbLivePreviewEnabled, onCheckedChange = null)
                        }

                        AnimatedVisibility(
                            visible = uiState.xmbLivePreviewEnabled,
                            enter = if (reducedMotion) fadeIn(tween(80)) else expandVertically() + fadeIn(tween(180)),
                            exit = if (reducedMotion) fadeOut(tween(80)) else shrinkVertically() + fadeOut(tween(140)),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = { viewModel.captureXmbScreenshot(fast = true) },
                                    enabled = !uiState.isCapturingScreenshot,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    if (uiState.isCapturingScreenshot) {
                                        LoadingIndicator(modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                                    }
                                    Text(AppLocale.tr("Atualizar prévia agora", "Refresh preview now"))
                                }
                                livePreviewBitmap?.let { bitmap ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                                    ) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = AppLocale.tr("Prévia atual da tela do console", "Current console screen preview"),
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                uiState.screenshotError?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        HorizontalDivider()

                        val fullCaptureReason = when {
                            uiState.activeProfile == null -> AppLocale.tr("Selecione um console para capturar a tela.", "Select a console to capture the screen.")
                            !uiState.isOnline -> AppLocale.tr("Disponível quando o console estiver online.", "Available when console is online.")
                            uiState.isLite -> AppLocale.tr("Disponível apenas na edição Full do webMAN MOD.", "Only available in webMAN MOD Full edition.")
                            else -> null
                        }
                        FilledTonalButton(
                            onClick = { screenshotFolderPicker.launch(null) },
                            enabled = fullCaptureReason == null && !uiState.isSavingFullScreenshot,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            if (uiState.isSavingFullScreenshot) {
                                LoadingIndicator(modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(
                                text = AppLocale.tr("Capturar tela", "Capture screen"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (uiState.isSavingFullScreenshot) {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (fullCaptureReason != null) {
                            Text(
                                text = fullCaptureReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            Text(
                                text = AppLocale.tr(
                                    "Solicita captura BMP completa no menu principal (XMB) e salva na pasta escolhida.",
                                    "Requests full BMP capture on main menu (XMB) and saves to the chosen folder.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        uiState.fullScreenshotStatus?.let { statusMsg ->
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        uiState.fullScreenshotError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.sendVpadWithPreview("L2") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text("L2", maxLines = 1) }
                    FilledTonalButton(
                        onClick = { viewModel.sendVpadWithPreview("L1") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text("L1", maxLines = 1) }
                    FilledTonalButton(
                        onClick = { viewModel.sendVpadWithPreview("R1") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text("R1", maxLines = 1) }
                    FilledTonalButton(
                        onClick = { viewModel.sendVpadWithPreview("R2") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text("R2", maxLines = 1) }
                }

                // Direcional e Ações
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(MdSpacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            Text(AppLocale.tr("Direcional", "D-Pad"), style = MaterialTheme.typography.labelLarge)
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("up") },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = AppLocale.tr("Cima", "Up"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                FilledTonalButton(
                                    onClick = { viewModel.sendVpadWithPreview("left") },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = AppLocale.tr("Esquerda", "Left"))
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.sendVpadWithPreview("right") },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = AppLocale.tr("Direita", "Right"))
                                }
                            }
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("down") },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = AppLocale.tr("Baixo", "Down"))
                            }
                        }
}

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(MdSpacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            Text(AppLocale.tr("Ações", "Actions"), style = MaterialTheme.typography.labelLarge)
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("triangle") },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Triângulo", "Triangle"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), modifier = Modifier.fillMaxWidth()) {
                                FilledTonalButton(
                                    onClick = { viewModel.sendVpadWithPreview("square") },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Quad.", "Square"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                FilledTonalButton(
                                    onClick = { viewModel.sendVpadWithPreview("circle") },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) { Text(AppLocale.tr("Círc.", "Circle"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            Button(
                                onClick = { viewModel.sendVpadWithPreview("cross") },
                                shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Cruz (X)", "Cross (X)"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }

                // Analógicos Esquerdo e Direito
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    AnalogStickCard(
                        title = AppLocale.tr("Analógico L", "Analog L"),
                        stickPrefix = "analogL",
                        clickCommand = "L3",
                        onSend = viewModel::sendVpadWithPreview,
                        modifier = Modifier.weight(1f),
                    )
                    AnalogStickCard(
                        title = AppLocale.tr("Analógico R", "Analog R"),
                        stickPrefix = "analogR",
                        clickCommand = "R3",
                        onSend = viewModel::sendVpadWithPreview,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.sendVpadWithPreview("select") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("SELECT", "SELECT"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Button(
                        onClick = { viewModel.sendVpadWithPreview("psbtn") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(AppLocale.tr("Início", "Home"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { viewModel.sendVpadWithPreview("start") },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                    ) { Text(AppLocale.tr("START", "START"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }

                // Navegação rápida de sistema (Aceitar/Cancelar/L3/R3)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Text(AppLocale.tr("Navegação e confirmação", "Navigation & confirm"), style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("enter") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Aceitar", "Accept"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            OutlinedButton(
                                onClick = { viewModel.sendVpadWithPreview("cancel") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Cancelar", "Cancel"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("L3") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("L3", "L3"), maxLines = 1) }
                            FilledTonalButton(
                                onClick = { viewModel.sendVpadWithPreview("R3") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("R3", "R3"), maxLines = 1) }
                        }
                        OutlinedButton(
                            onClick = { viewModel.swapEnterButton("swap") },
                            enabled = !uiState.isBusy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MdSpacing.xs))
                            Text(AppLocale.tr("Alternar botão Confirmar (X/O)", "Swap Confirm button (X/O)"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Combos rápidos
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Text(AppLocale.tr("Combos rápidos", "Quick combos"), style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.sendCombo("L3+R3") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("FPS (L3+R3)", "FPS (L3+R3)"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            FilledTonalButton(
                                onClick = { viewModel.sendCombo("select+L3") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Atualizar XML", "Refresh XML"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.sendCombo("select+circle") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Desmontar (SEL+O)", "Unmount (SEL+O)"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            FilledTonalButton(
                                onClick = { viewModel.sendCombo("select+start") },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                            ) { Text(AppLocale.tr("Temps na TV", "Temps on TV"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        OutlinedButton(
                            onClick = { viewModel.sendVpadWithPreview("off") },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                        ) { Text(AppLocale.tr("Desconectar VPAD", "Disconnect VPAD"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

private data class SavedScreenshotInfo(
    val fileName: String,
    val folderLabel: String,
)

private fun writeBmpToTree(
    context: Context,
    treeUri: Uri,
    bmpBytes: ByteArray,
): Result<SavedScreenshotInfo> {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val fileName = "wMANdroid_xmb_$stamp.bmp"
    var createdDocUri: Uri? = null
    return try {
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val folderLabel = resolveTreeFolderDisplayName(context, parentDocUri, parentDocId)
        val docUri = DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            "image/bmp",
            fileName,
        ) ?: throw IOException(
            AppLocale.tr(
                "Não foi possível criar o arquivo na pasta escolhida.",
                "Could not create the file in the selected folder.",
            ),
        )
        createdDocUri = docUri
        val output = context.contentResolver.openOutputStream(docUri)
            ?: throw IOException(
                AppLocale.tr(
                    "Não foi possível abrir o arquivo para gravação.",
                    "Could not open the file for writing.",
                ),
            )
        output.use { stream ->
            stream.write(bmpBytes)
            stream.flush()
        }
        Result.success(SavedScreenshotInfo(fileName = fileName, folderLabel = folderLabel))
    } catch (c: CancellationException) {
        createdDocUri?.let { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it) } }
        throw c
    } catch (e: Exception) {
        createdDocUri?.let { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it) } }
        Result.failure(e)
    }
}

private fun resolveTreeFolderDisplayName(
    context: Context,
    parentDocUri: Uri,
    parentDocId: String,
): String {
    runCatching {
        context.contentResolver.query(
            parentDocUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)?.trim()
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return parentDocId.substringAfter(':', parentDocId)
        .substringAfterLast('/')
        .ifBlank { AppLocale.tr("pasta selecionada", "selected folder") }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnalogStickCard(
    title: String,
    stickPrefix: String,
    clickCommand: String,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(MdSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            FilledTonalButton(
                onClick = { onSend("${stickPrefix}_up") },
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = AppLocale.tr("$title cima", "$title up"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                FilledTonalButton(
                    onClick = { onSend("${stickPrefix}_left") },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = AppLocale.tr("$title esquerda", "$title left"))
                }
                FilledTonalButton(
                    onClick = { onSend("${stickPrefix}_right") },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = AppLocale.tr("$title direita", "$title right"))
                }
            }
            FilledTonalButton(
                onClick = { onSend("${stickPrefix}_down") },
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(MdSpacing.minTouchTarget),
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = AppLocale.tr("$title baixo", "$title down"))
            }
            OutlinedButton(
                onClick = { onSend(clickCommand) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
            ) {
                Text(clickCommand)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NetworkContentScreen(
    viewModel: FunctionsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    LaunchedEffect(uiState.activeProfile?.connectionKey(), uiState.isOnline) {
        if (uiState.isOnline) {
            viewModel.loadNetworkSources()
            viewModel.loadNetworkServices()
            viewModel.loadConsoleNetworkEnabled()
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
                title = { Text(AppLocale.tr("Conteúdo na rede", "Network content")) },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.loadNetworkSources()
                            viewModel.loadNetworkServices()
                            viewModel.loadConsoleNetworkEnabled()
                        },
                        enabled = uiState.isOnline,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar", "Refresh"))
                    }
                },
            )
        },
    ) { innerPadding ->
        val netKey = when {
            uiState.isLoadingNetwork -> "loading"
            uiState.networkSources.isEmpty() -> "empty"
            else -> "list"
        }
        AnimatedContent(
            targetState = netKey,
            transitionSpec = {
                fadeIn(tween(if (reducedMotion) 60 else 200)) togetherWith
                    fadeOut(tween(if (reducedMotion) 60 else 140))
            },
            label = "networkContentState",
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) { stateKey ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                    contentPadding = PaddingValues(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    val conn = uiState.connectionState
                    if (conn is ConnectionState.Offline) {
                        item(key = "net_offline") {
                            OfflineBanner(
                                reason = conn.reason,
                                onRetry = {
                                    viewModel.loadNetworkSources()
                                    viewModel.loadNetworkServices()
                                    viewModel.loadConsoleNetworkEnabled()
                                },
                            )
                        }
                    }

                    when (stateKey) {
                        "loading" -> {
                            item(key = "net_loading") {
                                Box(modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg), contentAlignment = Alignment.Center) {
                                    WmandroidLogoLoadingIndicator()
                                }
                            }
                        }
                        "empty" -> {
                            item(key = "net_empty") {
                                Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                    Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                        Text(AppLocale.tr("Nenhuma fonte de rede detectada", "No network sources detected"), style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = AppLocale.tr(
                                                "Configure e habilite /net0../net4 na aba webMAN (seção Escanear jogos e vídeos em LAN) com seu servidor de rede ativo.",
                                                "Configure and enable /net0../net4 in webMAN tab (Scan games and videos on LAN section) with your network server active."
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            items(uiState.networkSources, key = { it.path }) { root ->
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    modifier = itemMod,
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        leadingContent = { Icon(Icons.Rounded.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                        headlineContent = { Text(root.label) },
                                        supportingContent = { Text(root.path) },
                                        trailingContent = {
                                            FilledTonalButton(
                                                onClick = { viewModel.mountNetworkSource(root.path) },
                                                enabled = uiState.isOnline && !uiState.isBusy,
                                                shapes = ButtonDefaults.shapes(),
                                                modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                            ) {
                                                Text(AppLocale.tr("Montar raiz", "Mount root"))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item(key = "net_services_inline_card") {
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = itemMod,
                        ) {
                            Column(
                                modifier = Modifier.padding(MdSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(AppLocale.tr("Serviços de rede", "Network services"), style = MaterialTheme.typography.titleMedium)
                                        uiState.consoleNetworkEnabled?.let { netOn ->
                                            Surface(
                                                shape = CircleShape,
                                                color = if (netOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                            ) {
                                                Text(
                                                    text = if (netOn)
                                                        AppLocale.tr("Rede do console ativa", "Console network active")
                                                    else
                                                        AppLocale.tr("Rede do console desativada", "Console network disabled"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (netOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = MdSpacing.sm, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.loadNetworkServices()
                                            viewModel.loadConsoleNetworkEnabled()
                                        },
                                        enabled = uiState.isOnline,
                                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Atualizar serviços", "Refresh services"))
                                    }
                                }
                                uiState.networkServicesError?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.controlAllNetworkServices("start") },
                                        enabled = uiState.isOnline && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) { Text(AppLocale.tr("Iniciar todos", "Start all")) }
                                    OutlinedButton(
                                        onClick = { viewModel.controlAllNetworkServices("stop") },
                                        enabled = uiState.isOnline && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) { Text(AppLocale.tr("Parar todos", "Stop all")) }
                                    FilledTonalButton(
                                        onClick = { viewModel.controlAllNetworkServices("restart") },
                                        enabled = uiState.isOnline && !uiState.isBusy,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                    ) { Text(AppLocale.tr("Reiniciar todos", "Restart all")) }
                                }
                                when {
                                    uiState.isLoadingNetworkServices && uiState.networkServices.isEmpty() -> LoadingIndicator()
                                    uiState.networkServices.isEmpty() -> {
                                        Text(
                                            text = AppLocale.tr("Nenhum status individual retornado.", "No individual status returned."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    else -> {
                                        uiState.networkServices.forEach { srv ->
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.xs),
                                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(srv.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                                OutlinedButton(
                                                    onClick = { viewModel.resetNetworkService(srv.serviceId) },
                                                    enabled = uiState.isOnline && !uiState.isBusy,
                                                    shapes = ButtonDefaults.shapes(),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                                ) {
                                                    Text(AppLocale.tr("Reiniciar", "Restart"), maxLines = 1)
                                                }
                                                Switch(
                                                    checked = srv.enabled,
                                                    enabled = uiState.isOnline && !uiState.isBusy,
                                                    onCheckedChange = { next -> viewModel.toggleNetworkService(srv.serviceId, next) },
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
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdatesCatalogScreen(
    viewModel: FunctionsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current

    val profileKey = uiState.activeProfile?.connectionKey()
    val folderStack = remember(profileKey) { mutableStateListOf<CatalogNode>() }
    var pendingPackageConfirm by remember(profileKey) { mutableStateOf<CatalogNode?>(null) }

    LaunchedEffect(profileKey, uiState.isOnline) {
        folderStack.clear()
        if (uiState.isOnline) {
            viewModel.loadUpdatesCatalogIfNeeded()
        }
    }
    LaunchedEffect(uiState.catalogRoots) {
        if (uiState.catalogRoots.isEmpty()) {
            folderStack.clear()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }

    val handleBack: () -> Unit = {
        if (folderStack.isNotEmpty()) {
            folderStack.removeAt(folderStack.lastIndex)
        } else {
            onNavigateBack()
        }
    }
    BackHandler { handleBack() }

    val currentNodes = folderStack.lastOrNull()?.children ?: uiState.catalogRoots
    val visibleNodes = remember(currentNodes, uiState.pkgAvailability) {
        currentNodes.filterNot { node ->
            node.type == CatalogNodeType.PACKAGE &&
                uiState.pkgAvailability[node.id] == PackageAvailability.REMOVED
        }
    }
    val hiddenRemovedCount = currentNodes.size - visibleNodes.size

    LaunchedEffect(currentNodes, profileKey) {
        if (uiState.isOnline && currentNodes.isNotEmpty()) {
            viewModel.verifyVisibleCatalogPackages(currentNodes)
        }
    }

    val screenTitle = folderStack.lastOrNull()?.title ?: AppLocale.tr("Atualizações do webMAN MOD", "webMAN MOD updates")
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = handleBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(screenTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    IconButton(
                        onClick = { viewModel.loadUpdatesCatalogIfNeeded(force = true) },
                        enabled = !uiState.isLoadingCatalog,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = AppLocale.tr("Recarregar catálogo", "Reload catalog"))
                    }
                },
            )
        },
    ) { innerPadding ->
        val catalogKey = Triple(
            folderStack.size,
            uiState.isLoadingCatalog,
            uiState.catalogError != null,
        )
        AnimatedContent(
            targetState = catalogKey,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                } else if (targetState.first > initialState.first) {
                    (slideInHorizontally(tween(260, easing = WebmanMotion.EmphasizedDecelerate)) { it / 6 } +
                        fadeIn(tween(200, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                        (slideOutHorizontally(tween(180, easing = WebmanMotion.EmphasizedAccelerate)) { -it / 10 } +
                            fadeOut(tween(140, easing = WebmanMotion.EmphasizedAccelerate)))
                } else if (targetState.first < initialState.first) {
                    (slideInHorizontally(tween(260, easing = WebmanMotion.EmphasizedDecelerate)) { -it / 10 } +
                        fadeIn(tween(200, easing = WebmanMotion.EmphasizedDecelerate))) togetherWith
                        (slideOutHorizontally(tween(180, easing = WebmanMotion.EmphasizedAccelerate)) { it / 6 } +
                            fadeOut(tween(140, easing = WebmanMotion.EmphasizedAccelerate)))
                } else {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                }
            },
            label = "catalogStateTransition",
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) { (_, isLoading, hasError) ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                    contentPadding = PaddingValues(MdSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    when {
                        isLoading -> {
                            item(key = "cat_loading") {
                                Box(modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                        WmandroidLogoLoadingIndicator()
                                        Text(AppLocale.tr("Consultando catálogo wm_apps.xml no console...", "Querying wm_apps.xml catalog on console..."), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        hasError -> {
                            item(key = "cat_err") {
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ),
                                ) {
                                    Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                        Text(AppLocale.tr("Não foi possível consultar o catálogo", "Could not query catalog"), style = MaterialTheme.typography.titleMedium)
                                        Text(uiState.catalogError.orEmpty(), style = MaterialTheme.typography.bodySmall)
                                        Button(
                                            onClick = { viewModel.loadUpdatesCatalogIfNeeded(force = true) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.onErrorContainer,
                                                contentColor = MaterialTheme.colorScheme.errorContainer,
                                            ),
                                            shapes = ButtonDefaults.shapes(),
                                            modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                                        ) {
                                            Text(AppLocale.tr("Tentar novamente", "Try again"))
                                        }
                                    }
                                }
                            }
                        }

                        visibleNodes.isEmpty() -> {
                            item(key = "cat_empty") {
                                Text(
                                    text = AppLocale.tr("Nenhum item disponível nesta pasta do catálogo.", "No items available in this catalog folder."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        else -> {
                            items(visibleNodes, key = { it.id }) { node ->
                                val availability = uiState.pkgAvailability[node.id] ?: PackageAvailability.UNKNOWN
                                val interactionSource = remember { MutableInteractionSource() }
                                val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    modifier = itemMod
                                        .fillMaxWidth()
                                        .expressivePressScale(interactionSource)
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = LocalIndication.current,
                                        ) {
                                            when (node.type) {
                                                CatalogNodeType.FOLDER -> folderStack.add(node)
                                                CatalogNodeType.PACKAGE -> {
                                                    viewModel.verifyCatalogPackage(node)
                                                    pendingPackageConfirm = node
                                                }
                                                CatalogNodeType.LINK -> {
                                                    val link = node.linkUrl ?: return@clickable
                                                    if (link.startsWith("http://") || link.startsWith("https://")) {
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        leadingContent = {
                                            val ic = when (node.type) {
                                                CatalogNodeType.FOLDER -> Icons.Rounded.Folder
                                                CatalogNodeType.PACKAGE -> Icons.Rounded.InstallMobile
                                                CatalogNodeType.LINK -> Icons.AutoMirrored.Rounded.OpenInNew
                                            }
                                            Icon(ic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        headlineContent = { Text(node.title, style = MaterialTheme.typography.titleSmall) },
                                        supportingContent = {
                                            val details = buildList {
                                                node.version?.let { add(AppLocale.tr("Versão $it", "Version $it")) }
                                                node.sizeText?.let { add(it) }
                                                if (node.info.isNotBlank()) add(node.info)
                                                if (availability == PackageAvailability.REMOVED) add(AppLocale.tr("Indisponível na origem", "Unavailable at source"))
                                            }.joinToString(" • ")
                                            if (details.isNotBlank()) {
                                                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        trailingContent = {
                                            when {
                                                node.type == CatalogNodeType.FOLDER ->
                                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                                availability == PackageAvailability.CHECKING ->
                                                    LoadingIndicator(modifier = Modifier.size(20.dp))
                                                else -> Unit
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (!isLoading && !hasError && hiddenRemovedCount > 0) {
                        item(key = "cat_hidden_removed") {
                            val noteText = if (hiddenRemovedCount == 1) {
                                AppLocale.tr(
                                    "1 item indisponível no servidor foi ocultado.",
                                    "1 unavailable item on the server was hidden.",
                                )
                            } else {
                                AppLocale.tr(
                                    "$hiddenRemovedCount itens indisponíveis no servidor foram ocultados.",
                                    "$hiddenRemovedCount unavailable items on the server were hidden.",
                                )
                            }
                            Text(
                                text = noteText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = MdSpacing.xs, vertical = MdSpacing.xs),
                            )
                        }
                    }
                }
            }
        }
    }

    pendingPackageConfirm?.let { pkg ->
        val availability = uiState.pkgAvailability[pkg.id] ?: PackageAvailability.UNKNOWN
        val isRemoved = availability == PackageAvailability.REMOVED
        val isCheckFailed = availability == PackageAvailability.CHECK_FAILED
        val isChecking = availability == PackageAvailability.CHECKING

        WebmanExpressiveDialog(
            title = pkg.title,
            message = buildString {
                if (pkg.info.isNotBlank()) {
                    append(pkg.info)
                    append("\n\n")
                }
                append(
                    when (availability) {
                        PackageAvailability.CHECKING -> AppLocale.tr("Verificando disponibilidade do pacote na origem...", "Checking package availability at source...")
                        PackageAvailability.AVAILABLE -> AppLocale.tr("Pacote disponível para download e instalação pelo console.", "Package available for download and installation by console.")
                        PackageAvailability.REMOVED -> AppLocale.tr("Este pacote foi removido ou não foi encontrado na origem (HTTP 404/410).", "This package was removed or not found at source (HTTP 404/410).")
                        PackageAvailability.CHECK_FAILED -> AppLocale.tr("Falha temporária ao consultar a origem. Tente verificar novamente.", "Temporary failure querying source. Try checking again.")
                        PackageAvailability.UNKNOWN -> AppLocale.tr("Confirme para enviar a instalação ao console.", "Confirm to send installation to console.")
                    },
                )
            },
            confirmLabel = if (isCheckFailed) AppLocale.tr("Tentar novamente", "Try again") else AppLocale.tr("Instalar", "Install"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            confirmEnabled = isCheckFailed || (!isRemoved && !isChecking && !uiState.isBusy),
            onConfirm = {
                if (isCheckFailed) {
                    viewModel.verifyCatalogPackage(pkg)
                } else {
                    pendingPackageConfirm = null
                    viewModel.installCatalogPackage(pkg)
                }
            },
            onDismiss = { pendingPackageConfirm = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WebmanHelpScreen(onNavigateBack: () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(AppLocale.tr("Ajuda do webMAN MOD", "webMAN MOD help")) },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                val topics = listOf(
                    AppLocale.tr("Edição Full vs Lite", "Full vs Lite edition") to AppLocale.tr(
                        "A edição Full inclui VPAD, Gerenciador de Arquivos completo, conteúdo de rede LAN, PS3MAPI completo, Redirecionar USB000 e Game Data externo. Na edição Lite, recursos indisponíveis ficam desativados com aviso.",
                        "Full edition includes VPAD, complete File Manager, LAN network content, full PS3MAPI, USB000 Redirect and external Game Data. In Lite edition, unavailable features are disabled with notice."
                    ),
                    AppLocale.tr("Modo Admin e senha", "Admin mode & password") to AppLocale.tr(
                        "Comandos de gravação, pacotes, arquivos e PS3MAPI exigem o modo Admin ativo. O wMANdroid só envia a senha cadastrada quando o console responde ADMIN Disabled, protegendo o limite de 3 tentativas do webMAN MOD.",
                        "Write commands, packages, files and PS3MAPI require active Admin mode. wMANdroid only sends stored password when console responds ADMIN Disabled, protecting webMAN MOD's 3-attempt limit."
                    ),
                    AppLocale.tr("Menu principal (XMB)", "Main menu (XMB)") to AppLocale.tr(
                        "Operações como instalar .pkg, abrir menu VSH, compactar ZIP ou aplicar certos bloqueios exigem que o console esteja fora de jogos, no menu principal (XMB).",
                        "Operations like installing .pkg, opening VSH menu, compressing ZIP or applying certain blocks require console to be outside games, on main menu (XMB)."
                    ),
                    AppLocale.tr("Envio de arquivos (FTP)", "File transfer (FTP)") to AppLocale.tr(
                        "O explorador de Arquivos envia arquivos via servidor FTP interno do webMAN MOD na porta 21, com no máximo uma transferência ativa por vez.",
                        "File Explorer sends files via webMAN MOD's internal FTP server on port 21, with at most one active transfer at a time."
                    ),
                    AppLocale.tr("Ajuda hospedada no console", "Console-hosted help") to AppLocale.tr(
                        "Quando a página de ajuda do webMAN MOD está instalada no console, a opção Ajuda do webMAN MOD verifica a disponibilidade e a abre no navegador do celular.",
                        "When the webMAN MOD help page is installed on the console, the webMAN MOD Help option verifies availability and opens it in your phone's browser.",
                    ),
                )
                items(topics, key = { it.first }) { (heading, body) ->
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = itemMod.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                            Text(heading, style = MaterialTheme.typography.titleMedium)
                            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
