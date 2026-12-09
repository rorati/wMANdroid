package com.webman.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.webman.android.model.GamePlatform
import com.webman.android.model.Ps3Profile
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing

/**
 * Componente compartilhado para exibição de capas e ícones do console.
 * - Reserva espaço consistente através de [modifier] e [shape].
 * - Preserva a proporção original com [ContentScale.Fit] (evita cortes em ICON0.PNG 320x176 ou capas verticais).
 * - Usa chaves de cache em memória e disco consistentes no Coil (cache de 100 MB no AppContainer).
 */
@Composable
fun GameCoverImage(
    iconPath: String,
    title: String,
    activeProfile: Ps3Profile?,
    shape: Shape = MaterialTheme.shapes.small,
    platform: GamePlatform = GamePlatform.PS3,
    placeholderIcon: ImageVector = platform.placeholderIcon(),
    placeholderIconSize: Dp = 32.dp,
    showPlaceholderLabel: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val imageUrl = remember(activeProfile, iconPath) {
        activeProfile?.resolveUrl(iconPath).orEmpty()
    }
    val context = LocalContext.current

    Surface(
        modifier = modifier.clip(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        if (imageUrl.isBlank()) {
            GameCoverPlaceholder(
                icon = placeholderIcon,
                iconSize = placeholderIconSize,
                showLabel = showPlaceholderLabel,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val request = remember(imageUrl, context) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .diskCacheKey(imageUrl)
                    .memoryCacheKey(imageUrl)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = AppLocale.tr("Capa de $title", "Cover of $title"),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    GameCoverPlaceholder(
                        icon = placeholderIcon,
                        iconSize = placeholderIconSize,
                        showLabel = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                error = {
                    GameCoverPlaceholder(
                        icon = placeholderIcon,
                        iconSize = placeholderIconSize,
                        showLabel = showPlaceholderLabel,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        }
    }
}

@Composable
fun GameCoverPlaceholder(
    icon: ImageVector = Icons.Rounded.Album,
    iconSize: Dp = 32.dp,
    showLabel: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(MdSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
            if (showLabel) {
                Text(
                    text = AppLocale.tr("Sem capa", "No cover"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

fun GamePlatform.displayLabel(): String = when (this) {
    GamePlatform.ALL -> AppLocale.tr("Todos", "All")
    GamePlatform.PS3 -> AppLocale.tr("Console", "Console")
    GamePlatform.PS2 -> AppLocale.tr("Clássico 2", "Classic 2")
    GamePlatform.PS1 -> AppLocale.tr("Clássico 1", "Classic 1")
    GamePlatform.PSP -> AppLocale.tr("Portátil", "Portable")
    GamePlatform.ROM -> AppLocale.tr("ROMs", "ROMs")
    GamePlatform.XMB -> AppLocale.tr("XMB", "XMB")
    GamePlatform.BLURAY -> AppLocale.tr("Blu-ray", "Blu-ray")
    GamePlatform.DVD -> AppLocale.tr("DVD", "DVD")
    GamePlatform.VIDEO -> AppLocale.tr("Vídeos", "Videos")
}

fun GamePlatform.placeholderIcon(): ImageVector = when (this) {
    GamePlatform.ALL -> Icons.Rounded.Apps
    GamePlatform.PS3 -> Icons.Rounded.SportsEsports
    GamePlatform.PS2 -> Icons.Rounded.DiscFull
    GamePlatform.PS1 -> Icons.Rounded.Album
    GamePlatform.PSP -> Icons.Rounded.Smartphone
    GamePlatform.ROM -> Icons.Rounded.VideogameAsset
    GamePlatform.XMB -> Icons.Rounded.Widgets
    GamePlatform.BLURAY -> Icons.Rounded.Movie
    GamePlatform.DVD -> Icons.Rounded.Movie
    GamePlatform.VIDEO -> Icons.Rounded.Movie
}
