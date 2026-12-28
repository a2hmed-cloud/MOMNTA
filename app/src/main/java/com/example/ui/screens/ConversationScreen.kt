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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.MutedPurpleDeep
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSurface
import com.example.core.designsystem.momentTypeIcon
import com.example.data.repository.SocialRepository
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility

@Composable
fun ConversationScreen(
    isArabic: Boolean,
    currentUserId: String,
    conversation: Conversation?,
    messages: List<ChatMessage>,
    shareableMoments: List<Moment> = emptyList(),
    isLoading: Boolean = false,
    errorMessage: String? = null,
    embedded: Boolean = false,
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onShareMoment: (Moment, String) -> Unit = { _, _ -> },
    onOpenMoment: (String) -> Unit = {},
    onMarkRead: (List<ChatMessage>) -> Unit = {},
    onReportUser: (String, String) -> Unit = { _, _ -> },
    onBlockUser: (String) -> Unit = {}
) {
    var draft by remember { mutableStateOf("") }
    var showSharePicker by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val resolvedTitle = remember(conversation, currentUserId) {
        if (conversation == null) {
            if (isArabic) "محادثة" else "Conversation"
        } else {
            SocialRepository.resolveConversationTitle(conversation, currentUserId)
        }
    }
    val otherPeerId = remember(conversation, currentUserId) {
        conversation?.takeIf { !it.isGroupConversation }?.memberUids?.firstOrNull { it != currentUserId }
    }

    // Mark incoming messages read when conversation opens or new messages arrive
    LaunchedEffect(conversation?.id, messages.size) {
        if (conversation != null && messages.isNotEmpty()) {
            onMarkRead(messages)
        }
    }

    // Auto-scroll to newest message
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .let { if (embedded) it else it.widthIn(max = 720.dp) }
        ) {
            // Conversation header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (embedded) 16.dp else 8.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (!embedded) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("conversation_back_btn")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = WarmIvory)
                        }
                    }
                    if (conversation?.isGroupConversation == true) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .background(MutedPurple.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = MutedPurple, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (conversation?.isGroupConversation == true) {
                                val count = conversation.memberUids.size
                                if (isArabic) "محادثة جماعية · $count أعضاء" else "Group chat · $count members"
                            } else {
                                if (isArabic) "مستقلة عن دورة حياة اللحظة" else "Independent of Moment lifecycle"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = NeutralAccent
                        )
                    }
                }

                if (otherPeerId != null) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("conversation_menu_btn")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = WarmSecondaryText)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(WarmElevatedSurface)
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "الإبلاغ" else "Report", color = WarmIvory) },
                                leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = WarmSecondaryText) },
                                onClick = {
                                    showMenu = false
                                    showReportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "حظر المستخدم" else "Block user", color = WarmIvory) },
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = WarmSecondaryText) },
                                onClick = {
                                    showMenu = false
                                    onBlockUser(otherPeerId)
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = WarmBorder)

            when {
                isLoading && messages.isEmpty() -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CircularProgressIndicator(color = NeutralAccent, strokeWidth = 2.dp)
                    }
                }
                !errorMessage.isNullOrBlank() && messages.isEmpty() -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                        EditorialErrorBanner(
                            message = errorMessage,
                            retryLabel = stringResource(R.string.action_retry),
                            onRetry = onRetry
                        )
                    }
                }
                messages.isEmpty() -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                        EditorialEmptyState(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = if (isArabic) "ابدأ الحوار" else "Start the conversation",
                            subtitle = if (isArabic) "أرسل رسالة أو شارك لحظة أو أثرًا متتابعًا." else "Send a note or share a living Moment or Ripple."
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            val readByOthers = conversation != null && msg.readByUids.any { it != currentUserId }
                            Box(
                                contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp
                                    ),
                                    color = if (isMine) MutedPurpleDeep.copy(alpha = 0.55f) else WarmSurface,
                                    border = BorderStroke(1.dp, if (isMine) MutedPurple.copy(alpha = 0.4f) else WarmBorder),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        if (!isMine && (conversation?.isGroupConversation == true || msg.senderName.isNotBlank())) {
                                            Text(
                                                text = msg.senderName.ifBlank { "Member" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeutralAccent
                                            )
                                        }
                                        if (msg.hasSharedMoment) {
                                            SharedMomentBubble(
                                                message = msg,
                                                isArabic = isArabic,
                                                onOpen = { onOpenMoment(msg.sharedMomentId) }
                                            )
                                        }
                                        if (msg.body.isNotBlank()) {
                                            Text(
                                                text = msg.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = WarmIvory
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = formatRelativeMomentTime(msg.createdAt?.toDate()?.time ?: 0L, isArabic),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WarmSecondaryText
                                            )
                                            if (isMine) {
                                                Icon(
                                                    imageVector = if (readByOthers) Icons.Outlined.DoneAll else Icons.Outlined.Done,
                                                    contentDescription = if (readByOthers) "Read" else "Sent",
                                                    tint = if (readByOthers) MutedPurple else WarmSecondaryText,
                                                    modifier = Modifier.size(14.dp)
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

            HorizontalDivider(color = WarmBorder)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = { showSharePicker = true },
                    modifier = Modifier.testTag("attach_moment_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = if (isArabic) "مشاركة لحظة" else "Share Moment",
                        tint = NeutralAccent
                    )
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    placeholder = { Text(if (isArabic) "اكتب رسالة…" else "Write a message…", color = WarmSecondaryText) },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeutralAccent,
                        unfocusedBorderColor = WarmBorder,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory,
                        focusedContainerColor = WarmElevatedSurface,
                        unfocusedContainerColor = WarmElevatedSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input")
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (draft.trim().isNotEmpty()) {
                            onSendMessage(draft.trim())
                            draft = ""
                        }
                    },
                    modifier = Modifier.testTag("send_message_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send",
                        tint = if (draft.trim().isNotEmpty()) WarmIvory else WarmSecondaryText
                    )
                }
            }
        }
    }

    if (showSharePicker) {
        // Never allow leaking PRIVATE Moments in chat sharing
        val allowed = remember(shareableMoments) {
            shareableMoments.filter { it.visibilityEnum != MomentVisibility.PRIVATE }
        }
        AlertDialog(
            onDismissRequest = { showSharePicker = false },
            containerColor = WarmSurface,
            title = {
                Text(
                    text = if (isArabic) "مشاركة لحظة أو أثر متتابع" else "Share a Moment or Ripple",
                    color = WarmIvory
                )
            },
            text = {
                if (allowed.isEmpty()) {
                    Text(
                        text = if (isArabic) "لا توجد لحظات عامة أو قابلة للمشاركة حالياً." else "No shareable non-private Moments available yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmSecondaryText
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(280.dp)
                    ) {
                        items(allowed, key = { it.id }) { m ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WarmElevatedSurface,
                                border = BorderStroke(1.dp, WarmBorder),
                                onClick = {
                                    onShareMoment(m, draft.trim())
                                    draft = ""
                                    showSharePicker = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_picker_moment_${m.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (m.isRemix) Icons.Rounded.Hub else momentTypeIcon(m.momentTypeEnum),
                                        contentDescription = null,
                                        tint = if (m.isRemix) MutedPurple else NeutralAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.title, style = MaterialTheme.typography.labelLarge, color = WarmIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = if (m.isRemix) {
                                                if (isArabic) "أثر متتابع · ${m.ownerDisplayName}" else "Ripple · ${m.ownerDisplayName}"
                                            } else {
                                                "${m.momentTypeEnum.label(isArabic)} · ${m.ownerDisplayName}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmSecondaryText,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSharePicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = WarmSecondaryText)
                }
            }
        )
    }

    if (showReportDialog && otherPeerId != null) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = WarmSurface,
            title = { Text(if (isArabic) "الإبلاغ عن المحادثة" else "Report conversation", color = WarmIvory) },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it.take(300) },
                    label = { Text(if (isArabic) "السبب" else "Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (reportReason.trim().length >= 3) {
                        onReportUser(otherPeerId, reportReason.trim())
                        reportReason = ""
                        showReportDialog = false
                    }
                }) { Text(if (isArabic) "إرسال" else "Submit", color = WarmIvory) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = WarmSecondaryText)
                }
            }
        )
    }
}

