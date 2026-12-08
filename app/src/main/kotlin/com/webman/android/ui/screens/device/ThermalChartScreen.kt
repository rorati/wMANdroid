package com.webman.android.ui.screens.device

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.ConnectionState
import com.webman.android.model.ThermalChartPoint
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WmandroidLogoLoadingIndicator
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThermalChartScreen(
    viewModel: DeviceViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val isOnline = uiState.connectionState is ConnectionState.Online
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()

    LaunchedEffect(uiState.activeProfile?.connectionKey(), isOnline) {
        if (isOnline) {
            viewModel.loadThermalChart()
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
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = AppLocale.tr("Voltar", "Back"),
                        )
                    }
                },
                title = { Text(AppLocale.tr("Gráfico térmico", "Thermal chart")) },
                actions = {
                    IconButton(
                        onClick = viewModel::loadThermalChart,
                        enabled = isOnline && !uiState.isLoadingThermalChart,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        if (uiState.isLoadingThermalChart) {
                            LoadingIndicator(modifier = Modifier.size(22.dp))
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = AppLocale.tr("Atualizar histórico", "Refresh history"),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            val points = uiState.thermalChartPoints
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                item(key = "chart_canvas") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    AppLocale.tr("Evolução CPU / RSX / Ventoinha", "CPU / RSX / Fan trend"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            if (uiState.isLoadingThermalChart && points.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                                    WmandroidLogoLoadingIndicator()
                                }
                            } else if (points.isEmpty()) {
                                Text(
                                    text = AppLocale.tr(
                                        "Nenhum registro térmico salvo no console ainda. Ative a opção \"CPU/RSX/FAN Chart\" na aba webMAN (Controle dinâmico de fan) e aguarde algumas leituras.",
                                        "No thermal records saved on the console yet. Enable \"CPU/RSX/FAN Chart\" in the webMAN tab (Dynamic fan control) and wait for a few readings.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                ThermalLineCanvas(points = points)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                                ) {
                                    LegendChip("CPU", MaterialTheme.colorScheme.primary)
                                    LegendChip("RSX", MaterialTheme.colorScheme.error)
                                    LegendChip(AppLocale.tr("Fan %", "Fan %"), MaterialTheme.colorScheme.tertiary)
                                }
                            }
                        }
                    }
                }

                if (points.isNotEmpty()) {
                    val recentReversed = points.takeLast(20).reversed()
                    item(key = "chart_table_header") {
                        Text(
                            text = AppLocale.tr(
                                "Últimos ${recentReversed.size} registros",
                                "Last ${recentReversed.size} readings",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    itemsIndexed(
                        items = recentReversed,
                        key = { idx, p -> "${idx}_${p.timestampLabel}_${p.cpuTempC}_${p.rsxTempC}" },
                    ) { _, p ->
                        val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                        Card(
                            shape = MaterialTheme.shapes.small,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = itemMod,
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text("CPU ${p.cpuTempC}°C  •  RSX ${p.rsxTempC}°C") },
                                supportingContent = {
                                    Text(AppLocale.tr("Horário: ${p.timestampLabel}", "Time: ${p.timestampLabel}"))
                                },
                                trailingContent = {
                                    Text("Fan ${p.fanPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ThermalLineCanvas(points: List<ThermalChartPoint>) {
    val cpuColor = MaterialTheme.colorScheme.primary
    val rsxColor = MaterialTheme.colorScheme.error
    val fanColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val visible = points.takeLast(48)
    val latest = visible.lastOrNull()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(end = MdSpacing.xs),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("95°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("60°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("20°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .semantics {
                    contentDescription = if (latest != null) {
                        AppLocale.tr(
                            "Gráfico térmico com ${visible.size} registros. Última leitura: CPU ${latest.cpuTempC}°C, RSX ${latest.rsxTempC}°C, ventoinha ${latest.fanPercent}%.",
                            "Thermal chart with ${visible.size} readings. Latest: CPU ${latest.cpuTempC}°C, RSX ${latest.rsxTempC}°C, fan ${latest.fanPercent}%.",
                        )
                    } else {
                        AppLocale.tr("Gráfico térmico vazio", "Empty thermal chart")
                    }
                },
        ) {
            val minY = 20f
            val maxY = 95f
            val w = size.width
            val h = size.height

            for (step in listOf(40f, 60f, 80f)) {
                val y = h - ((step - minY) / (maxY - minY)) * h
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            if (visible.size == 1) {
                val p = visible.first()
                fun yFor(v: Int) = h - ((v.toFloat().coerceIn(minY, maxY) - minY) / (maxY - minY)) * h
                drawCircle(cpuColor, radius = 5.dp.toPx(), center = Offset(w / 2f, yFor(p.cpuTempC)))
                drawCircle(rsxColor, radius = 5.dp.toPx(), center = Offset(w / 2f, yFor(p.rsxTempC)))
                drawCircle(fanColor, radius = 5.dp.toPx(), center = Offset(w / 2f, yFor(p.fanPercent)))
                return@Canvas
            }

            fun buildPath(selector: (ThermalChartPoint) -> Int): Path {
                val path = Path()
                visible.forEachIndexed { idx, pt ->
                    val x = (idx.toFloat() / (visible.size - 1)) * w
                    val v = selector(pt).toFloat().coerceIn(minY, maxY)
                    val y = h - ((v - minY) / (maxY - minY)) * h
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                return path
            }

            val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(buildPath { it.fanPercent }, fanColor, style = stroke)
            drawPath(buildPath { it.cpuTempC }, cpuColor, style = stroke)
            drawPath(buildPath { it.rsxTempC }, rsxColor, style = stroke)
        }
    }
}
