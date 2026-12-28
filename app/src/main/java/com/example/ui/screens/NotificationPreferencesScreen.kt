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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.firebase.FcmTokenManager
import com.example.domain.notifications.InterestSignalRecord
import com.example.domain.notifications.NotificationCategory
import com.example.domain.notifications.NotificationFrequency
import com.example.domain.notifications.NotificationIntelligenceEngine
import com.example.domain.notifications.NotificationPreferences
import com.example.domain.notifications.NotificationPriorityLevel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationPreferencesScreen(
    isArabic: Boolean,
    initialPrefs: NotificationPreferences,
    interestSignals: List<InterestSignalRecord>,
    onBack: () -> Unit,
    onSave: (NotificationPreferences) -> Unit
) {
    val palette = MomentaColors.current
    var prefs by remember(initialPrefs) { mutableStateOf(initialPrefs) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch { FcmTokenManager.syncCurrentToken(context.applicationContext) }
        }
    }

    fun ensurePushPermissionIfNeeded(enable: Boolean) {
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("notif_prefs_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Text(
                    text = if (isArabic) "تفضيلات الإشعارات الهادئة" else "Notification Preferences",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.primaryText
                )
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.elevatedSurface,
                border = BorderStroke(1.dp, palette.neutralAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(Icons.Outlined.SelfImprovement, contentDescription = null, tint = palette.neutralAccent)
                    Text(
                        text = if (isArabic) {
                            "تخدم الإشعارات حياتك ولا تنافس انتباهك. نمنع التكرار ونحترم ساعات الهدوء دون إلحاح مصطنع."
                        } else {
                            "Notifications serve your life rather than compete for it. We group updates, respect quiet hours, and avoid artificial urgency."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = if (isArabic) "ساعات الهدوء والتجميع" else "Quiet Hours & Delivery",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = palette.mutedPurple)
                            Column {
                                Text(if (isArabic) "تفعيل ساعات الهدوء" else "Quiet hours", style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                                Text(
                                    text = if (isArabic) "من ${formatHour(prefs.quietStartHour)} إلى ${formatHour(prefs.quietEndHour)}"
                                    else "From ${formatHour(prefs.quietStartHour)} to ${formatHour(prefs.quietEndHour)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                            }
                        }
                        Switch(
                            checked = prefs.quietHoursEnabled,
                            onCheckedChange = { prefs = prefs.copy(quietHoursEnabled = it) },
                            modifier = Modifier.testTag("quiet_hours_switch")
                        )
                    }
                    if (prefs.quietHoursEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorialChip(
                                label = if (isArabic) "البداية: ${formatHour(prefs.quietStartHour)}" else "Start: ${formatHour(prefs.quietStartHour)}",
                                onClick = {
                                    prefs = prefs.copy(quietStartHour = (prefs.quietStartHour + 1L) % 24L)
                                }
                            )
                            EditorialChip(
                                label = if (isArabic) "النهاية: ${formatHour(prefs.quietEndHour)}" else "End: ${formatHour(prefs.quietEndHour)}",
                                onClick = {
                                    prefs = prefs.copy(quietEndHour = (prefs.quietEndHour + 1L) % 24L)
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = palette.border)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isArabic) "تجميع الإشعارات المتشابهة" else "Group similar activity", style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                            Text(
                                text = if (isArabic) "يدمج المساهمات والتجاوبات لنفس اللحظة." else "Bundles repeated activity on the same Moment.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                        Switch(
                            checked = prefs.groupingEnabled,
                            onCheckedChange = { prefs = prefs.copy(groupingEnabled = it) },
                            modifier = Modifier.testTag("grouping_switch")
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorialChip(
                            label = if (isArabic) "وقت الملخص: ${formatHour(prefs.digestHour)}" else "Digest: ${formatHour(prefs.digestHour)}",
                            onClick = { prefs = prefs.copy(digestHour = (prefs.digestHour + 2L) % 24L) }
                        )
                        EditorialChip(
                            label = if (isArabic) "حد يومي للاكتشاف: ${prefs.maxDailyInterestPushes}" else "Interest cap: ${prefs.maxDailyInterestPushes}/day",
                            onClick = { prefs = prefs.copy(maxDailyInterestPushes = (prefs.maxDailyInterestPushes + 1L) % 6L) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (isArabic) "التحكم التفصيلي حسب الفئة" else "Category Controls",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NotificationCategory.entries.forEach { category ->
                    val catPref = prefs.forCategory(category)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(category.label(isArabic), style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                            Text(category.desc(isArabic), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (isArabic) "داخل التطبيق" else "In-app", style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                                    Switch(
                                        checked = catPref.inAppEnabled,
                                        onCheckedChange = {
                                            prefs = prefs.withCategory(category, catPref.copy(inAppEnabled = it))
                                        }
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (isArabic) "دفع فوري" else "Push", style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                                    Switch(
                                        checked = catPref.pushEnabled,
                                        onCheckedChange = { enabled ->
                                            ensurePushPermissionIfNeeded(enabled)
                                            prefs = prefs.withCategory(category, catPref.copy(pushEnabled = enabled))
                                        }
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                NotificationFrequency.entries.forEach { freq ->
                                    EditorialChip(
                                        label = freq.label(isArabic),
                                        selected = catPref.frequencyEnum == freq,
                                        accentColor = palette.mutedPurple,
                                        onClick = {
                                            prefs = prefs.withCategory(category, catPref.copy(frequency = freq.name))
                                        }
                                    )
                                }
                                NotificationPriorityLevel.entries.forEach { pri ->
                                    EditorialChip(
                                        label = pri.label(isArabic),
                                        selected = catPref.priorityEnum == pri,
                                        accentColor = palette.neutralAccent,
                                        onClick = {
                                            prefs = prefs.withCategory(category, catPref.copy(priority = pri.name))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (interestSignals.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = if (isArabic) "اهتماماتك المرصودة (خاصة بك فقط)" else "Observed Interests (Private to you)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.neutralAccent
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    interestSignals.take(8).forEach { sig ->
                        val strength = NotificationIntelligenceEngine.classifyInterest(sig.weightedScore, sig.eventCount)
                        EditorialChip(
                            label = "${sig.topic} · ${strength.label(isArabic)}",
                            selected = NotificationIntelligenceEngine.isEligibleForInterestNotification(sig.weightedScore, sig.eventCount),
                            accentColor = palette.mutedPurple
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            EditorialPrimaryButton(
                text = if (isArabic) "حفظ التفضيلات" else "Save Preferences",
                onClick = { onSave(prefs) },
                testTag = "save_notif_prefs_btn"
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun formatHour(hour: Long): String {
    val h = hour.coerceIn(0L, 23L)
    return "%02d:00".format(h)
}
