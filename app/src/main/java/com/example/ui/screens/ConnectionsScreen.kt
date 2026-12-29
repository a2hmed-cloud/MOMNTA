package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.data.repository.PeerVerificationInfo
import com.example.data.repository.SocialRepository
import android.graphics.Bitmap
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.ConnectionRelationship
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.UserProfile
import com.example.core.preferences.ChatCategory
import com.example.core.preferences.ChatOrganizationState
import com.example.core.preferences.ResolvedChatPreview
import com.example.core.preferences.sortConversationsByRecent
import com.example.domain.model.resolveConnectionRelationship
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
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
    onOpenUserProfile: (String) -> Unit = {},
    selectedConversationId: String? = null,
    selectedConversationMessages: List<ChatMessage> = emptyList(),
    onSelectConversationForSplit: (String?) -> Unit = {},
    onSendSplitMessage: (Conversation, String) -> Unit = { _, _ -> },
    onSendSplitImageMessage: (Conversation, String, String) -> Unit = { _, _, _ -> },
    onSendSplitVoiceMessage: (Conversation, String, Long, String) -> Unit = { _, _, _, _ -> },
    onLoadChatImageBitmap: suspend (ChatMessage) -> Bitmap? = { null },
    onLoadChatAudioFile: suspend (ChatMessage, File) -> File? = { _, _ -> null },
    onRetrySplitMessage: (Conversation, ChatMessage) -> Unit = { _, _ -> },
    onShareMomentInSplit: (Conversation, Moment, String) -> Unit = { _, _, _ -> },
    onMarkSplitRead: (String, List<ChatMessage>) -> Unit = { _, _ -> },
    onClearSplitUnread: (Conversation) -> Unit = {},
    onLoadPeerVerification: (String, (PeerVerificationInfo?) -> Unit) -> Unit = { _, cb -> cb(null) },
    onMarkPeerVerified: (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onOpenMoment: (String) -> Unit = {},
    onReportUser: (String, String) -> Unit = { _, _ -> },
    hasMoreDirectory: Boolean = false,
    onLoadMoreDirectory: () -> Unit = {},
    splitHasMoreMessages: Boolean = false,
    onLoadMoreSplitMessages: () -> Unit = {},
    splitWallpaperPath: String? = null,
    onSetSplitWallpaper: (String?) -> Unit = {},
    onToggleSplitReaction: (String, String) -> Unit = { _, _ -> },
    onSplitPresenceChanged: (String, Boolean) -> Unit = { _, _ -> },
    onSendSplitReplyMessage: ((Conversation, String, ChatMessage) -> Unit)? = null,
    chatAppearance: com.example.core.preferences.ChatAppearanceSettings = com.example.core.preferences.ChatAppearanceSettings(),
    onBubbleShapeChange: (com.example.core.preferences.ChatBubbleShape) -> Unit = {},
    onBubbleThemeChange: (com.example.core.preferences.ChatBubbleTheme) -> Unit = {},
    onWallpaperPresetChange: (com.example.core.preferences.ChatWallpaperPreset) -> Unit = {},
    chatOrganization: ChatOrganizationState = ChatOrganizationState(),
    chatPreviews: Map<String, ResolvedChatPreview> = emptyMap(),
    onEnsurePreviewsLoaded: (List<Conversation>) -> Unit = {},
    onAddChatCategory: (String) -> Unit = {},
    onRenameChatCategory: (String, String) -> Unit = { _, _ -> },
    onDeleteChatCategory: (String) -> Unit = {},
    onAssignConversationCategory: (String, String?) -> Unit = { _, _ -> },
    onSaveCustomNickname: (String, String?) -> Unit = { _, _ -> },
    initialTab: Int? = null,
    onInitialTabConsumed: () -> Unit = {}
) {
    val palette = MomentaColors.current
    val windowClass = LocalMomentaWindowClass.current
    val isExpanded = windowClass == MomentaWindowClass.EXPANDED

    var selectedTab by remember { mutableIntStateOf(0) }
    var conversationQuery by remember { mutableStateOf("") }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    // Category filter: null = All, "__UNREAD__" = Unread, else categoryId
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var managingConversation by remember { mutableStateOf<Conversation?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ChatCategory?>(null) }

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            selectedTab = initialTab.coerceIn(0, 2)
            onInitialTabConsumed()
        }
    }

    LaunchedEffect(chatOrganization.categories) {
        val activeFilter = selectedCategoryFilter
        if (activeFilter != null && activeFilter != "__UNREAD__" &&
            chatOrganization.categories.none { it.id == activeFilter }
        ) {
            selectedCategoryFilter = null
        }
    }

    LaunchedEffect(selectedTab, conversations) {
        if (selectedTab == 2 && conversations.isNotEmpty()) {
            onEnsurePreviewsLoaded(conversations)
        }
    }

    val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }
    val pendingIncoming = remember(connections, currentUserId) {
        connections.filter { it.status == "PENDING" && it.targetId == currentUserId }
    }
    val pendingOutgoing = remember(connections, currentUserId) {
        connections.filter { it.status == "PENDING" && it.requesterId == currentUserId }
    }
    val accepted = remember(connections) {
        connections.filter { it.status == "ACCEPTED" }
    }
    val acceptedIds = remember(accepted) { accepted.flatMap { it.memberUids }.toSet() }
    val suggestions = remember(directoryProfiles, acceptedIds, blockedIds, currentUserId) {
        directoryProfiles.filter { it.userId != currentUserId && it.userId !in acceptedIds && it.userId !in blockedIds }
    }
    val unreadConversationCount = remember(conversations, currentUserId) {
        conversations.count { it.unreadCountFor(currentUserId) > 0L }
    }

    val filteredConversations = remember(
        conversations,
        conversationQuery,
        selectedCategoryFilter,
        chatOrganization,
        chatPreviews,
        currentUserId
    ) {
        val q = conversationQuery.trim().lowercase()
        val byCategory = when (selectedCategoryFilter) {
            null -> conversations
            "__UNREAD__" -> conversations.filter { it.unreadCountFor(currentUserId) > 0L }
            else -> conversations.filter { chatOrganization.categoryFor(it.id) == selectedCategoryFilter }
        }
        val byQuery = if (q.isEmpty()) byCategory else byCategory.filter { conv ->
            val displayTitle = chatOrganization.resolveDisplayTitle(conv, currentUserId).lowercase()
            val originalTitle = SocialRepository.resolveConversationTitle(conv, currentUserId).lowercase()
            val previewText = chatPreviews[conv.id]?.text?.lowercase().orEmpty()
            val plainFallback = if (!conv.encrypted) conv.lastMessagePreview.lowercase() else ""
            displayTitle.contains(q) || originalTitle.contains(q) || previewText.contains(q) || plainFallback.contains(q)
        }
        sortConversationsByRecent(byQuery)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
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
                    color = palette.primaryText
                )
                if (selectedTab == 2 && accepted.isNotEmpty()) {
                    IconButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier.testTag("new_group_chat_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GroupAdd,
                            contentDescription = if (isArabic) "محادثة جماعية جديدة" else "New group chat",
                            tint = palette.mutedPurple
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
                    accentColor = palette.mutedPurple,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("connections_tab_people")
                )
                EditorialChip(
                    label = if (isArabic) "الطلبات (${pendingIncoming.size + pendingOutgoing.size})" else "Requests (${pendingIncoming.size + pendingOutgoing.size})",
                    selected = selectedTab == 1,
                    accentColor = palette.mutedPurple,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("connections_tab_requests")
                )
                EditorialChip(
                    label = if (isArabic) "المحادثات (${conversations.size})" else "Messages (${conversations.size})",
                    selected = selectedTab == 2,
                    accentColor = palette.mutedPurple,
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
                            color = palette.secondaryText
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.neutralAccent) },
                    trailingIcon = {
                        if (conversationQuery.isNotEmpty()) {
                            IconButton(onClick = { conversationQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = palette.secondaryText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("conversation_search_input")
                )

                // Local-only category filter chips (0 Firestore reads/writes)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    EditorialChip(
                        label = if (isArabic) "الكل" else "All",
                        selected = selectedCategoryFilter == null,
                        accentColor = palette.mutedPurple,
                        onClick = { selectedCategoryFilter = null },
                        modifier = Modifier.testTag("chat_cat_filter_all")
                    )
                    EditorialChip(
                        label = if (unreadConversationCount > 0) {
                            if (isArabic) "غير مقروءة ($unreadConversationCount)" else "Unread ($unreadConversationCount)"
                        } else {
                            if (isArabic) "غير مقروءة" else "Unread"
                        },
                        selected = selectedCategoryFilter == "__UNREAD__",
                        accentColor = palette.mutedPurple,
                        onClick = { selectedCategoryFilter = "__UNREAD__" },
                        modifier = Modifier.testTag("chat_cat_filter_unread")
                    )
                    chatOrganization.categories.forEach { cat ->
                        val catSelected = selectedCategoryFilter == cat.id
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (catSelected) palette.mutedPurple.copy(alpha = 0.22f) else palette.elevatedSurface,
                            border = BorderStroke(1.dp, if (catSelected) palette.mutedPurple else palette.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .combinedClickable(
                                    onClick = { selectedCategoryFilter = cat.id },
                                    onLongClick = {
                                        editingCategory = cat
                                        showCategoryDialog = true
                                    }
                                )
                                .testTag("chat_cat_filter_${cat.id}")
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (catSelected) palette.primaryText else palette.secondaryText,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                    if (chatOrganization.categories.size < ChatOrganizationState.MAX_CATEGORIES) {
                        EditorialChip(
                            label = if (isArabic) "جديد" else "New",
                            selected = false,
                            icon = Icons.Outlined.Add,
                            accentColor = palette.mutedPurple,
                            onClick = {
                                editingCategory = null
                                showCategoryDialog = true
                            },
                            modifier = Modifier.testTag("chat_cat_add_btn")
                        )
                    }
                }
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
                                    subtitle = if (isArabic) "تواصل مع الأشخاص الذين يشاركونك لحظات حية لبناء روابط موثوقة." else "Build mutual connections with people who share living Moments."
                                )
                            }
                        } else {
                            if (accepted.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isArabic) "روابطك" else "Connected",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.neutralAccent
                                    )
                                }
                                items(accepted, key = { it.id }) { edge ->
                                    val otherId = if (edge.requesterId == currentUserId) edge.targetId else edge.requesterId
                                    val otherName = if (edge.requesterId == currentUserId) edge.targetName else edge.requesterName
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { if (otherId.isNotBlank()) onOpenUserProfile(otherId) }
                                            .testTag("connected_user_card_$otherId")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(otherName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                                Text(if (isArabic) "رابط موثوق" else "Connected", style = MaterialTheme.typography.labelSmall, color = palette.neutralAccent)
                                            }
                                            Row {
                                                IconButton(onClick = { onMessageUser(otherId, otherName.ifBlank { "Member" }) }) {
                                                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Message", tint = palette.primaryText)
                                                }
                                                IconButton(onClick = { onBlockUser(otherId) }) {
                                                    Icon(Icons.Outlined.Block, contentDescription = "Block", tint = palette.secondaryText)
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
                                        color = palette.neutralAccent
                                    )
                                }
                                items(suggestions, key = { it.userId }) { profile ->
                                    val relState = remember(connections, currentUserId, profile.userId) {
                                        resolveConnectionRelationship(currentUserId, profile.userId, connections)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { if (profile.userId.isNotBlank()) onOpenUserProfile(profile.userId) }
                                            .testTag("discover_user_card_${profile.userId}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                                if (profile.pseudonym.isNotBlank()) {
                                                    Text("@${profile.pseudonym}", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                                }
                                                if (profile.bio.isNotBlank()) {
                                                    Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText, maxLines = 2)
                                                }
                                            }
                                            when (relState.relationship) {
                                                ConnectionRelationship.REQUEST_SENT -> {
                                                    EditorialChip(
                                                        label = stringResource(R.string.action_request_sent),
                                                        selected = true,
                                                        accentColor = palette.neutralAccent,
                                                        onClick = {
                                                            val edgeId = relState.edge?.id.orEmpty()
                                                            if (edgeId.isNotBlank()) onRemoveConnection(edgeId)
                                                        },
                                                        modifier = Modifier.testTag("connect_btn_${profile.userId}")
                                                    )
                                                }
                                                ConnectionRelationship.REQUEST_RECEIVED -> {
                                                    EditorialChip(
                                                        label = stringResource(R.string.action_accept_connection),
                                                        selected = true,
                                                        accentColor = palette.mutedPurple,
                                                        onClick = {
                                                            val edgeId = relState.edge?.id.orEmpty()
                                                            if (edgeId.isNotBlank()) onAcceptRequest(edgeId)
                                                        },
                                                        modifier = Modifier.testTag("connect_btn_${profile.userId}")
                                                    )
                                                }
                                                else -> {
                                                    EditorialChip(
                                                        label = stringResource(R.string.action_connect),
                                                        selected = false,
                                                        accentColor = palette.mutedPurple,
                                                        icon = Icons.Outlined.PersonAdd,
                                                        onClick = { onSendRequest(profile) },
                                                        modifier = Modifier.testTag("connect_btn_${profile.userId}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (hasMoreDirectory) {
                                    item(key = "directory_load_more") {
                                        ShowMoreArrowButton(
                                            label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                            onClick = onLoadMoreDirectory,
                                            testTag = "directory_show_more_btn"
                                        )
                                    }
                                }
                            }
                            if (blocks.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(8.dp))
                                    Text(if (isArabic) "المحظورون" else "Blocked", style = MaterialTheme.typography.labelLarge, color = palette.secondaryText)
                                }
                                items(blocks, key = { it.id }) { block ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(block.blockedId.take(16), style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                            EditorialChip(label = if (isArabic) "إلغاء الحظر" else "Unblock", onClick = { onUnblockUser(block.blockedId) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (pendingIncoming.isEmpty() && pendingOutgoing.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PeopleOutline,
                                    title = if (isArabic) "لا طلبات معلّقة" else "No pending requests",
                                    subtitle = if (isArabic) "ستظهر هنا طلبات التواصل الواردة والمرسلة." else "Incoming and sent connection requests will appear here."
                                )
                            }
                        } else {
                            if (pendingIncoming.isNotEmpty()) {
                                item {
                                    Text(
                                        text = if (isArabic) "طلبات واردة" else "Incoming",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.neutralAccent
                                    )
                                }
                                items(pendingIncoming, key = { it.id }) { edge ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { if (edge.requesterId.isNotBlank()) onOpenUserProfile(edge.requesterId) }
                                            .testTag("request_incoming_card_${edge.requesterId}")
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Text(edge.requesterName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                            if (edge.note.isNotBlank()) {
                                                Text(edge.note, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                EditorialChip(
                                                    label = if (isArabic) "قبول" else "Accept",
                                                    selected = true,
                                                    accentColor = palette.mutedPurple,
                                                    onClick = { onAcceptRequest(edge.id) },
                                                    modifier = Modifier.testTag("request_accept_${edge.requesterId}")
                                                )
                                                EditorialChip(
                                                    label = if (isArabic) "تجاهل" else "Decline",
                                                    onClick = { onRemoveConnection(edge.id) },
                                                    modifier = Modifier.testTag("request_decline_${edge.requesterId}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (pendingOutgoing.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (isArabic) "طلبات مرسلة" else "Sent",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.neutralAccent
                                    )
                                }
                                items(pendingOutgoing, key = { it.id }) { edge ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { if (edge.targetId.isNotBlank()) onOpenUserProfile(edge.targetId) }
                                            .testTag("request_outgoing_card_${edge.targetId}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(edge.targetName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                                Text(
                                                    text = stringResource(R.string.action_request_sent),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.neutralAccent
                                                )
                                            }
                                            EditorialChip(
                                                label = stringResource(R.string.action_cancel),
                                                onClick = { onRemoveConnection(edge.id) },
                                                modifier = Modifier.testTag("request_cancel_${edge.targetId}")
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
                                    title = when {
                                        conversationQuery.isNotBlank() ->
                                            if (isArabic) "لا توجد نتائج" else "No matching chats"
                                        selectedCategoryFilter == "__UNREAD__" ->
                                            if (isArabic) "كل المحادثات مقروءة" else "All caught up"
                                        selectedCategoryFilter != null ->
                                            if (isArabic) "لا توجد محادثات في هذا التصنيف" else "No chats in this category"
                                        else ->
                                            if (isArabic) "لا محادثات بعد" else "No conversations yet"
                                    },
                                    subtitle = if (selectedCategoryFilter != null && selectedCategoryFilter != "__UNREAD__") {
                                        if (isArabic) "اضغط مطولاً على أي محادثة لإضافتها هنا." else "Long-press any conversation to organize it here."
                                    } else {
                                        if (isArabic) "تبقى المحادثات مستقلة حتى بعد إغلاق اللحظة أو أرشفتها." else "Conversations stay alive independently of any Moment's lifecycle."
                                    }
                                )
                            }
                        } else {
                            items(filteredConversations, key = { it.id }) { conv ->
                                val title = chatOrganization.resolveDisplayTitle(conv, currentUserId)
                                val hasCustomAlias = chatOrganization.customNicknameFor(conv, currentUserId) != null
                                val assignedCat = chatOrganization.categoryFor(conv.id)?.let { cid ->
                                    chatOrganization.categories.firstOrNull { it.id == cid }
                                }
                                val unreadForMe = conv.unreadCountFor(currentUserId)
                                val hasUnread = unreadForMe > 0L
                                val resolvedPreview = chatPreviews[conv.id]
                                val isSelected = isExpanded && conv.id == selectedConversationId

                                val directionPrefix = when {
                                    resolvedPreview != null && resolvedPreview.isFromMe ->
                                        if (isArabic) "أنت: " else "You: "
                                    conv.lastMessageSenderId == currentUserId ->
                                        if (isArabic) "أنت: " else "You: "
                                    resolvedPreview != null && conv.isGroupConversation && resolvedPreview.senderName.isNotBlank() ->
                                        "${resolvedPreview.senderName}: "
                                    else -> ""
                                }

                                val previewIcon = when {
                                    resolvedPreview?.isImage == true -> Icons.Outlined.Image
                                    resolvedPreview?.isAudio == true -> Icons.Outlined.Mic
                                    resolvedPreview?.isSharedMoment == true -> Icons.Outlined.AutoAwesome
                                    else -> null
                                }

                                val previewBody = when {
                                    resolvedPreview != null -> when {
                                        resolvedPreview.decryptFailed ->
                                            if (isArabic) "رسالة مشفرة" else stringResource(R.string.e2ee_preview_hidden)
                                        resolvedPreview.isImage ->
                                            resolvedPreview.text.ifBlank { if (isArabic) "صورة" else "Photo" }
                                        resolvedPreview.isAudio ->
                                            resolvedPreview.text.ifBlank { if (isArabic) "رسالة صوتية" else "Voice note" }
                                        resolvedPreview.isSharedMoment ->
                                            resolvedPreview.text.ifBlank {
                                                resolvedPreview.sharedMomentTitle.ifBlank {
                                                    if (isArabic) "لحظة مشتركة" else "Shared Moment"
                                                }
                                            }
                                        resolvedPreview.text.isNotBlank() -> resolvedPreview.text
                                        else -> ""
                                    }
                                    conv.encrypted && conv.lastMessagePreview.isNotBlank() ->
                                        stringResource(R.string.e2ee_preview_hidden)
                                    else -> conv.lastMessagePreview
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) palette.mutedPurple.copy(alpha = 0.14f) else palette.surface,
                                    border = BorderStroke(
                                        width = if (isSelected || hasUnread) 1.2.dp else 1.dp,
                                        color = when {
                                            isSelected -> palette.mutedPurple
                                            hasUnread -> palette.mutedPurple.copy(alpha = 0.55f)
                                            else -> palette.border
                                        }
                                    ),
                                    modifier = Modifier
                                        .animateItem()
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (isExpanded) {
                                                    onSelectConversationForSplit(conv.id)
                                                } else {
                                                    onOpenConversation(conv.id)
                                                }
                                            },
                                            onLongClick = { managingConversation = conv }
                                        )
                                        .testTag("conversation_row_${conv.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (conv.isGroupConversation) palette.mutedPurple.copy(alpha = 0.22f)
                                                    else palette.elevatedSurface
                                                )
                                        ) {
                                            if (conv.isGroupConversation) {
                                                Icon(Icons.Rounded.Group, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(22.dp))
                                            } else {
                                                Text(
                                                    text = title.take(1).uppercase().ifBlank { "M" },
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                                                    color = palette.primaryText
                                                )
                                            }
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                                                    color = palette.primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (conv.encrypted) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Lock,
                                                        contentDescription = stringResource(R.string.e2ee_badge),
                                                        tint = palette.success,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                                if (assignedCat != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = palette.mutedPurple.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = assignedCat.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.mutedPurple,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (previewBody.isNotBlank() || previewIcon != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (directionPrefix.isNotBlank()) {
                                                        Text(
                                                            text = directionPrefix,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = if (hasUnread) palette.primaryText else palette.neutralAccent,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    if (previewIcon != null) {
                                                        Icon(
                                                            imageVector = previewIcon,
                                                            contentDescription = null,
                                                            tint = if (hasUnread) palette.mutedPurple else palette.neutralAccent,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = previewBody,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                                                        color = if (hasUnread) palette.primaryText else palette.secondaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                            } else if (hasCustomAlias) {
                                                Text(
                                                    text = SocialRepository.resolveConversationTitle(conv, currentUserId),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.neutralAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = formatRelativeMomentTime(conv.updatedAt?.toDate()?.time ?: 0L, isArabic),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (hasUnread) palette.mutedPurple else palette.neutralAccent
                                            )
                                            if (hasUnread) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = palette.mutedPurple,
                                                    modifier = Modifier.testTag("conversation_unread_badge_${conv.id}")
                                                ) {
                                                    Text(
                                                        text = if (unreadForMe > 99L) "99+" else unreadForMe.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.onPrimaryButton,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { managingConversation = conv },
                                            modifier = Modifier.testTag("conversation_manage_btn_${conv.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.MoreVert,
                                                contentDescription = if (isArabic) "تنظيم المحادثة" else "Organize chat",
                                                tint = palette.secondaryText,
                                                modifier = Modifier.size(18.dp)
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

    if (isExpanded && selectedTab == 2) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            listContent(Modifier.weight(0.42f).fillMaxHeight())
            VerticalDivider(color = palette.border)
            Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                val activeConv = conversations.firstOrNull { it.id == selectedConversationId }
                if (activeConv == null) {
                    EditorialEmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = if (isArabic) "اختر محادثة" else "Select a conversation",
                        subtitle = if (isArabic) "اختر محادثة من القائمة لعرض الرسائل ومشاركة اللحظات." else "Pick a conversation on the side to read and reply."
                    )
                } else {
                    val splitPeerId = activeConv.takeIf { !it.isGroupConversation }?.memberUids?.firstOrNull { it != currentUserId }
                    ConversationScreen(
                        isArabic = isArabic,
                        currentUserId = currentUserId,
                        conversation = activeConv,
                        messages = selectedConversationMessages,
                        shareableMoments = shareableMoments,
                        embedded = true,
                        onBack = { onSelectConversationForSplit(null) },
                        onSendMessage = { text -> onSendSplitMessage(activeConv, text) },
                        onRetryMessage = { failed -> onRetrySplitMessage(activeConv, failed) },
                        onShareMoment = { m, note -> onShareMomentInSplit(activeConv, m, note) },
                        onOpenMoment = onOpenMoment,
                        onOpenUserProfile = onOpenUserProfile,
                        onMarkRead = { msgs -> onMarkSplitRead(activeConv.id, msgs) },
                        onLoadPeerVerification = onLoadPeerVerification,
                        onMarkPeerVerified = onMarkPeerVerified,
                        onReportUser = onReportUser,
                        onBlockUser = onBlockUser,
                        onUnblockUser = onUnblockUser,
                        isPeerBlocked = splitPeerId != null && splitPeerId in blockedIds,
                        onSendImageMessage = { uri, caption -> onSendSplitImageMessage(activeConv, uri, caption) },
                        onSendVoiceMessage = { path, dur, caption -> onSendSplitVoiceMessage(activeConv, path, dur, caption) },
                        onLoadChatImageBitmap = onLoadChatImageBitmap,
                        onLoadChatAudioFile = onLoadChatAudioFile,
                        hasMoreMessages = splitHasMoreMessages,
                        onLoadMoreMessages = onLoadMoreSplitMessages,
                        wallpaperPath = splitWallpaperPath,
                        onSetWallpaper = onSetSplitWallpaper,
                        onToggleReaction = onToggleSplitReaction,
                        onPresenceChanged = onSplitPresenceChanged,
                        onSendReplyMessage = onSendSplitReplyMessage?.let { cb ->
                            { text, reply -> cb(activeConv, text, reply) }
                        },
                        appearance = chatAppearance,
                        onBubbleShapeChange = onBubbleShapeChange,
                        onBubbleThemeChange = onBubbleThemeChange,
                        onWallpaperPresetChange = onWallpaperPresetChange,
                        displayTitleOverride = chatOrganization.customNicknameFor(activeConv, currentUserId),
                        onClearUnread = { onClearSplitUnread(activeConv) }
                    )
                }
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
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
            containerColor = palette.surface,
            title = { Text(if (isArabic) "محادثة جماعية جديدة" else "New group conversation", color = palette.primaryText) },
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
                        color = palette.neutralAccent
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
                                    colors = CheckboxDefaults.colors(checkedColor = palette.mutedPurple, checkmarkColor = palette.onPrimaryButton)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(otherName, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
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
                    Text(if (isArabic) "إنشاء" else "Create", color = palette.primaryText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }

    managingConversation?.let { targetConv ->
        ManageChatSheet(
            isArabic = isArabic,
            conversation = targetConv,
            currentUserId = currentUserId,
            organization = chatOrganization,
            onDismiss = { managingConversation = null },
            onSaveNickname = onSaveCustomNickname,
            onAssignCategory = onAssignConversationCategory,
            onRequestNewCategory = {
                editingCategory = null
                showCategoryDialog = true
            }
        )
    }

    if (showCategoryDialog) {
        val currentEditing = editingCategory
        ManageCategoryDialog(
            isArabic = isArabic,
            editingCategory = currentEditing,
            onDismiss = {
                showCategoryDialog = false
                editingCategory = null
            },
            onSave = { label ->
                if (currentEditing != null) {
                    onRenameChatCategory(currentEditing.id, label)
                } else {
                    onAddChatCategory(label)
                }
            },
            onDelete = if (currentEditing != null) {
                { catId -> onDeleteChatCategory(catId) }
            } else null
        )
    }
}
