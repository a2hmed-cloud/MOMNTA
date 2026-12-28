package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.data.repository.SocialRepository
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.UserProfile

@Composable
fun ConnectionsScreen(
    isArabic: Boolean,
    currentUserId: String,
    connections: List<ConnectionEdge>,
    blocks: List<BlockRecord>,
    directoryProfiles: List<UserProfile>,
    conversations: List<Conversation>,
    shareableMoments: List<Moment> = emptyList(),
    onAcceptRequest: (String) -> Unit,
    onRemoveConnection: (String) -> Unit,
    onSendRequest: (UserProfile) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onMessageUser: (String, String) -> Unit,
    onCreateGroupConversation: (String, List<Pair<String, String>>) -> Unit = { _, _ -> },
    onOpenConversation: (String) -> Unit,
    selectedConversationId: String? = null,
    selectedConversationMessages: List<ChatMessage> = emptyList(),
    onSelectConversationForSplit: (String?) -> Unit = {},
    onSendSplitMessage: (Conversation, String) -> Unit = { _, _ -> },
    onShareMomentInSplit: (Conversation, Moment, String) -> Unit = { _, _, _ -> },
    onMarkSplitRead: (String, List<ChatMessage>) -> Unit = { _, _ -> },
    onOpenMoment: (String) -> Unit = {},
    onReportUser: (String, String) -> Unit = { _, _ -> }
) {
    val windowClass = LocalMomentaWindowClass.current
    val isExpanded = windowClass == MomentaWindowClass.EXPANDED

    var selectedTab by remember { mutableIntStateOf(0) }
    var conversationQuery by remember { mutableStateOf("") }
    var showNewGroupDialog by remember { mutableStateOf(false) }

    val blockedIds = blocks.map { it.blockedId }.toSet()
    val pendingIncoming = connections.filter { it.status == "PENDING" && it.targetId == currentUserId }
    val accepted = connections.filter { it.status == "ACCEPTED" }
    val connectedOrPendingIds = connections.flatMap { it.memberUids }.toSet()
    val suggestions = directoryProfiles.filter { it.userId !in connectedOrPendingIds && it.userId !in blockedIds }

    val filteredConversations = remember(conversations, conversationQuery, currentUserId) {
        val q = conversationQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter { conv ->
            val title = SocialRepository.resolveConversationTitle(conv, currentUserId).lowercase()
            title.contains(q) || conv.lastMessagePreview.lowercase().contains(q)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeutralAccent,
        unfocusedBorderColor = WarmBorder,
        focusedTextColor = WarmIvory,
        unfocusedTextColor = WarmIvory,
        focusedContainerColor = WarmElevatedSurface,
        unfocusedContainerColor = WarmElevatedSurface
    )

    val listContent: @Composable (Modifier) -> Unit = { listMod ->
        Column(modifier = listMod) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 10.dp)
            ) {
                Text(
                    text = if (isArabic) "الروابط والمحادثات" else "Connections",
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory
                )
                if (selectedTab == 2 && accepted.isNotEmpty()) {
                    IconButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier.testTag("new_group_chat_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GroupAdd,
                            contentDescription = if (isArabic) "محادثة جماعية جديدة" else "New group chat",
                            tint = MutedPurple
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                EditorialChip(
                    label = if (isArabic) "الروابط (${accepted.size})" else "People (${accepted.size})",
                    selected = selectedTab == 0,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("connections_tab_people")
                )
                EditorialChip(
                    label = if (isArabic) "الطلبات (${pendingIncoming.size})" else "Requests (${pendingIncoming.size})",
                    selected = selectedTab == 1,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("connections_tab_requests")
                )
                EditorialChip(
                    label = if (isArabic) "المحادثات (${conversations.size})" else "Messages (${conversations.size})",
                    selected = selectedTab == 2,
                    accentColor = MutedPurple,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.testTag("connections_tab_messages")
                )
            }

            if (selectedTab == 2) {
                OutlinedTextField(
                    value = conversationQuery,
                    onValueChange = { conversationQuery = it },
                    placeholder = {
                        Text(
                            text = if (isArabic) "ابحث في المحادثات…" else "Search conversations…",
                            color = WarmSecondaryText
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = NeutralAccent) },
                    trailingIcon = {
                        if (conversationQuery.isNotEmpty()) {
                            IconButton(onClick = { conversationQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = WarmSecondaryText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("conversation_search_input")
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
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
                        if (filteredConversations.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    title = if (conversationQuery.isNotBlank()) {
                                        if (isArabic) "لا توجد نتائج" else "No matching chats"
                                    } else {
                                        if (isArabic) "لا محادثات بعد" else "No conversations yet"
                                    },
                                    subtitle = if (isArabic) "تبقى المحادثات مستقلة حتى بعد إغلاق اللحظة أو أرشفتها." else "Conversations stay alive independently of any Moment's lifecycle."
                                )
                            }
                        } else {
                            items(filteredConversations, key = { it.id }) { conv ->
                                val title = SocialRepository.resolveConversationTitle(conv, currentUserId)
                                val isSelected = isExpanded && conv.id == selectedConversationId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) MutedPurple.copy(alpha = 0.14f) else WarmSurface,
                                    border = BorderStroke(1.dp, if (isSelected) MutedPurple else WarmBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (isExpanded) {
                                                onSelectConversationForSplit(conv.id)
                                            } else {
                                                onOpenConversation(conv.id)
                                            }
                                        }
                                        .testTag("conversation_row_${conv.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (conv.isGroupConversation) MutedPurple.copy(alpha = 0.22f)
                                                    else WarmElevatedSurface
                                                )
                                        ) {
                                            if (conv.isGroupConversation) {
                                                Icon(Icons.Rounded.Group, contentDescription = null, tint = MutedPurple, modifier = Modifier.size(20.dp))
                                            } else {
                                                Text(
                                                    text = title.take(1).uppercase().ifBlank { "M" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = WarmIvory
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = WarmIvory,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (conv.lastMessagePreview.isNotBlank()) {
                                                Text(
                                                    text = conv.lastMessagePreview,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = WarmSecondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = formatRelativeMomentTime(conv.updatedAt?.toDate()?.time ?: 0L, isArabic),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeutralAccent
                                            )
                                            if (conv.unreadCount > 0) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(MutedPurple)
                                                ) {
                                                    Text(
                                                        text = conv.unreadCount.coerceAtMost(99).toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WarmBlack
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
        }
    }

    if (isExpanded && selectedTab == 2) {
        // Tablet List-Detail split pane for Messages
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(WarmBlack)
        ) {
            listContent(Modifier.weight(0.42f).fillMaxHeight())
            VerticalDivider(color = WarmBorder)
            Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                val activeConv = conversations.firstOrNull { it.id == selectedConversationId }
                if (activeConv == null) {
                    EditorialEmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = if (isArabic) "اختر محادثة" else "Select a conversation",
                        subtitle = if (isArabic) "اختر محادثة من القائمة لعرض الرسائل ومشاركة اللحظات." else "Pick a conversation on the side to read and reply."
                    )
                } else {
                    ConversationScreen(
                        isArabic = isArabic,
                        currentUserId = currentUserId,
                        conversation = activeConv,
                        messages = selectedConversationMessages,
                        shareableMoments = shareableMoments,
                        embedded = true,
                        onBack = { onSelectConversationForSplit(null) },
                        onSendMessage = { text -> onSendSplitMessage(activeConv, text) },
                        onShareMoment = { m, note -> onShareMomentInSplit(activeConv, m, note) },
                        onOpenMoment = onOpenMoment,
                        onMarkRead = { msgs -> onMarkSplitRead(activeConv.id, msgs) },
                        onReportUser = onReportUser,
                        onBlockUser = onBlockUser
                    )
                }
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .background(WarmBlack)
        ) {
            listContent(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            )
        }
    }

    if (showNewGroupDialog) {
        var groupTitle by remember { mutableStateOf("") }
        val selectedMembers = remember { mutableStateListOf<String>() }

        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            containerColor = WarmSurface,
            title = { Text(if (isArabic) "محادثة جماعية جديدة" else "New group conversation", color = WarmIvory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { groupTitle = it.take(80) },
                        label = { Text(if (isArabic) "اسم المجموعة" else "Group name") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("new_group_title_input")
                    )
                    Text(
                        text = if (isArabic) "اختر المشاركين من روابطك" else "Select members from your connections",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeutralAccent
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.height(200.dp)
                    ) {
                        items(accepted, key = { it.id }) { edge ->
                            val otherId = if (edge.requesterId == currentUserId) edge.targetId else edge.requesterId
                            val otherName = (if (edge.requesterId == currentUserId) edge.targetName else edge.requesterName).ifBlank { "Member" }
                            val checked = otherId in selectedMembers
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedMembers.remove(otherId)
                                        else selectedMembers.add(otherId)
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (otherId !in selectedMembers) selectedMembers.add(otherId)
                                        } else selectedMembers.remove(otherId)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = MutedPurple, checkmarkColor = WarmBlack)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(otherName, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = groupTitle.trim().length >= 2 && selectedMembers.isNotEmpty(),
                    onClick = {
                        val members = accepted.mapNotNull { edge ->
                            val otherId = if (edge.requesterId == currentUserId) edge.targetId else edge.requesterId
                            val otherName = (if (edge.requesterId == currentUserId) edge.targetName else edge.requesterName).ifBlank { "Member" }
                            if (otherId in selectedMembers) otherId to otherName else null
                        }
                        onCreateGroupConversation(groupTitle.trim(), members)
                        showNewGroupDialog = false
                    },
                    modifier = Modifier.testTag("create_group_confirm_btn")
                ) {
                    Text(if (isArabic) "إنشاء" else "Create", color = WarmIvory)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = WarmSecondaryText)
                }
            }
        )
    }
}
