package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MomentaColors
import com.example.domain.model.AppNotification
import kotlinx.coroutines.delay

/**
 * Pure filtering logic for the in-app top popup banner.
 * Only allows newly arriving unread MESSAGE (outside active chat) and CONNECTION_REQUEST events.
 */
fun selectInAppBannerCandidate(
    notifications: List<AppNotification>,
    seenIds: Set<String>,
    sessionStartedAtMs: Long,
    activeConversationId: String?,
    appInForeground: Boolean
): AppNotification? {
    if (!appInForeground) return null
    val activeClean = activeConversationId?.trim().orEmpty()
    return notifications
        .asSequence()
        .filter { !it.read && it.id.isNotBlank() && it.id !in seenIds }
        .filter { it.kind == "MESSAGE" || it.kind == "CONNECTION_REQUEST" }
        .filter { n ->
            val createdMs = n.createdAt?.toDate()?.time ?: 0L
            // Ignore historical items from before this foreground session began.
            createdMs >= sessionStartedAtMs - 2_000L
        }
        .filter { n ->
            !(n.kind == "MESSAGE" && activeClean.isNotBlank() && n.targetId.trim() == activeClean)
        }
        .maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
}

data class InAppBannerPayload(
    val notification: AppNotification,
    val title: String,
    val body: String
)

@Composable
fun InAppNotificationBanner(
    payload: InAppBannerPayload?,
    isArabic: Boolean,
    onOpen: (AppNotification) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MomentaColors.current
    var dragAccumulated by remember(payload?.notification?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(payload?.notification?.id) {
        if (payload != null) {
            delay(4_500L)
            onDismiss()
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AnimatedVisibility(
            visible = payload != null,
            enter = slideInVertically(
                initialOffsetY = { -it - 40 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { -it - 40 },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut()
        ) {
            val current = payload ?: return@AnimatedVisibility
            val isMessage = current.notification.kind == "MESSAGE"
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.elevatedSurface,
                border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .shadow(12.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .pointerInput(current.notification.id) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragAccumulated < -48f) {
                                    onDismiss()
                                }
                                dragAccumulated = 0f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount < 0f) dragAccumulated += dragAmount
                            }
                        )
                    }
                    .clickable {
                        onOpen(current.notification)
                        onDismiss()
                    }
                    .testTag("in_app_notification_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.mutedPurple.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = if (isMessage) Icons.Outlined.ChatBubbleOutline else Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            tint = palette.mutedPurple,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = current.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("in_app_banner_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = if (isArabic) "إغلاق" else "Dismiss",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
