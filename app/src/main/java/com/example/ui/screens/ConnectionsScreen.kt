package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.domain.model.BlockRecord
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.UserProfile

@Composable
fun ConnectionsScreen(
    isArabic: Boolean,
    currentUserId: String,
    connections: List<ConnectionEdge>,
    blocks: List<BlockRecord>,
    directoryProfiles: List<UserProfile>,
    conversations: List<Conversation>,
    onAcceptRequest: (String) -> Unit,
    onRemoveConnection: (String) -> Unit,
    onSendRequest: (UserProfile) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onMessageUser: (String, String) -> Unit,
    onOpenConversation: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val blockedIds = blocks.map { it.blockedId }.toSet()
    val pendingIncoming = connections.filter { it.status == "PENDING" && it.targetId == currentUserId }
    val accepted = connections.filter { it.status == "ACCEPTED" }
    val connectedOrPendingIds = connections.flatMap { it.memberUids }.toSet()
    val suggestions = directoryProfiles.filter { it.userId !in connectedOrPendingIds && it.userId !in blockedIds }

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
            Text(
                text = if (isArabic) "الروابط والمحادثات" else "Connections",
                style = MaterialTheme.typography.headlineMedium,
                color = WarmIvory,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                EditorialChip(
                    label = if (isArabic) "الروابط (${accepted.size})" else "People (${accepted.size})",
                    selected = selectedTab == 0,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 0 }
                )
                EditorialChip(
                    label = if (isArabic) "الطلبات (${pendingIncoming.size})" else "Requests (${pendingIncoming.size})",
                    selected = selectedTab == 1,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 1 }
                )
                EditorialChip(
                    label = if (isArabic) "المحادثات (${conversations.size})" else "Messages (${conversations.size})",
                    selected = selectedTab == 2,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 2 }
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (accepted.isEmpty() && suggestions.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PeopleOutline,
                                    title = if (isArabic) "روابط ذات معنى" else "Meaningful connections",
                                    subtitle = if (isArabic) "لا عدّادات متابعين هنا — تواصل مع الأشخاص الذين يشاركونك لحظات حية." else "No follower scoreboards here — connect with people who share living Moments."
                                )
                            }
                        } else {
                            if (accepted.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isArabic) "روابطك" else "Connected",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeutralAccent
                                    )
                                }
                                items(accepted, key = { it.id }) { edge ->
                                    val otherId = if (edge.requesterId == currentUserId) edge.targetId else edge.requesterId
                                    val otherName = if (edge.requesterId == currentUserId) edge.targetName else edge.requesterName
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = WarmSurface,
                                        border = BorderStroke(1.dp, WarmBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(otherName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                                Text(if (isArabic) "رابط موثوق" else "Connected", style = MaterialTheme.typography.labelSmall, color = NeutralAccent)
                                            }
                                            Row {
                                                IconButton(onClick = { onMessageUser(otherId, otherName.ifBlank { "Member" }) }) {
                                                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Message", tint = WarmIvory)
                                                }
                                                IconButton(onClick = { onBlockUser(otherId) }) {
                                                    Icon(Icons.Outlined.Block, contentDescription = "Block", tint = WarmSecondaryText)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (suggestions.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (isArabic) "أشخاص على MOMENTA" else "Discover people",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeutralAccent
                                    )
                                }
                                items(suggestions, key = { it.userId }) { profile ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = WarmSurface,
                                        border = BorderStroke(1.dp, WarmBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                                if (profile.pseudonym.isNotBlank()) {
                                                    Text("@${profile.pseudonym}", style = MaterialTheme.typography.labelSmall, color = WarmSecondaryText)
                                                }
                                                if (profile.bio.isNotBlank()) {
                                                    Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = WarmSecondaryText, maxLines = 2)
                                                }
                                            }
                                            IconButton(
                                                onClick = { onSendRequest(profile) },
                                                modifier = Modifier.testTag("connect_btn_${profile.userId}")
                                            ) {
                                                Icon(Icons.Outlined.PersonAdd, contentDescription = "Request connection", tint = MutedPurple)
                                            }
                                        }
                                    }
                                }
                            }
                            if (blocks.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(8.dp))
                                    Text(if (isArabic) "المحظورون" else "Blocked", style = MaterialTheme.typography.labelLarge, color = WarmSecondaryText)
                                }
                                items(blocks, key = { it.id }) { block ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WarmSurface,
                                        border = BorderStroke(1.dp, WarmBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(block.blockedId.take(16), style = MaterialTheme.typography.bodySmall, color = WarmSecondaryText)
                                            EditorialChip(label = if (isArabic) "إلغاء الحظر" else "Unblock", onClick = { onUnblockUser(block.blockedId) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (pendingIncoming.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PeopleOutline,
                                    title = if (isArabic) "لا طلبات معلّقة" else "No pending requests",
                                    subtitle = if (isArabic) "ستظهر هنا طلبات التواصل الواردة." else "Incoming connection requests will appear here."
                                )
                            }
                        } else {
                            items(pendingIncoming, key = { it.id }) { edge ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = WarmSurface,
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Text(edge.requesterName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                        if (edge.note.isNotBlank()) {
                                            Text(edge.note, style = MaterialTheme.typography.bodySmall, color = WarmSecondaryText)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            EditorialChip(
                                                label = if (isArabic) "قبول" else "Accept",
                                                selected = true,
                                                accentColor = MutedPurple,
                                                onClick = { onAcceptRequest(edge.id) }
                                            )
                                            EditorialChip(
                                                label = if (isArabic) "تجاهل" else "Decline",
                                                onClick = { onRemoveConnection(edge.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (conversations.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    title = if (isArabic) "لا محادثات بعد" else "No conversations yet",
                                    subtitle = if (isArabic) "تبقى المحادثات مستقلة حتى بعد إغلاق اللحظة أو أرشفتها." else "Conversations stay alive independently of any Moment's lifecycle."
                                )
                            }
                        } else {
                            items(conversations, key = { it.id }) { conv ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = WarmSurface,
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenConversation(conv.id) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(conv.title, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                            if (conv.lastMessagePreview.isNotBlank()) {
                                                Text(conv.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = WarmSecondaryText, maxLines = 1)
                                            }
                                        }
                                        Text(
                                            text = formatRelativeMomentTime(conv.updatedAt?.toDate()?.time ?: 0L, isArabic),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeutralAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
