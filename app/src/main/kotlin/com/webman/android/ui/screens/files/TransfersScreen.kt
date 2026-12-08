package com.webman.android.ui.screens.files

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.SystemMetrics
import com.webman.android.model.TransferDirection
import com.webman.android.model.TransferRecord
import com.webman.android.model.TransferStatus
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatTransferTime(epochMs: Long): String {
    val pattern = AppLocale.tr("dd/MM HH:mm", "MM/dd HH:mm")
    return DateTimeFormatter.ofPattern(pattern, AppLocale.resolveLocale())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMs))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TransfersScreen(
    viewModel: FilesViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = AppLocale.tr("Voltar", "Back"),
                        )
                    }
                },
                title = { Text(AppLocale.tr("Transferências", "Transfers")) },
                actions = {
                    if (uiState.transfers.any { it.status != TransferStatus.IN_PROGRESS }) {
                        IconButton(onClick = viewModel::clearCompletedTransfers, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = AppLocale.tr("Limpar histórico concluído", "Clear completed history"),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                if (uiState.transfers.isEmpty()) {
                    item(key = "empty_transfers") {
                        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                Text(
                                    AppLocale.tr("Nenhuma transferência registrada", "No transfers recorded"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = AppLocale.tr(
                                        "Downloads de arquivos do console e envios via FTP aparecerão aqui com progresso e histórico.",
                                        "File downloads from the console and FTP uploads will appear here with progress and history.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.transfers, key = { it.id }) { record ->
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        TransferRecordCard(
                            record = record,
                            onCancel = { viewModel.cancelTransfer(record.id) },
                            onRetry = { viewModel.retryTransfer(record) },
                            modifier = itemMod,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TransferRecordCard(
    record: TransferRecord,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val timeLabel = formatTransferTime(record.updatedAtMs)
    val statusText = when (record.status) {
        TransferStatus.IN_PROGRESS -> if (record.direction == TransferDirection.DOWNLOAD) {
            AppLocale.tr("Baixando...", "Downloading...")
        } else {
            AppLocale.tr("Enviando...", "Uploading...")
        }
        TransferStatus.COMPLETED -> AppLocale.tr("Concluído", "Completed")
        TransferStatus.CANCELLED -> AppLocale.tr("Cancelado", "Cancelled")
        TransferStatus.FAILED -> AppLocale.tr("Falhou", "Failed")
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.animateContentSize(animationSpec = sizeSpec)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                Icon(
                    imageVector = if (record.direction == TransferDirection.DOWNLOAD) Icons.Rounded.Download else Icons.Rounded.Upload,
                    contentDescription = null,
                    tint = when (record.status) {
                        TransferStatus.FAILED -> MaterialTheme.colorScheme.error
                        TransferStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${record.consoleName} • $statusText • $timeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = record.remotePath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (record.status == TransferStatus.IN_PROGRESS) {
                if (record.totalBytes > 0) {
                    val rawProgress = (record.bytesTransferred.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
                    val animatedProgress by animateFloatAsState(
                        targetValue = rawProgress,
                        animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
                        label = "transferWavyProgress",
                    )
                    val effectiveProgress = if (reducedMotion) rawProgress else animatedProgress
                    LinearWavyProgressIndicator(
                        progress = { effectiveProgress },
                        amplitude = if (reducedMotion) { { 0f } } else WavyProgressIndicatorDefaults.indicatorAmplitude,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${SystemMetrics.formatStorageBytes(record.bytesTransferred)} / ${SystemMetrics.formatStorageBytes(record.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                OutlinedButton(
                    onClick = onCancel,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(MdSpacing.xs))
                    Text(AppLocale.tr("Cancelar", "Cancel"))
                }
            } else {
                record.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if ((record.status == TransferStatus.FAILED || record.status == TransferStatus.CANCELLED) && !record.localUri.isNullOrBlank()) {
                    FilledTonalButton(
                        onClick = onRetry,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(MdSpacing.xs))
                        Text(AppLocale.tr("Tentar novamente", "Retry"))
                    }
                }
            }
        }
    }
}
