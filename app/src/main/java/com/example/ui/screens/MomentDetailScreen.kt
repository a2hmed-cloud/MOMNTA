package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.core.common.distinctByNonBlankId
import com.example.core.common.findBaseActivityContext
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialCoverImage
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.EditorialPrimaryButton
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.LifecyclePill
import com.example.core.designsystem.LocalMomentaWindowClass
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.MomentaWindowClass
import com.example.core.designsystem.MomentImageViewerData
import com.example.core.designsystem.MomentImageViewerDialog
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.core.designsystem.momentTypeIcon
import com.example.core.designsystem.visibilityIcon
import com.example.data.repository.SocialRepository
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.ArchiveRequest
import com.example.domain.model.ConnectionRelationship
import com.example.domain.model.Contribution
import com.example.domain.model.ContributionContentType
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentEvent
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.domain.model.ResolvedConnectionState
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
    onAddContribution: (ContributionContentType, String, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onEditMoment: (String, String, String, MomentVisibility, ParticipationPermission, List<String>) -> Unit = { _, _, _, _, _, _ -> },
    onEditContribution: (Contribution, String, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteContribution: (Contribution) -> Unit = {},
    onInitiateClosing: () -> Unit,
    onRespondConsent: (ArchiveConsentState) -> Unit,
    onFinalizeArchive: () -> Unit,
    onGenerateArchiveSummary: () -> Unit,
    onReport: (String, String) -> Unit,
    isAuthorBlocked: Boolean = false,
    authorConnectionState: ResolvedConnectionState = ResolvedConnectionState(ConnectionRelationship.NONE),
    onSendConnectionRequest: (String, String) -> Unit = { _, _ -> },
    onAcceptConnection: (String) -> Unit = {},
    onRemoveConnection: (String) -> Unit = {},
    onOpenUserProfile: (String) -> Unit = {},
    onToggleBlockAuthor: (String) -> Unit = {},
    onDeleteMoment: ((() -> Unit) -> Unit)? = null,
    hasMoreContributions: Boolean = false,
    onLoadMoreContributions: () -> Unit = {},
    hasMoreEvents: Boolean = false,
    onLoadMoreEvents: () -> Unit = {}
) {
    val palette = MomentaColors.current
    val context = LocalContext.current
    val windowClass = LocalMomentaWindowClass.current
    val isTablet = windowClass != MomentaWindowClass.COMPACT

    var showComposer by remember { mutableStateOf(false) }
    var showEditMomentDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var isDeletingMoment by remember { mutableStateOf(false) }
    var showShareSheetDialog by remember { mutableStateOf(false) }
    var linkCopiedJustNow by remember { mutableStateOf(false) }
    var showShareToChatDialog by remember { mutableStateOf(false) }
    var editingContribution by remember { mutableStateOf<Contribution?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var viewerData by remember { mutableStateOf<MomentImageViewerData?>(null) }
    // Shared tab state separates Contributions, Ripples, and History on BOTH mobile and tablet.
    var activeDetailTab by remember { mutableIntStateOf(0) }

    val moment = (momentState as? UiState.Success)?.data

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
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
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Row {
                    if (moment != null) {
                        if (moment.ownerId == currentUserId && moment.lifecycleEnum != MomentLifecycle.ARCHIVED) {
                            IconButton(
                                onClick = { showEditMomentDialog = true },
                                modifier = Modifier.testTag("detail_edit_moment_btn")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit Moment", tint = palette.primaryText)
                            }
                            if (onDeleteMoment != null) {
                                IconButton(
                                    onClick = { showDeleteConfirmDialog = true },
                                    modifier = Modifier.testTag("detail_delete_moment_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = stringResource(
                                            if (moment.isRemix) R.string.action_delete_ripple else R.string.action_delete_moment
                                        ),
                                        tint = palette.danger
                                    )
                                }
                            }
                        }
                        if (moment.ownerId != currentUserId && moment.ownerId.isNotBlank()) {
                            IconButton(
                                onClick = { onToggleBlockAuthor(moment.ownerId) },
                                modifier = Modifier.testTag("detail_block_author_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = stringResource(
                                        if (isAuthorBlocked) R.string.action_unblock_user else R.string.action_block_user
                                    ),
                                    tint = if (isAuthorBlocked) palette.danger else palette.secondaryText
                                )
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
                                    tint = palette.neutralAccent
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                linkCopiedJustNow = false
                                showShareSheetDialog = true
                            },
                            modifier = Modifier.testTag("detail_share_btn")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share Moment", tint = palette.secondaryText)
                        }
                        IconButton(onClick = { showReportDialog = true }) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report", tint = palette.secondaryText)
                        }
                    }
                }
            }

            when (momentState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp)
                }
                is UiState.Error -> Box(Modifier.padding(20.dp)) {
                    EditorialErrorBanner(momentState.message, stringResource(R.string.action_retry))
                }
                is UiState.Success -> {
                    if (moment == null || isAuthorBlocked) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = if (isAuthorBlocked) {
                                    if (isArabic) "تم إخفاء هذا المحتوى لأنك حظرت صاحبه." else "This content is hidden because you blocked the author."
                                } else {
                                    if (isArabic) "هذه اللحظة غير متاحة أو خاصة." else "This Moment is unavailable or restricted."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.secondaryText
                            )
                            if (isAuthorBlocked && moment != null) {
                                EditorialChip(
                                    label = stringResource(R.string.action_unblock_user),
                                    accentColor = palette.mutedPurple,
                                    onClick = { onToggleBlockAuthor(moment.ownerId) },
                                    modifier = Modifier.testTag("detail_unblock_author_btn")
                                )
                            }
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
                        val visibleContributions = remember(contributions, isArchived) {
                            val filtered = if (isArchived) {
                                contributions.filter { it.consentEnum == ArchiveConsentState.APPROVED }
                            } else contributions
                            filtered.distinctByNonBlankId { it.id }
                        }
                        val safeEvents = remember(events) { events.distinctByNonBlankId { it.id } }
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
                                    accentColor = palette.neutralAccent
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
                                    color = palette.mutedPurple.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.4f)),
                                    onClick = { onOpenOrigin(moment.originMomentId) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (isArabic) "أثر متتابع (الجيل ${moment.rippleGeneration}) من: ${moment.originTitle}" else "Ripple Gen ${moment.rippleGeneration} · Origin: ${moment.originTitle}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primaryText
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Text(moment.title, style = MaterialTheme.typography.headlineLarge, color = palette.primaryText)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${moment.ownerDisplayName}${if (moment.ownerPseudonym.isNotBlank()) " · @${moment.ownerPseudonym}" else ""} · ${moment.participationEnum.label(isArabic)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.mutedPurple,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .let { mod ->
                                            if (moment.ownerId.isNotBlank()) {
                                                mod
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onOpenUserProfile(moment.ownerId) }
                                                    .testTag("detail_author_profile_btn")
                                            } else mod
                                        }
                                        .padding(vertical = 4.dp)
                                )
                                if (!isOwner && moment.ownerId.isNotBlank()) {
                                    val (labelRes, selected, accent, action) = when (authorConnectionState.relationship) {
                                        ConnectionRelationship.CONNECTED -> Quad(
                                            R.string.action_connected,
                                            true,
                                            palette.success
                                        ) { onOpenUserProfile(moment.ownerId) }
                                        ConnectionRelationship.REQUEST_SENT -> Quad(
                                            R.string.action_request_sent,
                                            true,
                                            palette.neutralAccent
                                        ) {
                                            val edgeId = authorConnectionState.edge?.id.orEmpty()
                                            if (edgeId.isNotBlank()) onRemoveConnection(edgeId)
                                        }
                                        ConnectionRelationship.REQUEST_RECEIVED -> Quad(
                                            R.string.action_accept_connection,
                                            true,
                                            palette.mutedPurple
                                        ) {
                                            val edgeId = authorConnectionState.edge?.id.orEmpty()
                                            if (edgeId.isNotBlank()) onAcceptConnection(edgeId)
                                        }
                                        else -> Quad(
                                            R.string.action_connect,
                                            false,
                                            palette.mutedPurple
                                        ) { onSendConnectionRequest(moment.ownerId, moment.ownerDisplayName) }
                                    }
                                    EditorialChip(
                                        label = stringResource(labelRes),
                                        selected = selected,
                                        accentColor = accent,
                                        onClick = action,
                                        modifier = Modifier.testTag("detail_connect_author_btn")
                                    )
                                }
                            }
                            if (moment.purpose.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = moment.purpose,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.neutralAccent
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(moment.description, style = MaterialTheme.typography.bodyLarge, color = palette.primaryText)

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
                                    accentColor = palette.mutedPurple,
                                    onClick = onResonate,
                                    modifier = Modifier.testTag("detail_resonate_btn")
                                )
                                if (!isOwner && !isArchived && !isClosing && moment.participationEnum == ParticipationPermission.OPEN) {
                                    EditorialChip(
                                        label = if (isJoined) stringResource(R.string.action_joined) else stringResource(R.string.action_join),
                                        selected = isJoined,
                                        accentColor = palette.neutralAccent,
                                        onClick = onJoin
                                    )
                                }
                                EditorialChip(
                                    label = stringResource(R.string.action_remix),
                                    icon = Icons.Rounded.Hub,
                                    accentColor = palette.mutedPurple,
                                    onClick = { onRemix(moment) },
                                    modifier = Modifier.testTag("detail_ripple_btn")
                                )
                                EditorialChip(
                                    label = if (isArabic) "خريطة التفرّع" else "Mind Map",
                                    accentColor = palette.neutralAccent,
                                    onClick = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.MIND_MAP) },
                                    modifier = Modifier.testTag("detail_open_map_btn")
                                )
                            }
                        }

                        val archiveCardBlock: @Composable () -> Unit = {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, if (isClosing) palette.warning.copy(alpha = 0.5f) else palette.border),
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
                                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = if (isArchived) palette.neutralAccent else palette.warning, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = if (isArchived) stringResource(R.string.archive_read_only) else stringResource(R.string.archive_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.primaryText
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isArchived -> if (isArabic) "أرشيف دائم للقراءة فقط. تُعرض هنا المساهمات التي وافق أصحابها صراحةً فقط." else "Permanent read-only archive. Only contributions approved by their authors appear here."
                                            isClosing -> if (isArabic) "هذه اللحظة قيد الإغلاق. يملك كل مساهم قرار حفظ مساهمته بشكل مستقل ولا يمكن للمالك تجاوز قراره." else "This Moment is closing. Each contributor independently approves or declines preservation — owners cannot override."
                                            else -> if (isArabic) "عند جاهزية الإغلاق، سيُطلب من كل مساهم الموافقة بشكل مستقل قبل الأرشفة." else "When ready to close, every contributor will receive an individual consent request before archiving."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText
                                    )
                                    val myArchiveRequest = archiveRequests.firstOrNull { it.contributorId == currentUserId }
                                    val myCurrentConsent = myContributions.firstOrNull()?.consentEnum
                                        ?: myArchiveRequest?.statusEnum
                                        ?: ArchiveConsentState.PENDING
                                    if (isClosing && (myContributions.isNotEmpty() || myArchiveRequest != null)) {
                                        Text(
                                            text = if (myCurrentConsent == ArchiveConsentState.PENDING) {
                                                stringResource(R.string.archive_pending)
                                            } else {
                                                if (isArabic) "قرارك: ${myCurrentConsent.label(true)}" else "Your choice: ${myCurrentConsent.label(false)}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.neutralAccent
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            EditorialChip(
                                                label = stringResource(R.string.archive_approve),
                                                selected = myCurrentConsent == ArchiveConsentState.APPROVED,
                                                accentColor = palette.success,
                                                onClick = { onRespondConsent(ArchiveConsentState.APPROVED) },
                                                modifier = Modifier.testTag("consent_approve_btn")
                                            )
                                            EditorialChip(
                                                label = stringResource(R.string.archive_decline),
                                                selected = myCurrentConsent == ArchiveConsentState.DECLINED,
                                                accentColor = palette.danger,
                                                onClick = { onRespondConsent(ArchiveConsentState.DECLINED) },
                                                modifier = Modifier.testTag("consent_decline_btn")
                                            )
                                        }
                                    } else if (isArchived && (myContributions.isNotEmpty() || myArchiveRequest != null)) {
                                        Text(
                                            text = if (isArabic) {
                                                "قرارك النهائي: ${myCurrentConsent.label(true)}"
                                            } else {
                                                "Final choice: ${myCurrentConsent.label(false)}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.secondaryText
                                        )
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
                                            color = palette.secondaryText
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
                                            accentColor = palette.mutedPurple,
                                            onClick = onGenerateArchiveSummary
                                        )
                                        when (archiveSummaryState) {
                                            is UiState.Loading -> CircularProgressIndicator(color = palette.mutedPurple, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                            is UiState.Error -> Text(archiveSummaryState.message, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                                            is UiState.Success -> Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = palette.elevatedSurface
                                            ) {
                                                Text(
                                                    text = archiveSummaryState.data,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.primaryText,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                            null -> {}
                                        }
                                    }
                                }
                            }
                        }

                        val tabStrip: @Composable () -> Unit = {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EditorialChip(
                                    label = if (isArabic) "المساهمات (${visibleContributions.size})" else "Contributions (${visibleContributions.size})",
                                    selected = activeDetailTab == 0,
                                    accentColor = palette.mutedPurple,
                                    onClick = { activeDetailTab = 0 },
                                    modifier = Modifier.testTag("detail_tab_contributions")
                                )
                                EditorialChip(
                                    label = if (isArabic) "التفرعات (${rippleBranches.size})" else "Ripples (${rippleBranches.size})",
                                    selected = activeDetailTab == 1,
                                    accentColor = palette.mutedPurple,
                                    onClick = { activeDetailTab = 1 },
                                    modifier = Modifier.testTag("detail_tab_ripples")
                                )
                                EditorialChip(
                                    label = if (isArabic) "السجل (${events.size})" else "History (${events.size})",
                                    selected = activeDetailTab == 2,
                                    accentColor = palette.neutralAccent,
                                    onClick = { activeDetailTab = 2 },
                                    modifier = Modifier.testTag("detail_tab_history")
                                )
                            }
                        }

                        val tabListItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
                            when (activeDetailTab) {
                                0 -> {
                                    if (canContribute) {
                                        item {
                                            EditorialChip(
                                                label = if (showComposer) stringResource(R.string.action_cancel) else stringResource(R.string.action_contribute),
                                                selected = !showComposer,
                                                accentColor = palette.mutedPurple,
                                                onClick = { showComposer = !showComposer },
                                                modifier = Modifier.testTag("toggle_contribution_composer_btn")
                                            )
                                        }
                                    }
                                    if (showComposer && canContribute) {
                                        item {
                                            ContributionComposer(
                                                isArabic = isArabic,
                                                onSubmit = { type, body, link, img, prompt, answer, onFinished ->
                                                    onAddContribution(type, body, link, img, prompt, answer) { ok ->
                                                        onFinished(ok)
                                                        if (ok) {
                                                            showComposer = false
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    if (uploadProgress != null) {
                                        item {
                                            LinearProgressIndicator(
                                                progress = { uploadProgress },
                                                color = palette.mutedPurple,
                                                trackColor = palette.border,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    if (visibleContributions.isEmpty()) {
                                        item {
                                            Text(
                                                text = if (isArchived) {
                                                    if (isArabic) "لا توجد مساهمات موافق على حفظها في هذا الأرشيف." else "No contributions were approved for permanent preservation."
                                                } else {
                                                    if (isArabic) "لا مساهمات بعد. كن أول من يشارك في تشكيل هذه اللحظة." else "No contributions yet. Enter this Moment and add what comes next."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.secondaryText
                                            )
                                        }
                                    } else {
                                        itemsIndexed(
                                            items = visibleContributions,
                                            key = { idx, c -> c.id.ifBlank { "contrib_tmp_$idx" } }
                                        ) { _, contrib ->
                                            val canModify = contrib.authorId == currentUserId && !isArchived && !isClosing
                                            ContributionCard(
                                                contrib = contrib,
                                                isArabic = isArabic,
                                                canModify = canModify,
                                                onEdit = { editingContribution = contrib },
                                                onDelete = { onDeleteContribution(contrib) },
                                                onOpenAuthorProfile = onOpenUserProfile,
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
                                        if (hasMoreContributions) {
                                            item(key = "detail_contribs_load_more") {
                                                ShowMoreArrowButton(
                                                    label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                                    onClick = onLoadMoreContributions,
                                                    testTag = "detail_contribs_show_more_btn"
                                                )
                                            }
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
                                            onOpenMindMap = { onOpenRippleExplorer(rootId, moment.id, RippleViewMode.MIND_MAP) },
                                            onOpenAuthorProfile = onOpenUserProfile
                                        )
                                    }
                                }
                                2 -> {
                                    if (safeEvents.isEmpty()) {
                                        item {
                                            Text(
                                                text = if (isArabic) "لا يوجد سجل بعد." else "No history events yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.secondaryText
                                            )
                                        }
                                    } else {
                                        itemsIndexed(
                                            items = safeEvents,
                                            key = { idx, ev -> ev.id.ifBlank { "event_tmp_$idx" } }
                                        ) { _, ev ->
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "${ev.actorName}: ${ev.summary}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (ev.actorId.isNotBlank()) palette.mutedPurple else palette.secondaryText,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .let { mod ->
                                                            if (ev.actorId.isNotBlank()) {
                                                                mod
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .clickable { onOpenUserProfile(ev.actorId) }
                                                                    .testTag("detail_event_actor_${ev.id}")
                                                            } else mod
                                                        }
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = formatRelativeMomentTime(ev.createdAt?.toDate()?.time ?: 0L, isArabic),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.neutralAccent
                                                )
                                            }
                                        }
                                        if (hasMoreEvents) {
                                            item(key = "detail_events_load_more") {
                                                ShowMoreArrowButton(
                                                    label = if (isArabic) "عرض المزيد" else stringResource(R.string.action_show_more),
                                                    onClick = onLoadMoreEvents,
                                                    testTag = "detail_events_show_more_btn"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isTablet) {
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
                                VerticalDivider(color = palette.border)
                                Column(modifier = Modifier.weight(0.5f).fillMaxHeight()) {
                                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                        tabStrip()
                                    }
                                    HorizontalDivider(color = palette.border)
                                    LazyColumn(
                                        contentPadding = PaddingValues(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.fillMaxSize().testTag("moment_detail_content_list"),
                                        content = tabListItems
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize().testTag("moment_detail_list")
                            ) {
                                item { headerAndMetaBlock() }
                                if (isClosing || isArchived || (isOwner && contributions.isNotEmpty())) {
                                    item { archiveCardBlock() }
                                }
                                item {
                                    HorizontalDivider(color = palette.border)
                                    Spacer(Modifier.height(10.dp))
                                    tabStrip()
                                }
                                tabListItems()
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

    if (showShareSheetDialog && moment != null) {
        val smartUrl = remember(moment.id) {
            com.example.core.common.buildMomentShareUrl(
                momentId = moment.id,
                baseUrl = com.example.BuildConfig.APP_LINKS_BASE_URL
            )
        }
        AlertDialog(
            onDismissRequest = { showShareSheetDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = if (isArabic) "مشاركة اللحظة" else "Share Moment",
                    color = palette.primaryText
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("share_moment_dialog")
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevatedSurface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_moment_preview_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "${moment.momentTypeEnum.label(isArabic)} · ${moment.ownerDisplayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.neutralAccent
                            )
                            Text(
                                text = moment.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = palette.mutedPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = smartUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedPurple,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("share_moment_canonical_url")
                                )
                            }
                            if (moment.visibilityEnum != MomentVisibility.PUBLIC) {
                                Text(
                                    text = if (isArabic) {
                                        "لحظة مقيدة الخصوصية — لن يظهر محتواها للزوار غير المخولين."
                                    } else {
                                        "Restricted visibility — preview stays private unless opened with access in MOMENTA."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    }

                    EditorialSecondaryButton(
                        text = when {
                            linkCopiedJustNow && isArabic -> "تم نسخ الرابط"
                            linkCopiedJustNow -> "Link copied"
                            isArabic -> "نسخ الرابط"
                            else -> "Copy link"
                        },
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("MOMENTA", smartUrl))
                            linkCopiedJustNow = true
                            Toast.makeText(
                                context,
                                if (isArabic) "تم نسخ رابط اللحظة" else "Moment link copied",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        testTag = "copy_moment_link_btn",
                        modifier = Modifier.fillMaxWidth()
                    )

                    EditorialPrimaryButton(
                        text = if (isArabic) "مشاركة عبر تطبيق آخر" else "Share via Android…",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "${moment.title}\n${moment.purpose.ifBlank { moment.description.take(120) }}\n$smartUrl"
                                )
                            }
                            showShareSheetDialog = false
                            launchSafeIntent(
                                context = context.findBaseActivityContext(),
                                intent = Intent.createChooser(shareIntent, "Share Moment")
                            )
                        },
                        testTag = "share_moment_external_btn"
                    )

                    if (moment.visibilityEnum != MomentVisibility.PRIVATE && conversations.isNotEmpty()) {
                        EditorialSecondaryButton(
                            text = if (isArabic) "إرسال في محادثة داخل التطبيق" else "Send to MOMENTA chat",
                            onClick = {
                                showShareSheetDialog = false
                                showShareToChatDialog = true
                            },
                            testTag = "share_moment_in_chat_option",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareSheetDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }

    if (showShareToChatDialog && moment != null) {
        AlertDialog(
            onDismissRequest = { showShareToChatDialog = false },
            containerColor = palette.surface,
            title = { Text(if (isArabic) "إرسال اللحظة في محادثة" else "Send to conversation", color = palette.primaryText) },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    itemsIndexed(
                        items = conversations.distinctByNonBlankId { it.id },
                        key = { idx, conv -> conv.id.ifBlank { "conv_tmp_$idx" } }
                    ) { _, conv ->
                        val title = SocialRepository.resolveConversationTitle(conv, currentUserId)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedSurface,
                            border = BorderStroke(1.dp, palette.border),
                            onClick = {
                                onShareToConversation(conv, moment)
                                showShareToChatDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (conv.lastMessagePreview.isNotBlank()) {
                                    Text(conv.lastMessagePreview, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareToChatDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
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
            containerColor = palette.surface,
            title = { Text(if (isArabic) "الإبلاغ عن اللحظة" else "Report Moment", color = palette.primaryText) },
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
                }) { Text(if (isArabic) "إرسال" else "Submit", color = palette.primaryText) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }

    if (showDeleteConfirmDialog && moment != null && onDeleteMoment != null) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingMoment) showDeleteConfirmDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = stringResource(R.string.delete_moment_confirm_title),
                    color = palette.primaryText
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (moment.isRemix) R.string.delete_ripple_confirm_body else R.string.delete_moment_confirm_body
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingMoment,
                    onClick = {
                        isDeletingMoment = true
                        onDeleteMoment {
                            isDeletingMoment = false
                            showDeleteConfirmDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_moment_btn")
                ) {
                    Text(
                        text = stringResource(if (moment.isRemix) R.string.action_delete_ripple else R.string.action_delete_moment),
                        color = palette.danger
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingMoment,
                    onClick = { showDeleteConfirmDialog = false }
                ) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun ContributionComposer(
    isArabic: Boolean,
    onSubmit: (ContributionContentType, String, String, String, String, String, (Boolean) -> Unit) -> Unit
) {
    val palette = MomentaColors.current
    var contentType by remember { mutableStateOf(ContributionContentType.TEXT) }
    var body by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var pickerError by remember { mutableStateOf<String?>(null) }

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
        focusedBorderColor = palette.neutralAccent,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText,
        focusedContainerColor = palette.elevatedSurface,
        unfocusedContainerColor = palette.elevatedSurface
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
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
                        accentColor = palette.neutralAccent,
                        onClick = {
                            pickerError = null
                            if (t == ContributionContentType.IMAGE) {
                                try {
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                } catch (_: android.content.ActivityNotFoundException) {
                                    pickerError = if (isArabic) "منتقي الصور غير متاح على هذا الجهاز." else "Photo picker is unavailable on this device."
                                } catch (_: SecurityException) {
                                    pickerError = if (isArabic) "تعذّر الوصول للصور حالياً." else "Unable to access photos right now."
                                } catch (_: IllegalStateException) {
                                    pickerError = if (isArabic) "حاول اختيار الصورة مرة أخرى." else "Please try selecting the photo again."
                                }
                            }
                            contentType = t
                        }
                    )
                }
            }
            if (!pickerError.isNullOrBlank()) {
                Text(
                    text = pickerError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger
                )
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
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, tint = palette.neutralAccent) },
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
                loading = isSubmitting,
                testTag = "submit_contribution_btn",
                onClick = {
                    if (isSubmitting) return@EditorialPrimaryButton
                    isSubmitting = true
                    onSubmit(contentType, body, linkUrl, imageUri, prompt, answer) { ok ->
                        isSubmitting = false
                        if (ok) {
                            body = ""
                            linkUrl = ""
                            imageUri = ""
                            prompt = ""
                            answer = ""
                        }
                    }
                }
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
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    onImageClick: (() -> Unit)? = null
) {
    val palette = MomentaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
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
                    color = if (contrib.authorId.isNotBlank() && onOpenAuthorProfile != null) palette.mutedPurple else palette.primaryText,
                    modifier = Modifier.let { mod ->
                        if (onOpenAuthorProfile != null && contrib.authorId.isNotBlank()) {
                            mod
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenAuthorProfile(contrib.authorId) }
                                .testTag("contrib_author_${contrib.id}")
                        } else mod
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatRelativeMomentTime(contrib.createdAt?.toDate()?.time ?: 0L, isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText
                    )
                    if (canModify) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_contribution_btn")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit contribution", tint = palette.secondaryText, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_contribution_btn")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete contribution", tint = palette.danger, modifier = Modifier.size(18.dp))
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
                    Text(contrib.structuredPrompt, style = MaterialTheme.typography.labelSmall, color = palette.neutralAccent)
                }
                Text(contrib.structuredAnswer, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            }
            if (contrib.body.isNotBlank()) {
                Text(contrib.body, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
            }
            if (contrib.linkUrl.isNotBlank()) {
                Text(contrib.linkUrl, style = MaterialTheme.typography.labelMedium, color = palette.mutedPurple)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = contrib.contentTypeEnum.label(isArabic),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText
                )
                Text(
                    text = "· Archive consent: ${contrib.consentEnum.label(isArabic)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = when (contrib.consentEnum) {
                        ArchiveConsentState.APPROVED -> palette.success
                        ArchiveConsentState.DECLINED -> palette.danger
                        ArchiveConsentState.PENDING -> palette.neutralAccent
                    }
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
