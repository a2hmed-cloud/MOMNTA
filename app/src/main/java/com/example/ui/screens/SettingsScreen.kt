package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.domain.model.UserPrivateInfo
import com.example.domain.model.UserProfile

@Composable
fun SettingsScreen(
    isArabic: Boolean,
    currentLanguage: AppLanguage,
    profile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSaveProfile: (String, String, String, AppLanguage, List<String>) -> Unit,
    onSavePrivacy: (String, String, Boolean) -> Unit,
    onOpenNotificationPrefs: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var pseudonym by remember(profile?.pseudonym) { mutableStateOf(profile?.pseudonym.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var activityVis by remember(privateInfo?.activityVisibility) { mutableStateOf(privateInfo?.activityVisibility ?: "CONNECTIONS") }
    var defaultConsent by remember(privateInfo?.defaultArchiveConsent) { mutableStateOf(privateInfo?.defaultArchiveConsent ?: "ASK_EVERY_TIME") }
    var notifEnabled by remember(privateInfo?.notificationsEnabled) { mutableStateOf(privateInfo?.notificationsEnabled ?: true) }
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifEnabled = granted
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeutralAccent,
        unfocusedBorderColor = WarmBorder,
        focusedTextColor = WarmIvory,
        unfocusedTextColor = WarmIvory,
        focusedContainerColor = WarmElevatedSurface,
        unfocusedContainerColor = WarmElevatedSurface
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = WarmIvory)
                }
                Text(
                    text = if (isArabic) "الإعدادات والخصوصية" else "Settings & Privacy",
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmIvory
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isArabic) "اللغة والاتجاه" else "Language & Direction",
                style = MaterialTheme.typography.labelLarge,
                color = NeutralAccent
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    EditorialChip(
                        label = lang.nativeLabel,
                        selected = currentLanguage == lang,
                        accentColor = MutedPurple,
                        onClick = { onLanguageChange(lang) },
                        modifier = Modifier.testTag("settings_lang_${lang.code.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WarmBorder)
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "الهوية الهجينة" else "Hybrid Identity",
                style = MaterialTheme.typography.labelLarge,
                color = NeutralAccent
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text(stringResource(R.string.onboarding_display_name)) },
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pseudonym,
                onValueChange = { pseudonym = it.take(40) },
                label = { Text(stringResource(R.string.onboarding_pseudonym)) },
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(280) },
                label = { Text(stringResource(R.string.onboarding_bio)) },
                minLines = 2,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            EditorialPrimaryButton(
                text = stringResource(R.string.action_save_changes),
                onClick = { onSaveProfile(displayName, pseudonym, bio, currentLanguage, profile?.interests.orEmpty()) }
            )

            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = WarmBorder)
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "الخصوصية والموافقة" else "Privacy & Archive Defaults",
                style = MaterialTheme.typography.labelLarge,
                color = NeutralAccent
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WarmSurface,
                border = BorderStroke(1.dp, WarmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(if (isArabic) "ظهور النشاط" else "Activity visibility", style = MaterialTheme.typography.labelMedium, color = WarmIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLIC", "CONNECTIONS", "PRIVATE").forEach { v ->
                            EditorialChip(
                                label = v.lowercase().replaceFirstChar { it.uppercase() },
                                selected = activityVis == v,
                                accentColor = MutedPurple,
                                onClick = { activityVis = v }
                            )
                        }
                    }
                    Text(if (isArabic) "افتراضي موافقة الأرشفة" else "Default archive consent", style = MaterialTheme.typography.labelMedium, color = WarmIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorialChip(
                            label = if (isArabic) "اسألني دائماً" else "Ask every time",
                            selected = defaultConsent == "ASK_EVERY_TIME",
                            accentColor = MutedPurple,
                            onClick = { defaultConsent = "ASK_EVERY_TIME" }
                        )
                        EditorialChip(
                            label = if (isArabic) "رفض افتراضي" else "Auto decline",
                            selected = defaultConsent == "AUTO_DECLINE",
                            accentColor = MutedPurple,
                            onClick = { defaultConsent = "AUTO_DECLINE" }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isArabic) "الإشعارات" else "Notifications", style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                        Switch(
                            checked = notifEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notifEnabled = enable
                                }
                            }
                        )
                    }
                    EditorialSecondaryButton(
                        text = if (isArabic) "حفظ تفضيلات الخصوصية" else "Save Privacy Preferences",
                        onClick = { onSavePrivacy(activityVis, defaultConsent, notifEnabled) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    EditorialSecondaryButton(
                        text = if (isArabic) "تخصيص الإشعارات وساعات الهدوء" else "Notification Preferences & Quiet Hours",
                        onClick = onOpenNotificationPrefs,
                        testTag = "settings_notif_prefs_btn",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!privateInfo?.email.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Private account: ${privateInfo!!.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmSecondaryText
                )
            }

            Spacer(Modifier.height(24.dp))
            EditorialSecondaryButton(
                text = stringResource(R.string.action_sign_out),
                onClick = onSignOut,
                testTag = "sign_out_button",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
