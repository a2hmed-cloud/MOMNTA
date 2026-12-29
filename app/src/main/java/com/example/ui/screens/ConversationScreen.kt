package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialEmptyState
import com.example.core.designsystem.EditorialErrorBanner
import com.example.core.designsystem.MomentImageViewerData
import com.example.core.designsystem.MomentImageViewerDialog
import com.example.core.designsystem.MomentaColors
import com.example.core.designsystem.ShowMoreArrowButton
import com.example.core.designsystem.momentTypeIcon
import com.example.core.media.ChatAudioPlayer
import com.example.core.media.ChatAudioRecorder
import com.example.core.media.RecordedAudioDraft
import com.example.core.media.VoiceRecorderState
import com.example.data.repository.PeerVerificationInfo
import com.example.data.repository.SocialRepository
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageDeliveryStatus
import com.example.domain.model.Moment
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversationScreen(
    isArabic: Boolean,
    currentUserId: String,
    conversation: Conversation?,
    messages: List<ChatMessage>,
    shareableMoments: List<Moment> = emptyList(),
    isLoading: Boolean = false,
    errorMessage: String? = null,
    embedded: Boolean = false,
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onRetryMessage: (ChatMessage) -> Unit = {},
    onShareMoment: (Moment, String) -> Unit = { _, _ -> },
    onOpenMoment: (String) -> Unit = {},
    onMarkRead: (List<ChatMessage>) -> Unit = {},
    onLoadPeerVerification: (String, (PeerVerificationInfo?) -> Unit) -> Unit = { _, cb -> cb(null) },
    onMarkPeerVerified: (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onReportUser: (String, String) -> Unit = { _, _ -> },
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    isPeerBlocked: Boolean = false,
    onSendImageMessage: (String, String) -> Unit = { _, _ -> },
    onSendVoiceMessage: (String, Long, String) -> Unit = { _, _, _ -> },
    onLoadChatImageBitmap: suspend (ChatMessage) -> Bitmap? = { null },
    onLoadChatAudioFile: suspend (ChatMessage, File) -> File? = { _, _ -> null },
    hasMoreMessages: Boolean = false,
    onLoadMoreMessages: () -> Unit = {},
    wallpaperPath: String? = null,
    onSetWallpaper: (String?) -> Unit = {},
    onToggleReaction: (String, String) -> Unit = { _, _ -> },
    onOpenUserProfile: (String) -> Unit = {},
    onPresenceChanged: (String, Boolean) -> Unit = { _, _ -> },
    onSendReplyMessage: ((String, ChatMessage) -> Unit)? = null,
    appearance: com.example.core.preferences.ChatAppearanceSettings = com.example.core.preferences.ChatAppearanceSettings(),
    onBubbleShapeChange: (com.example.core.preferences.ChatBubbleShape) -> Unit = {},
    onBubbleThemeChange: (com.example.core.preferences.ChatBubbleTheme) -> Unit = {},
    onWallpaperPresetChange: (com.example.core.preferences.ChatWallpaperPreset) -> Unit = {},
    displayTitleOverride: String? = null,
    onClearUnread: () -> Unit = {}
) {
    val palette = MomentaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingShareNote by remember { mutableStateOf("") }
    var pendingImageUri by remember { mutableStateOf<String?>(null) }
    var pendingAudioDraft by remember { mutableStateOf<RecordedAudioDraft?>(null) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var mediaHint by remember { mutableStateOf<String?>(null) }
    var viewerData by remember { mutableStateOf<MomentImageViewerData?>(null) }
    var showSharePicker by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var replyingTo by remember(conversation?.id) { mutableStateOf<ChatMessage?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var verificationInfo by remember { mutableStateOf<PeerVerificationInfo?>(null) }
    var activeReactionMsgId by remember(conversation?.id) { mutableStateOf<String?>(null) }
    var hasInitialScrollDone by remember(conversation?.id) { mutableStateOf(false) }
    var lastSeenLatestMsgKey by remember(conversation?.id) { mutableStateOf("") }
    var lastLatestMsgKey by remember(conversation?.id) { mutableStateOf("") }
    var forceScrollToLatest by remember { mutableStateOf(false) }
    val reactionEmojis = remember { listOf("❤️", "👍", "😂", "😮", "🙏") }
    val messagesById = remember(messages) {
        messages.associateBy { it.id }
    }
    val bubbleTheme = appearance.bubbleTheme
    val myBubbleBg = if (palette.isDark) bubbleTheme.myBgDark else bubbleTheme.myBgLight
    val myBubbleText = if (palette.isDark) bubbleTheme.myTextDark else bubbleTheme.myTextLight
    val peerBubbleBg = if (palette.isDark) bubbleTheme.peerBgDark else bubbleTheme.peerBgLight
    val chatAccent = if (palette.isDark) bubbleTheme.accentDark else bubbleTheme.accentLight

    val listState = rememberLazyListState()
    val audioRecorder = remember(context) { ChatAudioRecorder(context) }
    val audioPlayer = remember { ChatAudioPlayer() }
    val recorderState by audioRecorder.state.collectAsStateWithLifecycle()
    val playbackState by audioPlayer.state.collectAsStateWithLifecycle()

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(Unit) {
        onDispose {
            audioRecorder.cancelFireAndForget()
            audioPlayer.stopFireAndForget()
        }
    }

    DisposableEffect(conversation?.id, lifecycleOwner) {
        val convId = conversation?.id?.takeIf { it.isNotBlank() }
        if (convId == null) {
            return@DisposableEffect onDispose {}
        }
        var markedActive = false
        fun enterChat() {
            if (!markedActive) {
                markedActive = true
                com.example.core.firebase.ActiveChatTracker.setActiveConversation(convId)
                com.example.core.firebase.ActiveChatTracker.cancelConversationNotification(context, convId)
                onPresenceChanged(convId, true)
            }
        }
        fun leaveChat() {
            if (markedActive) {
                markedActive = false
                com.example.core.firebase.ActiveChatTracker.clearActiveConversation(convId)
                onPresenceChanged(convId, false)
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            enterChat()
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> enterChat()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> leaveChat()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            leaveChat()
        }
    }

    LaunchedEffect(playbackState.isPlaying) {
        while (playbackState.isPlaying) {
            audioPlayer.pollPosition()
            delay(200L)
        }
    }

    LaunchedEffect(recorderState) {
        val rec = recorderState as? VoiceRecorderState.Recording ?: return@LaunchedEffect
        recordingElapsedMs = 0L
        while (recorderState is VoiceRecorderState.Recording) {
            val elapsed = System.currentTimeMillis() - rec.startedAtMs
            recordingElapsedMs = elapsed
            if (elapsed >= ChatAudioRecorder.MAX_DURATION_MS) {
                val draftAudio = audioRecorder.stopAsync()
                if (draftAudio != null) {
                    pendingAudioDraft = draftAudio
                }
                break
            }
            delay(200L)
        }
    }

    val startRecordingAction: () -> Unit = {
        if (recorderState is VoiceRecorderState.Idle) {
            mediaHint = null
            audioPlayer.stopFireAndForget()
            pendingImageUri = null
            val oldDraft = pendingAudioDraft
            pendingAudioDraft = null
            scope.launch(Dispatchers.IO) { runCatching { oldDraft?.file?.delete() } }
            scope.launch {
                val result = audioRecorder.startAsync()
                if (result.isFailure) {
                    mediaHint = if (isArabic) "تعذّر تشغيل الميكروفون." else "Could not start microphone recording."
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecordingAction()
        } else {
            mediaHint = if (isArabic) {
                "إذن الميكروفون مطلوب لتسجيل رسالة صوتية."
            } else {
                "Microphone permission is required to record a voice note."
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            mediaHint = null
            pendingAudioDraft?.file?.delete()
            pendingAudioDraft = null
            pendingImageUri = uri.toString()
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val convId = conversation?.id?.takeIf { it.isNotBlank() } ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val previousPath = wallpaperPath
            val updatedToast = context.getString(R.string.chat_wallpaper_updated)
            scope.launch(Dispatchers.IO) {
                val savedFile = runCatching {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOpts)
                    }
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                    var sampleSize = 1
                    while (maxDim / sampleSize > 1600) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)
                    } ?: error("Decode failed")

                    val dir = File(context.filesDir, "chat_wallpapers").apply { mkdirs() }
                    val outFile = File(dir, "bg_${convId}_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(outFile).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                    }
                    bmp.recycle()
                    if (!previousPath.isNullOrBlank()) {
                        val oldFile = File(previousPath)
                        if (oldFile.parentFile?.name == "chat_wallpapers" && oldFile.absolutePath != outFile.absolutePath) {
                            oldFile.delete()
                        }
                    }
                    outFile
                }.getOrNull()

                if (savedFile != null) {
                    withContext(Dispatchers.Main) {
                        onSetWallpaper(savedFile.absolutePath)
                        Toast.makeText(context, updatedToast, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        mediaHint = if (isArabic) "تعذّر حفظ خلفية المحادثة." else "Could not save chat wallpaper."
                    }
                }
            }
        }
    }

    val wallpaperBitmap by produceState<Bitmap?>(initialValue = null, key1 = wallpaperPath) {
        value = if (wallpaperPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val f = File(wallpaperPath)
                if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
            }
        }
    }

    val resolvedTitle = remember(conversation, currentUserId, displayTitleOverride, isArabic) {
        val override = displayTitleOverride?.trim()?.takeIf { it.isNotBlank() }
        when {
            override != null -> override
            conversation == null -> if (isArabic) "محادثة" else "Conversation"
            else -> SocialRepository.resolveConversationTitle(conversation, currentUserId)
        }
    }
    val otherPeerId = remember(conversation, currentUserId) {
        conversation?.takeIf { !it.isGroupConversation }?.memberUids?.firstOrNull { it != currentUserId }
    }
    val isEncryptedChat = remember(conversation, messages) {
        conversation?.encrypted == true || messages.any { it.encrypted }
    }
    val hasKeyChangedWarning = remember(messages) {
        messages.any { it.keyChangedWarning }
    }
    val latestMsgKey = remember(messages) {
        messages.lastOrNull()?.let { it.clientMessageId.ifBlank { it.id } }.orEmpty()
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total == 0 || !listState.canScrollForward || lastVisible >= (total - 4).coerceAtLeast(0)
        }
    }
    val hasNewWhileScrolledUp = !isNearBottom && latestMsgKey.isNotEmpty() && latestMsgKey != lastSeenLatestMsgKey

    LaunchedEffect(otherPeerId, isEncryptedChat) {
        if (!otherPeerId.isNullOrBlank()) {
            onLoadPeerVerification(otherPeerId) { verificationInfo = it }
        }
    }

    // Mark incoming messages read and reset per-chat unread counter when conversation opens or receives new messages
    LaunchedEffect(conversation?.id, latestMsgKey, messages.size) {
        if (conversation != null && messages.isNotEmpty()) {
            onMarkRead(messages)
        }
    }
    LaunchedEffect(conversation?.id, conversation?.unreadCountFor(currentUserId)) {
        if (conversation != null && conversation.unreadCountFor(currentUserId) > 0L) {
            onClearUnread()
        }
    }

    // Smart auto-scroll: triggers on latestMsgKey change too (since paginated query keeps size capped at limit)
    val latestListIndex = ((if (hasMoreMessages) 1 else 0) + messages.lastIndex).coerceAtLeast(0)
    LaunchedEffect(conversation?.id, latestMsgKey, messages.size, forceScrollToLatest) {
        if (messages.isEmpty()) return@LaunchedEffect
        val latestIsMine = messages.last().senderId == currentUserId
        val isNewMessage = latestMsgKey.isNotEmpty() && latestMsgKey != lastLatestMsgKey
        val shouldScroll = !hasInitialScrollDone ||
            forceScrollToLatest ||
            (isNewMessage && (isNearBottom || latestIsMine))
        lastLatestMsgKey = latestMsgKey
        if (shouldScroll) {
            // Yield a frame so LazyColumn composes and measures the newest bubble before scrolling
            yield()
            if (!hasInitialScrollDone) {
                listState.scrollToItem(latestListIndex, scrollOffset = 100_000)
                hasInitialScrollDone = true
            } else {
                listState.animateScrollToItem(latestListIndex, scrollOffset = 100_000)
                if (listState.canScrollForward) {
                    listState.scrollToItem(latestListIndex, scrollOffset = 100_000)
                }
            }
            lastSeenLatestMsgKey = latestMsgKey
            forceScrollToLatest = false
        }
    }
    LaunchedEffect(imeVisible) {
        if (imeVisible && messages.isNotEmpty() && isNearBottom) {
            delay(80L)
            listState.animateScrollToItem(latestListIndex, scrollOffset = 100_000)
        }
    }
    LaunchedEffect(isNearBottom, latestMsgKey) {
        if (isNearBottom && latestMsgKey.isNotEmpty()) {
            lastSeenLatestMsgKey = latestMsgKey
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .let { if (embedded) it else it.widthIn(max = 720.dp) }
        ) {
            // Conversation header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (embedded) 16.dp else 8.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (!embedded) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("conversation_back_btn")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                        }
                    }
                    if (conversation?.isGroupConversation == true) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .background(palette.mutedPurple.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = palette.mutedPurple, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    val headerClickEnabled = !otherPeerId.isNullOrBlank()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .let { mod ->
                                if (headerClickEnabled) {
                                    mod
                                        .clickable { onOpenUserProfile(otherPeerId!!) }
                                        .testTag("conversation_header_profile_btn")
                                } else {
                                    mod
                                }
                            }
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = resolvedTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            if (isEncryptedChat) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.success.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, palette.success.copy(alpha = 0.4f)),
                                    onClick = {
                                        if (!otherPeerId.isNullOrBlank()) {
                                            onLoadPeerVerification(otherPeerId) { verificationInfo = it }
                                            showSafetyDialog = true
                                        }
                                    },
                                    modifier = Modifier.testTag("conversation_e2ee_badge")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (verificationInfo?.isVerified == true) {
                                                Icons.Outlined.VerifiedUser
                                            } else {
                                                Icons.Outlined.Lock
                                            },
                                            contentDescription = stringResource(R.string.e2ee_badge),
                                            tint = palette.success,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (verificationInfo?.isVerified == true) {
                                                stringResource(R.string.e2ee_verified_badge)
                                            } else {
                                                "E2EE"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.success
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = when {
                                isEncryptedChat -> stringResource(R.string.e2ee_badge)
                                conversation?.isGroupConversation == true -> {
                                    val count = conversation.memberUids.size
                                    if (isArabic) "محادثة جماعية · $count أعضاء" else "Group chat · $count members"
                                }
                                else -> if (isArabic) "مستقلة عن دورة حياة اللحظة" else "Independent of Moment lifecycle"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.neutralAccent
                        )
                        }
                    }
                }

                if (conversation != null) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("conversation_menu_btn")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options", tint = palette.secondaryText)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(palette.elevatedSurface)
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "تخصيص الشات (فقاعات وألوان)" else "Customize chat", color = palette.primaryText) },
                                leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null, tint = chatAccent) },
                                onClick = {
                                    showMenu = false
                                    showAppearanceSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_wallpaper_set), color = palette.primaryText) },
                                leadingIcon = { Icon(Icons.Outlined.Wallpaper, contentDescription = null, tint = palette.mutedPurple) },
                                onClick = {
                                    showMenu = false
                                    try {
                                        wallpaperPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } catch (_: Exception) {
                                        mediaHint = if (isArabic) "تعذّر فتح معرض الصور." else "Could not open photo picker."
                                    }
                                }
                            )
                            if (!wallpaperPath.isNullOrBlank()) {
                                val removedToast = stringResource(R.string.chat_wallpaper_removed)
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_wallpaper_remove), color = palette.danger) },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = palette.danger) },
                                    onClick = {
                                        showMenu = false
                                        val oldPath = wallpaperPath
                                        onSetWallpaper(null)
                                        scope.launch(Dispatchers.IO) {
                                            runCatching { File(oldPath).delete() }
                                        }
                                        Toast.makeText(context, removedToast, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                            if (otherPeerId != null) {
                                if (isEncryptedChat) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.e2ee_safety_number_title), color = palette.primaryText) },
                                        leadingIcon = { Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = palette.success) },
                                        onClick = {
                                            showMenu = false
                                            onLoadPeerVerification(otherPeerId) { verificationInfo = it }
                                            showSafetyDialog = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (isArabic) "الإبلاغ" else "Report", color = palette.primaryText) },
                                    leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = palette.secondaryText) },
                                    onClick = {
                                        showMenu = false
                                        showReportDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isPeerBlocked) {
                                                stringResource(R.string.action_unblock_user)
                                            } else {
                                                stringResource(R.string.action_block_user)
                                            },
                                            color = palette.primaryText
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = if (isPeerBlocked) palette.success else palette.secondaryText) },
                                    onClick = {
                                        showMenu = false
                                        if (isPeerBlocked) onUnblockUser(otherPeerId) else onBlockUser(otherPeerId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.border)

            if (hasKeyChangedWarning) {
                Surface(
                    color = palette.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable {
                            if (!otherPeerId.isNullOrBlank()) {
                                onLoadPeerVerification(otherPeerId) { verificationInfo = it }
                                showSafetyDialog = true
                            }
                        }
                        .testTag("e2ee_key_changed_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.e2ee_key_changed_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryText
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val bmp = wallpaperBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background.copy(alpha = if (palette.isDark) 0.64f else 0.72f))
                    )
                } else if (appearance.wallpaperPreset != com.example.core.preferences.ChatWallpaperPreset.NONE) {
                    ChatWallpaperBackdrop(
                        preset = appearance.wallpaperPreset,
                        isDark = palette.isDark,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                when {
                    isLoading && messages.isEmpty() -> {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp)
                        }
                    }
                    !errorMessage.isNullOrBlank() && messages.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                            EditorialErrorBanner(
                                message = errorMessage,
                                retryLabel = stringResource(R.string.action_retry),
                                onRetry = onRetry
                            )
                        }
                    }
                    messages.isEmpty() -> {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            EditorialEmptyState(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                title = if (isArabic) "ابدأ الحوار" else "Start the conversation",
                                subtitle = if (isArabic) "أرسل رسالة أو شارك لحظة أو أثرًا متتابعًا." else "Send a note or share a living Moment or Ripple."
                            )
                        }
                    }
                    else -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (hasMoreMessages) {
                                    item(key = "chat_load_older_messages") {
                                        ShowMoreArrowButton(
                                            label = if (isArabic) "عرض الرسائل الأقدم" else stringResource(R.string.action_load_older_messages),
                                            loadUpward = true,
                                            onClick = onLoadMoreMessages,
                                            testTag = "chat_load_older_btn"
                                        )
                                    }
                                }
                                items(messages, key = { it.clientMessageId.ifBlank { it.id } }) { msg ->
                                    val isMine = msg.senderId == currentUserId
                                    val readByOthers = conversation != null && msg.readByUids.any { it != currentUserId }
                                    val isFailed = msg.deliveryStatus == MessageDeliveryStatus.FAILED
                                    val isSending = msg.deliveryStatus == MessageDeliveryStatus.SENDING
                                    val canReact = msg.deliveryStatus == MessageDeliveryStatus.SENT && msg.id.isNotBlank() && !isFailed
                                    val showReactionBar = canReact && activeReactionMsgId == msg.id
                                    val groupedReactions = remember(msg.reactions) {
                                        msg.reactions.values
                                            .filter { it.isNotBlank() }
                                            .groupingBy { it }
                                            .eachCount()
                                            .entries
                                            .sortedByDescending { it.value }
                                    }
                                    val bubbleColor = when {
                                        isFailed -> palette.danger.copy(alpha = 0.14f)
                                        isMine -> myBubbleBg
                                        else -> peerBubbleBg
                                    }
                                    val bubbleBorder = when {
                                        isFailed -> palette.danger.copy(alpha = 0.6f)
                                        isMine -> chatAccent.copy(alpha = 0.35f)
                                        else -> palette.border.copy(alpha = 0.8f)
                                    }
                                    val bubbleTextColor = if (isMine && !isFailed) myBubbleText else palette.primaryText

                                    Box(
                                        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (showReactionBar) {
                                                Surface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    color = palette.elevatedSurface,
                                                    border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.45f)),
                                                    shadowElevation = 4.dp,
                                                    modifier = Modifier.testTag("chat_reaction_picker_${msg.id}")
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        reactionEmojis.forEach { emoji ->
                                                            val isSelected = msg.reactions[currentUserId] == emoji
                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .background(
                                                                        if (isSelected) palette.mutedPurple.copy(alpha = 0.25f)
                                                                        else androidx.compose.ui.graphics.Color.Transparent
                                                                    )
                                                                    .clickable {
                                                                        onToggleReaction(msg.id, emoji)
                                                                        activeReactionMsgId = null
                                                                    }
                                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                            ) {
                                                                Text(
                                                                    text = emoji,
                                                                    style = MaterialTheme.typography.titleMedium
                                                                )
                                                            }
                                                        }
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .clickable {
                                                                    replyingTo = msg
                                                                    activeReactionMsgId = null
                                                                }
                                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                                .testTag("chat_reply_action_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Outlined.Reply,
                                                                contentDescription = if (isArabic) "رد" else "Reply",
                                                                tint = chatAccent,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = appearance.bubbleShape.shapeFor(isMine = isMine, isRtl = isArabic),
                                                color = bubbleColor,
                                                border = BorderStroke(1.dp, bubbleBorder),
                                                modifier = Modifier
                                                    .widthIn(max = 320.dp)
                                                    .let { mod ->
                                                        when {
                                                            isFailed -> mod.clickable { onRetryMessage(msg) }
                                                            canReact -> mod.clickable {
                                                                activeReactionMsgId = if (activeReactionMsgId == msg.id) null else msg.id
                                                            }
                                                            else -> mod
                                                        }
                                                    }
                                                    .testTag("chat_msg_${msg.clientMessageId.ifBlank { msg.id }}")
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(12.dp)
                                                ) {
                                                    if (!isMine && (conversation?.isGroupConversation == true || msg.senderName.isNotBlank())) {
                                                        Text(
                                                            text = msg.senderName.ifBlank { "Member" },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.mutedPurple,
                                                            modifier = Modifier
                                                                .let { mod ->
                                                                    if (msg.senderId.isNotBlank()) {
                                                                        mod
                                                                            .minimumInteractiveComponentSize()
                                                                            .clip(RoundedCornerShape(6.dp))
                                                                            .clickable { onOpenUserProfile(msg.senderId) }
                                                                            .testTag("chat_sender_name_${msg.clientMessageId.ifBlank { msg.id }}")
                                                                    } else {
                                                                        mod
                                                                    }
                                                                }
                                                        )
                                                    }
                                                    if (msg.replyToMessageId.isNotBlank()) {
                                                        val liveTarget = messagesById[msg.replyToMessageId]
                                                        val quoteSender = liveTarget?.senderName?.takeIf { it.isNotBlank() }
                                                            ?: msg.replyToSenderName.ifBlank { if (isArabic) "عضو" else "Member" }
                                                        val quotePreview = when {
                                                            liveTarget != null && liveTarget.body.isNotBlank() && !liveTarget.decryptError -> liveTarget.body.replace("\n", " ")
                                                            liveTarget != null && liveTarget.isAudioMessage -> if (isArabic) "رسالة صوتية" else "Voice note"
                                                            liveTarget != null && liveTarget.isImageMessage -> if (isArabic) "صورة" else "Photo"
                                                            liveTarget != null && liveTarget.sharedMomentTitle.isNotBlank() -> liveTarget.sharedMomentTitle
                                                            else -> msg.replyToPreview
                                                        }
                                                        ChatQuotedReplyBlock(
                                                            senderName = quoteSender,
                                                            previewText = quotePreview,
                                                            accentColor = chatAccent,
                                                            textColor = bubbleTextColor,
                                                            isMine = isMine,
                                                            onClick = {
                                                                val idx = messages.indexOfFirst { it.id == msg.replyToMessageId }
                                                                if (idx >= 0) {
                                                                    val scrollIdx = if (hasMoreMessages) idx + 1 else idx
                                                                    scope.launch { listState.animateScrollToItem(scrollIdx) }
                                                                }
                                                            }
                                                        )
                                                    }
                                                    if (msg.hasSharedMoment) {
                                                        SharedMomentBubble(
                                                            message = msg,
                                                            isArabic = isArabic,
                                                            onOpen = { onOpenMoment(msg.sharedMomentId) }
                                                        )
                                                    }
                                                    if (msg.isImageMessage && !msg.decryptError && msg.hasMediaAttachment) {
                                                        ChatImageBubble(
                                                            message = msg,
                                                            isArabic = isArabic,
                                                            isSending = isSending,
                                                            onLoadImageBitmap = onLoadChatImageBitmap,
                                                            onOpenFullscreen = { bmp ->
                                                                viewerData = MomentImageViewerData(
                                                                    imageKey = msg.mediaId.ifBlank { msg.localMediaUri },
                                                                    title = msg.senderName.ifBlank { resolvedTitle },
                                                                    subtitle = msg.body,
                                                                    badge = if (msg.encrypted) "E2EE" else "",
                                                                    bitmapOverride = bmp
                                                                )
                                                            }
                                                        )
                                                    }
                                                    if (msg.isAudioMessage && !msg.decryptError && msg.hasMediaAttachment) {
                                                        ChatAudioBubble(
                                                            message = msg,
                                                            isArabic = isArabic,
                                                            isSending = isSending,
                                                            playbackState = playbackState,
                                                            onLoadAudioFile = onLoadChatAudioFile,
                                                            onTogglePlay = { k, path ->
                                                                scope.launch { audioPlayer.togglePlayAsync(k, path) }
                                                            }
                                                        )
                                                    }
                                                    when {
                                                        msg.decryptError -> {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = palette.warning, modifier = Modifier.size(14.dp))
                                                                Text(
                                                                    text = stringResource(R.string.e2ee_decrypt_error),
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = palette.secondaryText
                                                                )
                                                            }
                                                        }
                                                        msg.body.isNotBlank() -> {
                                                            Text(
                                                                text = msg.body,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = bubbleTextColor
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        when {
                                                            isFailed -> {
                                                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(14.dp))
                                                                Text(
                                                                    text = stringResource(R.string.chat_status_failed),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = palette.danger
                                                                )
                                                            }
                                                            isSending -> {
                                                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = palette.secondaryText, modifier = Modifier.size(13.dp))
                                                                Text(
                                                                    text = stringResource(R.string.chat_status_sending),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = palette.secondaryText
                                                                )
                                                            }
                                                            else -> {
                                                                if (msg.encrypted) {
                                                                    Icon(
                                                                        imageVector = Icons.Outlined.Lock,
                                                                        contentDescription = stringResource(R.string.e2ee_badge),
                                                                        tint = if (msg.keyChangedWarning) palette.warning else palette.success,
                                                                        modifier = Modifier.size(11.dp)
                                                                    )
                                                                }
                                                                Text(
                                                                    text = formatRelativeMomentTime(msg.createdAt?.toDate()?.time ?: 0L, isArabic),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = palette.secondaryText
                                                                )
                                                                if (isMine) {
                                                                    Icon(
                                                                        imageVector = if (readByOthers) Icons.Outlined.DoneAll else Icons.Outlined.Done,
                                                                        contentDescription = if (readByOthers) "Read" else "Sent",
                                                                        tint = if (readByOthers) chatAccent else palette.secondaryText,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            if (groupedReactions.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    groupedReactions.forEach { (emoji, count) ->
                                                        val reactedByMe = msg.reactions[currentUserId] == emoji
                                                        Surface(
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = if (reactedByMe) palette.mutedPurple.copy(alpha = 0.22f) else palette.elevatedSurface,
                                                            border = BorderStroke(
                                                                width = 1.dp,
                                                                color = if (reactedByMe) palette.mutedPurple else palette.border
                                                            ),
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .clickable {
                                                                    if (msg.id.isNotBlank()) onToggleReaction(msg.id, emoji)
                                                                }
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                            ) {
                                                                Text(emoji, style = MaterialTheme.typography.labelMedium)
                                                                if (count > 1) {
                                                                    Text(
                                                                        text = count.toString(),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = if (reactedByMe) palette.mutedPurple else palette.secondaryText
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
                            if (!isNearBottom && messages.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = palette.elevatedSurface,
                                    border = BorderStroke(1.dp, if (hasNewWhileScrolledUp) palette.mutedPurple else palette.border),
                                    shadowElevation = 4.dp,
                                    onClick = {
                                        scope.launch {
                                            forceScrollToLatest = true
                                            listState.animateScrollToItem(latestListIndex, scrollOffset = 100_000)
                                            if (listState.canScrollForward) {
                                                listState.scrollToItem(latestListIndex, scrollOffset = 100_000)
                                            }
                                            lastSeenLatestMsgKey = latestMsgKey
                                            forceScrollToLatest = false
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                        .testTag("chat_jump_latest_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ArrowDownward,
                                            contentDescription = if (isArabic) "أحدث الرسائل" else "Jump to latest",
                                            tint = palette.primaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        if (hasNewWhileScrolledUp) {
                                            Text(
                                                text = if (isArabic) "جديد" else "New",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.mutedPurple
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (mediaHint != null) {
                Text(
                    text = mediaHint.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            HorizontalDivider(color = palette.border)
            if (isPeerBlocked && otherPeerId != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.elevatedSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("conversation_blocked_banner")
                ) {
                    Text(
                        text = stringResource(R.string.chat_blocked_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onUnblockUser(otherPeerId) }) {
                        Text(stringResource(R.string.action_unblock_user), color = palette.mutedPurple)
                    }
                }
            } else {
                val replyTarget = replyingTo
                if (replyTarget != null) {
                    ChatReplyBanner(
                        target = replyTarget,
                        accentColor = chatAccent,
                        isArabic = isArabic,
                        onDismiss = { replyingTo = null },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                ChatComposerBar(
                    conversationId = conversation?.id,
                    isArabic = isArabic,
                    pendingImageUri = pendingImageUri,
                    pendingAudioDraft = pendingAudioDraft,
                    recorderState = recorderState,
                    recordingElapsedMs = recordingElapsedMs,
                    playbackState = playbackState,
                    onAttachMomentClick = { note ->
                        pendingShareNote = note
                        showSharePicker = true
                    },
                    onAttachImageClick = {
                        try {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } catch (_: Exception) {
                            mediaHint = if (isArabic) "تعذّر فتح معرض الصور." else "Could not open photo picker."
                        }
                    },
                    onStartRecordingClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            startRecordingAction()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onCancelRecordingClick = {
                        scope.launch { audioRecorder.cancelAsync() }
                    },
                    onStopRecordingClick = {
                        scope.launch {
                            val recorded = audioRecorder.stopAsync()
                            if (recorded != null) {
                                pendingAudioDraft = recorded
                            } else {
                                mediaHint = if (isArabic) "التسجيل قصير جداً." else "Recording was too short."
                            }
                        }
                    },
                    onTogglePreviewAudio = { k, path ->
                        scope.launch { audioPlayer.togglePlayAsync(k, path) }
                    },
                    onClearAttachment = {
                        audioPlayer.stopFireAndForget()
                        pendingImageUri = null
                        val oldDraft = pendingAudioDraft
                        pendingAudioDraft = null
                        scope.launch(Dispatchers.IO) { runCatching { oldDraft?.file?.delete() } }
                    },
                    onSendText = { text ->
                        val activeReply = replyingTo
                        replyingTo = null
                        if (activeReply != null && onSendReplyMessage != null) {
                            onSendReplyMessage(text, activeReply)
                        } else {
                            onSendMessage(text)
                        }
                    },
                    onSendImage = { img, caption ->
                        onSendImageMessage(img, caption)
                        pendingImageUri = null
                    },
                    onSendVoice = { path, durationMs, caption ->
                        audioPlayer.stopFireAndForget()
                        onSendVoiceMessage(path, durationMs, caption)
                        pendingAudioDraft = null
                    }
                )
            }
        }
    }

    val activeViewer = viewerData
    if (activeViewer != null) {
        MomentImageViewerDialog(
            data = activeViewer,
            isArabic = isArabic,
            onDismiss = { viewerData = null }
        )
    }

    if (showSafetyDialog && otherPeerId != null) {
        val info = verificationInfo
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            containerColor = palette.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = palette.success)
                    Text(stringResource(R.string.e2ee_safety_number_title), color = palette.primaryText)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.e2ee_safety_number_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                    if (info != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.elevatedSurface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = info.safetyNumber,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                color = palette.primaryText,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        EditorialChip(
                            label = if (info.isVerified) stringResource(R.string.e2ee_verified_badge) else stringResource(R.string.e2ee_mark_verified),
                            selected = info.isVerified,
                            accentColor = palette.success,
                            onClick = {
                                val next = !info.isVerified
                                onMarkPeerVerified(otherPeerId, info.peerDeviceId, info.peerFingerprint, next)
                                verificationInfo = info.copy(isVerified = next)
                            },
                            modifier = Modifier.testTag("e2ee_mark_verified_btn")
                        )
                    } else {
                        Text(
                            text = if (isArabic) "مفتاح الجهاز الآخر غير متاح حالياً." else "Peer device encryption key is not published yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSafetyDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.primaryText)
                }
            }
        )
    }

    if (showSharePicker) {
        val allowed = remember(shareableMoments) {
            shareableMoments.filter { it.visibilityEnum != MomentVisibility.PRIVATE }
        }
        AlertDialog(
            onDismissRequest = { showSharePicker = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = if (isArabic) "مشاركة لحظة أو أثر متتابع" else "Share a Moment or Ripple",
                    color = palette.primaryText
                )
            },
            text = {
                if (allowed.isEmpty()) {
                    Text(
                        text = if (isArabic) "لا توجد لحظات عامة أو قابلة للمشاركة حالياً." else "No shareable non-private Moments available yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(280.dp)
                    ) {
                        items(allowed, key = { it.id }) { m ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.elevatedSurface,
                                border = BorderStroke(1.dp, palette.border),
                                onClick = {
                                    onShareMoment(m, pendingShareNote.trim())
                                    pendingShareNote = ""
                                    showSharePicker = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_picker_moment_${m.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (m.isRemix) Icons.Rounded.Hub else momentTypeIcon(m.momentTypeEnum),
                                        contentDescription = null,
                                        tint = if (m.isRemix) palette.mutedPurple else palette.neutralAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.title, style = MaterialTheme.typography.labelLarge, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = if (m.isRemix) {
                                                if (isArabic) "أثر متتابع · ${m.ownerDisplayName}" else "Ripple · ${m.ownerDisplayName}"
                                            } else {
                                                "${m.momentTypeEnum.label(isArabic)} · ${m.ownerDisplayName}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSharePicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.secondaryText)
                }
            }
        )
    }

    if (showAppearanceSheet) {
        ChatAppearanceBottomSheet(
            isArabic = isArabic,
            appearance = appearance,
            hasCustomWallpaper = !wallpaperPath.isNullOrBlank(),
            onDismiss = { showAppearanceSheet = false },
            onShapeChange = onBubbleShapeChange,
            onThemeChange = onBubbleThemeChange,
            onPresetChange = { preset ->
                if (!wallpaperPath.isNullOrBlank()) {
                    val oldPath = wallpaperPath
                    onSetWallpaper(null)
                    scope.launch(Dispatchers.IO) { runCatching { File(oldPath).delete() } }
                }
                onWallpaperPresetChange(preset)
            },
            onPickCustomPhoto = {
                showAppearanceSheet = false
                try {
                    wallpaperPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: Exception) {
                    mediaHint = if (isArabic) "تعذّر فتح معرض الصور." else "Could not open photo picker."
                }
            },
            onRemoveCustomPhoto = {
                val oldPath = wallpaperPath
                onSetWallpaper(null)
                if (!oldPath.isNullOrBlank()) {
                    scope.launch(Dispatchers.IO) { runCatching { File(oldPath).delete() } }
                }
            }
        )
    }

    if (showReportDialog && otherPeerId != null) {
        // Privacy rule: reports never attach decrypted message plaintext automatically.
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
                        onReportUser(otherPeerId, reportReason.trim())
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
private fun SharedMomentBubble(
    message: ChatMessage,
    isArabic: Boolean,
    onOpen: () -> Unit
) {
    val palette = MomentaColors.current
    val parsedType = remember(message.sharedMomentType) {
        runCatching { MomentType.valueOf(message.sharedMomentType) }.getOrDefault(MomentType.EXPRESSION)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.background.copy(alpha = if (palette.isDark) 0.55f else 0.8f),
        border = BorderStroke(1.dp, if (message.sharedRipple) palette.mutedPurple.copy(alpha = 0.55f) else palette.neutralAccent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .testTag("shared_moment_card_${message.sharedMomentId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (message.sharedRipple) Icons.Rounded.Hub else momentTypeIcon(parsedType),
                    contentDescription = null,
                    tint = if (message.sharedRipple) palette.mutedPurple else palette.neutralAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (message.sharedRipple) {
                        if (isArabic) "أثر متتابع مشارك" else "Shared Ripple"
                    } else {
                        if (isArabic) "لحظة مشاركة" else "Shared Moment"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.sharedRipple) palette.mutedPurple else palette.neutralAccent
                )
            }
            Text(
                text = message.sharedMomentTitle.ifBlank { if (isArabic) "افتح اللحظة" else "Open Moment" },
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            EditorialChip(
                label = if (isArabic) "فتح اللحظة" else "View",
                selected = false,
                accentColor = palette.mutedPurple
            )
        }
    }
}
