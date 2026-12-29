package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.MomentaColors
import com.example.core.preferences.ChatCategory
import com.example.core.preferences.ChatOrganizationState
import com.example.data.repository.SocialRepository
import com.example.domain.model.Conversation

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageChatSheet(
    isArabic: Boolean,
    conversation: Conversation,
    currentUserId: String,
    organization: ChatOrganizationState,
    onDismiss: () -> Unit,
    onSaveNickname: (key: String, nickname: String?) -> Unit,
    onAssignCategory: (conversationId: String, categoryId: String?) -> Unit,
    onRequestNewCategory: () -> Unit
) {
    val palette = MomentaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val originalTitle = remember(conversation, currentUserId) {
        SocialRepository.resolveConversationTitle(conversation, currentUserId)
    }
    val nicknameKey = remember(conversation, currentUserId) {
        organization.nicknameKeyFor(conversation, currentUserId)
    }
    val existingNickname = remember(organization, nicknameKey) {
        organization.customNicknameForKey(nicknameKey).orEmpty()
    }
    var nicknameDraft by remember(nicknameKey, existingNickname) { mutableStateOf(existingNickname) }
    val assignedCategoryId = organization.categoryFor(conversation.id)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.mutedPurple,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.primaryText
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isArabic) "تنظيم المحادثة" else "Organize chat",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primaryText
                )
                Text(
                    text = if (isArabic) {
                        "الأسماء والتصنيفات تُحفظ محلياً على جهازك فقط — لا يراها الطرف الآخر."
                    } else {
                        "Nicknames and categories stay strictly on your device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }

            // Custom local nickname
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.elevatedSurface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = null,
                                tint = palette.mutedPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isArabic) "اسم مخصص عندك" else "Custom nickname",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText
                            )
                        }
                        if (existingNickname.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    nicknameDraft = ""
                                    onSaveNickname(nicknameKey, null)
                                },
                                modifier = Modifier.testTag("manage_chat_reset_nickname_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = null,
                                    tint = palette.secondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text(
                                    text = if (isArabic) "استعادة الأصلي" else "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nicknameDraft,
                        onValueChange = { nicknameDraft = it.take(ChatOrganizationState.MAX_NICKNAME_LEN) },
                        placeholder = {
                            Text(originalTitle, color = palette.secondaryText)
                        },
                        supportingText = {
                            Text(
                                text = if (isArabic) "الاسم الأصلي: $originalTitle" else "Original: $originalTitle",
                                color = palette.neutralAccent
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_chat_nickname_input")
                    )

                    Button(
                        onClick = {
                            onSaveNickname(nicknameKey, nicknameDraft.trim().ifBlank { null })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.mutedPurple,
                            contentColor = palette.onPrimaryButton
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_chat_save_nickname_btn")
                    ) {
                        Text(if (isArabic) "حفظ الاسم" else "Save nickname")
                    }
                }
            }

            HorizontalDivider(color = palette.border, thickness = 0.5.dp)

            // Category assignment
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Label,
                        contentDescription = null,
                        tint = palette.mutedPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isArabic) "تصنيف المحادثة" else "Category",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryText
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorialChip(
                        label = if (isArabic) "بدون تصنيف" else "None",
                        selected = assignedCategoryId == null,
                        accentColor = palette.neutralAccent,
                        onClick = { onAssignCategory(conversation.id, null) },
                        modifier = Modifier.testTag("manage_chat_cat_none")
                    )
                    organization.categories.forEach { cat ->
                        EditorialChip(
                            label = cat.label,
                            selected = assignedCategoryId == cat.id,
                            accentColor = palette.mutedPurple,
                            onClick = { onAssignCategory(conversation.id, cat.id) },
                            modifier = Modifier.testTag("manage_chat_cat_${cat.id}")
                        )
                    }
                    if (organization.categories.size < ChatOrganizationState.MAX_CATEGORIES) {
                        EditorialChip(
                            label = if (isArabic) "تصنيف جديد" else "New category",
                            selected = false,
                            icon = Icons.Outlined.Add,
                            accentColor = palette.mutedPurple,
                            onClick = {
                                onDismiss()
                                onRequestNewCategory()
                            },
                            modifier = Modifier.testTag("manage_chat_cat_new")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ManageCategoryDialog(
    isArabic: Boolean,
    editingCategory: ChatCategory?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val palette = MomentaColors.current
    var label by remember(editingCategory?.id) { mutableStateOf(editingCategory?.label.orEmpty()) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.mutedPurple,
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
                text = when {
                    editingCategory != null && isArabic -> "تعديل التصنيف"
                    editingCategory != null -> "Edit category"
                    isArabic -> "تصنيف جديد"
                    else -> "New category"
                },
                color = palette.primaryText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(ChatOrganizationState.MAX_CATEGORY_LABEL_LEN) },
                    label = {
                        Text(if (isArabic) "مثال: الشغل، العائلة، الأصحاب" else "e.g. Work, Family, Close")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_label_input")
                )
                if (editingCategory != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(editingCategory.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("category_delete_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = if (isArabic) "حذف التصنيف" else "Delete category",
                            color = palette.danger
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.trim().isNotEmpty(),
                onClick = {
                    onSave(label.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("category_save_btn")
            ) {
                Text(
                    text = if (isArabic) "حفظ" else "Save",
                    color = palette.mutedPurple,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel", color = palette.secondaryText)
            }
        }
    )
}
