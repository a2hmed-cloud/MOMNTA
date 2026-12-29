package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.domain.model.AppNotification
import com.example.domain.notifications.NotificationCategory
import com.example.domain.notifications.NotificationIntelligenceEngine

@Composable
fun NotificationsScreen(
    isArabic: Boolean,
    notifications: List<AppNotification>,
    groupingEnabled: Boolean = true,
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    onOpenNotification: (AppNotification) -> Unit,
    onOpenUserProfile: (String) -> Unit = {}
) {
    val palette = MomentaColors.current
    var selectedCategory by remember { mutableStateOf<NotificationCategory?>(null) }

    val filtered = remember(notifications, selectedCategory) {
        if (selectedCategory == null) notifications
        else notifications.filter { n ->
            val cat = NotificationCategory.safeFrom(
                n.category.ifBlank { NotificationCategory.fromNotificationKind(n.kind).name }
            )
            cat == selectedCategory
        }
    }

    val groups = remember(filtered, groupingEnabled) {
        NotificationIntelligenceEngine.groupNotifications(filtered, groupingEnabled)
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
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                    }
                    Text(
                        text = if (isArabic) "الإشعارات" else "Notifications",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.primaryText
                    )
                }
                Row {
                    if (notifications.any { !it.read }) {
                        IconButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notif_mark_all_read_btn")
                        ) {
                            Icon(Icons.Outlined.DoneAll, contentDescription = "Mark all read", tint = palette.neutralAccent)
                        }
                    }
                    IconButton(
                        onClick = onOpenPreferences,
                        modifier = Modifier.testTag("notif_open_prefs_btn")
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Notification preferences", tint = palette.primaryText)
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    EditorialChip(
                        label = if (isArabic) "الكل" else "All",
                        selected = selectedCategory == null,
                        accentColor = palette.mutedPurple,
                        onClick = { selectedCategory = null }
                    )
                }
                items(NotificationCategory.entries) { cat ->
                    EditorialChip(
                        label = cat.label(isArabic),
                        selected = selectedCategory == cat,
                        accentColor = palette.mutedPurple,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat }
                    )
                }
            }

            if (groups.isEmpty()) {
                EditorialEmptyState(
                    icon = Icons.Outlined.NotificationsNone,
                    title = if (isArabic) "هدوء تام" else "All quiet",
                    subtitle = if (isArabic) {
                        "ستصلك هنا تحديثات لحظاتك والمساهمات والتفرّعات وطلبات موافقة الأرشيف."
                    } else {
                        "Archive consent requests, contributions, Ripples, and messages appear quietly here."
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(groups, key = { it.groupKey }) { group ->
                        val n = group.representative
                        val isUnread = group.unreadCount > 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, if (isUnread) palette.mutedPurple.copy(alpha = 0.55f) else palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenNotification(n) }
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (n.descendantActivity) {
                                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            text = if (group.items.size > 1) {
                                                "${n.title} (+${group.items.size - 1})"
                                            } else n.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.primaryText
                                        )
                                    }
                                    Text(
                                        text = formatRelativeMomentTime(n.createdAt?.toDate()?.time ?: 0L, isArabic),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.neutralAccent
                                    )
                                }
                                if (n.body.isNotBlank()) {
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                }
                                if (n.actorId.isNotBlank()) {
                                    EditorialChip(
                                        label = n.actorName.ifBlank { if (isArabic) "عرض الملف" else "View profile" },
                                        accentColor = palette.mutedPurple,
                                        onClick = { onOpenUserProfile(n.actorId) },
                                        modifier = Modifier.testTag("notif_actor_${n.id}")
                                    )
                                }
                                if (n.descendantActivity || n.reason.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = palette.elevatedSurface
                                    ) {
                                        Text(
                                            text = if (n.reason.isNotBlank()) {
                                                n.reason
                                            } else if (isArabic) {
                                                "نشاط فرع لاحق مرتبط بلحظتك الأصلية"
                                            } else {
                                                "Descendant branch activity in your Moment lineage"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.neutralAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (hasMore) {
                        item(key = "notifications_load_more") {
                            ShowMoreArrowButton(
                                label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                onClick = onLoadMore,
                                testTag = "notifications_show_more_btn"
                            )
                        }
                    }
                }
            }
        }
    }
}
