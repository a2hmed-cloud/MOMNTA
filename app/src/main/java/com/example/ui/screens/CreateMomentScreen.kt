package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.cachePickedImageToLocalFile
import com.example.core.common.isLocalPickedImageUri
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialCoverImage
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.momentTypeIcon
import com.example.core.designsystem.visibilityIcon
import com.example.data.repository.MomentSuggestion
import com.example.domain.model.Moment
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.ui.state.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateMomentScreen(
    isArabic: Boolean,
    originMoment: Moment? = null,
    aiSuggestionState: UiState<MomentSuggestion>?,
    onRequestAiSuggestion: (title: String, description: String) -> Unit,
    onDismissAiSuggestion: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        purpose: String,
        type: MomentType,
        visibility: MomentVisibility,
        participation: ParticipationPermission,
        tags: List<String>,
        coverKey: String,
        onFinished: () -> Unit
    ) -> Unit
) {
    val palette = MomentaColors.current
    var title by remember(originMoment?.id) {
        mutableStateOf(if (originMoment != null) "Ripple: ${originMoment.title}".take(120) else "")
    }
    var description by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var tagsInput by remember { mutableStateOf(originMoment?.tags?.joinToString(", ").orEmpty()) }
    var selectedType by remember { mutableStateOf(originMoment?.momentTypeEnum ?: MomentType.EXPRESSION) }
    var visibility by remember { mutableStateOf(MomentVisibility.PUBLIC) }
    var participation by remember { mutableStateOf(ParticipationPermission.OPEN) }
    var coverKey by remember { mutableStateOf("studio") }
    var isSubmitting by remember { mutableStateOf(false) }
    var pickerError by remember { mutableStateOf<String?>(null) }

    val pickContext = LocalContext.current
    val pickScope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val pickedRaw = uri.toString()
            coverKey = pickedRaw
            pickScope.launch(Dispatchers.IO) {
                val cached = cachePickedImageToLocalFile(pickContext, uri)
                if (cached != null) {
                    withContext(Dispatchers.Main) {
                        if (coverKey == pickedRaw) {
                            coverKey = cached.toString()
                        }
                    }
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedLabelColor = palette.neutralAccent,
        unfocusedLabelColor = palette.secondaryText,
        cursorColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Text(
                text = when {
                    originMoment != null && isArabic -> "إنشاء أثر متتابع"
                    originMoment != null -> "Create a Ripple"
                    isArabic -> "إنشاء لحظة حية"
                    else -> "Create a Moment"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryText
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isArabic) "صمّم تجربة يستطيع الآخرون دخولها والمساهمة فيها." else "Design an experience others can enter, contribute to, and evolve.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText
            )

            if (originMoment != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.mutedPurple.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.mutedPurple)
                        Column {
                            Text(
                                text = if (isArabic) "أثر متتابع من (الجيل ${originMoment.rippleGeneration + 1})" else "Ripple attribution (Generation ${originMoment.rippleGeneration + 1})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.mutedPurple
                            )
                            Text(
                                text = "${originMoment.title} · ${originMoment.ownerDisplayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryText
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = if (isArabic) "نوع اللحظة" else "Moment Type",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MomentType.entries.forEach { type ->
                    EditorialChip(
                        label = type.label(isArabic),
                        selected = selectedType == type,
                        icon = momentTypeIcon(type),
                        accentColor = palette.neutralAccent,
                        onClick = { selectedType = type }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = selectedType.promptHint(isArabic),
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )

            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text(if (isArabic) "العنوان" else "Title") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_moment_title_input")
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(1500) },
                label = { Text(if (isArabic) "التجربة والسياق" else "Description & invitation") },
                minLines = 3,
                maxLines = 6,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_moment_description_input")
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = purpose,
                onValueChange = { purpose = it.take(280) },
                label = { Text(if (isArabic) "الغاية (اختياري)" else "Purpose (optional)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = tagsInput,
                onValueChange = { tagsInput = it.take(140) },
                label = { Text(if (isArabic) "الوسوم مفصولة بفاصلة" else "Tags (comma-separated)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.ai_assist_label), style = MaterialTheme.typography.labelLarge, color = palette.primaryText)
                        }
                        EditorialChip(
                            label = if (isArabic) "اقتراح تصنيف" else "Suggest",
                            selected = false,
                            accentColor = palette.mutedPurple,
                            onClick = { onRequestAiSuggestion(title, description) },
                            modifier = Modifier.testTag("ai_suggest_metadata_btn")
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ai_assist_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                    when (aiSuggestionState) {
                        is UiState.Loading -> {
                            Spacer(Modifier.height(10.dp))
                            CircularProgressIndicator(color = palette.mutedPurple, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        }
                        is UiState.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(aiSuggestionState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        is UiState.Success -> {
                            val s = aiSuggestionState.data
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "${s.suggestedType.label(isArabic)} · ${s.purposeSuggestion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryText
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EditorialChip(
                                    label = if (isArabic) "تطبيق الاقتراح" else "Apply suggestion",
                                    selected = true,
                                    accentColor = palette.mutedPurple,
                                    onClick = {
                                        selectedType = s.suggestedType
                                        if (s.purposeSuggestion.isNotBlank()) purpose = s.purposeSuggestion
                                        if (s.tags.isNotEmpty()) tagsInput = s.tags.joinToString(", ")
                                        onDismissAiSuggestion()
                                    }
                                )
                                EditorialChip(
                                    label = if (isArabic) "تجاهل" else "Dismiss",
                                    selected = false,
                                    onClick = onDismissAiSuggestion
                                )
                            }
                        }
                        null -> {}
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = if (isArabic) "غلاف تحريري" else "Editorial Cover",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("studio" to "Studio", "gathering" to "Dusk", "journal" to "Archive", "" to "Minimal").forEach { (key, label) ->
                    EditorialChip(
                        label = label,
                        selected = coverKey == key,
                        onClick = { coverKey = key }
                    )
                }
                EditorialChip(
                    label = if (isArabic) "صورة" else "Photo",
                    selected = isLocalPickedImageUri(coverKey),
                    icon = Icons.Outlined.Image,
                    onClick = {
                        pickerError = null
                        try {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (_: android.content.ActivityNotFoundException) {
                            pickerError = if (isArabic) "منتقي الصور غير متاح على هذا الجهاز." else "Photo picker is unavailable on this device."
                        } catch (_: SecurityException) {
                            pickerError = if (isArabic) "تعذّر الوصول للصور حالياً." else "Unable to access photos right now."
                        } catch (_: IllegalStateException) {
                            pickerError = if (isArabic) "حاول اختيار الصورة مرة أخرى." else "Please try selecting the photo again."
                        }
                    }
                )
            }
            if (!pickerError.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = pickerError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger
                )
            }
            if (coverKey.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                EditorialCoverImage(
                    coverKey = coverKey,
                    contentDescription = "Selected Moment cover preview",
                    aspectRatio = 16f / 7.5f,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                )
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (isArabic) "الوصول المختلط — من يمكنه المشاهدة" else "Mixed Access — Who Can View",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MomentVisibility.entries.forEach { vis ->
                    EditorialChip(
                        label = vis.label(isArabic),
                        selected = visibility == vis,
                        icon = visibilityIcon(vis),
                        accentColor = palette.mutedPurple,
                        onClick = { visibility = vis }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (isArabic) "من يمكنه المشاركة والمساهمة" else "Who Can Participate",
                style = MaterialTheme.typography.labelLarge,
                color = palette.neutralAccent
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParticipationPermission.entries.forEach { perm ->
                    EditorialChip(
                        label = perm.label(isArabic),
                        selected = participation == perm,
                        accentColor = palette.mutedPurple,
                        onClick = { participation = perm }
                    )
                }
            }

            Spacer(Modifier.height(26.dp))
            EditorialPrimaryButton(
                text = when {
                    originMoment != null && isArabic -> "إطلاق الأثر المتتابع"
                    originMoment != null -> "Publish Ripple"
                    isArabic -> "نشر اللحظة الحية"
                    else -> "Publish Moment"
                },
                enabled = title.trim().length >= 2 && description.trim().isNotEmpty(),
                loading = isSubmitting,
                testTag = "publish_moment_button",
                onClick = {
                    if (isSubmitting) return@EditorialPrimaryButton
                    isSubmitting = true
                    val tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                    onSubmit(title, description, purpose, selectedType, visibility, participation, tags, coverKey) {
                        isSubmitting = false
                    }
                }
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
