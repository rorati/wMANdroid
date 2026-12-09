package com.webman.android.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.webman.android.BuildConfig
import com.webman.android.R
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.theme.MdSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val isDarkBg = MaterialTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val logoRes = if (isDarkBg) R.drawable.wmandroid_logo_dark else R.drawable.wmandroid_logo_light
    val uriHandler = LocalUriHandler.current

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.size(MdSpacing.minTouchTarget)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppLocale.tr("Voltar", "Back"))
                    }
                },
                title = { Text(AppLocale.tr("Sobre o wMANdroid", "About wMANdroid")) },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = MdSpacing.maxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(MdSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Image(
                            painter = painterResource(id = logoRes),
                            contentDescription = AppLocale.tr("Logo do wMANdroid", "wMANdroid logo"),
                            modifier = Modifier.size(136.dp),
                        )
                        Text(
                            text = "wMANdroid",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = AppLocale.tr(
                                "Versão ${BuildConfig.VERSION_NAME}",
                                "Version ${BuildConfig.VERSION_NAME}",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(MdSpacing.xs))
                        Text(
                            text = AppLocale.tr("Cliente Android nativo em Material 3 Expressive para controlar o plugin webMAN MOD pela rede local.", "Native Android client in Material 3 Expressive to control the webMAN MOD plugin over the local network."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                    ) {
                        Text(
                            text = AppLocale.tr("Créditos", "Credits"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = AppLocale.tr(
                                "O wMANdroid usa os serviços locais do plugin webMAN MOD, mantido por aldostools e colaboradores da comunidade.",
                                "wMANdroid uses the local services of the webMAN MOD plugin, maintained by aldostools and community contributors.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = AppLocale.tr(
                                "O plugin webMAN original foi criado por DeanK.",
                                "The original webMAN plugin was created by DeanK.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { runCatching { uriHandler.openUri("https://github.com/aldostools/webMAN-MOD") } }) {
                            Text(AppLocale.tr("Projeto webMAN MOD", "webMAN MOD project"))
                        }
                        TextButton(onClick = { runCatching { uriHandler.openUri("https://github.com/aldostools/webMAN-MOD/wiki") } }) {
                            Text(AppLocale.tr("Documentação do webMAN MOD", "webMAN MOD documentation"))
                        }
                    }
                }

                FilledTonalButton(
                    onClick = onReplayOnboarding,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MdSpacing.minTouchTarget),
                ) {
                    Text(AppLocale.tr("Rever apresentação inicial", "Replay initial presentation"))
                }
            }
        }
    }
}
