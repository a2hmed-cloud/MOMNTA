package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.distinctByNonBlankId
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.LifecyclePill
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.SavedMoment
import com.example.domain.model.UserProfile
import com.example.ui.state.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    isArabic: Boolean,
    profile: UserProfile?,
    myMomentsState: UiState<List<Moment>>,
    savedMoments: List<SavedMoment>,
    connectionsCount: Int,
    hasMoreMyMoments: Boolean = false,
    onLoadMoreMyMoments: () -> Unit = {},
    onOpenMoment: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = MomentaColors.current
    var tab by remember { mutableIntStateOf(0) }
    val myMoments = ((myMomentsState as? UiState.Success)?.data.orEmpty()).distinctByNonBlankId { it.id }
    val safeSavedMoments = savedMoments.distinctByNonBlankId { it.momentId }
    val archivedMoments = myMoments.filter { it.lifecycleEnum == MomentLifecycle.ARCHIVED }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.45f else 0.16f))
                                .border(1.dp, palette.neutralAccent.copy(alpha = 0.4f), CircleShape)
                        ) {
                            Text(
                                text = (profile?.displayName?.take(1) ?: "M").uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.primaryText
                            )
                        }
                        Column {
                            Text(
                                text = profile?.displayName ?: "Member",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primaryText
                            )
                            if (!profile?.pseudonym.isNullOrBlank()) {
                                Text(
                                    text = "@${profile!!.pseudonym}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.mutedPurple
                                )
                            }
                            Text(
                                text = if (isArabic) "هوية هجينة · البريد خاص" else "Hybrid identity · email stays private",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("profile_settings_btn")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = palette.primaryText)
                    }
                }

                if (!profile?.bio.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(profile!!.bio, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                }

                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        ImpactMetric("${myMoments.size}", if (isArabic) "اللحظات" else "Moments")
                        ImpactMetric("${profile?.contributionsCount ?: 0L}", if (isArabic) "المساهمات" else "Contributions")
                        ImpactMetric("${profile?.remixesCount ?: 0L}", if (isArabic) "الأثر" else "Ripples")
                        ImpactMetric("$connectionsCount", if (isArabic) "الروابط" else "Connections")
                    }
                }

                if (!profile?.interests.isNullOrEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profile!!.interests.forEach { topic ->
                            EditorialChip(label = topic)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialChip(
                        label = if (isArabic) "لحظاتي" else "Moments",
                        selected = tab == 0,
                        accentColor = palette.mutedPurple,
                        onClick = { tab = 0 }
                    )
                    EditorialChip(
                        label = if (isArabic) "المحفوظة" else "Saved",
                        selected = tab == 1,
                        accentColor = palette.mutedPurple,
                        onClick = { tab = 1 }
                    )
                    EditorialChip(
                        label = if (isArabic) "الأرشيف" else "Archive",
                        selected = tab == 2,
                        accentColor = palette.mutedPurple,
                        onClick = { tab = 2 }
                    )
                }
            }

            when (tab) {
                0 -> {
                    if (myMoments.isEmpty()) {
                        item {
                            EditorialEmptyState(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = if (isArabic) "لم تنشئ لحظة بعد" else "No Moments created yet",
                                subtitle = if (isArabic) "ابدأ لحظة حية وادعُ الآخرين للمساهمة." else "Start a living Moment and invite others in."
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = myMoments,
                            key = { idx, m -> m.id.ifBlank { "my_tmp_$idx" } }
                        ) { _, m ->
                            CompactMomentRow(m, isArabic) { onOpenMoment(m.id) }
                        }
                        if (hasMoreMyMoments) {
                            item(key = "profile_moments_load_more") {
                                ShowMoreArrowButton(
                                    label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                    onClick = onLoadMoreMyMoments,
                                    testTag = "profile_show_more_btn"
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (safeSavedMoments.isEmpty()) {
                        item {
                            EditorialEmptyState(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = if (isArabic) "لا توجد لحظات محفوظة" else "No saved Moments",
                                subtitle = if (isArabic) "احفظ اللحظات الملهمة للعودة إليها لاحقاً." else "Preserve Moments in your personal collection."
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = safeSavedMoments,
                            key = { idx, s -> s.momentId.ifBlank { "saved_tmp_$idx" } }
                        ) { _, s ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenMoment(s.momentId) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(s.title, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                    Text(s.ownerDisplayName, style = MaterialTheme.typography.labelSmall, color = palette.neutralAccent)
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (archivedMoments.isEmpty()) {
                        item {
                            EditorialEmptyState(
                                icon = Icons.Outlined.Lock,
                                title = if (isArabic) "أرشيفك فارغ" else "Personal archive is empty",
                                subtitle = if (isArabic) "تظهر هنا اللحظات المؤرشفة بعد استكمال موافقات المساهمين." else "Archived Moments appear here once contributor consent is completed."
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = archivedMoments,
                            key = { idx, m -> m.id.ifBlank { "arch_tmp_$idx" } }
                        ) { _, m ->
                            CompactMomentRow(m, isArabic) { onOpenMoment(m.id) }
                        }
                        if (hasMoreMyMoments) {
                            item(key = "profile_archive_load_more") {
                                ShowMoreArrowButton(
                                    label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                    onClick = onLoadMoreMyMoments,
                                    testTag = "profile_archive_show_more_btn"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImpactMetric(value: String, label: String) {
    val palette = MomentaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = palette.primaryText)
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
    }
}

@Composable
private fun CompactMomentRow(moment: Moment, isArabic: Boolean, onClick: () -> Unit) {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(moment.title, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                Text(
                    text = "${moment.momentTypeEnum.label(isArabic)} · ${moment.visibilityEnum.label(isArabic)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText
                )
            }
            LifecyclePill(lifecycle = moment.lifecycleEnum, isArabic = isArabic)
        }
    }
}
