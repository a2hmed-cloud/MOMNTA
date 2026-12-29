package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.core.common.distinctByNonBlankId
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentCard
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.domain.model.ConnectionRelationship
import com.example.domain.model.Moment
import com.example.domain.model.ResolvedConnectionState
import com.example.domain.model.SavedMoment
import com.example.domain.model.UserProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    isArabic: Boolean,
    targetUserId: String,
    profile: UserProfile?,
    isLoading: Boolean = false,
    connectionState: ResolvedConnectionState,
    isBlocked: Boolean = false,
    moments: List<Moment> = emptyList(),
    savedMoments: List<SavedMoment> = emptyList(),
    hasMoreMoments: Boolean = false,
    onLoadMoreMoments: () -> Unit = {},
    onBack: () -> Unit,
    onSendConnectionRequest: (String, String) -> Unit,
    onAcceptConnection: (String) -> Unit,
    onRemoveConnection: (String) -> Unit,
    onMessageUser: (String, String) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onReportUser: (String, String) -> Unit,
    onOpenMoment: (String) -> Unit,
    onResonateMoment: (Moment) -> Unit = {},
    onRemixMoment: (Moment) -> Unit = {},
    onSaveMoment: (Moment) -> Unit = {}
) {
    val palette = MomentaColors.current
    var showMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    val savedIds = remember(savedMoments) { savedMoments.map { it.momentId }.toSet() }
    val resolvedName = profile?.displayName?.ifBlank { "Member" } ?: if (isArabic) "الملف الشخصي" else "Profile"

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("user_profile_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.primaryText
                        )
                    }
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (targetUserId.isNotBlank() && connectionState.relationship != ConnectionRelationship.SELF) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("user_profile_menu_btn")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = palette.secondaryText)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(palette.elevatedSurface)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(if (isBlocked) R.string.action_unblock_user else R.string.action_block_user),
                                        color = if (isBlocked) palette.success else palette.danger
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Block,
                                        contentDescription = null,
                                        tint = if (isBlocked) palette.success else palette.danger
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    if (isBlocked) onUnblockUser(targetUserId) else onBlockUser(targetUserId)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "الإبلاغ" else "Report", color = palette.primaryText) },
                                leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = palette.secondaryText) },
                                onClick = {
                                    showMenu = false
                                    showReportDialog = true
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.border)

            when {
                isLoading && profile == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp)
                    }
                }
                profile == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EditorialEmptyState(
                            icon = Icons.Outlined.PersonOff,
                            title = if (isArabic) "الملف غير متاح" else "Profile unavailable",
                            subtitle = stringResource(R.string.profile_unavailable),
                            actionLabel = if (isArabic) "رجوع" else "Go back",
                            onAction = onBack,
                            modifier = Modifier.testTag("user_profile_unavailable")
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize().testTag("user_profile_list")
                    ) {
                        item(key = "user_profile_header") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.5f else 0.18f))
                                                .border(1.dp, palette.mutedPurple.copy(alpha = 0.45f), CircleShape)
                                        ) {
                                            Text(
                                                text = resolvedName.take(1).uppercase().ifBlank { "M" },
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = palette.primaryText
                                            )
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = resolvedName,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = palette.primaryText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (profile.pseudonym.isNotBlank()) {
                                                Text(
                                                    text = "@${profile.pseudonym}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.neutralAccent
                                                )
                                            }
                                        }
                                    }

                                    if (profile.bio.isNotBlank() && !isBlocked) {
                                        Text(
                                            text = profile.bio,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.secondaryText
                                        )
                                    }

                                    if (profile.interests.isNotEmpty() && !isBlocked) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            profile.interests.forEach { interest ->
                                                EditorialChip(label = interest)
                                            }
                                        }
                                    }

                                    if (!isBlocked) {
                                        HorizontalDivider(color = palette.border)
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            ProfileStatItem(
                                                count = profile.momentsCount,
                                                label = if (isArabic) "لحظات" else "Moments"
                                            )
                                            ProfileStatItem(
                                                count = profile.contributionsCount,
                                                label = if (isArabic) "مساهمات" else "Contributions"
                                            )
                                            ProfileStatItem(
                                                count = profile.remixesCount,
                                                label = if (isArabic) "تفرّعات" else "Ripples"
                                            )
                                        }
                                    }

                                    if (isBlocked) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.danger.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth().testTag("user_profile_blocked_banner")
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(14.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.profile_blocked_hint),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.primaryText
                                                )
                                                EditorialSecondaryButton(
                                                    text = stringResource(R.string.action_unblock_user),
                                                    onClick = { onUnblockUser(targetUserId) },
                                                    testTag = "user_profile_unblock_btn"
                                                )
                                            }
                                        }
                                    } else {
                                        when (connectionState.relationship) {
                                            ConnectionRelationship.NONE -> {
                                                EditorialPrimaryButton(
                                                    text = stringResource(R.string.action_connect),
                                                    onClick = { onSendConnectionRequest(targetUserId, resolvedName) },
                                                    testTag = "user_profile_connect_btn"
                                                )
                                            }
                                            ConnectionRelationship.REQUEST_SENT -> {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    EditorialChip(
                                                        label = stringResource(R.string.action_request_sent),
                                                        selected = true,
                                                        icon = Icons.Outlined.Schedule,
                                                        accentColor = palette.neutralAccent,
                                                        modifier = Modifier.testTag("user_profile_request_sent_badge")
                                                    )
                                                    Spacer(Modifier.weight(1f))
                                                    connectionState.edge?.id?.takeIf { it.isNotBlank() }?.let { edgeId ->
                                                        EditorialSecondaryButton(
                                                            text = stringResource(R.string.action_cancel),
                                                            onClick = { onRemoveConnection(edgeId) },
                                                            testTag = "user_profile_cancel_request_btn"
                                                        )
                                                    }
                                                }
                                            }
                                            ConnectionRelationship.REQUEST_RECEIVED -> {
                                                val edgeId = connectionState.edge?.id.orEmpty()
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    EditorialPrimaryButton(
                                                        text = stringResource(R.string.action_accept_connection),
                                                        onClick = { if (edgeId.isNotBlank()) onAcceptConnection(edgeId) },
                                                        testTag = "user_profile_accept_btn",
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    EditorialSecondaryButton(
                                                        text = if (isArabic) "تجاهل" else "Decline",
                                                        onClick = { if (edgeId.isNotBlank()) onRemoveConnection(edgeId) },
                                                        testTag = "user_profile_decline_btn"
                                                    )
                                                }
                                            }
                                            ConnectionRelationship.CONNECTED -> {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        EditorialChip(
                                                            label = stringResource(R.string.action_connected),
                                                            selected = true,
                                                            icon = Icons.Outlined.CheckCircle,
                                                            accentColor = palette.success,
                                                            modifier = Modifier.testTag("user_profile_connected_badge")
                                                        )
                                                        Spacer(Modifier.weight(1f))
                                                        connectionState.edge?.id?.takeIf { it.isNotBlank() }?.let {
                                                            TextButton(
                                                                onClick = { showRemoveConfirm = true },
                                                                modifier = Modifier.testTag("user_profile_remove_btn")
                                                            ) {
                                                                Text(
                                                                    text = stringResource(R.string.action_remove_connection),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = palette.secondaryText
                                                                )
                                                            }
                                                        }
                                                    }
                                                    EditorialPrimaryButton(
                                                        text = stringResource(R.string.profile_message_action),
                                                        onClick = { onMessageUser(targetUserId, resolvedName) },
                                                        testTag = "user_profile_message_btn"
                                                    )
                                                }
                                            }
                                            ConnectionRelationship.SELF -> {
                                                EditorialChip(
                                                    label = if (isArabic) "هذا ملفك الشخصي" else "Your profile",
                                                    icon = Icons.Outlined.PersonOutline,
                                                    accentColor = palette.neutralAccent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!isBlocked) {
                            item(key = "user_moments_title") {
                                Text(
                                    text = if (isArabic) "اللحظات العامة" else "Public Moments",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            val safeMoments = moments.distinctByNonBlankId { it.id }
                            if (safeMoments.isEmpty()) {
                                item(key = "user_moments_empty") {
                                    EditorialEmptyState(
                                        icon = Icons.Outlined.PersonAdd,
                                        title = if (isArabic) "لا لحظات عامة بعد" else "No public Moments yet",
                                        subtitle = if (isArabic) "ستظهر هنا اللحظات العامة التي ينشرها هذا الشخص." else "Public living Moments shared by this person will appear here."
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = safeMoments,
                                    key = { idx, m -> m.id.ifBlank { "user_m_tmp_$idx" } }
                                ) { _, moment ->
                                    MomentCard(
                                        moment = moment,
                                        isArabic = isArabic,
                                        isSaved = moment.id in savedIds,
                                        onOpen = { onOpenMoment(moment.id) },
                                        onResonate = { onResonateMoment(moment) },
                                        onRemix = { onRemixMoment(moment) },
                                        onSave = { onSaveMoment(moment) }
                                    )
                                }
                                if (hasMoreMoments) {
                                    item(key = "user_moments_load_more") {
                                        ShowMoreArrowButton(
                                            label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                            onClick = onLoadMoreMoments,
                                            testTag = "user_profile_show_more_btn"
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

    if (showRemoveConfirm) {
        val edgeId = connectionState.edge?.id.orEmpty()
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.action_remove_connection), color = palette.primaryText) },
            text = {
                Text(
                    text = if (isArabic) "هل تريد إزالة الرابط مع $resolvedName؟" else "Remove your connection with $resolvedName?",
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (edgeId.isNotBlank()) onRemoveConnection(edgeId)
                        showRemoveConfirm = false
                    }
                ) {
                    Text(stringResource(R.string.action_remove_connection), color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }

    if (showReportDialog && targetUserId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = palette.surface,
            title = { Text(if (isArabic) "الإبلاغ عن المستخدم" else "Report user", color = palette.primaryText) },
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
                        onReportUser(targetUserId, reportReason.trim())
                        reportReason = ""
                        showReportDialog = false
                    }
                }) { Text(if (isArabic) "إرسال" else "Submit", color = palette.primaryText) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatItem(count: Long, label: String) {
    val palette = MomentaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.coerceAtLeast(0L).toString(),
            style = MaterialTheme.typography.titleLarge,
            color = palette.primaryText
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryText
        )
    }
}
