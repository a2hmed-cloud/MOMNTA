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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.domain.model.BlockRecord
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.ConnectionRelationship
import com.example.domain.model.UserProfile
import com.example.domain.model.resolveConnectionRelationship

@Composable
fun ConnectionsScreen(
    isArabic: Boolean,
    currentUserId: String,
    connections: List<ConnectionEdge>,
    blocks: List<BlockRecord>,
    directoryProfiles: List<UserProfile>,
    unreadMessagesCount: Int = 0,
    onOpenChats: () -> Unit = {},
    onAcceptRequest: (String) -> Unit,
    onRemoveConnection: (String) -> Unit,
    onSendRequest: (UserProfile) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onMessageUser: (String, String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    hasMoreDirectory: Boolean = false,
    onLoadMoreDirectory: () -> Unit = {},
    initialTab: Int? = null,
    onInitialTabConsumed: () -> Unit = {}
) {
    val palette = MomentaColors.current
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            selectedTab = initialTab.coerceIn(0, 1)
            onInitialTabConsumed()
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
                    .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 10.dp)
            ) {
                Text(
                    text = if (isArabic) "الروابط" else "Connections",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.primaryText
                )
                IconButton(
                    onClick = onOpenChats,
                    modifier = Modifier.testTag("connections_chats_btn")
                ) {
                    if (unreadMessagesCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = palette.mutedPurple) {
                                    Text(unreadMessagesCount.coerceAtMost(99).toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = if (isArabic) "المحادثات" else "Chats",
                                tint = palette.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = if (isArabic) "المحادثات" else "Chats",
                            tint = palette.primaryText,
                            modifier = Modifier.size(22.dp)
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
                }
            }
        }
    }
}
