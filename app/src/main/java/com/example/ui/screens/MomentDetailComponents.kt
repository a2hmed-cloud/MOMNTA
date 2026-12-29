package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.MomentaColors
import com.example.domain.model.Contribution
import com.example.domain.model.Moment
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMomentDialog(
    moment: Moment,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, MomentVisibility, ParticipationPermission, List<String>) -> Unit
) {
    val palette = MomentaColors.current
    var title by remember(moment.id) { mutableStateOf(moment.title) }
    var description by remember(moment.id) { mutableStateOf(moment.description) }
    var purpose by remember(moment.id) { mutableStateOf(moment.purpose) }
    var tagsInput by remember(moment.id) { mutableStateOf(moment.tags.joinToString(", ")) }
    var visibility by remember(moment.id) { mutableStateOf(moment.visibilityEnum) }
    var participation by remember(moment.id) { mutableStateOf(moment.participationEnum) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (isArabic) "تعديل اللحظة" else "Edit Moment",
                color = palette.primaryText
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text(if (isArabic) "العنوان" else "Title") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("edit_moment_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1500) },
                    label = { Text(if (isArabic) "الوصف" else "Description") },
                    minLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("edit_moment_desc_input")
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it.take(280) },
                    label = { Text(if (isArabic) "الغاية" else "Purpose") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it.take(140) },
                    label = { Text(if (isArabic) "الوسوم" else "Tags (comma-separated)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (isArabic) "من يمكنه المشاهدة" else "Who can view",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.neutralAccent
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MomentVisibility.entries.forEach { vis ->
                        EditorialChip(
                            label = vis.label(isArabic),
                            selected = visibility == vis,
                            accentColor = palette.mutedPurple,
                            onClick = { visibility = vis }
                        )
                    }
                }
                Text(
                    text = if (isArabic) "من يمكنه المشاركة" else "Who can participate",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.neutralAccent
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ParticipationPermission.entries.forEach { perm ->
                        EditorialChip(
                            label = perm.label(isArabic),
                            selected = participation == perm,
                            accentColor = palette.mutedPurple,
                            onClick = { participation = perm }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().length >= 2 && description.trim().isNotEmpty(),
                onClick = {
                    val tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                    onSave(title, description, purpose, visibility, participation, tags)
                    onDismiss()
                },
                modifier = Modifier.testTag("edit_moment_save_btn")
            ) {
                Text(stringResource(R.string.action_save_changes), color = palette.primaryText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
            }
        }
    )
}

@Composable
fun EditContributionDialog(
    contribution: Contribution,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (body: String, linkUrl: String, structuredAnswer: String) -> Unit
) {
    val palette = MomentaColors.current
    var body by remember(contribution.id) { mutableStateOf(contribution.body) }
    var linkUrl by remember(contribution.id) { mutableStateOf(contribution.linkUrl) }
    var structuredAnswer by remember(contribution.id) { mutableStateOf(contribution.structuredAnswer) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(if (isArabic) "تعديل المساهمة" else "Edit Contribution", color = palette.primaryText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (contribution.structuredPrompt.isNotBlank() || contribution.structuredAnswer.isNotBlank()) {
                    OutlinedTextField(
                        value = structuredAnswer,
                        onValueChange = { structuredAnswer = it.take(1000) },
                        label = { Text(contribution.structuredPrompt.ifBlank { if (isArabic) "الإجابة" else "Answer" }) },
                        minLines = 2,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(2000) },
                        label = { Text(if (isArabic) "المحتوى" else "Content") },
                        minLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("edit_contribution_body_input")
                    )
                }
                if (contribution.linkUrl.isNotBlank()) {
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it.take(500) },
                        label = { Text("https://…") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = body.trim().isNotEmpty() || structuredAnswer.trim().isNotEmpty(),
                onClick = {
                    onSave(body, linkUrl, structuredAnswer)
                    onDismiss()
                },
                modifier = Modifier.testTag("edit_contribution_save_btn")
            ) {
                Text(stringResource(R.string.action_save_changes), color = palette.primaryText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
            }
        }
    )
}

@Composable
fun RippleBranchesSection(
    branches: List<Moment>,
    isArabic: Boolean,
    onOpenBranch: (String) -> Unit,
    onOpenThread: (() -> Unit)? = null,
    onOpenMindMap: (() -> Unit)? = null,
    onOpenAuthorProfile: ((String) -> Unit)? = null
) {
    val palette = MomentaColors.current
    if (branches.isEmpty() && onOpenThread == null && onOpenMindMap == null) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = palette.border)
        Spacer(Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(18.dp))
            Text(
                text = if (isArabic) "الآثار المتتابعة (${branches.size})" else "Ripple Branches (${branches.size})",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primaryText
            )
        }
        if (onOpenThread != null || onOpenMindMap != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onOpenThread != null) {
                    EditorialChip(
                        label = if (isArabic) "عرض التسلسل" else "Thread",
                        selected = true,
                        icon = Icons.Rounded.Hub,
                        accentColor = palette.mutedPurple,
                        onClick = onOpenThread,
                        modifier = Modifier.testTag("open_ripple_thread_btn")
                    )
                }
                if (onOpenMindMap != null) {
                    EditorialChip(
                        label = if (isArabic) "خريطة التفرّع" else "Mind Map",
                        selected = false,
                        accentColor = palette.neutralAccent,
                        onClick = onOpenMindMap,
                        modifier = Modifier.testTag("open_ripple_map_btn")
                    )
                }
            }
        }
        branches.forEach { branch ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.35f)),
                onClick = { onOpenBranch(branch.id) },
                modifier = Modifier.fillMaxWidth().testTag("ripple_branch_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = if (isArabic) "الجيل ${branch.rippleGeneration} · ${branch.ownerDisplayName}" else "Gen ${branch.rippleGeneration} · ${branch.ownerDisplayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedPurple,
                        modifier = Modifier
                            .let { mod ->
                                if (onOpenAuthorProfile != null && branch.ownerId.isNotBlank()) {
                                    mod
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenAuthorProfile(branch.ownerId) }
                                        .testTag("ripple_branch_author_${branch.id}")
                                } else mod
                            }
                    )
                    Text(
                        text = branch.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText
                    )
                    if (branch.purpose.isNotBlank()) {
                        Text(
                            text = branch.purpose,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
            }
        }
    }
}
