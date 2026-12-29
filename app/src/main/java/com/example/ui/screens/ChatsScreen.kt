package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.preferences.ChatAppearanceSettings
import com.example.core.preferences.ChatBubbleShape
import com.example.core.preferences.ChatBubbleTheme
import com.example.core.preferences.ChatCategory
import com.example.core.preferences.ChatOrganizationState
import com.example.core.preferences.ChatWallpaperPreset
import com.example.core.preferences.ResolvedChatPreview
import com.example.core.preferences.sortConversationsByRecent
import com.example.data.repository.PeerVerificationInfo
import com.example.data.repository.SocialRepository
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    isArabic: Boolean,
    currentUserId: String,
    connections: List<ConnectionEdge>,
    blocks: List<BlockRecord>,
    conversations: List<Conversation>,
    shareableMoments: List<Moment> = emptyList(),
    showBackButton: Boolean = true,
    onBack: () -> Unit = {},
    onMessageUser: (String, String) -> Unit,
    onCreateGroupConversation: (String, List<Pair<String, String>>) -> Unit = { _, _ -> },
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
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
    splitHasMoreMessages: Boolean = false,
    onLoadMoreSplitMessages: () -> Unit = {},
    splitWallpaperPath: String? = null,
    onSetSplitWallpaper: (String?) -> Unit = {},
    onToggleSplitReaction: (String, String) -> Unit = { _, _ -> },
    onSplitPresenceChanged: (String, Boolean) -> Unit = { _, _ -> },
    onSendSplitReplyMessage: ((Conversation, String, ChatMessage) -> Unit)? = null,
    chatAppearance: ChatAppearanceSettings = ChatAppearanceSettings(),
    onBubbleShapeChange: (ChatBubbleShape) -> Unit = {},
    onBubbleThemeChange: (ChatBubbleTheme) -> Unit = {},
    onWallpaperPresetChange: (ChatWallpaperPreset) -> Unit = {},
    chatOrganization: ChatOrganizationState = ChatOrganizationState(),
    chatPreviews: Map<String, ResolvedChatPreview> = emptyMap(),
    onEnsurePreviewsLoaded: (List<Conversation>) -> Unit = {},
    onAddChatCategory: (String) -> Unit = {},
    onRenameChatCategory: (String, String) -> Unit = { _, _ -> },
    onDeleteChatCategory: (String) -> Unit = {},
    onAssignConversationCategory: (String, String?) -> Unit = { _, _ -> },
    onSaveCustomNickname: (String, String?) -> Unit = { _, _ -> }
) {
    val palette = MomentaColors.current
    val windowClass = LocalMomentaWindowClass.current
    val isExpanded = windowClass == MomentaWindowClass.EXPANDED

    var conversationQuery by remember { mutableStateOf("") }
    var showNewDirectDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var managingConversation by remember { mutableStateOf<Conversation?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ChatCategory?>(null) }

    LaunchedEffect(chatOrganization.categories) {
        val activeFilter = selectedCategoryFilter
        if (activeFilter != null && activeFilter != "__UNREAD__" &&
            chatOrganization.categories.none { it.id == activeFilter }
        ) {
            selectedCategoryFilter = null
        }
    }

    LaunchedEffect(conversations) {
        if (conversations.isNotEmpty()) {
            onEnsurePreviewsLoaded(conversations)
        }
    }

    val blockedIds = remember(blocks) { blocks.map { it.blockedId }.toSet() }
    val accepted = remember(connections) {
        connections.filter { it.status == "ACCEPTED" }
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
                    .padding(
                        start = if (showBackButton) 8.dp else 20.dp,
                        end = 12.dp,
                        top = 16.dp,
                        bottom = 10.dp
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chats_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = if (isArabic) "رجوع" else "Back",
                                tint = palette.primaryText
                            )
                        }
                    }
                    Text(
                        text = if (isArabic) "المحادثات" else "Chats",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (accepted.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showNewDirectDialog = true },
                            modifier = Modifier.testTag("new_direct_chat_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddComment,
                                contentDescription = if (isArabic) "محادثة جديدة" else "New chat",
                                tint = palette.primaryText
                            )
                        }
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
            }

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
                            Icon(Icons.Outlined.Close, contentDescription = if (isArabic) "مسح" else "Clear", tint = palette.secondaryText)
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
                            .minimumInteractiveComponentSize()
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

            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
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

    if (isExpanded) {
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

    if (showNewDirectDialog) {
        AlertDialog(
            onDismissRequest = { showNewDirectDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = if (isArabic) "بدء محادثة جديدة" else "Start a conversation",
                    color = palette.primaryText
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(accepted, key = { it.id }) { edge ->
                        val otherId = if (edge.requesterId == currentUserId) edge.targetId else edge.requesterId
                        val rawName = (if (edge.requesterId == currentUserId) edge.targetName else edge.requesterName).ifBlank { "Member" }
                        val displayName = chatOrganization.customNicknameForKey(otherId) ?: rawName
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedSurface,
                            border = BorderStroke(1.dp, palette.border),
                            onClick = {
                                showNewDirectDialog = false
                                onMessageUser(otherId, rawName)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direct_chat_pick_$otherId")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(palette.mutedPurple.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = displayName.take(1).uppercase().ifBlank { "M" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText
                                    )
                                }
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewDirectDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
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
