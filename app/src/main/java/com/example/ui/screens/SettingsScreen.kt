package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.common.AppLanguageMode
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.ThemeMode
import com.example.core.firebase.FcmTokenManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.core.preferences.AppIconOption
import com.example.core.update.UpdateUiState
import com.example.domain.model.UserPrivateInfo
import com.example.domain.model.UserProfile
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isArabic: Boolean,
    currentLanguage: AppLanguage,
    languageMode: AppLanguageMode,
    themeMode: ThemeMode,
    profile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    onBack: () -> Unit,
    onLanguageModeChange: (AppLanguageMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    selectedAppIcon: AppIconOption = AppIconOption.OBSIDIAN,
    onAppIconChange: (AppIconOption) -> Unit = {},
    onSaveProfile: (String, String, String, AppLanguage, List<String>) -> Unit,
    onSavePrivacy: (String, String, Boolean) -> Unit,
    onOpenNotificationPrefs: () -> Unit = {},
    updateState: UpdateUiState? = null,
    onCheckUpdates: () -> Unit = {},
    onToggleUpdateMobileData: (Boolean) -> Unit = {},
    onStartOrRetryUpdateDownload: () -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onInstallUpdateNow: () -> Unit = {},
    onConfirmUpdateInAndroid: (android.content.Intent?) -> Unit = {},
    onOpenUnknownSources: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val palette = MomentaColors.current
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var pseudonym by remember(profile?.pseudonym) { mutableStateOf(profile?.pseudonym.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var activityVis by remember(privateInfo?.activityVisibility) { mutableStateOf(privateInfo?.activityVisibility ?: "CONNECTIONS") }
    var defaultConsent by remember(privateInfo?.defaultArchiveConsent) { mutableStateOf(privateInfo?.defaultArchiveConsent ?: "ASK_EVERY_TIME") }
    var notifEnabled by remember(privateInfo?.notificationsEnabled) { mutableStateOf(privateInfo?.notificationsEnabled ?: true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifEnabled = granted
        if (granted) {
            scope.launch { FcmTokenManager.syncCurrentToken(context.applicationContext) }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.primaryText
                )
            }

            // Appearance / Theme selector
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.settings_appearance),
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorialChip(
                    label = stringResource(R.string.theme_system),
                    selected = themeMode == ThemeMode.SYSTEM,
                    icon = Icons.Outlined.SettingsBrightness,
                    accentColor = palette.mutedPurple,
                    onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                    modifier = Modifier.testTag("settings_theme_system")
                )
                EditorialChip(
                    label = stringResource(R.string.theme_light),
                    selected = themeMode == ThemeMode.LIGHT,
                    icon = Icons.Outlined.LightMode,
                    accentColor = palette.mutedPurple,
                    onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                    modifier = Modifier.testTag("settings_theme_light")
                )
                EditorialChip(
                    label = stringResource(R.string.theme_dark),
                    selected = themeMode == ThemeMode.DARK,
                    icon = Icons.Outlined.DarkMode,
                    accentColor = palette.mutedPurple,
                    onClick = { onThemeModeChange(ThemeMode.DARK) },
                    modifier = Modifier.testTag("settings_theme_dark")
                )
            }

            // Selectable Launcher App Icon
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = palette.border)
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "أيقونة التطبيق" else "App Icon",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isArabic) "اختار شكل الأيقونة اللي يظهر على شاشة موبايلك." else "Choose the icon style shown on your home screen.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                AppIconOption.entries.forEach { option ->
                    val isSelected = selectedAppIcon == option
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onAppIconChange(option) }
                            .padding(vertical = 4.dp)
                            .testTag("settings_app_icon_${option.code.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) palette.mutedPurple else palette.border
                                ),
                                modifier = Modifier.size(62.dp)
                            ) {
                                Image(
                                    painter = painterResource(option.previewRes),
                                    contentDescription = if (isArabic) option.labelAr else option.labelEn,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isSelected) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(palette.mutedPurple)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = palette.onAccentLight,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isArabic) option.labelAr else option.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) palette.primaryText else palette.secondaryText,
                            maxLines = 1
                        )
                    }
                }
            }

            // Language & Direction (4 modes: Automatic, Egyptian Arabic, Standard Arabic, English)
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = palette.border)
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.settings_language),
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    AppLanguageMode.AUTO to R.string.lang_auto,
                    AppLanguageMode.AR_EG to R.string.lang_ar_eg,
                    AppLanguageMode.AR to R.string.lang_ar,
                    AppLanguageMode.EN to R.string.lang_en
                ).forEach { (mode, labelRes) ->
                    EditorialChip(
                        label = stringResource(labelRes),
                        selected = languageMode == mode,
                        accentColor = palette.mutedPurple,
                        onClick = { onLanguageModeChange(mode) },
                        modifier = Modifier.testTag("settings_lang_${mode.code.lowercase()}")
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.lang_auto_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )

            // Hybrid identity
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = palette.border)
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "الهوية الهجينة" else "Hybrid Identity",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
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

            // Privacy & Archive Defaults
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = palette.border)
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "الخصوصية والموافقة" else "Privacy & Archive Defaults",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(if (isArabic) "ظهور النشاط" else "Activity visibility", style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLIC", "CONNECTIONS", "PRIVATE").forEach { v ->
                            EditorialChip(
                                label = v.lowercase().replaceFirstChar { it.uppercase() },
                                selected = activityVis == v,
                                accentColor = palette.mutedPurple,
                                onClick = { activityVis = v }
                            )
                        }
                    }
                    Text(if (isArabic) "افتراضي موافقة الأرشفة" else "Default archive consent", style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorialChip(
                            label = if (isArabic) "اسألني دائماً" else "Ask every time",
                            selected = defaultConsent == "ASK_EVERY_TIME",
                            accentColor = palette.mutedPurple,
                            onClick = { defaultConsent = "ASK_EVERY_TIME" }
                        )
                        EditorialChip(
                            label = if (isArabic) "رفض افتراضي" else "Auto decline",
                            selected = defaultConsent == "AUTO_DECLINE",
                            accentColor = palette.mutedPurple,
                            onClick = { defaultConsent = "AUTO_DECLINE" }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isArabic) "الإشعارات" else "Notifications", style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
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
                    color = palette.secondaryText
                )
            }

            if (updateState != null) {
                Spacer(Modifier.height(22.dp))
                HorizontalDivider(color = palette.border)
                Spacer(Modifier.height(18.dp))
                UpdateSettingsCard(
                    state = updateState,
                    language = currentLanguage,
                    onCheckNow = onCheckUpdates,
                    onToggleMobileData = onToggleUpdateMobileData,
                    onStartOrRetryDownload = onStartOrRetryUpdateDownload,
                    onCancelDownload = onCancelUpdateDownload,
                    onInstallNow = onInstallUpdateNow,
                    onConfirmInAndroid = onConfirmUpdateInAndroid,
                    onOpenUnknownSources = onOpenUnknownSources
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
