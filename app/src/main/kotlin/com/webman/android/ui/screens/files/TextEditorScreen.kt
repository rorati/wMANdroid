package com.webman.android.ui.screens.files

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.data.network.WebmanEndpoints
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TextEditorScreen(
    viewModel: FilesViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val editorPath = uiState.editorPath.orEmpty()
    val hasChanges = uiState.editorHasChanges

    val attemptBack: () -> Unit = {
        if (hasChanges && !uiState.isSavingEditor) {
            showDiscardConfirm = true
        } else {
            viewModel.closeTextEditor()
            onNavigateBack()
        }
    }

    BackHandler(enabled = hasChanges && !uiState.isSavingEditor, onBack = attemptBack)

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { snackbarHostState.showSnackbar(it) }
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.closeTextEditor() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = attemptBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = AppLocale.tr("Voltar", "Back"),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = editorPath.substringAfterLast('/').ifBlank {
                                AppLocale.tr("Editor de texto", "Text editor")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (editorPath.isNotBlank()) {
                            Text(
                                text = editorPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    Button(
                        onClick = viewModel::saveTextEditor,
                        enabled = uiState.isOnline &&
                            !uiState.isLoadingEditor &&
                            !uiState.isSavingEditor &&
                            uiState.editorLoadError == null &&
                            editorPath.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = MdSpacing.sm).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" " + AppLocale.tr("Salvar", "Save"))
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(), contentAlignment = Alignment.TopCenter) {
            when {
                uiState.isLoadingEditor -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WmandroidLogoLoadingIndicator()
                    }
                }
                uiState.editorLoadError != null -> {
                    Box(
                        modifier = Modifier
                            .widthIn(max = MdSpacing.maxContentWidth)
                            .fillMaxSize()
                            .padding(MdSpacing.md),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(MdSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            ) {
                                Text(
                                    AppLocale.tr("Não foi possível carregar o arquivo", "Could not load file"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(uiState.editorLoadError.orEmpty(), style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = { if (editorPath.isNotBlank()) viewModel.openTextFile(editorPath) },
                                    enabled = uiState.isOnline && editorPath.isNotBlank(),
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
                else -> {
                    val urlBytes = remember(editorPath, uiState.editorContent) {
                        WebmanEndpoints.editSave(editorPath, uiState.editorContent).toByteArray(Charsets.UTF_8).size
                    }
                    val contentBytes = remember(uiState.editorContent) {
                        uiState.editorContent.toByteArray(Charsets.UTF_8).size
                    }
                    val viaFtp = urlBytes > WebmanEndpoints.MAX_EDIT_URL_BYTES
                    Column(
                        modifier = Modifier
                            .widthIn(max = MdSpacing.maxContentWidth)
                            .fillMaxSize()
                            .padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (viaFtp) {
                                        AppLocale.tr("Salvamento automático via FTP", "Auto-save via FTP")
                                    } else {
                                        AppLocale.tr(
                                            "Salvamento rápido por HTTP ($urlBytes/${WebmanEndpoints.MAX_EDIT_URL_BYTES} B)",
                                            "Quick save via HTTP ($urlBytes/${WebmanEndpoints.MAX_EDIT_URL_BYTES} B)",
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "$contentBytes B",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.editorContent,
                            onValueChange = viewModel::onEditorContentChange,
                            enabled = !uiState.isSavingEditor,
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Descartar alterações?", "Discard changes?"),
            message = AppLocale.tr(
                "Há modificações não salvas neste arquivo. Se você sair agora, as mudanças serão perdidas.",
                "There are unsaved changes in this file. If you leave now, your changes will be lost.",
            ),
            confirmLabel = AppLocale.tr("Descartar", "Discard"),
            dismissLabel = AppLocale.tr("Continuar editando", "Keep editing"),
            isDestructive = true,
            onConfirm = {
                showDiscardConfirm = false
                viewModel.closeTextEditor()
                onNavigateBack()
            },
            onDismiss = { showDiscardConfirm = false },
        )
    }
}
