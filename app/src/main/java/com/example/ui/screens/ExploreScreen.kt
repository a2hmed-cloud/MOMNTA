package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.distinctByNonBlankId
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.MomentCard
import com.example.core.designsystem.MomentImageViewerData
import com.example.core.designsystem.MomentImageViewerDialog
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.core.designsystem.TabletMomentCard
import com.example.core.designsystem.momentTypeIcon
import com.example.domain.model.Moment
import com.example.domain.model.MomentType
import com.example.domain.model.SavedMoment
import com.example.ui.state.UiState

@Composable
fun ExploreScreen(
    isArabic: Boolean,
    query: String,
    typeFilter: MomentType?,
    momentsState: UiState<List<Moment>>,
    savedMoments: List<SavedMoment>,
    unreadMessagesCount: Int = 0,
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onTypeFilterChange: (MomentType?) -> Unit,
    onOpenMoment: (String) -> Unit,
    onResonate: (Moment) -> Unit,
    onRemix: (Moment) -> Unit,
    onSave: (Moment) -> Unit,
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
            Column(modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.nav_explore),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.primaryText
                    )
                    IconButton(
                        onClick = onOpenChats,
                        modifier = Modifier.testTag("explore_chats_btn")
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
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.explore_search_hint), color = palette.secondaryText) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.neutralAccent) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = palette.secondaryText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.neutralAccent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        focusedContainerColor = palette.elevatedSurface,
                        unfocusedContainerColor = palette.elevatedSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    EditorialChip(
                        label = stringResource(R.string.explore_all_types),
                        selected = typeFilter == null,
                        accentColor = palette.mutedPurple,
                        onClick = { onTypeFilterChange(null) }
                    )
                }
                items(MomentType.entries) { type ->
                    EditorialChip(
                        label = type.label(isArabic),
                        selected = typeFilter == type,
                        icon = momentTypeIcon(type),
                        accentColor = palette.neutralAccent,
                        onClick = { onTypeFilterChange(if (typeFilter == type) null else type) }
                    )
                }
            }

            when (momentsState) {
                is UiState.Loading -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) { CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp) }

                is UiState.Error -> EditorialEmptyState(
                    icon = Icons.Outlined.Search,
                    title = if (isArabic) "تعذّر التحميل" else "Could not load",
                    subtitle = momentsState.message
                )

                is UiState.Success -> {
                    val filtered = remember(momentsState.data, query, typeFilter) {
                        val q = query.trim().lowercase()
                        momentsState.data.filter { m ->
                            val matchesType = typeFilter == null || m.momentTypeEnum == typeFilter
                            val matchesQuery = q.isEmpty() ||
                                m.title.lowercase().contains(q) ||
                                m.description.lowercase().contains(q) ||
                                m.purpose.lowercase().contains(q) ||
                                m.tags.any { it.lowercase().contains(q) }
                            matchesType && matchesQuery
                        }.distinctByNonBlankId { it.id }
                    }
                    if (filtered.isEmpty()) {
                        EditorialEmptyState(
                            icon = Icons.Outlined.Search,
                            title = if (isArabic) "لا توجد لحظات مطابقة" else "No matching Moments",
                            subtitle = if (isArabic) "جرّب كلمة بحث مختلفة أو أزل عامل التصفية." else "Try another keyword or clear the type filter."
                        )
                    } else if (isTablet) {
                        val gridCells = if (windowClass == MomentaWindowClass.EXPANDED) {
                            GridCells.Adaptive(minSize = 320.dp)
                        } else {
                            GridCells.Fixed(2)
                        }
                        LazyVerticalGrid(
                            columns = gridCells,
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize().testTag("explore_tablet_grid")
                        ) {
                            gridItemsIndexed(
                                items = filtered,
                                key = { idx, m -> m.id.ifBlank { "explore_tmp_$idx" } }
                            ) { _, moment ->
                                TabletMomentCard(
                                    moment = moment,
                                    isArabic = isArabic,
                                    isSaved = moment.id in savedIds,
                                    onOpen = { onOpenMoment(moment.id) },
                                    onResonate = { onResonate(moment) },
                                    onRemix = { onRemix(moment) },
                                    onSave = { onSave(moment) },
                                    onOpenAuthorProfile = onOpenUserProfile,
                                    onImageClick = {
                                        viewerData = MomentImageViewerData(
                                            imageKey = moment.coverKey,
                                            title = moment.title,
                                            subtitle = moment.ownerDisplayName + if (moment.purpose.isNotBlank()) " · ${moment.purpose}" else "",
                                            badge = moment.momentTypeEnum.label(isArabic),
                                            openMomentId = moment.id
                                        )
                                    }
                                )
                            }
                            if (hasMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "explore_load_more") {
                                    ShowMoreArrowButton(
                                        label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                        onClick = onLoadMore,
                                        testTag = "explore_show_more_btn"
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            itemsIndexed(
                                items = filtered,
                                key = { idx, m -> m.id.ifBlank { "explore_tmp_$idx" } }
                            ) { _, moment ->
                                MomentCard(
                                    moment = moment,
                                    isArabic = isArabic,
                                    isSaved = moment.id in savedIds,
                                    onOpen = { onOpenMoment(moment.id) },
                                    onResonate = { onResonate(moment) },
                                    onRemix = { onRemix(moment) },
                                    onSave = { onSave(moment) },
                                    onOpenAuthorProfile = onOpenUserProfile,
                                    onImageClick = {
                                        viewerData = MomentImageViewerData(
                                            imageKey = moment.coverKey,
                                            title = moment.title,
                                            subtitle = moment.ownerDisplayName + if (moment.purpose.isNotBlank()) " · ${moment.purpose}" else "",
                                            badge = moment.momentTypeEnum.label(isArabic),
                                            openMomentId = moment.id
                                        )
                                    }
                                )
                            }
                            if (hasMore) {
                                item(key = "explore_load_more") {
                                    ShowMoreArrowButton(
                                        label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                        onClick = onLoadMore,
                                        testTag = "explore_show_more_btn"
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
