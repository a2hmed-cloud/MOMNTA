package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.cachePickedImageToLocalFile
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialCoverImage
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.LifecyclePill
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.MomentImageViewerData
import com.example.core.designsystem.MomentImageViewerDialog
import com.example.core.designsystem.MutedPurple
import com.example.core.designsystem.NeutralAccent
import com.example.core.designsystem.WarmBlack
import com.example.core.designsystem.WarmBorder
import com.example.core.designsystem.WarmDanger
import com.example.core.designsystem.WarmElevatedSurface
import com.example.core.designsystem.WarmIvory
import com.example.core.designsystem.WarmSecondaryText
import com.example.core.designsystem.WarmSuccess
import com.example.core.designsystem.WarmSurface
import com.example.core.designsystem.WarmWarning
import com.example.core.designsystem.momentTypeIcon
import com.example.core.designsystem.visibilityIcon
import com.example.data.repository.SocialRepository
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.ArchiveRequest
import com.example.domain.model.Contribution
import com.example.domain.model.ContributionContentType
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentEvent
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.ui.state.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MomentDetailScreen(
    isArabic: Boolean,
    currentUserId: String,
    momentState: UiState<Moment?>,
    contributions: List<Contribution>,
    events: List<MomentEvent>,
    rippleBranches: List<Moment> = emptyList(),
    conversations: List<Conversation> = emptyList(),
    uploadProgress: Float? = null,
    isResonated: Boolean,
    archiveRequests: List<ArchiveRequest>,
    archiveSummaryState: UiState<String>?,
    onBack: () -> Unit,
    onResonate: () -> Unit,
    onJoin: () -> Unit,
    onRemix: (Moment) -> Unit,
    onOpenOrigin: (String) -> Unit,
    onOpenRippleExplorer: (rootId: String, focusId: String, mode: RippleViewMode) -> Unit = { _, _, _ -> },
    onShareToConversation: (Conversation, Moment) -> Unit = { _, _ -> },
    onAddContribution: (ContributionContentType, String, String, String, String, String) -> Unit,
    onEditMoment: (String, String, String, MomentVisibility, ParticipationPermission, List<String>) -> Unit = { _, _, _, _, _, _ -> },
    onEditContribution: (Contribution, String, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteContribution: (Contribution) -> Unit = {},
    onInitiateClosing: () -> Unit,
    onRespondConsent: (ArchiveConsentState) -> Unit,
    onFinalizeArchive: () -> Unit,
    onGenerateArchiveSummary: () -> Unit,
    onReport: (String, String) -> Unit
) {
    val context = LocalContext.current
    val windowClass = LocalMomentaWindowClass.current
    val isTablet = windowClass != MomentaWindowClass.COMPACT

    var showComposer by remember { mutableStateOf(false) }
    var showEditMomentDialog by remember { mutableStateOf(false) }
    var showShareToChatDialog by remember { mutableStateOf(false) }
    var editingContribution by remember { mutableStateOf<Contribution?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var viewerData by remember { mutableStateOf<MomentImageViewerData?>(null) }
    var tabletRightTab by remember { mutableIntStateOf(0) } // 0 = Contributions, 1 = Ripples, 2 = History

    val moment = (momentState as? UiState.Success)?.data

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .let { if (isTablet) it.widthIn(max = 1280.dp) else it.widthIn(max = 640.dp) }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = WarmIvory)
                }
                Row {
                    if (moment != null) {
                        if (moment.ownerId == currentUserId && moment.lifecycleEnum != MomentLifecycle.ARCHIVED) {
                            IconButton(
                                onClick = { showEditMomentDialog = true },
                                modifier = Modifier.testTag("detail_edit_moment_btn")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit Moment", tint = WarmIvory)
                            }
                        }
                        if (moment.visibilityEnum != MomentVisibility.PRIVATE && conversations.isNotEmpty()) {
                            IconButton(
                                onClick = { showShareToChatDialog = true },
                                modifier = Modifier.testTag("detail_share_chat_btn")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = if (isArabic) "إرسال في محادثة" else "Send to chat",
                                    tint = NeutralAccent
                                )
                            }
                        }
                        IconButton(onClick = {
                            val smartUrl = com.example.core.common.buildMomentShareUrl(
                                momentId = moment.id,
                                baseUrl = com.example.BuildConfig.APP_LINKS_BASE_URL
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "${moment.title}\n${moment.purpose.ifBlank { moment.description.take(120) }}\n$smartUrl"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Moment"))
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share link", tint = WarmSecondaryText)
                        }
                        IconButton(onClick = { showReportDialog = true }) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report", tint = WarmSecondaryText)
                        }
                    }
                }
            }

            when (momentState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeutralAccent, strokeWidth = 2.dp)
                }
                is UiState.Error -> Box(Modifier.padding(20.dp)) {
                    EditorialErrorBanner(momentState.message, stringResource(R.string.action_retry))
                }
                is UiState.Success -> {
                    if (moment == null) {
                        Box(Modifier.padding(24.dp)) {
                            Text(
                                text = if (isArabic) "هذه اللحظة غير متاحة أو خاصة." else "This Moment is unavailable or restricted.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = WarmSecondaryText
                            )
                        }
                    } else {
                        val isOwner = moment.ownerId == currentUserId
                        val isJoined = currentUserId in moment.participantUids
                        val isArchived = moment.lifecycleEnum == MomentLifecycle.ARCHIVED
                        val isClosing = moment.lifecycleEnum == MomentLifecycle.CLOSING
                        val canContribute = !isArchived && !isClosing && (
                            isOwner ||
                                currentUserId in moment.moderatorUids ||
                                moment.participationEnum == ParticipationPermission.OPEN ||
                                (moment.participationEnum == ParticipationPermission.APPROVAL_REQUIRED && isJoined)
                            )
                        val myContributions = contributions.filter { it.authorId == currentUserId }
                        val myPendingConsent = myContributions.isNotEmpty() && myContributions.any { it.consentEnum == ArchiveConsentState.PENDING }
                        val visibleContributions = if (isArchived) {
                            contributions.filter { it.consentEnum == ArchiveConsentState.APPROVED }
                        } else contributions
                        val rootId = moment.effectiveRootMomentId.ifBlank { moment.id }

                        val headerAndMetaBlock: @Composable () -> Unit = {
                            if (moment.coverKey.isNotBlank()) {
                                EditorialCoverImage(
                                    coverKey = moment.coverKey,
                                    contentDescription = moment.title,
                                    aspectRatio = 16f / 9f,
                                    onClick = {
                                        viewerData = MomentImageViewerData(
                                            imageKey = moment.coverKey,
                                            title = moment.title,
                                            subtitle = moment.ownerDisplayName + if (moment.purpose.isNotBlank()) " · ${moment.purpose}" else "",
                                            badge = moment.momentTypeEnum.label(isArabic)
                                        )
                                    },
                                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                                )
                                Spacer(Modifier.height(14.dp))
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EditorialChip(
                                    label = moment.momentTypeEnum.label(isArabic),
                                    selected = true,
                                    icon = momentTypeIcon(moment.momentTypeEnum),
                                    accentColor = NeutralAccent
                                )
                                LifecyclePill(lifecycle = moment.lifecycleEnum, isArabic = isArabic)
                                EditorialChip(
                                    label = moment.visibilityEnum.label(isArabic),
                                    icon = visibilityIcon(moment.visibilityEnum)
                                )
                            }

                            if (moment.isRemix && moment.originMomentId.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MutedPurple.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, MutedPurple.copy(alpha = 0.4f)),
                                    onClick = { onOpenOrigin(moment.originMomentId) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Hub, contentDescription = null, tint = MutedPurple, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (isArabic) "أثر متتابع (الجيل ${moment.rippleGeneration}) من: ${moment.originTitle}" else "Ripple Gen ${moment.rippleGeneration} · Origin: ${moment.originTitle}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WarmIvory
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(moment.title, style = MaterialTheme.typography.headlineLarge, color = WarmIvory)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${moment.ownerDisplayName}${if (moment.ownerPseudonym.isNotBlank()) " · @${moment.ownerPseudonym}" else ""} · ${moment.participationEnum.label(isArabic)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmSecondaryText
                            )
                            if (moment.purpose.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = moment.purpose,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeutralAccent
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(moment.description, style = MaterialTheme.typography.bodyLarge, color = WarmIvory)

                            if (moment.tags.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    moment.tags.forEach { tag ->
                                        EditorialChip(label = "#$tag")
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EditorialChip(
                                    label = if (isResonated) stringResource(R.string.action_resonate) else stringResource(R.string.action_resonate_verb),
                                    selected = isResonated,
                                    accentColor = MutedPurple,
                                    onClick = onResonate,
                                    modifier = Modifier.testTag("detail_resonate_btn")
                                )
                                if (!isOwner && !isArchived && !isClosing && moment.participationEnum == ParticipationPermission.OPEN) {
                                    EditorialChip(
                                        label = if (isJoined) stringResource(R.string.action_joined) else stringResource(R.string.action_join),
                                        selected = isJoined,
                                        accentColor = NeutralAccent,
                                        onClick = onJoin
                                    )
                                }
                                EditorialChip(
                                    label = stringResource(R.string.action_remix),
                                    icon = Icons.Rounded.Hub,
                                    accentColor = MutedPurple,
                                    onClick = { onRemix(moment) },
                                    modifier = Modifier.testTag("detail_ripple_btn")
                                )
                                EditorialChip(
                                    label = if (isArabic) "خريطة التفرّع" else "Mind Map",
                                    accentColor = NeutralAccent,
                                    onClick = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.MIND_MAP) },
                                    modifier = Modifier.testTag("detail_open_map_btn")
                                )
                            }
                        }

                        val archiveCardBlock: @Composable () -> Unit = {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = WarmSurface,
                                border = BorderStroke(1.dp, if (isClosing) WarmWarning.copy(alpha = 0.5f) else WarmBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = if (isArchived) NeutralAccent else WarmWarning, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = if (isArchived) stringResource(R.string.archive_read_only) else stringResource(R.string.archive_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmIvory
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isArchived -> if (isArabic) "أرشيف دائم للقراءة فقط. تُعرض هنا المساهمات التي وافق أصحابها صراحةً فقط." else "Permanent read-only archive. Only contributions approved by their authors appear here."
                                            isClosing -> if (isArabic) "هذه اللحظة قيد الإغلاق. يملك كل مساهم قرار حفظ مساهمته بشكل مستقل ولا يمكن للمالك تجاوز قراره." else "This Moment is closing. Each contributor independently approves or declines preservation — owners cannot override."
                                            else -> if (isArabic) "عند جاهزية الإغلاق، سيُطلب من كل مساهم الموافقة بشكل مستقل قبل الأرشفة." else "When ready to close, every contributor will receive an individual consent request before archiving."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmSecondaryText
                                    )
                                    if ((isClosing || isArchived) && myContributions.isNotEmpty()) {
                                        Text(
                                            text = if (myPendingConsent) stringResource(R.string.archive_pending) else "Your choice: ${myContributions.first().consentEnum.label(isArabic)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NeutralAccent
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            EditorialChip(
                                                label = stringResource(R.string.archive_approve),
                                                selected = myContributions.first().consentEnum == ArchiveConsentState.APPROVED,
                                                accentColor = WarmSuccess,
                                                onClick = { onRespondConsent(ArchiveConsentState.APPROVED) },
                                                modifier = Modifier.testTag("consent_approve_btn")
                                            )
                                            EditorialChip(
                                                label = stringResource(R.string.archive_decline),
                                                selected = myContributions.first().consentEnum == ArchiveConsentState.DECLINED,
                                                accentColor = WarmDanger,
                                                onClick = { onRespondConsent(ArchiveConsentState.DECLINED) },
                                                modifier = Modifier.testTag("consent_decline_btn")
                                            )
                                        }
                                    }
                                    if (isOwner && !isClosing && !isArchived) {
                                        EditorialSecondaryButton(
                                            text = if (isArabic) "بدء الإغلاق وطلب الموافقات" else "Initiate Closing & Request Consent",
                                            onClick = onInitiateClosing,
                                            testTag = "initiate_closing_btn"
                                        )
                                    }
                                    if (isOwner && isClosing) {
                                        val approved = archiveRequests.count { it.statusEnum == ArchiveConsentState.APPROVED }
                                        val declined = archiveRequests.count { it.statusEnum == ArchiveConsentState.DECLINED }
                                        val pending = archiveRequests.count { it.statusEnum == ArchiveConsentState.PENDING }
                                        Text(
                                            text = "$approved approved · $declined declined · $pending pending",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmSecondaryText
                                        )
                                        EditorialPrimaryButton(
                                            text = if (isArabic) "تثبيت الأرشيف للقراءة فقط" else "Finalize Read-Only Archive",
                                            onClick = onFinalizeArchive,
                                            testTag = "finalize_archive_btn"
                                        )
                                    }
                                    if (isArchived) {
                                        EditorialChip(
                                            label = if (isArabic) "ملخص الأرشيف (مساعد هادئ)" else "Summarize Approved Archive",
                                            icon = Icons.Outlined.AutoAwesome,
                                            accentColor = MutedPurple,
                                            onClick = onGenerateArchiveSummary
                                        )
                                        when (archiveSummaryState) {
                                            is UiState.Loading -> CircularProgressIndicator(color = MutedPurple, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                            is UiState.Error -> Text(archiveSummaryState.message, style = MaterialTheme.typography.bodySmall, color = WarmDanger)
                                            is UiState.Success -> Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = WarmElevatedSurface
                                            ) {
                                                Text(
                                                    text = archiveSummaryState.data,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = WarmIvory,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                            null -> {}
                                        }
                                    }
                                }
                            }
                        }

                        if (isTablet) {
                            // Dedicated two-pane tablet Moment Detail layout
                            Row(modifier = Modifier.fillMaxSize().testTag("detail_tablet_split")) {
                                LazyColumn(
                                    contentPadding = PaddingValues(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.weight(0.5f).fillMaxHeight()
                                ) {
                                    item { headerAndMetaBlock() }
                                    if (isClosing || isArchived || (isOwner && contributions.isNotEmpty())) {
                                        item { archiveCardBlock() }
                                    }
                                }
                                VerticalDivider(color = WarmBorder)
                                Column(modifier = Modifier.weight(0.5f).fillMaxHeight()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                    ) {
                                        EditorialChip(
                                            label = if (isArabic) "المساهمات (${visibleContributions.size})" else "Contributions (${visibleContributions.size})",
                                            selected = tabletRightTab == 0,
                                            accentColor = MutedPurple,
                                            onClick = { tabletRightTab = 0 }
                                        )
                                        EditorialChip(
                                            label = if (isArabic) "التفرعات (${rippleBranches.size})" else "Ripples (${rippleBranches.size})",
                                            selected = tabletRightTab == 1,
                                            accentColor = MutedPurple,
                                            onClick = { tabletRightTab = 1 }
                                        )
                                        EditorialChip(
                                            label = if (isArabic) "السجل (${events.size})" else "History (${events.size})",
                                            selected = tabletRightTab == 2,
                                            accentColor = NeutralAccent,
                                            onClick = { tabletRightTab = 2 }
                                        )
                                    }
                                    HorizontalDivider(color = WarmBorder)
                                    LazyColumn(
                                        contentPadding = PaddingValues(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        when (tabletRightTab) {
                                            0 -> {
                                                if (canContribute) {
                                                    item {
                                                        EditorialChip(
                                                            label = if (showComposer) stringResource(R.string.action_cancel) else stringResource(R.string.action_contribute),
                                                            selected = !showComposer,
                                                            accentColor = MutedPurple,
                                                            onClick = { showComposer = !showComposer },
                                                            modifier = Modifier.testTag("toggle_contribution_composer_btn")
                                                        )
                                                    }
                                                }
                                                if (showComposer && canContribute) {
                                                    item {
                                                        ContributionComposer(
                                                            isArabic = isArabic,
                                                            onSubmit = { type, body, link, img, prompt, answer ->
                                                                onAddContribution(type, body, link, img, prompt, answer)
                                                                showComposer = false
                                                            }
                                                        )
                                                    }
                                                }
                                                if (uploadProgress != null) {
                                                    item {
                                                        LinearProgressIndicator(
                                                            progress = { uploadProgress },
                                                            color = MutedPurple,
                                                            trackColor = WarmBorder,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                    }
                                                }
                                                if (visibleContributions.isEmpty()) {
                                                    item {
                                                        Text(
                                                            text = if (isArabic) "لا مساهمات بعد." else "No contributions yet.",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = WarmSecondaryText
                                                        )
                                                    }
                                                } else {
                                                    items(visibleContributions, key = { it.id }) { contrib ->
                                                        val canModify = contrib.authorId == currentUserId && !isArchived && !isClosing
                                                        ContributionCard(
                                                            contrib = contrib,
                                                            isArabic = isArabic,
                                                            canModify = canModify,
                                                            onEdit = { editingContribution = contrib },
                                                            onDelete = { onDeleteContribution(contrib) },
                                                            onImageClick = {
                                                                viewerData = MomentImageViewerData(
                                                                    imageKey = contrib.imageUri,
                                                                    title = contrib.authorName.ifBlank { "Participant" },
                                                                    subtitle = contrib.body.ifBlank { contrib.structuredAnswer },
                                                                    badge = contrib.contentTypeEnum.label(isArabic)
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                            1 -> {
                                                item {
                                                    RippleBranchesSection(
                                                        branches = rippleBranches,
                                                        isArabic = isArabic,
                                                        onOpenBranch = onOpenOrigin,
                                                        onOpenThread = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.THREAD) },
                                                        onOpenMindMap = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.MIND_MAP) }
                                                    )
                                                }
                                            }
                                            2 -> {
                                                if (events.isEmpty()) {
                                                    item {
                                                        Text(
                                                            text = if (isArabic) "لا يوجد سجل بعد." else "No history events yet.",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = WarmSecondaryText
                                                        )
                                                    }
                                                } else {
                                                    items(events, key = { it.id }) { ev ->
                                                        Row(
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = "${ev.actorName}: ${ev.summary}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = WarmSecondaryText,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Text(
                                                                text = formatRelativeMomentTime(ev.createdAt?.toDate()?.time ?: 0L, isArabic),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = NeutralAccent
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Mobile single-column Moment Detail layout
                            LazyColumn(
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item { headerAndMetaBlock() }

                                if (isClosing || isArchived || (isOwner && contributions.isNotEmpty())) {
                                    item { archiveCardBlock() }
                                }

                                item {
                                    HorizontalDivider(color = WarmBorder)
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isArchived) {
                                                if (isArabic) "المساهمات الموافق على حفظها" else "Consented Contributions"
                                            } else {
                                                if (isArabic) "المساهمات" else "Contributions"
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            color = WarmIvory
                                        )
                                        if (canContribute) {
                                            EditorialChip(
                                                label = if (showComposer) stringResource(R.string.action_cancel) else stringResource(R.string.action_contribute),
                                                selected = !showComposer,
                                                accentColor = MutedPurple,
                                                onClick = { showComposer = !showComposer },
                                                modifier = Modifier.testTag("toggle_contribution_composer_btn")
                                            )
                                        }
                                    }
                                }

                                if (showComposer && canContribute) {
                                    item {
                                        ContributionComposer(
                                            isArabic = isArabic,
                                            onSubmit = { type, body, link, img, prompt, answer ->
                                                onAddContribution(type, body, link, img, prompt, answer)
                                                showComposer = false
                                            }
                                        )
                                    }
                                }

                                if (uploadProgress != null) {
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (isArabic) "جارٍ رفع الصورة..." else "Uploading media…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeutralAccent
                                            )
                                            LinearProgressIndicator(
                                                progress = { uploadProgress },
                                                color = MutedPurple,
                                                trackColor = WarmBorder,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                if (visibleContributions.isEmpty()) {
                                    item {
                                        Text(
                                            text = if (isArchived) {
                                                if (isArabic) "لا توجد مساهمات موافق على حفظها في هذا الأرشيف." else "No contributions were approved for permanent preservation."
                                            } else {
                                                if (isArabic) "كن أول من يضيف مساهمة تشكّل هذه اللحظة." else "No contributions yet. Enter this Moment and add what comes next."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = WarmSecondaryText
                                        )
                                    }
                                } else {
                                    items(visibleContributions, key = { it.id }) { contrib ->
                                        val canModify = contrib.authorId == currentUserId && !isArchived && !isClosing
                                        ContributionCard(
                                            contrib = contrib,
                                            isArabic = isArabic,
                                            canModify = canModify,
                                            onEdit = { editingContribution = contrib },
                                            onDelete = { onDeleteContribution(contrib) },
                                            onImageClick = {
                                                viewerData = MomentImageViewerData(
                                                    imageKey = contrib.imageUri,
                                                    title = contrib.authorName.ifBlank { "Participant" },
                                                    subtitle = contrib.body.ifBlank { contrib.structuredAnswer },
                                                    badge = contrib.contentTypeEnum.label(isArabic)
                                                )
                                            }
                                        )
                                    }
                                }

                                item {
                                    RippleBranchesSection(
                                        branches = rippleBranches,
                                        isArabic = isArabic,
                                        onOpenBranch = onOpenOrigin,
                                        onOpenThread = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.THREAD) },
                                        onOpenMindMap = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.MIND_MAP) }
                                    )
                                }

                                if (events.isNotEmpty()) {
                                    item {
                                        Spacer(Modifier.height(8.dp))
                                        HorizontalDivider(color = WarmBorder)
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = if (isArabic) "السجل الزمني للحظة" else "Chronological History",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = WarmIvory
                                        )
                                    }
                                    items(events, key = { it.id }) { ev ->
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "${ev.actorName}: ${ev.summary}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WarmSecondaryText,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatRelativeMomentTime(ev.createdAt?.toDate()?.time ?: 0L, isArabic),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeutralAccent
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

    viewerData?.let { data ->
        MomentImageViewerDialog(
            data = data,
            isArabic = isArabic,
            onDismiss = { viewerData = null }
        )
    }

    if (showShareToChatDialog && moment != null) {
        AlertDialog(
            onDismissRequest = { showShareToChatDialog = false },
            containerColor = WarmSurface,
            title = { Text(if (isArabic) "إرسال اللحظة في محادثة" else "Send to conversation", color = WarmIvory) },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val title = SocialRepository.resolveConversationTitle(conv, currentUserId)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WarmElevatedSurface,
                            border = BorderStroke(1.dp, WarmBorder),
                            onClick = {
                                onShareToConversation(conv, moment)
                                showShareToChatDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall, color = WarmIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (conv.lastMessagePreview.isNotBlank()) {
                                    Text(conv.lastMessagePreview, style = MaterialTheme.typography.labelSmall, color = WarmSecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareToChatDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = WarmSecondaryText)
                }
            }
        )
    }

    if (showEditMomentDialog && moment != null) {
        EditMomentDialog(
            moment = moment,
            isArabic = isArabic,
            onDismiss = { showEditMomentDialog = false },
            onSave = onEditMoment
        )
    }

    editingContribution?.let { target ->
        EditContributionDialog(
            contribution = target,
            isArabic = isArabic,
            onDismiss = { editingContribution = null },
            onSave = { body, link, answer -> onEditContribution(target, body, link, answer) }
        )
    }

    if (showReportDialog && moment != null) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = WarmSurface,
            title = { Text(if (isArabic) "الإبلاغ عن اللحظة" else "Report Moment", color = WarmIvory) },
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
                        onReport(moment.id, reportReason.trim())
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
private fun ContributionComposer(
    isArabic: Boolean,
    onSubmit: (ContributionContentType, String, String, String, String, String) -> Unit
) {
    var contentType by remember { mutableStateOf(ContributionContentType.TEXT) }
    var body by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }

    val composerContext = LocalContext.current
    val composerScope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val pickedRaw = uri.toString()
            imageUri = pickedRaw
            contentType = ContributionContentType.IMAGE
            composerScope.launch(Dispatchers.IO) {
                val cached = cachePickedImageToLocalFile(composerContext, uri)
                if (cached != null) {
                    withContext(Dispatchers.Main) {
                        if (imageUri == pickedRaw) {
                            imageUri = cached.toString()
                        }
                    }
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NeutralAccent,
        unfocusedBorderColor = WarmBorder,
        focusedTextColor = WarmIvory,
        unfocusedTextColor = WarmIvory,
        focusedContainerColor = WarmElevatedSurface,
        unfocusedContainerColor = WarmElevatedSurface
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ContributionContentType.entries.forEach { t ->
                    EditorialChip(
                        label = t.label(isArabic),
                        selected = contentType == t,
                        accentColor = NeutralAccent,
                        onClick = {
                            if (t == ContributionContentType.IMAGE) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            contentType = t
                        }
                    )
                }
            }
            if (contentType == ContributionContentType.STRUCTURED_ANSWER) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it.take(180) },
                    label = { Text(if (isArabic) "المحور أو السؤال" else "Aspect / Prompt") },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it.take(1000) },
                    label = { Text(if (isArabic) "إجابتك" else "Your answer") },
                    minLines = 2,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(2000) },
                    label = { Text(if (isArabic) "أضف مساهمتك..." else "Add your contribution…") },
                    minLines = 2,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contribution_body_input")
                )
            }
            if (contentType == ContributionContentType.LINK) {
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it.take(500) },
                    label = { Text("https://…") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, tint = NeutralAccent) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (contentType == ContributionContentType.IMAGE && imageUri.isNotBlank()) {
                EditorialCoverImage(
                    coverKey = imageUri,
                    contentDescription = "Attached contribution image",
                    aspectRatio = 16f / 9f,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                )
            }
            EditorialPrimaryButton(
                text = if (isArabic) "إضافة المساهمة" else "Add Contribution",
                enabled = body.trim().isNotEmpty() || answer.trim().isNotEmpty() || imageUri.isNotBlank(),
                testTag = "submit_contribution_btn",
                onClick = { onSubmit(contentType, body, linkUrl, imageUri, prompt, answer) }
            )
        }
    }
}

@Composable
private fun ContributionCard(
    contrib: Contribution,
    isArabic: Boolean,
    canModify: Boolean = false,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onImageClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = contrib.authorName.ifBlank { "Participant" },
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmIvory
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatRelativeMomentTime(contrib.createdAt?.toDate()?.time ?: 0L, isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmSecondaryText
                    )
                    if (canModify) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_contribution_btn")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit contribution", tint = WarmSecondaryText, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_contribution_btn")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete contribution", tint = WarmDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (contrib.imageUri.isNotBlank()) {
                EditorialCoverImage(
                    coverKey = contrib.imageUri,
                    contentDescription = "Contribution visual",
                    aspectRatio = 16f / 9f,
                    onClick = onImageClick,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                )
            }
            if (contrib.structuredAnswer.isNotBlank()) {
                if (contrib.structuredPrompt.isNotBlank()) {
                    Text(contrib.structuredPrompt, style = MaterialTheme.typography.labelSmall, color = NeutralAccent)
                }
                Text(contrib.structuredAnswer, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
            }
            if (contrib.body.isNotBlank()) {
                Text(contrib.body, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
            }
            if (contrib.linkUrl.isNotBlank()) {
                Text(contrib.linkUrl, style = MaterialTheme.typography.labelMedium, color = MutedPurple)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = contrib.contentTypeEnum.label(isArabic),
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmSecondaryText
                )
                Text(
                    text = "· Archive consent: ${contrib.consentEnum.label(isArabic)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = when (contrib.consentEnum) {
                        ArchiveConsentState.APPROVED -> WarmSuccess
                        ArchiveConsentState.DECLINED -> WarmDanger
                        ArchiveConsentState.PENDING -> NeutralAccent
                    }
                )
            }
        }
    }
}
