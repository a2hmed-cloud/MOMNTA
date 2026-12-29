package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.distinctByNonBlankId
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaBrandMark
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.MomentCard
import com.example.core.designsystem.MomentImageViewerData
import com.example.core.designsystem.MomentImageViewerDialog
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.core.designsystem.TabletMomentCard
import com.example.domain.model.Moment
import com.example.domain.model.PulseChannel
import com.example.domain.model.SavedMoment
import com.example.domain.ranking.RankedMoment
import com.example.ui.state.UiState

@Composable
fun PulseScreen(
    isArabic: Boolean,
    selectedChannel: PulseChannel,
    pulseState: UiState<List<RankedMoment>>,
    savedMoments: List<SavedMoment>,
    unreadNotificationCount: Int,
    unreadMessagesCount: Int = 0,
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onSelectChannel: (PulseChannel) -> Unit,
    onOpenMoment: (String) -> Unit,
    onResonate: (Moment) -> Unit,
    onRemix: (Moment) -> Unit,
    onSave: (Moment) -> Unit,
    onCreateMoment: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChats: () -> Unit = {},
    onOpenUserProfile: (String) -> Unit = {}
) {
    val palette = MomentaColors.current
    val windowClass = LocalMomentaWindowClass.current
    val isTablet = windowClass != MomentaWindowClass.COMPACT
    val savedIds = savedMoments.map { it.momentId }.toSet()
    var viewerData by remember { mutableStateOf<MomentImageViewerData?>(null) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (windowClass == MomentaWindowClass.EXPANDED) 1280.dp else if (isTablet) 920.dp else 640.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MomentaBrandMark(size = 34.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.nav_pulse),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primaryText
                        )
                        Text(
                            text = stringResource(R.string.brand_slogan),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.neutralAccent
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenChats,
                        modifier = Modifier.testTag("pulse_chats_btn")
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
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = if (isArabic) "الإشعارات" else "Notifications",
                                tint = palette.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .padding(top = 10.dp, end = 10.dp)
                                    .clip(CircleShape)
                                    .background(palette.mutedPurple)
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PulseChannel.entries) { channel ->
                    val label = when (channel) {
                        PulseChannel.FOR_YOU -> stringResource(R.string.pulse_channel_for_you)
                        PulseChannel.AROUND_INTERESTS -> stringResource(R.string.pulse_channel_interests)
                        PulseChannel.UNEXPECTED -> stringResource(R.string.pulse_channel_unexpected)
                    }
                    EditorialChip(
                        label = label,
                        selected = selectedChannel == channel,
                        accentColor = palette.mutedPurple,
                        onClick = { onSelectChannel(channel) },
                        modifier = Modifier.testTag("pulse_channel_${channel.name.lowercase()}")
                    )
                }
            }

            val channelSubtitle = when (selectedChannel) {
                PulseChannel.FOR_YOU -> if (isArabic) "مختارات هادئة بحسب اهتماماتك والمشاركة الحقيقية." else "Curated calmly around relevance and meaningful participation."
                PulseChannel.AROUND_INTERESTS -> if (isArabic) "لحظات متصلة بالمواضيع التي اخترتها." else "Living experiences anchored to your chosen interests."
                PulseChannel.UNEXPECTED -> if (isArabic) "اكتشافات مغايرة خارج دائرتك المعتادة." else "Thoughtful discoveries beyond your usual circle."
            }

            when (pulseState) {
                is UiState.Loading -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) { CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp) }

                is UiState.Error -> Box(modifier = Modifier.padding(20.dp)) {
                    EditorialErrorBanner(
                        message = pulseState.message,
                        retryLabel = stringResource(R.string.action_retry),
                        onRetry = { onSelectChannel(selectedChannel) }
                    )
                }

                is UiState.Success -> {
                    if (pulseState.data.isEmpty()) {
                        EditorialEmptyState(
                            icon = Icons.Outlined.Explore,
                            title = stringResource(R.string.pulse_empty_title),
                            subtitle = stringResource(R.string.pulse_empty_subtitle),
                            actionLabel = if (isArabic) "إنشاء لحظة" else "Create a Moment",
                            onAction = onCreateMoment
                        )
                    } else if (isTablet) {
                        val gridCells = if (windowClass == MomentaWindowClass.EXPANDED) {
                            GridCells.Adaptive(minSize = 320.dp)
                        } else {
                            GridCells.Fixed(2)
                        }
                        LazyVerticalGrid(
                            columns = gridCells,
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize().testTag("pulse_tablet_grid")
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = channelSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            val safeRanked = pulseState.data.distinctByNonBlankId { it.moment.id }
                            gridItemsIndexed(
                                items = safeRanked,
                                key = { idx, item -> item.moment.id.ifBlank { "pulse_tmp_$idx" } }
                            ) { _, ranked ->
                                val m = ranked.moment
                                TabletMomentCard(
                                    moment = m,
                                    isArabic = isArabic,
                                    explanation = "${stringResource(R.string.pulse_why_prefix)} ${ranked.explanation(isArabic)}",
                                    isSaved = m.id in savedIds,
                                    onOpen = { onOpenMoment(m.id) },
                                    onResonate = { onResonate(m) },
                                    onRemix = { onRemix(m) },
                                    onSave = { onSave(m) },
                                    onOpenAuthorProfile = onOpenUserProfile,
                                    onImageClick = {
                                        viewerData = MomentImageViewerData(
                                            imageKey = m.coverKey,
                                            title = m.title,
                                            subtitle = m.ownerDisplayName + if (m.purpose.isNotBlank()) " · ${m.purpose}" else "",
                                            badge = m.momentTypeEnum.label(isArabic),
                                            openMomentId = m.id
                                        )
                                    }
                                )
                            }
                            if (hasMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "pulse_load_more") {
                                    ShowMoreArrowButton(
                                        label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                        onClick = onLoadMore,
                                        testTag = "pulse_show_more_btn"
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Text(
                                    text = channelSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            val safeRanked = pulseState.data.distinctByNonBlankId { it.moment.id }
                            itemsIndexed(
                                items = safeRanked,
                                key = { idx, item -> item.moment.id.ifBlank { "pulse_tmp_$idx" } }
                            ) { _, ranked ->
                                val m = ranked.moment
                                MomentCard(
                                    moment = m,
                                    isArabic = isArabic,
                                    explanation = "${stringResource(R.string.pulse_why_prefix)} ${ranked.explanation(isArabic)}",
                                    isSaved = m.id in savedIds,
                                    onOpen = { onOpenMoment(m.id) },
                                    onResonate = { onResonate(m) },
                                    onRemix = { onRemix(m) },
                                    onSave = { onSave(m) },
                                    onOpenAuthorProfile = onOpenUserProfile,
                                    onImageClick = {
                                        viewerData = MomentImageViewerData(
                                            imageKey = m.coverKey,
                                            title = m.title,
                                            subtitle = m.ownerDisplayName + if (m.purpose.isNotBlank()) " · ${m.purpose}" else "",
                                            badge = m.momentTypeEnum.label(isArabic),
                                            openMomentId = m.id
                                        )
                                    }
                                )
                            }
                            if (hasMore) {
                                item(key = "pulse_load_more") {
                                    ShowMoreArrowButton(
                                        label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                        onClick = onLoadMore,
                                        testTag = "pulse_show_more_btn"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewerData?.let { data ->
        MomentImageViewerDialog(
            data = data,
            isArabic = isArabic,
            onDismiss = { viewerData = null },
            onOpenMoment = onOpenMoment
        )
    }
}
