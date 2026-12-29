package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MomentType(val labelEn: String, val labelAr: String, val promptHintEn: String, val promptHintAr: String) {
    EXPRESSION("Expression", "تعبير", "Share a feeling, reflection, or observation", "شارك شعوراً أو تأملاً أو ملاحظة"),
    QUESTION("Question", "سؤال", "Gather thoughtful perspectives around a question", "اجمع وجهات نظر متأملة حول سؤال"),
    CREATION("Creation", "إبداع", "Build or shape something collaboratively", "ابنِ أو شكّل شيئاً بالتعاون مع الآخرين"),
    DISCOVERY("Discovery", "اكتشاف", "Share and explore something worth uncovering", "شارك واستكشف شيئاً يستحق التأمل"),
    CHALLENGE("Challenge", "تحدٍّ", "Invite shared creative practice or action", "ادعُ إلى ممارسة إبداعية مشتركة"),
    GATHERING("Gathering", "تجمّع", "Bring people together around a shared moment", "اجمع الناس حول تجربة مشتركة");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun promptHint(isArabic: Boolean): String = if (isArabic) promptHintAr else promptHintEn

    companion object {
        fun safeFrom(raw: String?): MomentType =
            entries.firstOrNull { it.name == raw } ?: EXPRESSION
    }
}

enum class MomentVisibility(val labelEn: String, val labelAr: String, val descEn: String, val descAr: String) {
    PUBLIC("Public", "عام", "Discoverable across Pulse & Explore", "قابل للاكتشاف في النبض والاستكشاف"),
    CONNECTIONS("Connections", "الروابط", "Only your accepted connections", "لروابطك المقبولة فقط"),
    INVITE_ONLY("Invite-only", "بدعوة فقط", "Only people you explicitly invite", "فقط لمن تدعوهم صراحةً"),
    PRIVATE("Private", "خاص", "Visible strictly to you", "مرئي لك وحدك");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun desc(isArabic: Boolean): String = if (isArabic) descAr else descEn

