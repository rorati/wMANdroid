package com.webman.android.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Detecta de forma pura se a preferência de redução de movimento do sistema está ativa. */
fun readReducedMotionPreference(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

/** CompositionLocal reativo atualizado por [WebmanTheme] quando a escala do sistema muda. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Retorna a preferência de redução de movimento fornecida reativamente pelo tema.
 */
@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current

/**
 * Curvas e transições oficiais do Material Design 3 para navegação entre abas e subtelas.
 */
object WebmanMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardDecelerate = CubicBezierEasing(0.0f, 0.0f, 0.0f, 1.0f)

    /** Transição M3 Fade-Through de entrada entre abas principais. */
    fun tabEnterTransition(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(durationMillis = 80))
        } else {
            fadeIn(
                animationSpec = tween(
                    durationMillis = 220,
                    delayMillis = 60,
                    easing = EmphasizedDecelerate,
                ),
            ) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(
                    durationMillis = 280,
                    easing = EmphasizedDecelerate,
                ),
            )
        }

    /** Transição M3 Fade-Through de saída entre abas principais. */
    fun tabExitTransition(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(animationSpec = tween(durationMillis = 80))
        } else {
            fadeOut(
                animationSpec = tween(
                    durationMillis = 140,
                    easing = EmphasizedAccelerate,
                ),
            )
        }

    /** Transição M3 Shared-Axis X ao abrir uma subtela. */
    fun detailEnterTransition(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(durationMillis = 80))
        } else {
            slideInHorizontally(
                animationSpec = tween(durationMillis = 320, easing = EmphasizedDecelerate),
                initialOffsetX = { fullWidth -> fullWidth / 6 },
            ) + fadeIn(
                animationSpec = tween(durationMillis = 260, easing = EmphasizedDecelerate),
            )
        }

    /** Transição M3 Shared-Axis X da tela anterior ao abrir uma subtela. */
    fun detailExitTransition(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(animationSpec = tween(durationMillis = 80))
        } else {
            slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = EmphasizedAccelerate),
                targetOffsetX = { fullWidth -> -fullWidth / 10 },
            ) + fadeOut(
                animationSpec = tween(durationMillis = 160, easing = EmphasizedAccelerate),
            )
        }

    /** Transição M3 Shared-Axis X ao retornar para a tela anterior. */
    fun detailPopEnterTransition(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(durationMillis = 80))
        } else {
            slideInHorizontally(
                animationSpec = tween(durationMillis = 300, easing = EmphasizedDecelerate),
                initialOffsetX = { fullWidth -> -fullWidth / 10 },
            ) + fadeIn(
                animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
            )
        }

    /** Transição M3 Shared-Axis X de saída ao fechar uma subtela. */
    fun detailPopExitTransition(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(animationSpec = tween(durationMillis = 80))
        } else {
            slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = EmphasizedAccelerate),
                targetOffsetX = { fullWidth -> fullWidth / 6 },
            ) + fadeOut(
                animationSpec = tween(durationMillis = 160, easing = EmphasizedAccelerate),
            )
        }
}

/**
 * Feedback tátil com física de mola Expressive ao pressionar cartões ou itens clicáveis.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.expressivePressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion || !enabled) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "expressivePressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Container tonal com forma orgânica do Material 3 Expressive para destacar ícones de seção.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveIconContainer(
    icon: ImageVector,
    contentDescription: String? = null,
    shape: Shape = MaterialShapes.Cookie6Sided.toShape(),
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(containerSize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
