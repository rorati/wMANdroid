package com.webman.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion

/**
 * Canal global de snackbars do wMANdroid exibidas sempre no topo da janela.
 */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("LocalSnackbarHostState não fornecido na hierarquia Compose")
}

/**
 * Host compartilhado de snackbars exibidas abaixo da barra de status do Android,
 * acima da barra superior e do conteúdo de todas as telas, com entrada animada vinda
 * do topo e dispensa por deslize horizontal preservando as ações enquanto visíveis.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TopSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 28.dp.toPx() }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = MdSpacing.md, vertical = MdSpacing.sm)
            .zIndex(100f),
        contentAlignment = Alignment.TopCenter,
    ) {
        SnackbarHost(
            hostState = hostState,
            modifier = Modifier.widthIn(max = MdSpacing.maxContentWidth),
        ) { snackbarData ->
            val enterProgress = remember(snackbarData) {
                Animatable(if (reducedMotion) 1f else 0f)
            }
            LaunchedEffect(snackbarData, reducedMotion) {
                if (reducedMotion) {
                    enterProgress.snapTo(1f)
                } else {
                    enterProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spatialSpec,
                    )
                }
            }

            val dismissState = rememberSwipeToDismissBoxState()
            LaunchedEffect(dismissState.currentValue) {
                if (dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd ||
                    dismissState.currentValue == SwipeToDismissBoxValue.EndToStart
                ) {
                    snackbarData.dismiss()
                }
            }
            val p = enterProgress.value
            val scale = 0.96f + 0.04f * p
            Box(
                modifier = Modifier.graphicsLayer {
                    translationY = -slideOffsetPx * (1f - p)
                    alpha = p.coerceIn(0f, 1f)
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {},
                    enableDismissFromStartToEnd = true,
                    enableDismissFromEndToStart = true,
                ) {
                    Snackbar(
                        snackbarData = snackbarData,
                        shape = MaterialTheme.shapes.medium,
                    )
                }
            }
        }
    }
}
