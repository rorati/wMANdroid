package com.webman.android.ui.screens.settings

import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.model.DashboardBlockId
import com.webman.android.model.defaultDashboardBlocks
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.i18n.localizedDescription
import com.webman.android.ui.i18n.localizedTitle
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomizeDashboardScreen(
    viewModel: AppSettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val isDefaultLayout = uiState.dashboardBlocks == defaultDashboardBlocks()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(AppLocale.tr("Personalizar painel", "Customize Home layout")) },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth).fillMaxSize(),
                contentPadding = PaddingValues(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                item(key = "carousel_toggle") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.clip(MaterialTheme.shapes.medium),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .toggleable(
                                    value = uiState.experimentalCarouselEnabled,
                                    role = Role.Switch,
                                    onValueChange = viewModel::setExperimentalCarouselEnabled,
                                )
                                .padding(MdSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                        ) {
                            Icon(Icons.Rounded.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(AppLocale.tr("Carrossel experimental", "Experimental carousel"), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = AppLocale.tr(
                                        "Mostra um carrossel horizontal de jogos na Tela inicial.",
                                        "Shows a horizontal game carousel on the Home screen.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.experimentalCarouselEnabled,
                                onCheckedChange = null,
                            )
                        }
                    }
                }

                itemsIndexed(uiState.dashboardBlocks, key = { _, b -> b.id.name }) { index, block ->
                    val carouselDisabled = block.id == DashboardBlockId.CAROUSEL && !uiState.experimentalCarouselEnabled
                    val itemMod = (if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec))
                        .let { if (carouselDisabled) it.alpha(0.58f) else it }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = itemMod,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.id.localizedTitle(),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (carouselDisabled) {
                                        AppLocale.tr(
                                            "${block.id.localizedDescription()} (ative o carrossel experimental acima para exibir)",
                                            "${block.id.localizedDescription()} (enable the experimental carousel above to show)",
                                        )
                                    } else {
                                        block.id.localizedDescription()
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.moveDashboardBlock(index, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = AppLocale.tr("Mover para cima", "Move up"))
                            }
                            IconButton(
                                onClick = { viewModel.moveDashboardBlock(index, +1) },
                                enabled = index < uiState.dashboardBlocks.lastIndex,
                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = AppLocale.tr("Mover para baixo", "Move down"))
                            }
                            Switch(
                                checked = block.visible,
                                onCheckedChange = { vis -> viewModel.toggleDashboardBlockVisibility(block.id, vis) },
                            )
                        }
                    }
                }

                item(key = "restore_defaults") {
                    val itemMod = if (reducedMotion) Modifier else Modifier.animateItem(placementSpec = placementSpec)
                    OutlinedButton(
                        onClick = {
                            viewModel.resetDashboardLayout()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    AppLocale.tr(
                                        "Organização padrão do painel restaurada.",
                                        "Default Home layout restored.",
                                    ),
                                )
                            }
                        },
                        enabled = !isDefaultLayout,
                        shapes = ButtonDefaults.shapes(),
                        modifier = itemMod.fillMaxWidth().padding(top = MdSpacing.sm).heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(AppLocale.tr("Restaurar organização do painel", "Reset Home layout"))
                    }
                }
            }
        }
    }
}
