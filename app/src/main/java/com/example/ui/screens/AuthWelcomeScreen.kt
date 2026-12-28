package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.common.findBaseActivityContext
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.MomentaBrandMark
import com.example.core.designsystem.MomentaColors
import com.example.data.repository.onGoogleSignInClicked

@Composable
fun AuthWelcomeScreen(
    language: AppLanguage,
    languageMode: AppLanguageMode,
    onSelectLanguageMode: (AppLanguageMode) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val palette = MomentaColors.current
    val context = LocalContext.current
    val activityContext = remember(context) { context.findBaseActivityContext() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLangMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Crisp, unblurred full-bleed architectural hero image — no top haze veil.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_welcome_hero),
                contentDescription = "MOMENTA warm architectural courtyard",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Gentle bottom transition into screen background only (lower 32%)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, palette.background)
                        )
                    )
            )
            // Top bar overlaid cleanly with translucent pills (zero full-image dimming)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = palette.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.7f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        MomentaBrandMark(size = 32.dp)
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText
                        )
                    }
                }
                Box {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = palette.surface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showLangMenu = true }
                            .testTag("language_toggle_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = "Switch language",
                                tint = palette.mutedPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = languageMode.selectorLabel(language),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryText
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showLangMenu,
                        onDismissRequest = { showLangMenu = false },
                        modifier = Modifier.background(palette.elevatedSurface)
                    ) {
                        AppLanguageMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.selectorLabel(language),
                                        color = if (mode == languageMode) palette.mutedPurple else palette.primaryText
                                    )
                                },
                                onClick = {
                                    showLangMenu = false
                                    onSelectLanguageMode(mode)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Editorial Content below the crisp hero image
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.brand_identity),
                style = MaterialTheme.typography.labelMedium,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.auth_welcome_title),
                style = MaterialTheme.typography.displayLarge,
                color = palette.primaryText
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.brand_slogan),
                style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                color = palette.mutedPurple
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.auth_welcome_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.secondaryText
            )

            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    PillarRow(Icons.Outlined.TouchApp, stringResource(R.string.auth_pillar_participate))
                    PillarRow(Icons.Rounded.Hub, stringResource(R.string.auth_pillar_ripple))
                    PillarRow(Icons.Outlined.Lock, stringResource(R.string.auth_pillar_consent))
                }
            }

            Spacer(Modifier.height(24.dp))

            if (errorMessage != null) {
                EditorialErrorBanner(
                    message = errorMessage!!,
                    retryLabel = stringResource(R.string.action_retry),
                    onRetry = { errorMessage = null }
                )
                Spacer(Modifier.height(14.dp))
            }

            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = activityContext,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryText,
                    contentColor = palette.onPrimaryButton,
                    disabledContainerColor = palette.elevatedSurface,
                    disabledContentColor = palette.secondaryText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = palette.onPrimaryButton,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.auth_signing_in), style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(stringResource(R.string.auth_sign_in_google), style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.auth_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
    }
}

@Composable
private fun PillarRow(icon: ImageVector, label: String) {
    val palette = MomentaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.neutralAccent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primaryText
        )
    }
}