@Composable
private fun SharedMomentBubble(
    message: ChatMessage,
    isArabic: Boolean,
    onOpen: () -> Unit
) {
    val parsedType = remember(message.sharedMomentType) {
        runCatching { MomentType.valueOf(message.sharedMomentType) }.getOrDefault(MomentType.EXPRESSION)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WarmBlack.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (message.sharedRipple) MutedPurple.copy(alpha = 0.55f) else NeutralAccent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .testTag("shared_moment_card_${message.sharedMomentId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (message.sharedRipple) Icons.Rounded.Hub else momentTypeIcon(parsedType),
                    contentDescription = null,
                    tint = if (message.sharedRipple) MutedPurple else NeutralAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (message.sharedRipple) {
                        if (isArabic) "أثر متتابع مشارك" else "Shared Ripple"
                    } else {
                        if (isArabic) "لحظة مشاركة" else "Shared Moment"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.sharedRipple) MutedPurple else NeutralAccent
                )
            }
            Text(
                text = message.sharedMomentTitle.ifBlank { if (isArabic) "افتح اللحظة" else "Open Moment" },
                style = MaterialTheme.typography.titleSmall,
                color = WarmIvory,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            EditorialChip(
                label = if (isArabic) "فتح اللحظة" else "View",
                selected = false,
                accentColor = MutedPurple
            )
        }
    }
}
