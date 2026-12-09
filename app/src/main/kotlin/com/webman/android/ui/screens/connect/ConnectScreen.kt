package com.webman.android.ui.screens.connect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.webman.android.ui.components.LocalSnackbarHostState
import com.webman.android.ui.i18n.AppLocale
import com.webman.android.ui.screens.settings.rememberAuthenticateSensitiveAction
import com.webman.android.ui.security.HideSensitiveOnBackgroundEffect
import com.webman.android.ui.security.SecureScreenFlagEffect
import com.webman.android.ui.theme.MdSpacing
import com.webman.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectScreen(
    viewModel: ConnectViewModel,
    onConnected: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var passwordVisible by remember(viewModel) { mutableStateOf(false) }
    val hasSavedAdminPassword = remember(viewModel) { uiState.isEditing && uiState.adminPassword.isNotBlank() }
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val authenticate = rememberAuthenticateSensitiveAction(
        owner = viewModel,
        subtitle = AppLocale.tr("Confirme sua identidade para ver a senha salva.", "Confirm your identity to view the saved password."),
        onError = { message -> scope.launch { snackbar.showSnackbar(message) } },
    )
    SecureScreenFlagEffect(uiState.showAdvanced && passwordVisible)
    HideSensitiveOnBackgroundEffect { passwordVisible = false }
    val reducedMotion = rememberReducedMotion()
    val sizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val chevronRotation by animateFloatAsState(
        targetValue = if (uiState.showAdvanced) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "connectAdvancedChevron",
    )

    LaunchedEffect(viewModel) {
        viewModel.connectedEvents.collect {
            onConnected()
        }
    }

    Scaffold(
        topBar = {
            if (onCancel != null || uiState.isEditing) {
                TopAppBar(
                    title = {
                        Text(
                            text = if (uiState.isEditing) AppLocale.tr("Editar console", "Edit console") else AppLocale.tr("Adicionar console", "Add console"),
                        )
                    },
                    navigationIcon = {
                        if (onCancel != null) {
                            IconButton(
                                onClick = onCancel,
                                modifier = Modifier.size(MdSpacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = AppLocale.tr("Fechar", "Close"),
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MdSpacing.lg, vertical = MdSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                if (!uiState.isEditing) {
                    Spacer(modifier = Modifier.height(MdSpacing.sm))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    Text(
                        text = AppLocale.tr("Conectar ao console", "Connect to console"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = AppLocale.tr("Certifique-se de que o console esteja ligado na mesma rede Wi-Fi com o webMAN MOD ativo.", "Make sure the console is on the same Wi-Fi network with webMAN MOD active."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(MdSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                    ) {
                        OutlinedTextField(
                            value = uiState.host,
                            onValueChange = viewModel::onHostChange,
                            label = { Text(AppLocale.tr("Endereço IP do console", "Console IP address")) },
                            placeholder = { Text("192.168.1.100") },
                            supportingText = {
                                Text(
                                    text = uiState.hostError
                                        ?: AppLocale.tr("Veja em Configurações > Rede > Lista de Configurações no console", "See Settings > Network > Settings List on the console"),
                                )
                            },
                            isError = uiState.hostError != null,
                            singleLine = true,
                            enabled = !uiState.isTesting,
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = { Text(AppLocale.tr("Apelido (opcional)", "Nickname (optional)")) },
                            placeholder = { Text(AppLocale.tr("Detectar automaticamente", "Auto-detect")) },
                            supportingText = {
                                Text(AppLocale.tr("Deixe em branco para ler o nome configurado no console", "Leave blank to read the name configured on the console"))
                            },
                            singleLine = true,
                            enabled = !uiState.isTesting,
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (uiState.showAdvanced) ImeAction.Next else ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!uiState.isTesting) viewModel.testAndConnect()
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MdSpacing.minTouchTarget)
                                .clip(MaterialTheme.shapes.small)
                                .clickable(enabled = !uiState.isTesting) {
                                    passwordVisible = false
                                    viewModel.onToggleAdvanced()
                                }
                                .padding(horizontal = MdSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = AppLocale.tr("Opções avançadas (porta e senha)", "Advanced options (port & password)"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = if (uiState.showAdvanced) {
                                    AppLocale.tr("Ocultar opções avançadas", "Hide advanced options")
                                } else {
                                    AppLocale.tr("Mostrar opções avançadas", "Show advanced options")
                                },
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = if (reducedMotion) {
                                        if (uiState.showAdvanced) 180f else 0f
                                    } else {
                                        chevronRotation
                                    }
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = uiState.showAdvanced,
                            enter = if (reducedMotion) fadeIn(tween(80)) else expandVertically(animationSpec = sizeSpec) + fadeIn(tween(200)),
                            exit = if (reducedMotion) fadeOut(tween(80)) else shrinkVertically(animationSpec = sizeSpec) + fadeOut(tween(150)),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.md)) {
                                OutlinedTextField(
                                    value = uiState.portText,
                                    onValueChange = viewModel::onPortChange,
                                    label = { Text(AppLocale.tr("Porta HTTP", "HTTP Port")) },
                                    placeholder = { Text("80") },
                                    supportingText = {
                                        Text(uiState.portError ?: AppLocale.tr("Padrão do webMAN MOD: 80", "webMAN MOD default: 80"))
                                    },
                                    isError = uiState.portError != null,
                                    singleLine = true,
                                    enabled = !uiState.isTesting,
                                    shape = MaterialTheme.shapes.small,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedTextField(
                                    value = uiState.adminPassword,
                                    onValueChange = viewModel::onAdminPasswordChange,
                                    label = { Text(AppLocale.tr("Senha Admin (opcional)", "Admin Password (optional)")) },
                                    supportingText = {
                                        if (hasSavedAdminPassword && passwordVisible) {
                                            Text(uiState.adminPassword)
                                        } else {
                                            Text(AppLocale.tr("Necessária apenas se o modo Admin do webMAN MOD estiver protegido por senha.", "Only needed if webMAN MOD Admin mode is password protected."))
                                        }
                                    },
                                    singleLine = true,
                                    enabled = !uiState.isTesting,
                                    shape = MaterialTheme.shapes.small,
                                    visualTransformation = if (passwordVisible && !hasSavedAdminPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            enabled = !uiState.isTesting,
                                            onClick = {
                                                when {
                                                    passwordVisible -> passwordVisible = false
                                                    hasSavedAdminPassword -> authenticate {
                                                        if (viewModel.uiState.value.showAdvanced) passwordVisible = true
                                                    }
                                                    else -> passwordVisible = true
                                                }
                                            },
                                            modifier = Modifier.size(MdSpacing.minTouchTarget),
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) {
                                                    Icons.Rounded.VisibilityOff
                                                } else {
                                                    Icons.Rounded.Visibility
                                                },
                                                contentDescription = if (passwordVisible) {
                                                    AppLocale.tr("Ocultar senha", "Hide password")
                                                } else {
                                                    AppLocale.tr("Mostrar senha", "Show password")
                                                },
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!uiState.isTesting) viewModel.testAndConnect()
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.isTesting) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(MdSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MdSpacing.md),
                            ) {
                                ContainedLoadingIndicator()
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.testingStatus.ifBlank { AppLocale.tr("Conectando ao console...", "Connecting to console...") },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = AppLocale.tr("Aguarde enquanto verificamos o servidor webMAN MOD na rede local.", "Please wait while we verify the webMAN MOD server on the local network."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.testResult != null && !uiState.isTesting) {
                    when (val result = uiState.testResult) {
                        is ConnectTestResult.Success -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(MdSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = AppLocale.tr("Conectado com sucesso", "Connected successfully"),
                                    )
                                    Text(
                                        text = result.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }

                        is ConnectTestResult.Error -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(MdSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiOff,
                                        contentDescription = AppLocale.tr("Falha na conexão", "Connection failed"),
                                    )
                                    Text(
                                        text = result.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }

                        null -> Unit
                    }
                }

                Button(
                    onClick = viewModel::testAndConnect,
                    enabled = !uiState.isTesting && uiState.host.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    if (uiState.isTesting) {
                        LoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(MdSpacing.sm))
                        Text(text = AppLocale.tr("Testando conexão...", "Testing connection..."))
                    } else {
                        Text(
                            text = if (uiState.testResult is ConnectTestResult.Error) {
                                AppLocale.tr("Tentar novamente", "Try again")
                            } else {
                                AppLocale.tr("Testar e Conectar", "Test & Connect")
                            },
                        )
                    }
                }

                if ((uiState.isEditing || uiState.testResult is ConnectTestResult.Error) && !uiState.isTesting) {
                    TextButton(
                        onClick = viewModel::saveWithoutTesting,
                        enabled = uiState.host.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = MdSpacing.minTouchTarget),
                    ) {
                        Text(text = AppLocale.tr("Salvar mesmo com o console desligado", "Save even with console off"))
                    }
                }
            }
        }
    }
}
