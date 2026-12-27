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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.domain.model.AppNotification

@Composable
fun NotificationsScreen(
    isArabic: Boolean,
    notifications: List<AppNotification>,
    onBack: () -> Unit,
    onOpenNotification: (AppNotification) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = WarmIvory)
                }
                Text(
                    text = if (isArabic) "الإشعارات" else "Notifications",
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmIvory
                )
            }
            if (notifications.isEmpty()) {
                EditorialEmptyState(
                    icon = Icons.Outlined.NotificationsNone,
                    title = if (isArabic) "هدوء تام" else "All quiet",
                    subtitle = if (isArabic) "ستصلك هنا طلبات موافقة الأرشيف والتجاوبات وطلبات الروابط." else "Archive consent requests, ripples, and connection notes appear here."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { it.id }) { n ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmSurface,
                            border = BorderStroke(1.dp, if (!n.read) MutedPurple.copy(alpha = 0.55f) else WarmBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenNotification(n) }
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
                                    Text(
                                        text = formatRelativeMomentTime(n.createdAt?.toDate()?.time ?: 0L, isArabic),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeutralAccent
                                    )
                                }
                                if (n.body.isNotBlank()) {
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = WarmSecondaryText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
