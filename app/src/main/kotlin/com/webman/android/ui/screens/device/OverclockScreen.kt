package com.webman.android.ui.screens.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.ConnectionState
import com.webman.android.model.connectionKey
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.components.WebmanExpressiveDialog
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing
import kotlin.math.roundToInt

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun OverclockScreen(
    viewModel: DeviceViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current

    val isOnline = uiState.connectionState is ConnectionState.Online
    val clocks = uiState.rsxClockState

    val profileKey = uiState.activeProfile?.connectionKey()
    var selectedCore by remember(profileKey, clocks?.coreMhz) {
        mutableIntStateOf((clocks?.coreMhz?.takeIf { it in 300..1200 } ?: 500))
    }
    var selectedVram by remember(profileKey, clocks?.vramMhz) {
        mutableIntStateOf((clocks?.vramMhz?.takeIf { it in 300..1200 } ?: 650))
    }
    var selectedVram2 by remember(profileKey, clocks?.vram2Mhz) {
        mutableIntStateOf((clocks?.vram2Mhz?.takeIf { it in 300..1200 } ?: selectedVram))
    }
    var pendingApply by remember { mutableStateOf(false) }

    LaunchedEffect(profileKey, isOnline) {
        pendingApply = false
        if (isOnline) {
            viewModel.loadRsxClocks()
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
                title = { Text(AppLocale.tr("Overclock RSX", "RSX Overclock")) },
                actions = {
                    IconButton(
                        onClick = viewModel::loadRsxClocks,
                        enabled = isOnline && !uiState.isLoadingClocks,
                        modifier = Modifier.size(MdSpacing.minTouchTarget),
                    ) {
                        if (uiState.isLoadingClocks) {
                            LoadingIndicator(modifier = Modifier.size(22.dp))
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = AppLocale.tr("Atualizar frequências", "Refresh frequencies"),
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
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                item(key = "oc_warning") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(MdSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null)
                            Text(
                                text = AppLocale.tr(
                                    "Atenção: aumentar as frequências do RSX eleva o consumo térmico e pode causar artefatos gráficos ou travamentos se o hardware não suportar o ajuste. As frequências retornam ao padrão ao reiniciar (ou mantenha apenas perfis seguros).",
                                    "Warning: increasing RSX frequencies raises thermal output and may cause graphical artifacts or freezes if the hardware cannot sustain the setting. Clocks revert to default on reboot (or keep only safe profiles).",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                item(key = "oc_current") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    AppLocale.tr("Leitura atual de clock", "Current clock reading"),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            when {
                                !isOnline -> Text(
                                    AppLocale.tr(
                                        "Conecte ao console para consultar os clocks atuais.",
                                        "Connect to the console to query current clocks.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                uiState.isLoadingClocks && clocks == null -> LoadingIndicator(modifier = Modifier.size(24.dp))
                                clocks == null || !clocks.supported -> Text(
                                    text = AppLocale.tr(
                                        "Ajuste de clock RSX indisponível neste console ou compilação (comum em HEN ou quando syscalls do kernel estão desabilitadas).",
                                        "RSX clock adjustment is unavailable on this console or build (common on HEN or when kernel syscalls are disabled).",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                else -> Text(
                                    text = "GPU Core: ${clocks.coreMhz} MHz  •  VRAM: ${clocks.vramMhz}/${clocks.vram2Mhz} MHz",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                val canEdit = isOnline && clocks?.supported == true && !uiState.isRunningAction
                item(key = "oc_controls") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(MdSpacing.md), verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                            Text(
                                AppLocale.tr("Predefinições rápidas", "Quick presets"),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs), verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                listOf(
                                    Triple(AppLocale.tr("Padrão (500/650)", "Default (500/650)"), 500, 650),
                                    Triple(AppLocale.tr("Leve (550/700)", "Light (550/700)"), 550, 700),
                                    Triple(AppLocale.tr("Equilibrado (600/750)", "Balanced (600/750)"), 600, 750),
                                    Triple(AppLocale.tr("Alto (650/800)", "High (650/800)"), 650, 800),
                                ).forEach { (label, c, v) ->
                                    FilterChip(
                                        selected = selectedCore == c && selectedVram == v && selectedVram2 == v,
                                        enabled = canEdit,
                                        onClick = {
                                            selectedCore = c
                                            selectedVram = v
                                            selectedVram2 = v
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }

                            Column {
                                Text("GPU Core: $selectedCore MHz", style = MaterialTheme.typography.labelLarge)
                                Slider(
                                    value = selectedCore.toFloat(),
                                    onValueChange = { raw ->
                                        selectedCore = ((raw / 50f).roundToInt() * 50).coerceIn(300, 1000)
                                    },
                                    valueRange = 300f..1000f,
                                    steps = 13,
                                    enabled = canEdit,
                                )
                            }

                            Column {
                                Text(
                                    AppLocale.tr("VRAM Principal: $selectedVram MHz", "Primary VRAM: $selectedVram MHz"),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Slider(
                                    value = selectedVram.toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 25f).roundToInt() * 25).coerceIn(300, 1000)
                                        selectedVram = snapped
                                        selectedVram2 = snapped
                                    },
                                    valueRange = 300f..1000f,
                                    steps = 27,
                                    enabled = canEdit,
                                )
                            }

                            Column {
                                Text(
                                    AppLocale.tr("VRAM Secundária: $selectedVram2 MHz", "Secondary VRAM: $selectedVram2 MHz"),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Slider(
                                    value = selectedVram2.toFloat(),
                                    onValueChange = { raw ->
                                        selectedVram2 = ((raw / 25f).roundToInt() * 25).coerceIn(300, 1000)
                                    },
                                    valueRange = 300f..1000f,
                                    steps = 27,
                                    enabled = canEdit,
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                                OutlinedButton(
                                    onClick = {
                                        selectedCore = 500
                                        selectedVram = 650
                                        selectedVram2 = 650
                                        pendingApply = true
                                    },
                                    enabled = canEdit,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Text(AppLocale.tr("Padrão", "Default"))
                                }
                                Button(
                                    onClick = { pendingApply = true },
                                    enabled = canEdit,
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f).heightIn(min = MdSpacing.minTouchTarget),
                                ) {
                                    Text(AppLocale.tr("Aplicar frequências", "Apply frequencies"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingApply) {
        WebmanExpressiveDialog(
            title = AppLocale.tr("Aplicar frequências do RSX?", "Apply RSX frequencies?"),
            message = AppLocale.tr(
                "Novo ajuste:\n• GPU Core: $selectedCore MHz\n• VRAM: $selectedVram / $selectedVram2 MHz\n\nO webMAN MOD aplicará os passos de frequência gradualmente (~125ms por etapa). Certifique-se de que a ventilação esteja adequada.",
                "New setting:\n• GPU Core: $selectedCore MHz\n• VRAM: $selectedVram / $selectedVram2 MHz\n\nwebMAN MOD will apply frequency steps gradually (~125ms per step). Make sure cooling is adequate.",
            ),
            confirmLabel = AppLocale.tr("Aplicar", "Apply"),
            dismissLabel = AppLocale.tr("Cancelar", "Cancel"),
            icon = Icons.Rounded.Speed,
            onConfirm = {
                pendingApply = false
                viewModel.applyRsxClocks(selectedCore, selectedVram, selectedVram2)
            },
            onDismiss = { pendingApply = false },
        )
    }
}