    companion object {
        fun safeFrom(raw: String?): MomentVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class ParticipationPermission(val labelEn: String, val labelAr: String) {
    OPEN("Open participation", "مشاركة مفتوحة"),
    APPROVAL_REQUIRED("Approval required", "تتطلب موافقة"),
    VIEW_ONLY("View only", "مشاهدة فقط"),
    OWNER_AND_MODS("Owner & moderators", "المالك والمشرفون");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun safeFrom(raw: String?): ParticipationPermission =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MomentLifecycle(val labelEn: String, val labelAr: String) {
    CREATED("Created", "أُنشئت"),
    ACTIVE("Active", "نشطة"),
    EVOLVING("Evolving", "متطورة"),
    CLOSING("Closing", "قيد الإغلاق"),
    ARCHIVED("Archived", "مؤرشفة");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    val isReadOnly: Boolean get() = this == CLOSING || this == ARCHIVED

    companion object {
        fun safeFrom(raw: String?): MomentLifecycle =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ContributionContentType(val labelEn: String, val labelAr: String) {
    TEXT("Reflection", "تأمل نصي"),
    STRUCTURED_ANSWER("Answer", "إجابة منظمة"),
    LINK("Link", "رابط"),
    IMAGE("Visual", "صورة");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun safeFrom(raw: String?): ContributionContentType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class ArchiveConsentState(val labelEn: String, val labelAr: String) {
    PENDING("Pending", "بانتظار الموافقة"),
    APPROVED("Approved", "موافق عليه"),
    DECLINED("Declined", "مرفوض");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun safeFrom(raw: String?): ArchiveConsentState =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PulseChannel(val labelEn: String, val labelAr: String) {
    FOR_YOU("For You", "لك"),
    AROUND_INTERESTS("Around Interests", "حول اهتماماتك"),
    UNEXPECTED("Unexpected", "غير متوقع");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val pseudonym: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val language: String = "EN",
    val interests: List<String> = emptyList(),
    val momentsCount: Long = 0L,
    val contributionsCount: Long = 0L,
    val remixesCount: Long = 0L,
    val onboardingComplete: Boolean = false,
    val verified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val realName: String = "",
    val activityVisibility: String = "CONNECTIONS",
    val defaultArchiveConsent: String = "ASK_EVERY_TIME",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Moment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerDisplayName: String = "",
    val ownerPseudonym: String = "",
    val title: String = "",
    val description: String = "",
    val purpose: String = "",
    val type: String = MomentType.EXPRESSION.name,
    val visibility: String = MomentVisibility.PUBLIC.name,
    val participation: String = ParticipationPermission.OPEN.name,
    val lifecycle: String = MomentLifecycle.ACTIVE.name,
    val tags: List<String> = emptyList(),
    val coverKey: String = "",
    val originMomentId: String = "",
    val originTitle: String = "",
    val originOwnerId: String = "",
    val rootMomentId: String = "",
    val rippleGeneration: Long = 0L,
    val participantUids: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val moderatorUids: List<String> = emptyList(),
    val resonatedCount: Long = 0L,
    val contributionCount: Long = 0L,
    val remixCount: Long = 0L,
    val participantCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val momentTypeEnum: MomentType get() = MomentType.safeFrom(type)
    val visibilityEnum: MomentVisibility get() = MomentVisibility.safeFrom(visibility)
    val participationEnum: ParticipationPermission get() = ParticipationPermission.safeFrom(participation)
    val lifecycleEnum: MomentLifecycle get() = MomentLifecycle.safeFrom(lifecycle)
    val isRemix: Boolean get() = originMomentId.isNotBlank()
    /** Reuses existing originMomentId as the direct parent reference without duplicating fields. */
    val effectiveParentMomentId: String get() = originMomentId
    /** Root Moment ID for full lineage queries; falls back safely for legacy Ripples or root Moments. */
    val effectiveRootMomentId: String
        get() = when {
            rootMomentId.isNotBlank() -> rootMomentId
            originMomentId.isNotBlank() -> originMomentId
            else -> id
        }
}

@Keep
@IgnoreExtraProperties
data class Contribution(
    @DocumentId val id: String = "",
    val momentId: String = "",
    val momentOwnerId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPseudonym: String = "",
    val contentType: String = ContributionContentType.TEXT.name,
    val body: String = "",
    val linkUrl: String = "",
    val imageUri: String = "",
    val structuredPrompt: String = "",
    val structuredAnswer: String = "",
    val archiveConsent: String = ArchiveConsentState.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val contentTypeEnum: ContributionContentType get() = ContributionContentType.safeFrom(contentType)
    val consentEnum: ArchiveConsentState get() = ArchiveConsentState.safeFrom(archiveConsent)
}

@Keep
@IgnoreExtraProperties
data class MomentEvent(
    @DocumentId val id: String = "",
    val momentId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val eventType: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedMoment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val momentId: String = "",
    val title: String = "",
    val momentType: String = MomentType.EXPRESSION.name,
    val ownerDisplayName: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArchiveRequest(
    @DocumentId val id: String = "",
    val momentId: String = "",
    val momentTitle: String = "",
    val momentOwnerId: String = "",
    val contributorId: String = "",
    val contributorName: String = "",
    val status: String = ArchiveConsentState.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ArchiveConsentState get() = ArchiveConsentState.safeFrom(status)
}

@Keep
@IgnoreExtraProperties
data class ConnectionEdge(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val targetId: String = "",
    val targetName: String = "",
    val memberUids: List<String> = emptyList(),
    val status: String = "PENDING",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockRecord(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Legacy read-only model retained solely so existing Firestore data stays non-destructive.
 * All active social features use [ConnectionEdge] exclusively.
 */
@Deprecated("Replaced by ConnectionEdge")
@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    val followerName: String = "",
    val targetName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ConnectionRelationship {
    SELF,
    NONE,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    CONNECTED
}

data class ResolvedConnectionState(
    val relationship: ConnectionRelationship,
    val edge: ConnectionEdge? = null
)

fun resolveConnectionRelationship(
    currentUserId: String,
    targetUserId: String,
    connections: List<ConnectionEdge>
): ResolvedConnectionState {
    if (currentUserId.isBlank() || targetUserId.isBlank()) {
        return ResolvedConnectionState(ConnectionRelationship.NONE, null)
    }
    if (currentUserId == targetUserId) {
        return ResolvedConnectionState(ConnectionRelationship.SELF, null)
    }
    val edge = connections.firstOrNull { e ->
        (e.requesterId == currentUserId && e.targetId == targetUserId) ||
            (e.requesterId == targetUserId && e.targetId == currentUserId) ||
            (currentUserId in e.memberUids && targetUserId in e.memberUids)
    } ?: return ResolvedConnectionState(ConnectionRelationship.NONE, null)

    return when {
        edge.status == "ACCEPTED" -> ResolvedConnectionState(ConnectionRelationship.CONNECTED, edge)
        edge.requesterId == currentUserId -> ResolvedConnectionState(ConnectionRelationship.REQUEST_SENT, edge)
        edge.targetId == currentUserId -> ResolvedConnectionState(ConnectionRelationship.REQUEST_RECEIVED, edge)
        else -> ResolvedConnectionState(ConnectionRelationship.NONE, edge)
    }
}

enum class MessageDeliveryStatus {
    SENDING,
    SENT,
    FAILED
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val title: String = "",
    val lastMessagePreview: String = "",
    val originMomentId: String = "",
    val conversationKind: String = "DIRECT",
    val unreadCount: Long = 0L,
    val lastMessageSenderId: String = "",
    val unreadCounts: Map<String, Long> = emptyMap(),
    val encrypted: Boolean = false,
    val activeMembers: Map<String, Timestamp> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isGroupConversation: Boolean get() = conversationKind == "GROUP" || memberUids.size > 2

    fun unreadCountFor(uid: String): Long {
        if (uid.isBlank()) return 0L
        return (unreadCounts[uid] ?: 0L).coerceAtLeast(0L)
    }

    fun isMemberActivelyViewing(
        uid: String,
        nowMs: Long = System.currentTimeMillis(),
        windowMs: Long = ACTIVE_PRESENCE_WINDOW_MS
    ): Boolean {
        val ts = activeMembers[uid] ?: return false
        return isTimestampFresh(ts, nowMs, windowMs)
    }

    companion object {
        const val ACTIVE_PRESENCE_WINDOW_MS = 120_000L
        const val ONLINE_PRESENCE_WINDOW_MS = 120_000L
        private const val MAX_CLOCK_SKEW_MS = 30_000L

        fun isTimestampFresh(
            ts: Timestamp?,
            nowMs: Long = System.currentTimeMillis(),
            windowMs: Long = ONLINE_PRESENCE_WINDOW_MS
        ): Boolean {
            if (ts == null) return false
            val ageMs = nowMs - ts.toDate().time
            return ageMs in -MAX_CLOCK_SKEW_MS..windowMs
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val body: String = "",
    val memberUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val messageType: String = "TEXT",
    val sharedMomentId: String = "",
    val sharedMomentTitle: String = "",
    val sharedMomentType: String = "",
    val sharedMomentVisibility: String = "",
    val sharedRipple: Boolean = false,
    val encrypted: Boolean = false,
    val encryptionProtocol: String = "",
    val senderDeviceId: String = "",
    val senderSigningKeyFp: String = "",
    val cipherEnvelopes: Map<String, String> = emptyMap(),
    val signature: String = "",
    val mediaId: String = "",
    val mediaKind: String = "",
    val mediaMimeType: String = "",
    val mediaDurationMs: Long = 0L,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToPreview: String = "",
    val clientMessageId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @get:com.google.firebase.firestore.Exclude val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENT,
    @get:com.google.firebase.firestore.Exclude val keyChangedWarning: Boolean = false,
    @get:com.google.firebase.firestore.Exclude val decryptError: Boolean = false,
    @get:com.google.firebase.firestore.Exclude val mediaContentKeyB64: String = "",
    @get:com.google.firebase.firestore.Exclude val mediaIvB64: String = "",
    @get:com.google.firebase.firestore.Exclude val localMediaUri: String = "",
    @get:com.google.firebase.firestore.Exclude val uploadProgress: Float = 0f
) {
    val hasSharedMoment: Boolean get() = sharedMomentId.isNotBlank()
    val hasMediaAttachment: Boolean get() = mediaId.isNotBlank() || localMediaUri.isNotBlank()
    val isImageMessage: Boolean get() = mediaKind == "IMAGE" || messageType == "IMAGE"
    val isAudioMessage: Boolean get() = mediaKind == "AUDIO" || messageType == "AUDIO"
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val kind: String = "RESONATED",
    val category: String = "",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val messageId: String = "",
    val encrypted: Boolean? = null,
    val groupKey: String = "",
    val dedupKey: String = "",
    val descendantActivity: Boolean = false,
    val reason: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
