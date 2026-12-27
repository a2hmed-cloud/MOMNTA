package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.designsystem.EditorialCoverImage
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.MomentaBrandMark
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.data.repository.onGoogleSignInClicked

@Composable
fun AuthWelcomeScreen(
    language: AppLanguage,
    onToggleLanguage: (AppLanguage) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
    ) {
        // Editorial full-bleed background hero header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            EditorialCoverImage(
                coverKey = "hero",
                contentDescription = "MOMENTA warm architectural courtyard",
                aspectRatio = 16f / 11f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                WarmBlack.copy(alpha = 0.35f),
                                WarmBlack.copy(alpha = 0.72f),
                                WarmBlack
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with Brand & Language Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MomentaBrandMark(size = 40.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmIvory
                    )
                }
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = WarmSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onToggleLanguage(if (language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN)
                        }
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
                            tint = NeutralAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (language == AppLanguage.EN) "العربية" else "EN",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmIvory
                        )
                    }
                }
            }

            Spacer(Modifier.height(140.dp))

            // Hero Copy
            Column {
                Text(
                    text = stringResource(R.string.brand_identity),
                    style = MaterialTheme.typography.labelMedium,
                    color = NeutralAccent
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.auth_welcome_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = WarmIvory
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.brand_slogan),
                    style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                    color = MutedPurple
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.auth_welcome_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WarmSecondaryText
                )

                Spacer(Modifier.height(28.dp))

                // Three core locked principles
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = WarmSurface,
                    border = BorderStroke(1.dp, WarmBorder),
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
                            context = context,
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
                        containerColor = WarmIvory,
                        contentColor = WarmBlack,
                        disabledContainerColor = WarmElevatedSurface,
                        disabledContentColor = WarmSecondaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = WarmBlack,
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
                    color = WarmSecondaryText
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PillarRow(icon: ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NeutralAccent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = WarmIvory
        )
    }
}
