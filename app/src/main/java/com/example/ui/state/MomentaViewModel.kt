package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.designsystem.ThemeMode
import com.example.core.firebase.isPureCancellation
import com.example.core.firebase.unwrapFirestoreError
import com.example.data.repository.MomentaContainer
import com.example.data.repository.MomentSuggestion
import com.example.data.repository.PeerVerificationInfo
import com.example.data.repository.SocialRepository
import com.example.domain.model.AppNotification
import android.graphics.Bitmap
import android.net.Uri
import com.example.core.crypto.ChatMediaCrypto
import com.example.core.preferences.ChatCategory
import com.example.core.preferences.ChatOrganizationState
import com.example.core.preferences.ResolvedChatPreview
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.MessageDeliveryStatus
import com.example.domain.model.Moment
import java.io.File
import java.util.UUID
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
import com.example.domain.model.PulseChannel
import com.example.domain.model.SavedMoment
import com.example.domain.model.UserPrivateInfo
import com.example.domain.model.UserProfile
import com.example.domain.notifications.InterestSignalRecord
import com.example.domain.notifications.InterestSignalType
import com.example.domain.notifications.NotificationCategory
import com.example.domain.notifications.NotificationPreferences
import com.example.domain.ranking.PulseRankingEngine
import com.example.domain.ranking.RankedMoment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MomentaViewModel(
    val currentUserId: String,
    private val container: MomentaContainer
) : ViewModel() {

    private val _selectedChannel = MutableStateFlow(PulseChannel.FOR_YOU)
    val selectedChannel: StateFlow<PulseChannel> = _selectedChannel.asStateFlow()

    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _exploreTypeFilter = MutableStateFlow<MomentType?>(null)
    val exploreTypeFilter: StateFlow<MomentType?> = _exploreTypeFilter.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _aiSuggestionState = MutableStateFlow<UiState<MomentSuggestion>?>(null)
    val aiSuggestionState: StateFlow<UiState<MomentSuggestion>?> = _aiSuggestionState.asStateFlow()

    /** Transient local queue of SENDING / FAILED chat messages keyed by conversationId for safe retry. */
    private val _pendingChatMessages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val pendingChatMessages: StateFlow<Map<String, List<ChatMessage>>> = _pendingChatMessages.asStateFlow()

    /** Ephemeral in-memory map of decrypted latest message previews keyed by conversationId. */
    private val _chatPreviews = MutableStateFlow<Map<String, ResolvedChatPreview>>(emptyMap())
    val chatPreviews: StateFlow<Map<String, ResolvedChatPreview>> = _chatPreviews.asStateFlow()
    private val inFlightPreviewKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val _publicMomentsPageSize = MutableStateFlow(12L)
    val publicMomentsPageSize: StateFlow<Long> = _publicMomentsPageSize.asStateFlow()

    private val _myMomentsPageSize = MutableStateFlow(15L)
    val myMomentsPageSize: StateFlow<Long> = _myMomentsPageSize.asStateFlow()

    private val _notificationsPageSize = MutableStateFlow(15L)
    val notificationsPageSize: StateFlow<Long> = _notificationsPageSize.asStateFlow()

    private val _directoryPageSize = MutableStateFlow(15L)
    val directoryPageSize: StateFlow<Long> = _directoryPageSize.asStateFlow()

    private val _messagePageSizes = MutableStateFlow<Map<String, Long>>(emptyMap())
    val messagePageSizes: StateFlow<Map<String, Long>> = _messagePageSizes.asStateFlow()

    private val conversationMessageFlows = object : LinkedHashMap<String, StateFlow<List<ChatMessage>>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, StateFlow<List<ChatMessage>>>?): Boolean = size > 8
    }

    init {
        // Publish this device's PUBLIC E2EE bundle (never private keys) once signed in.
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                container.socialRepository.publishOwnE2eeDeviceBundle()
            }
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> = container.profileRepository
        .observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(UiState.Error(error.unwrapFirestoreError().message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val privateInfoState: StateFlow<UserPrivateInfo?> = container.profileRepository
        .observePrivateInfo(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val publicMomentsState: StateFlow<UiState<List<Moment>>> = _publicMomentsPageSize
        .flatMapLatest { limit -> container.momentRepository.observePublicMoments(limit) }
        .map<List<Moment>, UiState<List<Moment>>> { UiState.Success(it) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(UiState.Error(error.unwrapFirestoreError().message ?: "Failed to load Moments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val myMomentsState: StateFlow<UiState<List<Moment>>> = _myMomentsPageSize
        .flatMapLatest { limit -> container.momentRepository.observeMyMoments(currentUserId, limit) }
        .map<List<Moment>, UiState<List<Moment>>> { UiState.Success(it) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(UiState.Error(error.unwrapFirestoreError().message ?: "Failed to load your Moments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val savedMoments: StateFlow<List<SavedMoment>> = container.profileRepository
        .observeSavedMoments(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = _notificationsPageSize
        .flatMapLatest { limit -> container.profileRepository.observeNotifications(currentUserId, limit) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val notificationPrefs: StateFlow<NotificationPreferences> = container.profileRepository
        .observeNotificationPrefs(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(NotificationPreferences(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), NotificationPreferences(userId = currentUserId))

    val interestSignals: StateFlow<List<InterestSignalRecord>> = container.profileRepository
        .observeInterestSignals(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /** Filters in-app notifications based on the user's per-category in-app preference toggle. */
    val visibleNotifications: StateFlow<List<AppNotification>> = combine(
        notifications,
        notificationPrefs
    ) { items, prefs ->
        items.filter { n ->
            val cat = NotificationCategory.safeFrom(
                n.category.ifBlank { NotificationCategory.fromNotificationKind(n.kind).name }
            )
            prefs.forCategory(cat).inAppEnabled
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val directoryProfiles: StateFlow<List<UserProfile>> = _directoryPageSize
        .flatMapLatest { limit -> container.profileRepository.observeDirectoryProfiles(limit) }
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val connections: StateFlow<List<ConnectionEdge>> = container.socialRepository
        .observeConnections(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val blocks: StateFlow<List<BlockRecord>> = container.socialRepository
        .observeBlocks(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val conversations: StateFlow<List<Conversation>> = container.socialRepository
        .observeConversations(currentUserId)
        .catch { error ->
            if (error.isPureCancellation()) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val exploreMomentsState: StateFlow<UiState<List<Moment>>> = combine(
        publicMomentsState,
        blocks
    ) { momentsUi, blockList ->
        when (momentsUi) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(momentsUi.message)
            is UiState.Success -> {
                val blockedIds = blockList.map { it.blockedId }.toSet()
                UiState.Success(momentsUi.data.filterNot { it.ownerId in blockedIds })
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val pulseMoments: StateFlow<UiState<List<RankedMoment>>> = combine(
        publicMomentsState,
        profileState,
        selectedChannel,
        blocks
    ) { momentsUi, profUi, channel, blockList ->
        when (momentsUi) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(momentsUi.message)
            is UiState.Success -> {
                val interests = (profUi as? UiState.Success)?.data?.interests.orEmpty()
                val blockedIds = blockList.map { it.blockedId }.toSet()
                val ranked = PulseRankingEngine.rank(
                    moments = momentsUi.data,
                    userInterests = interests,
                    channel = channel,
                    currentUserId = currentUserId,
                    blockedIds = blockedIds
                )
                UiState.Success(ranked)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    fun selectChannel(channel: PulseChannel) { _selectedChannel.value = channel }
    fun setExploreQuery(q: String) { _exploreQuery.value = q }
    fun setExploreTypeFilter(type: MomentType?) { _exploreTypeFilter.value = type }
    fun clearFeedback() { _feedbackMessage.value = null }
    fun clearAiSuggestion() { _aiSuggestionState.value = null }

    fun loadMorePublicMoments() {
        _publicMomentsPageSize.value = (_publicMomentsPageSize.value + 12L).coerceAtMost(200L)
    }

    fun loadMoreMyMoments() {
        _myMomentsPageSize.value = (_myMomentsPageSize.value + 15L).coerceAtMost(200L)
    }

    fun loadMoreNotifications() {
        _notificationsPageSize.value = (_notificationsPageSize.value + 15L).coerceAtMost(200L)
    }

    fun loadMoreDirectoryProfiles() {
        _directoryPageSize.value = (_directoryPageSize.value + 15L).coerceAtMost(200L)
    }

    fun loadMoreMessages(conversationId: String) {
        if (conversationId.isBlank()) return
        val current = _messagePageSizes.value[conversationId] ?: 20L
        _messagePageSizes.value = _messagePageSizes.value + (conversationId to (current + 25L).coerceAtMost(400L))
    }

    fun currentMessagePageSize(conversationId: String): Long =
        _messagePageSizes.value[conversationId] ?: 20L

    fun setLanguageMode(mode: AppLanguageMode) {
        viewModelScope.launch {
            container.preferences.setLanguageMode(mode)
            val resolved = mode.resolve(java.util.Locale.getDefault())
            val prof = (profileState.value as? UiState.Success)?.data
            if (prof != null && prof.onboardingComplete) {
                container.profileRepository.updateProfile(
                    displayName = prof.displayName,
                    pseudonym = prof.pseudonym,
                    bio = prof.bio,
                    languageCode = resolved.firestoreCode,
                    interests = prof.interests
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.preferences.setThemeMode(mode)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferences.setLanguage(language)
            val prof = (profileState.value as? UiState.Success)?.data
            if (prof != null && prof.onboardingComplete) {
                container.profileRepository.updateProfile(
                    displayName = prof.displayName,
                    pseudonym = prof.pseudonym,
                    bio = prof.bio,
                    languageCode = language.firestoreCode,
                    interests = prof.interests
                )
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        pseudonym: String,
        bio: String,
        language: AppLanguage,
        interests: List<String>,
        email: String?,
        realName: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val res = container.profileRepository.completeOnboarding(
                displayName = displayName,
                pseudonym = pseudonym,
                bio = bio,
                languageCode = language.firestoreCode,
                interests = interests,
                email = email,
                realName = realName
            )
            res.onSuccess { onDone() }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save profile." }
        }
    }

    fun updateProfile(displayName: String, pseudonym: String, bio: String, language: AppLanguage, interests: List<String>) {
        viewModelScope.launch {
            container.profileRepository.updateProfile(displayName, pseudonym, bio, language.firestoreCode, interests)
                .onSuccess { _feedbackMessage.value = if (language.isArabic) "تم حفظ الملف" else "Profile updated" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun updatePrivacy(activityVisibility: String, defaultArchiveConsent: String, notificationsEnabled: Boolean) {
        viewModelScope.launch {
            container.profileRepository.updatePrivacySettings(activityVisibility, defaultArchiveConsent, notificationsEnabled)
                .onSuccess { _feedbackMessage.value = "Privacy preferences saved" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update privacy settings." }
        }
    }

    fun createMoment(
        title: String,
        description: String,
        purpose: String,
        type: MomentType,
        visibility: MomentVisibility,
        participation: ParticipationPermission,
        tags: List<String>,
        coverKey: String,
        originMoment: Moment? = null,
        onCreated: (String) -> Unit,
        onFinished: () -> Unit = {}
    ) {
        val prof = (profileState.value as? UiState.Success)?.data
        val displayName = prof?.displayName?.ifBlank { "Member" } ?: "Member"
        val pseudonym = prof?.pseudonym.orEmpty()
        viewModelScope.launch {
            try {
                val hasLocalCover = com.example.core.common.isLocalPickedImageUri(coverKey)
                val initialCover = if (hasLocalCover) "studio" else coverKey

                val res = container.momentRepository.createMoment(
                    ownerDisplayName = displayName,
                    ownerPseudonym = pseudonym,
                    title = title,
                    description = description,
                    purpose = purpose,
                    type = type,
                    visibility = visibility,
                    participation = participation,
                    tags = tags,
                    coverKey = initialCover,
                    originMoment = originMoment
                )
                res.onSuccess { id ->
                    if (hasLocalCover) {
                        val parsedUri = runCatching { android.net.Uri.parse(coverKey) }.getOrNull()
                        if (parsedUri != null) {
                            val upload = container.mediaStorageRepository.uploadMomentCover(
                                momentId = id,
                                localUri = parsedUri
                            )
                            upload.onSuccess { uploaded ->
                                container.momentRepository.updateMomentCover(id, uploaded.downloadUrl)
                            }.onFailure { err ->
                                _feedbackMessage.value = err.localizedMessage
                                    ?: "Moment created with default cover — photo could not be saved."
                            }
                        }
                    }
                    clearAiSuggestion()
                    if (id.isNotBlank()) {
                        onCreated(id)
                    }
                }.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not create Moment."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _feedbackMessage.value = e.localizedMessage ?: "Could not create Moment."
            } finally {
                onFinished()
            }
        }
    }

    fun requestAiMomentSuggestion(title: String, description: String, isArabic: Boolean) {
        if (title.isBlank() && description.isBlank()) {
            _feedbackMessage.value = if (isArabic) "أضف عنواناً أو وصفاً أولاً" else "Add a title or description first."
            return
        }
        viewModelScope.launch {
            _aiSuggestionState.value = UiState.Loading
            container.assistant.suggestMomentMetadata(title, description, isArabic)
                .onSuccess { _aiSuggestionState.value = UiState.Success(it) }
                .onFailure { _aiSuggestionState.value = UiState.Error(it.localizedMessage ?: "Assistant unavailable.") }
        }
    }

    fun toggleSave(moment: Moment) {
        val isCurrentlySaved = savedMoments.value.any { it.momentId == moment.id }
        viewModelScope.launch {
            container.momentRepository.toggleSaveMoment(moment, isCurrentlySaved)
                .onSuccess { saved ->
                    if (saved) recordMomentSignal(moment, InterestSignalType.SAVE)
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update saved Moments." }
        }
    }

    fun toggleResonate(moment: Moment) {
        viewModelScope.launch {
            container.momentRepository.toggleResonanceAuto(moment)
                .onSuccess { resonated ->
                    if (resonated) recordMomentSignal(moment, InterestSignalType.RESONATE)
                    _feedbackMessage.value = if (resonated) "Resonated" else "Resonance removed"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not resonate right now." }
        }
    }

    fun recordMomentSignal(moment: Moment, signalType: InterestSignalType) {
        viewModelScope.launch {
            val primaryTopic = moment.tags.firstOrNull()?.takeIf { it.isNotBlank() } ?: moment.momentTypeEnum.labelEn
            container.profileRepository.recordInterestSignal(primaryTopic, signalType)
        }
    }

    fun saveNotificationPrefs(prefs: NotificationPreferences, isArabic: Boolean) {
        viewModelScope.launch {
            container.profileRepository.saveNotificationPrefs(prefs)
                .onSuccess {
                    _feedbackMessage.value = if (isArabic) "تم حفظ تفضيلات الإشعارات" else "Notification preferences saved"
                }
                .onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not save notification preferences."
                }
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = visibleNotifications.value.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            container.profileRepository.markAllNotificationsRead(unreadIds)
        }
    }

    fun sendConnectionRequest(target: UserProfile, note: String = "") {
        sendConnectionRequest(target.userId, target.displayName, note)
    }

    fun sendConnectionRequest(targetId: String, targetName: String, note: String = "") {
        if (targetId.isBlank() || targetId == currentUserId) return
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            container.socialRepository.sendConnectionRequest(myName, targetId, targetName.ifBlank { "Member" }, note)
                .onSuccess { _feedbackMessage.value = "Connection request sent" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Request failed." }
        }
    }

    fun acceptConnection(edgeId: String) {
        viewModelScope.launch {
            container.socialRepository.acceptConnection(edgeId)
                .onSuccess { _feedbackMessage.value = "Connection accepted" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not accept request." }
        }
    }

    fun removeConnection(edgeId: String) {
        viewModelScope.launch {
            container.socialRepository.removeConnection(edgeId)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not remove connection." }
        }
    }

    fun blockUser(targetId: String) {
        viewModelScope.launch {
            container.socialRepository.blockUser(targetId)
                .onSuccess { _feedbackMessage.value = "User blocked" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not block user." }
        }
    }

    fun unblockUser(targetId: String) {
        viewModelScope.launch {
            container.socialRepository.unblockUser(targetId)
                .onSuccess { _feedbackMessage.value = "User unblocked" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not unblock user." }
        }
    }

    fun reportContent(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            container.socialRepository.submitReport(targetType, targetId, reason)
                .onSuccess { _feedbackMessage.value = "Report submitted confidentially" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not submit report." }
        }
    }

    fun startConversation(otherUserId: String, otherUserName: String, originMomentId: String? = null, onReady: (String) -> Unit) {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            container.socialRepository.startOrOpenConversation(myName, otherUserId, otherUserName, originMomentId)
                .onSuccess { convId -> onReady(convId) }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not open conversation." }
        }
    }

    fun createGroupConversation(
        title: String,
        members: List<Pair<String, String>>,
        onReady: (String) -> Unit
    ) {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            container.socialRepository.createGroupConversation(myName, title, members)
                .onSuccess { convId -> onReady(convId) }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not create group." }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        body: String,
        retryClientMessageId: String? = null,
        replyTo: ChatMessage? = null
    ) {
        val clean = body.trim()
        if (clean.isEmpty()) return
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        val clientMsgId = retryClientMessageId
            ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}"

        val pending = ChatMessage(
            id = clientMsgId,
            conversationId = conversation.id,
            senderId = currentUserId,
            senderName = myName,
            body = clean,
            memberUids = conversation.memberUids,
            readByUids = listOf(currentUserId),
            encrypted = conversation.encrypted,
            replyToMessageId = replyTo?.id.orEmpty(),
            replyToSenderName = replyTo?.senderName.orEmpty(),
            replyToPreview = replyTo?.let {
                when {
                    it.body.isNotBlank() -> it.body.trim().replace("\n", " ").take(120)
                    it.isAudioMessage -> "Voice note"
                    it.isImageMessage -> "Photo"
                    else -> it.sharedMomentTitle.take(120)
                }
            }.orEmpty(),
            clientMessageId = clientMsgId,
            createdAt = com.google.firebase.Timestamp.now(),
            deliveryStatus = MessageDeliveryStatus.SENDING
        )
        upsertPendingMessage(conversation.id, pending)

        viewModelScope.launch {
            container.socialRepository.sendMessage(conversation, myName, clean, clientMsgId, replyTo = replyTo)
                .onSuccess {
                    removePendingMessage(conversation.id, clientMsgId)
                }
                .onFailure { err ->
                    upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED))
                    _feedbackMessage.value = err.localizedMessage ?: "Message failed to send."
                }
        }
    }

    fun sendImageMessage(
        conversation: Conversation,
        localUriString: String,
        caption: String = "",
        retryClientMessageId: String? = null
    ) {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        val clientMsgId = retryClientMessageId
            ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val pending = ChatMessage(
            id = clientMsgId,
            conversationId = conversation.id,
            senderId = currentUserId,
            senderName = myName,
            body = caption.trim(),
            memberUids = conversation.memberUids,
            readByUids = listOf(currentUserId),
            messageType = ChatMediaCrypto.KIND_IMAGE,
            mediaKind = ChatMediaCrypto.KIND_IMAGE,
            mediaMimeType = "image/jpeg",
            encrypted = conversation.encrypted,
            clientMessageId = clientMsgId,
            createdAt = com.google.firebase.Timestamp.now(),
            deliveryStatus = MessageDeliveryStatus.SENDING,
            localMediaUri = localUriString,
            uploadProgress = 0.05f
        )
        upsertPendingMessage(conversation.id, pending)

        viewModelScope.launch {
            val uri = runCatching { Uri.parse(localUriString) }.getOrNull()
            if (uri == null) {
                upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED))
                _feedbackMessage.value = "Selected image could not be opened."
                return@launch
            }
            val compressed = container.mediaStorageRepository.compressImageForChat(
                uri,
                maxBytes = ChatMediaCrypto.MAX_MEDIA_PLAIN_BYTES
            ).getOrElse { err ->
                upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED))
                _feedbackMessage.value = err.localizedMessage ?: "Could not prepare image."
                return@launch
            }
            container.socialRepository.sendMediaMessage(
                conversation = conversation,
                senderName = myName,
                mediaKind = ChatMediaCrypto.KIND_IMAGE,
                rawBytes = compressed.bytes,
                mimeType = compressed.contentType,
                caption = caption,
                width = compressed.width,
                height = compressed.height,
                clientMessageId = clientMsgId,
                onProgress = { progress ->
                    upsertPendingMessage(conversation.id, pending.copy(uploadProgress = progress))
                }
            ).onSuccess {
                removePendingMessage(conversation.id, clientMsgId)
            }.onFailure { err ->
                upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED, uploadProgress = 0f))
                _feedbackMessage.value = err.localizedMessage ?: "Image failed to send."
            }
        }
    }

    fun sendVoiceMessage(
        conversation: Conversation,
        filePath: String,
        durationMs: Long,
        caption: String = "",
        retryClientMessageId: String? = null
    ) {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        val clientMsgId = retryClientMessageId
            ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val pending = ChatMessage(
            id = clientMsgId,
            conversationId = conversation.id,
            senderId = currentUserId,
            senderName = myName,
            body = caption.trim(),
            memberUids = conversation.memberUids,
            readByUids = listOf(currentUserId),
            messageType = ChatMediaCrypto.KIND_AUDIO,
            mediaKind = ChatMediaCrypto.KIND_AUDIO,
            mediaMimeType = "audio/mp4",
            mediaDurationMs = durationMs,
            encrypted = conversation.encrypted,
            clientMessageId = clientMsgId,
            createdAt = com.google.firebase.Timestamp.now(),
            deliveryStatus = MessageDeliveryStatus.SENDING,
            localMediaUri = filePath,
            uploadProgress = 0.05f
        )
        upsertPendingMessage(conversation.id, pending)

        viewModelScope.launch {
            val file = File(filePath)
            val rawBytes = runCatching {
                require(file.exists() && file.length() > 0L) { "Voice recording is empty." }
                require(file.length() <= ChatMediaCrypto.MAX_MEDIA_PLAIN_BYTES) {
                    "Voice note is too large (max ${ChatMediaCrypto.MAX_MEDIA_PLAIN_BYTES / 1000} KB)."
                }
                file.readBytes()
            }.getOrElse { err ->
                upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED))
                _feedbackMessage.value = err.localizedMessage ?: "Voice note could not be read."
                return@launch
            }
            container.socialRepository.sendMediaMessage(
                conversation = conversation,
                senderName = myName,
                mediaKind = ChatMediaCrypto.KIND_AUDIO,
                rawBytes = rawBytes,
                mimeType = "audio/mp4",
                caption = caption,
                durationMs = durationMs,
                clientMessageId = clientMsgId,
                onProgress = { progress ->
                    upsertPendingMessage(conversation.id, pending.copy(uploadProgress = progress))
                }
            ).onSuccess {
                removePendingMessage(conversation.id, clientMsgId)
                runCatching { file.delete() }
            }.onFailure { err ->
                upsertPendingMessage(conversation.id, pending.copy(deliveryStatus = MessageDeliveryStatus.FAILED, uploadProgress = 0f))
                _feedbackMessage.value = err.localizedMessage ?: "Voice note failed to send."
            }
        }
    }

    fun retryMessage(conversation: Conversation, failedMessage: ChatMessage) {
        val cid = failedMessage.clientMessageId.ifBlank { failedMessage.id }
        when {
            failedMessage.isImageMessage && failedMessage.localMediaUri.isNotBlank() ->
                sendImageMessage(conversation, failedMessage.localMediaUri, failedMessage.body, retryClientMessageId = cid)
            failedMessage.isAudioMessage && failedMessage.localMediaUri.isNotBlank() ->
                sendVoiceMessage(conversation, failedMessage.localMediaUri, failedMessage.mediaDurationMs, failedMessage.body, retryClientMessageId = cid)
            else -> sendMessage(conversation, failedMessage.body, retryClientMessageId = cid)
        }
    }

    suspend fun loadChatMediaBitmap(msg: ChatMessage): Bitmap? =
        container.socialRepository.loadChatMediaBitmap(msg)

    suspend fun loadChatMediaAudioFile(msg: ChatMessage, cacheDir: File): File? =
        container.socialRepository.loadChatMediaAudioFile(msg, cacheDir)

    private fun upsertPendingMessage(conversationId: String, msg: ChatMessage) {
        _pendingChatMessages.update { current ->
            val updated = current.toMutableMap()
            val list = updated[conversationId].orEmpty().filterNot { it.clientMessageId == msg.clientMessageId } + msg
            updated[conversationId] = list
            updated
        }
    }

    private fun removePendingMessage(conversationId: String, clientMessageId: String) {
        _pendingChatMessages.update { current ->
            val updated = current.toMutableMap()
            val remaining = updated[conversationId].orEmpty().filterNot { it.clientMessageId == clientMessageId }
            if (remaining.isEmpty()) updated.remove(conversationId) else updated[conversationId] = remaining
            updated
        }
    }

    fun loadPeerVerification(peerUserId: String, onLoaded: (PeerVerificationInfo?) -> Unit) {
        viewModelScope.launch {
            onLoaded(container.socialRepository.getPeerVerificationInfo(peerUserId))
        }
    }

    fun markPeerVerified(peerUserId: String, peerDeviceId: String, peerFingerprint: String, verified: Boolean) {
        container.socialRepository.markPeerVerified(peerUserId, peerDeviceId, peerFingerprint, verified)
    }

    fun shareMomentInConversation(conversation: Conversation, moment: Moment, note: String = "") {
        val myName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            container.socialRepository.sendSharedMoment(conversation, myName, moment, note)
                .onSuccess { _feedbackMessage.value = "Shared in ${SocialRepository.resolveConversationTitle(conversation, currentUserId)}" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not share Moment." }
        }
    }

    fun markMessagesRead(conversationId: String, messages: List<ChatMessage>) {
        val syncedOnly = messages.filter { it.deliveryStatus == MessageDeliveryStatus.SENT && it.id.isNotBlank() }
        viewModelScope.launch {
            container.socialRepository.markMessagesRead(conversationId, syncedOnly)
        }
    }

    fun setConversationPresence(conversationId: String, active: Boolean) {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            container.socialRepository.setConversationPresence(conversationId, active)
        }
    }

    fun clearConversationUnread(conversation: Conversation) {
        if (conversation.unreadCountFor(currentUserId) <= 0L) return
        viewModelScope.launch {
            container.socialRepository.clearConversationUnread(conversation)
        }
    }

    fun setAppOnlinePresence(online: Boolean) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            container.socialRepository.setAppOnlinePresence(online)
        }
    }

    fun ensureChatPreviewsLoaded(conversations: List<Conversation>) {
        if (conversations.isEmpty()) return
        val currentMap = _chatPreviews.value
        val stale = conversations.take(30).filter { conv ->
            val updatedAtMs = conv.updatedAt?.toDate()?.time ?: 0L
            val existing = currentMap[conv.id]
            val requestKey = "${conv.id}|$updatedAtMs"
            val needsFetch = existing == null || existing.updatedAtMs < updatedAtMs
            needsFetch && !inFlightPreviewKeys.contains(requestKey)
        }
        if (stale.isEmpty()) return
        viewModelScope.launch {
            stale.forEach { conv ->
                val updatedAtMs = conv.updatedAt?.toDate()?.time ?: 0L
                val requestKey = "${conv.id}|$updatedAtMs"
                if (inFlightPreviewKeys.add(requestKey)) {
                    launch {
                        try {
                            val preview = container.socialRepository.fetchLatestChatPreview(conv)
                            if (preview != null) {
                                _chatPreviews.update { map ->
                                    val existing = map[conv.id]
                                    if (existing != null && existing.updatedAtMs > preview.updatedAtMs) {
                                        map
                                    } else {
                                        map + (conv.id to preview)
                                    }
                                }
                            }
                        } finally {
                            inFlightPreviewKeys.remove(requestKey)
                        }
                    }
                }
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            container.profileRepository.markNotificationRead(notificationId)
        }
    }

    fun observeMessages(conversationId: String): StateFlow<List<ChatMessage>> =
        synchronized(conversationMessageFlows) {
            conversationMessageFlows.getOrPut(conversationId) {
                _messagePageSizes
                    .map { it[conversationId] ?: 20L }
                    .distinctUntilChanged()
                    .flatMapLatest { limit ->
                        container.socialRepository.observeMessages(conversationId, currentUserId, limit)
                    }
                    .catch { error ->
                        if (error.isPureCancellation()) throw error
                        emit(emptyList())
                    }
                    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())
            }
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        container.profileRepository.observeProfile(userId)
            .catch { error ->
                if (error.isPureCancellation()) throw error
                emit(null)
            }

    fun observeUserMoments(userId: String, limit: Long = 12L): Flow<List<Moment>> =
        container.momentRepository.observeUserMoments(userId, currentUserId, limit)
            .catch { error ->
                if (error.isPureCancellation()) throw error
                emit(emptyList())
            }

    fun toggleMessageReaction(conversationId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            container.socialRepository.toggleMessageReaction(conversationId, messageId, emoji)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update reaction." }
        }
    }

    fun observeChatWallpaper(conversationId: String) =
        container.preferences.observeChatWallpaper(currentUserId, conversationId)

    fun setChatWallpaper(conversationId: String, filePath: String?) {
        viewModelScope.launch {
            container.preferences.setChatWallpaper(currentUserId, conversationId, filePath)
        }
    }

    val chatAppearance: StateFlow<com.example.core.preferences.ChatAppearanceSettings> =
        container.preferences.chatAppearance.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            com.example.core.preferences.ChatAppearanceSettings()
        )

    fun setChatBubbleShape(shape: com.example.core.preferences.ChatBubbleShape) {
        viewModelScope.launch { container.preferences.setChatBubbleShape(shape) }
    }

    fun setChatBubbleTheme(theme: com.example.core.preferences.ChatBubbleTheme) {
        viewModelScope.launch { container.preferences.setChatBubbleTheme(theme) }
    }

    fun setChatWallpaperPreset(preset: com.example.core.preferences.ChatWallpaperPreset) {
        viewModelScope.launch { container.preferences.setChatWallpaperPreset(preset) }
    }

    val selectedAppIcon: StateFlow<com.example.core.preferences.AppIconOption> =
        container.preferences.selectedAppIcon.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            com.example.core.preferences.AppIconOption.OBSIDIAN
        )

    fun setAppIcon(context: android.content.Context, option: com.example.core.preferences.AppIconOption) {
        viewModelScope.launch {
            val applied = com.example.core.preferences.AppIconManager.applyIcon(context, option)
            if (applied) {
                container.preferences.setSelectedAppIcon(option)
                _feedbackMessage.value = "App icon updated to ${option.labelEn}"
            } else {
                _feedbackMessage.value = "Could not switch app icon on this launcher."
            }
        }
    }

    val chatOrganization: StateFlow<ChatOrganizationState> =
        container.preferences.observeChatOrganization(currentUserId).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            ChatOrganizationState()
        )

    fun addChatCategory(label: String) {
        val clean = label.trim().take(ChatOrganizationState.MAX_CATEGORY_LABEL_LEN)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            container.preferences.updateChatOrganization(currentUserId) { state ->
                if (state.categories.size >= ChatOrganizationState.MAX_CATEGORIES ||
                    state.categories.any { it.label.equals(clean, ignoreCase = true) }
                ) {
                    state
                } else {
                    val id = "cat_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                    state.copy(categories = state.categories + ChatCategory(id = id, label = clean))
                }
            }
        }
    }

    fun renameChatCategory(categoryId: String, newLabel: String) {
        val clean = newLabel.trim().take(ChatOrganizationState.MAX_CATEGORY_LABEL_LEN)
        if (categoryId.isBlank() || clean.isEmpty()) return
        viewModelScope.launch {
            container.preferences.updateChatOrganization(currentUserId) { state ->
                state.copy(
                    categories = state.categories.map { if (it.id == categoryId) it.copy(label = clean) else it }
                )
            }
        }
    }

    fun deleteChatCategory(categoryId: String) {
        if (categoryId.isBlank()) return
        viewModelScope.launch {
            container.preferences.updateChatOrganization(currentUserId) { state ->
                state.copy(
                    categories = state.categories.filterNot { it.id == categoryId },
                    conversationCategories = state.conversationCategories.filterValues { it != categoryId }
                )
            }
        }
    }

    fun assignConversationCategory(conversationId: String, categoryId: String?) {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            container.preferences.updateChatOrganization(currentUserId) { state ->
                val updated = state.conversationCategories.toMutableMap()
                if (categoryId.isNullOrBlank() || state.categories.none { it.id == categoryId }) {
                    updated.remove(conversationId)
                } else {
                    updated[conversationId] = categoryId
                }
                state.copy(conversationCategories = updated)
            }
        }
    }

    fun setCustomNickname(key: String, nickname: String?) {
        if (key.isBlank()) return
        val clean = nickname?.trim()?.take(ChatOrganizationState.MAX_NICKNAME_LEN).orEmpty()
        viewModelScope.launch {
            container.preferences.updateChatOrganization(currentUserId) { state ->
                val updated = state.nicknames.toMutableMap()
                if (clean.isEmpty()) updated.remove(key) else updated[key] = clean
                state.copy(nicknames = updated)
            }
        }
    }

    companion object {
        fun factory(userId: String, container: MomentaContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { MomentaViewModel(userId, container) }
            }
    }
}
