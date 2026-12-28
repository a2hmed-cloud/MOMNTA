package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.update.SilentIneligibilityReason
import com.example.core.update.SilentUpdateEligibility
import com.example.core.update.UpdateStatus
import com.example.core.update.UpdateUiState
import com.example.core.update.UpdateVerificationResult
import java.util.Locale

@Composable
fun UpdateSettingsCard(
    state: UpdateUiState,
    language: AppLanguage,
    onCheckNow: () -> Unit,
    onToggleMobileData: (Boolean) -> Unit,
    onStartOrRetryDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onConfirmInAndroid: (Intent?) -> Unit,
    onOpenUnknownSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    val status = state.status
    val manifest = state.availableManifest

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = stringResource(R.string.update_section_title),
                    tint = palette.mutedPurple,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            R.string.update_current_version,
                            state.currentVersionName,
                            state.currentVersionCode
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            }

            if (manifest != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.elevatedSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.update_available_version,
                                manifest.versionName,
                                manifest.versionCode
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryText
                        )
                        val notes = manifest.localizedReleaseNotes(language)
                        if (notes.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.update_release_notes),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.neutralAccent
                            )
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
            }

            // Status panel
            when (status) {
                is UpdateStatus.Idle -> Unit
                is UpdateStatus.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = palette.mutedPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.update_checking),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                is UpdateStatus.UpToDate -> {
                    StatusLine(
                        icon = Icons.Outlined.CheckCircle,
                        text = stringResource(R.string.update_up_to_date),
                        tint = palette.neutralAccent
                    )
                }
                is UpdateStatus.Available -> {
                    EditorialPrimaryButton(
                        text = stringResource(R.string.update_download_now),
                        onClick = onStartOrRetryDownload,
                        testTag = "update_download_btn",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is UpdateStatus.WaitingForWifi -> {
                    StatusLine(
                        icon = Icons.Outlined.Wifi,
                        text = stringResource(
                            R.string.update_waiting_wifi,
                            formatBytes(status.manifest.sizeBytes)
                        ),
                        tint = palette.neutralAccent
                    )
                    EditorialSecondaryButton(
                        text = stringResource(R.string.update_download_now),
                        onClick = onStartOrRetryDownload,
                        testTag = "update_download_anyway_btn",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is UpdateStatus.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(
                                R.string.update_downloading,
                                formatBytes(status.downloadedBytes),
                                formatBytes(status.totalBytes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryText
                        )
                        LinearProgressIndicator(
                            progress = { status.progressFraction },
                            color = palette.mutedPurple,
                            trackColor = palette.elevatedSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .testTag("update_progress_bar")
                        )
                        TextButton(
                            onClick = onCancelDownload,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("update_cancel_download_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                color = palette.secondaryText
                            )
                        }
                    }
                }
                is UpdateStatus.Verifying -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = palette.mutedPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.update_verifying),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                is UpdateStatus.VerifiedReady -> {
                    VerifiedSecurityBadge()
                    if (!status.silentEligibility.hasInstallPackagesPermission) {
                        EditorialPrimaryButton(
                            text = stringResource(R.string.update_allow_unknown_sources),
                            onClick = onOpenUnknownSources,
                            testTag = "update_allow_unknown_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        EditorialPrimaryButton(
                            text = stringResource(R.string.update_install_now),
                            onClick = onInstallNow,
                            testTag = "update_install_now_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is UpdateStatus.Installing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = palette.mutedPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                if (status.silentRequested) R.string.update_installing_silent
                                else R.string.update_installing_confirm
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                is UpdateStatus.NeedsUserConfirmation -> {
                    if (state.verification is UpdateVerificationResult.Verified) {
                        VerifiedSecurityBadge()
                    }
                    Text(
                        text = status.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                    if (status.confirmationIntent != null) {
                        EditorialPrimaryButton(
                            text = stringResource(R.string.update_confirm_android),
                            onClick = { onConfirmInAndroid(status.confirmationIntent) },
                            testTag = "update_confirm_android_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (!state.canRequestPackageInstalls) {
                        EditorialPrimaryButton(
                            text = stringResource(R.string.update_allow_unknown_sources),
                            onClick = onOpenUnknownSources,
                            testTag = "update_allow_unknown_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        EditorialPrimaryButton(
                            text = stringResource(R.string.update_install_now),
                            onClick = onInstallNow,
                            testTag = "update_install_now_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is UpdateStatus.Installed -> {
                    StatusLine(
                        icon = Icons.Outlined.CheckCircle,
                        text = stringResource(R.string.update_installed, status.versionName),
                        tint = palette.mutedPurple
                    )
                }
                is UpdateStatus.Failed -> {
                    StatusLine(
                        icon = Icons.Outlined.ErrorOutline,
                        text = status.message,
                        tint = MaterialTheme.colorScheme.error
                    )
                    if (status.retryable && manifest != null) {
                        EditorialSecondaryButton(
                            text = stringResource(R.string.update_resume_retry),
                            onClick = onStartOrRetryDownload,
                            testTag = "update_retry_btn",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Silent vs confirmation eligibility note
            state.silentEligibility?.let { eligibility ->
                Text(
                    text = eligibilityExplanation(eligibility),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }

            // Wi-Fi default / mobile data user toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.update_mobile_data_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primaryText
                    )
                    Text(
                        text = stringResource(R.string.update_mobile_data_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
                Switch(
                    checked = state.allowMobileData,
                    onCheckedChange = onToggleMobileData,
                    modifier = Modifier.testTag("settings_update_mobile_data_switch")
                )
            }

            // Manual check button (bypasses cooldown cleanly)
            EditorialSecondaryButton(
                text = stringResource(R.string.update_check_now),
                onClick = onCheckNow,
                enabled = status !is UpdateStatus.Checking && status !is UpdateStatus.Downloading && status !is UpdateStatus.Verifying,
                testTag = "settings_check_updates_btn",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun UpdateReadyBanner(
    state: UpdateUiState,
    onInstallNow: () -> Unit,
    onConfirmInAndroid: (Intent?) -> Unit,
    onOpenUnknownSources: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = state.status
    val manifest = state.availableManifest ?: return
    if (state.promptDismissedForVersion == manifest.versionCode) return

    val show = status is UpdateStatus.VerifiedReady || status is UpdateStatus.NeedsUserConfirmation
    if (!show) return

    val palette = MomentaColors.current
    val title = when (status) {
        is UpdateStatus.NeedsUserConfirmation ->
            stringResource(R.string.update_banner_confirm_title, manifest.versionName)
        else ->
            stringResource(R.string.update_banner_ready_title, manifest.versionName)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.elevatedSurface,
        border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("update_ready_banner")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = title,
                    tint = palette.mutedPurple,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryText,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_banner_later_btn")
                ) {
                    Text(
                        text = stringResource(R.string.update_later),
                        color = palette.secondaryText
                    )
                }
                Spacer(Modifier.weight(1f))
                when {
                    status is UpdateStatus.NeedsUserConfirmation && status.confirmationIntent != null -> {
                        Button(
                            onClick = { onConfirmInAndroid(status.confirmationIntent) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryText,
                                contentColor = palette.onPrimaryButton
                            ),
                            modifier = Modifier.testTag("update_banner_confirm_btn")
                        ) {
                            Text(stringResource(R.string.update_confirm_android))
                        }
                    }
                    !state.canRequestPackageInstalls -> {
                        Button(
                            onClick = onOpenUnknownSources,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryText,
                                contentColor = palette.onPrimaryButton
                            ),
                            modifier = Modifier.testTag("update_banner_allow_btn")
                        ) {
                            Text(stringResource(R.string.update_allow_unknown_sources))
                        }
                    }
                    else -> {
                        Button(
                            onClick = onInstallNow,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryText,
                                contentColor = palette.onPrimaryButton
                            ),
                            modifier = Modifier.testTag("update_banner_install_btn")
                        ) {
                            Text(stringResource(R.string.update_install_now))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedSecurityBadge() {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.mutedPurple.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("update_verified_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = stringResource(R.string.update_verified_badge),
                tint = palette.mutedPurple,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.update_verified_badge),
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryText
            )
        }
    }
}

@Composable
private fun StatusLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MomentaColors.current.primaryText
        )
    }
}

@Composable
private fun eligibilityExplanation(eligibility: SilentUpdateEligibility): String = when (eligibility.reason) {
    SilentIneligibilityReason.ELIGIBLE -> stringResource(R.string.update_silent_eligible)
    SilentIneligibilityReason.ANDROID_VERSION_TOO_OLD -> stringResource(R.string.update_reason_api_old)
    SilentIneligibilityReason.MISSING_INSTALL_UNKNOWN_APPS -> stringResource(R.string.update_reason_unknown_apps)
    SilentIneligibilityReason.MISSING_SILENT_PERMISSION -> stringResource(R.string.update_reason_missing_perm)
    SilentIneligibilityReason.TARGET_SDK_TOO_LOW -> stringResource(R.string.update_reason_target_sdk)
    SilentIneligibilityReason.NOT_INSTALLER_OR_UPDATE_OWNER -> stringResource(R.string.update_reason_installer)
}

fun launchSafeIntent(context: Context, intent: Intent?) {
    if (intent == null) return
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Gracefully ignore if the OS has no handler for the confirmation intent.
    } catch (_: SecurityException) {
        // Gracefully ignore if system denies launch without user context.
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
