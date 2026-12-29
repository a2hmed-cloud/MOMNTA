package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.example.core.common.sanitizeFirestoreId
import com.example.core.crypto.ChatMediaCrypto
import com.example.core.crypto.DecryptResult
import com.example.core.crypto.E2eeDevicePublicBundle
import com.example.core.crypto.EncryptedChatEnvelope
import com.example.core.crypto.MomentaE2eeManager
import com.example.core.crypto.MomentaE2eeProtocol
import com.example.core.firebase.MomentaPushDispatcher
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.firebase.isPureCancellation
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.MessageDeliveryStatus
import com.example.domain.model.Moment
import com.example.domain.model.MomentVisibility
import com.example.core.preferences.MomentaPreferences
import com.example.core.preferences.ResolvedChatPreview
import com.example.core.preferences.sortConversationsByRecent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class PeerVerificationInfo(
    val peerUserId: String,
    val peerDeviceId: String,
    val peerFingerprint: String,
    val safetyNumber: String,
    val isVerified: Boolean
)

class SocialRepository(
    private val db: FirebaseFirestore,
    private val e2eeManager: MomentaE2eeManager? = null,
    private val preferences: MomentaPreferences? = null
) {
    private data class CachedUserBundles(
        val bundles: List<E2eeDevicePublicBundle>,
        val fetchedAtMs: Long
    )

    private val auth = Firebase.auth
    private val peerBundleCache = ConcurrentHashMap<String, E2eeDevicePublicBundle>()
    private val missingPeerBundleTimestamps = ConcurrentHashMap<String, Long>()
    private val userBundlesCache = ConcurrentHashMap<String, CachedUserBundles>()
    private val publishedBundleSignatures = ConcurrentHashMap<String, String>()
    private val markedReadMessageIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val decryptedMessageCache = LruCache<String, ChatMessage>(300)
    private val chatImageBitmapCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun clearDecryptedCache() {
        decryptedMessageCache.evictAll()
        chatImageBitmapCache.evictAll()
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    /**
     * Publishes ONLY this device's public HPKE & Ed25519 keys to `/users/{uid}/e2eDevices/{deviceId}`.
     * Private keys remain wrapped inside Android Keystore on-device.
     * Skips redundant Firestore writes when this exact device bundle was already published.
     */
    suspend fun publishOwnE2eeDeviceBundle(forceRefresh: Boolean = false): Result<E2eeDevicePublicBundle> {
        val manager = e2eeManager ?: return Result.failure(IllegalStateException("E2EE manager unavailable."))
        return try {
            val uid = requireUserId()
            val bundle = manager.getPublicBundle(uid)
            val signatureKey = "${bundle.deviceId}:${bundle.signingFingerprint}"
            if (!forceRefresh) {
                val memMatched = publishedBundleSignatures[uid] == signatureKey
                val prefMatched = if (!memMatched) {
                    preferences?.getPublishedE2eeBundleKey(uid) == signatureKey
                } else false
                if (memMatched || prefMatched) {
                    publishedBundleSignatures[uid] = signatureKey
                    peerBundleCache["${uid}_${bundle.deviceId}"] = bundle
                    return Result.success(bundle)
                }
            }
            val payload = bundle.toPublicFirestoreMap() + ("updatedAt" to FieldValue.serverTimestamp())
            db.collection("users").document(uid)
                .collection("e2eDevices").document(bundle.deviceId)
                .set(payload, SetOptions.merge())
                .await()
            publishedBundleSignatures[uid] = signatureKey
            preferences?.setPublishedE2eeBundleKey(uid, signatureKey)
            peerBundleCache["${uid}_${bundle.deviceId}"] = bundle
            userBundlesCache.remove(uid)
            Result.success(bundle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchDeviceBundlesForUser(userId: String, forceRefresh: Boolean = false): List<E2eeDevicePublicBundle> {
        if (userId.isBlank()) return emptyList()
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            userBundlesCache[userId]?.let { cached ->
                val ttl = if (cached.bundles.isNotEmpty()) BUNDLE_CACHE_TTL_MS else NEGATIVE_BUNDLE_CACHE_TTL_MS
                if (now - cached.fetchedAtMs < ttl) {
                    return cached.bundles
                }
            }
        }
        return try {
            val snap = db.collection("users").document(userId)
                .collection("e2eDevices")
                .get()
                .await()
            val bundles = snap.toObjects(E2eeDevicePublicBundle::class.java)
                .filter { it.isUsable }
            userBundlesCache[userId] = CachedUserBundles(bundles, now)
            bundles.forEach {
                val key = "${userId}_${it.deviceId}"
                peerBundleCache[key] = it
                missingPeerBundleTimestamps.remove(key)
            }
            bundles
        } catch (_: Exception) {
            userBundlesCache[userId]?.bundles ?: emptyList()
        }
    }

    private suspend fun getSenderBundle(senderUid: String, senderDeviceId: String): E2eeDevicePublicBundle? {
        if (senderUid.isBlank() || senderDeviceId.isBlank()) return null
        val cacheKey = "${senderUid}_${senderDeviceId}"
        peerBundleCache[cacheKey]?.let { return it }
        val now = System.currentTimeMillis()
        missingPeerBundleTimestamps[cacheKey]?.let { missedAt ->
            if (now - missedAt < NEGATIVE_BUNDLE_CACHE_TTL_MS) return null
        }
        return try {
            val snap = db.collection("users").document(senderUid)
                .collection("e2eDevices").document(senderDeviceId)
                .get()
                .await()
            val bundle = snap.toObject(E2eeDevicePublicBundle::class.java)?.takeIf { it.isUsable }
            if (bundle != null) {
                peerBundleCache[cacheKey] = bundle
                missingPeerBundleTimestamps.remove(cacheKey)
            } else {
                missingPeerBundleTimestamps[cacheKey] = now
            }
            bundle
        } catch (_: Exception) {
            missingPeerBundleTimestamps[cacheKey] = now
            null
        }
    }

    suspend fun getPeerVerificationInfo(peerUserId: String): PeerVerificationInfo? {
        val manager = e2eeManager ?: return null
        val myUid = auth.currentUser?.uid ?: return null
        val myBundle = runCatching { manager.getPublicBundle(myUid) }.getOrNull() ?: return null
        val peerBundles = fetchDeviceBundlesForUser(peerUserId)
        val primaryPeer = peerBundles.firstOrNull() ?: return null
        val safetyNumber = manager.computeSafetyNumber(myBundle.signingFingerprint, primaryPeer.signingFingerprint)
        return PeerVerificationInfo(
            peerUserId = peerUserId,
            peerDeviceId = primaryPeer.deviceId,
            peerFingerprint = primaryPeer.signingFingerprint,
            safetyNumber = safetyNumber,
            isVerified = manager.isPeerVerified(peerUserId)
        )
    }

    fun markPeerVerified(peerUserId: String, peerDeviceId: String, peerFingerprint: String, verified: Boolean) {
        e2eeManager?.markPeerVerified(peerUserId, peerDeviceId, peerFingerprint, verified)
    }

    fun observeConnections(userId: String): Flow<List<ConnectionEdge>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "connections"
        emitAll(
            db.collection("connections")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConnectionEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlocks(userId: String): Flow<List<BlockRecord>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "blocks"
        emitAll(
            db.collection("blocks")
                .whereEqualTo("blockerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    sortConversationsByRecent(
                        snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, userId: String, limit: Long = 20L): Flow<List<ChatMessage>> = flow {
        if (conversationId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        val boundedLimit = limit.coerceIn(10L, 400L)
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    val raw = snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                    raw.map { msg -> decryptMessageIfNeeded(msg, userId) }
                }
                .distinctUntilChanged()
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    suspend fun fetchAndDecryptMessageOnce(conversationId: String, messageId: String): ChatMessage? {
        val uid = auth.currentUser?.uid ?: return null
        if (conversationId.isBlank() || messageId.isBlank()) return null
        return try {
            val snap = db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .get()
                .await()
            if (!snap.exists()) return null
            val raw = snap.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return null
            decryptMessageIfNeeded(raw, uid)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Lazily fetches and decrypts only the single latest message (limit 1) for a conversation
     * to populate rich previews on the outside chat list without disk caching.
     */
    suspend fun fetchLatestChatPreview(conversation: Conversation): ResolvedChatPreview? = withContext(Dispatchers.Default) {
        val uid = auth.currentUser?.uid ?: return@withContext null
        if (conversation.id.isBlank()) return@withContext null
        val updatedAtMs = conversation.updatedAt?.toDate()?.time ?: 0L
        try {
            val snap = db.collection("conversations").document(conversation.id)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull() ?: return@withContext null
            val raw = doc.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@withContext null
            val resolved = decryptMessageIfNeeded(raw, uid)
            ResolvedChatPreview(
                conversationId = conversation.id,
                messageId = resolved.id,
                updatedAtMs = updatedAtMs,
                senderId = resolved.senderId,
                senderName = resolved.senderName,
                isFromMe = resolved.senderId == uid,
                messageType = resolved.messageType,
                mediaKind = resolved.mediaKind,
                sharedMomentTitle = resolved.sharedMomentTitle,
                text = resolved.body.trim().replace("\n", " ").take(140),
                decryptFailed = resolved.decryptError
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getConversationOnce(conversationId: String): Conversation? {
        if (auth.currentUser?.uid == null || conversationId.isBlank()) return null
        return try {
            val snap = db.collection("conversations").document(conversationId).get().await()
            if (!snap.exists()) return null
            snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getMemberDisplayNameOnce(userId: String): String {
        if (userId.isBlank()) return auth.currentUser?.displayName?.take(60)?.ifBlank { "Member" } ?: "Member"
        return try {
            val snap = db.collection("users").document(userId).get().await()
            snap.getString("displayName")?.trim()?.take(60)?.ifBlank { null }
                ?: auth.currentUser?.displayName?.take(60)?.ifBlank { "Member" }
                ?: "Member"
        } catch (_: Exception) {
            auth.currentUser?.displayName?.take(60)?.ifBlank { "Member" } ?: "Member"
        }
    }

    private suspend fun decryptMessageIfNeeded(msg: ChatMessage, currentUserId: String): ChatMessage {
        if (!msg.encrypted) return msg.copy(deliveryStatus = MessageDeliveryStatus.SENT)
        val cacheKey = "${msg.conversationId}|${msg.id}|${msg.senderDeviceId}|${msg.signature.take(16)}|${msg.body.hashCode()}"
        decryptedMessageCache.get(cacheKey)?.let { cached ->
            return cached.copy(
                readByUids = msg.readByUids,
                reactions = msg.reactions,
                deliveryStatus = MessageDeliveryStatus.SENT
            )
        }
        val manager = e2eeManager ?: return msg.copy(
            body = "",
            decryptError = true,
            deliveryStatus = MessageDeliveryStatus.SENT
        )

        var senderBundle = getSenderBundle(msg.senderId, msg.senderDeviceId)
        val envelope = EncryptedChatEnvelope(
            cipherEnvelopes = msg.cipherEnvelopes,
            senderDeviceId = msg.senderDeviceId,
            senderSigningKeyFp = msg.senderSigningKeyFp,
            signatureBase64 = msg.signature,
            protocol = msg.encryptionProtocol.ifBlank { MomentaE2eeProtocol.PROTOCOL_VERSION }
        )

        var result = manager.decryptEnvelope(
            currentUserId = currentUserId,
            envelope = envelope,
            conversationId = msg.conversationId,
            messageId = msg.id,
            senderUid = msg.senderId,
            senderBundle = senderBundle
        )

        // If verification failed because cached bundle is stale, refresh once from Firestore
        if (result is DecryptResult.VerificationFailed && msg.senderId != currentUserId) {
            val peerKey = "${msg.senderId}_${msg.senderDeviceId}"
            peerBundleCache.remove(peerKey)
            missingPeerBundleTimestamps.remove(peerKey)
            senderBundle = getSenderBundle(msg.senderId, msg.senderDeviceId)
            result = manager.decryptEnvelope(
                currentUserId = currentUserId,
                envelope = envelope,
                conversationId = msg.conversationId,
                messageId = msg.id,
                senderUid = msg.senderId,
                senderBundle = senderBundle
            )
        }

        val resolved = when (result) {
            is DecryptResult.Success -> applyDecryptedPayload(msg, result.plaintext, result.keyChangedWarning)
            is DecryptResult.KeyChanged -> applyDecryptedPayload(msg, result.plaintext, true)
            is DecryptResult.MissingSession,
            is DecryptResult.VerificationFailed,
            is DecryptResult.DecryptionFailed -> msg.copy(
                body = "",
                decryptError = true,
                deliveryStatus = MessageDeliveryStatus.SENT
            )
        }
        if (!resolved.decryptError) {
            decryptedMessageCache.put(cacheKey, resolved)
        }
        return resolved
    }

    private fun applyDecryptedPayload(
        msg: ChatMessage,
        plaintext: String,
        keyChangedWarning: Boolean
    ): ChatMessage {
        val mediaMeta = ChatMediaCrypto.ChatMediaEnvelopeMeta.tryParse(plaintext)
        return if (mediaMeta != null) {
            msg.copy(
                body = mediaMeta.caption,
                mediaId = mediaMeta.mediaId,
                mediaKind = mediaMeta.mediaKind,
                mediaMimeType = mediaMeta.mimeType,
                mediaDurationMs = mediaMeta.durationMs,
                mediaWidth = mediaMeta.width,
                mediaHeight = mediaMeta.height,
                mediaContentKeyB64 = mediaMeta.contentKeyBase64,
                mediaIvB64 = mediaMeta.ivBase64,
                keyChangedWarning = keyChangedWarning,
                decryptError = false,
                deliveryStatus = MessageDeliveryStatus.SENT
            )
        } else {
            msg.copy(
                body = plaintext,
                keyChangedWarning = keyChangedWarning,
                decryptError = false,
                deliveryStatus = MessageDeliveryStatus.SENT
            )
        }
    }

    suspend fun sendConnectionRequest(
        requesterName: String,
        targetId: String,
        targetName: String,
        note: String = ""
    ): Result<Unit> {
        val path = "connections"
        return try {
            val uid = requireUserId()
            require(targetId != uid) { "Cannot connect with yourself." }
            val sorted = listOf(uid, targetId).sorted()
            val edgeId = sanitizeFirestoreId("${sorted[0]}_${sorted[1]}")
            val ref = db.collection("connections").document(edgeId)
            val existing = runCatching { ref.get().await() }.getOrNull()
            if (existing != null && existing.exists()) {
                val status = existing.getString("status").orEmpty()
                val existingRequester = existing.getString("requesterId").orEmpty()
                when {
                    status == "ACCEPTED" -> return Result.success(Unit)
                    status == "PENDING" && existingRequester == uid -> return Result.success(Unit)
                    status == "PENDING" && existingRequester != uid -> {
                        return Result.failure(IllegalStateException("This person already sent you a request. Accept it in Requests."))
                    }
                }
            }
            ref.set(
                mapOf(
                    "requesterId" to uid,
                    "requesterName" to requesterName.take(60),
                    "targetId" to targetId,
                    "targetName" to targetName.take(60),
                    "memberUids" to sorted,
                    "status" to "PENDING",
                    "note" to note.trim().take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            try {
                val notifRef = db.collection("users").document(targetId)
                    .collection("notifications").document()
                notifRef.set(
                    mapOf(
                        "userId" to targetId,
                        "actorId" to uid,
                        "actorName" to requesterName.take(60),
                        "kind" to "CONNECTION_REQUEST",
                        "title" to "New connection request",
                        "body" to "${requesterName.take(40)} would like to connect on MOMENTA.",
                        "targetId" to uid,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (!isRecipientActivelyOnline(targetId)) {
                    MomentaPushDispatcher.dispatchAsync(targetId, notifRef.id)
                }
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptConnection(connectionId: String): Result<Unit> {
        val path = "connections/$connectionId"
        return try {
            requireUserId()
            db.collection("connections").document(connectionId).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeConnection(connectionId: String): Result<Unit> {
        val path = "connections/$connectionId"
        return try {
            requireUserId()
            db.collection("connections").document(connectionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val blockId = sanitizeFirestoreId("${uid}_${targetId}")
        val path = "blocks/$blockId"
        return try {
            db.collection("blocks").document(blockId).set(
                mapOf(
                    "blockerId" to uid,
                    "blockedId" to targetId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val sorted = listOf(uid, targetId).sorted()
            val edgeId = sanitizeFirestoreId("${sorted[0]}_${sorted[1]}")
            try {
                db.collection("connections").document(edgeId).delete().await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val blockId = sanitizeFirestoreId("${uid}_${targetId}")
        val path = "blocks/$blockId"
        return try {
            db.collection("blocks").document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 3) { "Please provide a short reason." }
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to reason.trim().take(500),
                    "status" to "SUBMITTED",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun startOrOpenConversation(
        myName: String,
        otherUserId: String,
        otherUserName: String,
        originMomentId: String? = null
    ): Result<String> {
        val path = "conversations"
        return try {
            val uid = requireUserId()
            val sorted = listOf(uid, otherUserId).sorted()
            val convId = sanitizeFirestoreId("dm_${sorted[0]}_${sorted[1]}")
            val ref = db.collection("conversations").document(convId)
            val snap = try { ref.get().await() } catch (_: Exception) { null }
            if (snap == null || !snap.exists()) {
                val otherHasBundle = e2eeManager != null && fetchDeviceBundlesForUser(otherUserId).isNotEmpty()
                val sortedPairs = listOf(uid to myName.take(60), otherUserId to otherUserName.take(60))
                    .sortedBy { it.first }
                val payload = mutableMapOf<String, Any?>(
                    "memberUids" to sortedPairs.map { it.first },
                    "memberNames" to sortedPairs.map { it.second },
                    "title" to otherUserName.take(100),
                    "lastMessagePreview" to "",
                    "conversationKind" to "DIRECT",
                    "encrypted" to otherHasBundle,
                    "originMomentId" to originMomentId?.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        myName: String,
        title: String,
        members: List<Pair<String, String>>,
        originMomentId: String? = null
    ): Result<String> {
        val path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.length >= 2) { "Group title must be at least 2 characters." }
            val distinctOthers = members.filter { it.first.isNotBlank() && it.first != uid }.distinctBy { it.first }.take(9)
            require(distinctOthers.isNotEmpty()) { "Select at least one person for the conversation." }

            val allPairs = (listOf(uid to myName.trim().take(60).ifBlank { "Member" }) + distinctOthers)
                .sortedBy { it.first }
            val memberUids = allPairs.map { it.first }
            val memberNames = allPairs.map { it.second.trim().take(60).ifBlank { "Member" } }
            val allHaveBundles = e2eeManager != null &&
                distinctOthers.all { fetchDeviceBundlesForUser(it.first).isNotEmpty() }

            val docRef = db.collection("conversations").document()
            val payload = mutableMapOf<String, Any?>(
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "title" to cleanTitle,
                "lastMessagePreview" to "",
                "conversationKind" to if (memberUids.size > 2) "GROUP" else "DIRECT",
                "encrypted" to allHaveBundles,
                "originMomentId" to originMomentId?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Sends a message using an idempotent `clientMessageId` as the Firestore document ID so retries
     * after offline or transient failures never create duplicate messages.
     *
     * When recipients have registered E2EE public device bundles (or when the conversation is
     * already marked encrypted), the body is encrypted with Google Tink HPKE (RFC 9180) + Ed25519
     * signature so Firestore and push notifications never receive plaintext.
     */
    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        body: String,
        clientMessageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}",
        replyTo: ChatMessage? = null
    ): Result<String> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(2000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty." }
            val safeSender = senderName.trim().take(60).ifBlank { "Member" }
            val safeMsgId = sanitizeFirestoreId(clientMessageId)

            val recipientUids = conversation.memberUids.filter { it != uid }
            val manager = e2eeManager

            val recipientBundles = if (manager != null) {
                val collected = mutableListOf<E2eeDevicePublicBundle>()
                recipientUids.forEach { memberUid ->
                    collected.addAll(fetchDeviceBundlesForUser(memberUid))
                }
                collected
            } else {
                emptyList()
            }

            val everyPeerHasBundle = manager != null && recipientUids.all { peerId ->
                recipientBundles.any { it.userId == peerId }
            }

            if (conversation.encrypted && !everyPeerHasBundle) {
                return Result.failure(
                    IllegalStateException("Recipient encryption key unavailable — message not sent to avoid downgrade.")
                )
            }

            val docRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document(safeMsgId)

            if (everyPeerHasBundle && manager != null) {
                // Ensure sender's own public bundle is published before peers try to verify signature
                publishOwnE2eeDeviceBundle()
                val envelope = manager.encryptForRecipients(
                    plaintext = cleanBody,
                    conversationId = conversation.id,
                    messageId = safeMsgId,
                    senderUid = uid,
                    recipientBundles = recipientBundles
                )
                val encryptedPayload = mutableMapOf<String, Any>(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to MomentaE2eeProtocol.ENCRYPTED_PREVIEW_PLACEHOLDER,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to "TEXT",
                    "encrypted" to true,
                    "encryptionProtocol" to envelope.protocol,
                    "senderDeviceId" to envelope.senderDeviceId,
                    "senderSigningKeyFp" to envelope.senderSigningKeyFp,
                    "cipherEnvelopes" to envelope.cipherEnvelopes,
                    "signature" to envelope.signatureBase64,
                    "clientMessageId" to safeMsgId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                applyReplyFields(encryptedPayload, replyTo, encrypted = true)
                docRef.set(encryptedPayload).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to "Encrypted message",
                    "encrypted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, "Encrypted message", safeMsgId, isEncrypted = true)
            } else {
                val plainPayload = mutableMapOf<String, Any>(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to cleanBody,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to "TEXT",
                    "encrypted" to false,
                    "clientMessageId" to safeMsgId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                applyReplyFields(plainPayload, replyTo, encrypted = false)
                docRef.set(plainPayload).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to cleanBody.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, cleanBody.take(100), safeMsgId, isEncrypted = false)
            }
            Result.success(safeMsgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Shares a Moment or Ripple reference inside a conversation without leaking private content.
     * Private Moments cannot be shared with other users.
     */
    suspend fun sendSharedMoment(
        conversation: Conversation,
        senderName: String,
        moment: Moment,
        note: String = "",
        clientMessageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}"
    ): Result<String> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            require(moment.visibilityEnum != MomentVisibility.PRIVATE || conversation.memberUids.all { it == uid }) {
                "Private Moments cannot be shared in chat."
            }
            val safeSender = senderName.trim().take(60).ifBlank { "Member" }
            val safeMsgId = sanitizeFirestoreId(clientMessageId)
            val preview = note.trim().ifBlank {
                if (moment.isRemix) "Shared Ripple: ${moment.title}" else "Shared Moment: ${moment.title}"
            }.take(2000)

            val recipientUids = conversation.memberUids.filter { it != uid }
            val manager = e2eeManager
            val recipientBundles = if (manager != null) {
                val collected = mutableListOf<E2eeDevicePublicBundle>()
                recipientUids.forEach { collected.addAll(fetchDeviceBundlesForUser(it)) }
                collected
            } else emptyList()
            val everyPeerHasBundle = manager != null && recipientUids.all { peerId ->
                recipientBundles.any { it.userId == peerId }
            }

            if (conversation.encrypted && !everyPeerHasBundle) {
                return Result.failure(
                    IllegalStateException("Recipient encryption key unavailable — message not sent to avoid downgrade.")
                )
            }

            val docRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document(safeMsgId)

            val baseFields = mutableMapOf<String, Any>(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSender,
                "memberUids" to conversation.memberUids,
                "readByUids" to listOf(uid),
                "messageType" to "MOMENT_SHARE",
                "sharedMomentId" to moment.id.take(128),
                "sharedMomentTitle" to moment.title.take(120),
                "sharedMomentType" to moment.type,
                "sharedMomentVisibility" to moment.visibility,
                "sharedRipple" to moment.isRemix,
                "clientMessageId" to safeMsgId,
                "createdAt" to FieldValue.serverTimestamp()
            )

            if (everyPeerHasBundle && manager != null) {
                publishOwnE2eeDeviceBundle()
                val envelope = manager.encryptForRecipients(
                    plaintext = preview,
                    conversationId = conversation.id,
                    messageId = safeMsgId,
                    senderUid = uid,
                    recipientBundles = recipientBundles
                )
                baseFields["body"] = MomentaE2eeProtocol.ENCRYPTED_PREVIEW_PLACEHOLDER
                baseFields["encrypted"] = true
                baseFields["encryptionProtocol"] = envelope.protocol
                baseFields["senderDeviceId"] = envelope.senderDeviceId
                baseFields["senderSigningKeyFp"] = envelope.senderSigningKeyFp
                baseFields["cipherEnvelopes"] = envelope.cipherEnvelopes
                baseFields["signature"] = envelope.signatureBase64
                docRef.set(baseFields).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to "Encrypted message",
                    "encrypted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, "Encrypted message", safeMsgId, isEncrypted = true)
            } else {
                baseFields["body"] = preview
                baseFields["encrypted"] = false
                docRef.set(baseFields).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to preview.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, "Shared a Moment", safeMsgId, isEncrypted = false)
            }
            Result.success(safeMsgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(conversationId: String, messages: List<ChatMessage>) {
        val uid = auth.currentUser?.uid ?: return
        val unread = messages.filter { msg ->
            msg.senderId != uid &&
                uid !in msg.readByUids &&
                !markedReadMessageIds.contains("${conversationId}_${msg.id}")
        }.take(30)
        if (unread.isEmpty()) return
        unread.forEach { markedReadMessageIds.add("${conversationId}_${it.id}") }
        try {
            val batch = db.batch()
            unread.forEach { msg ->
                val ref = db.collection("conversations").document(conversationId)
                    .collection("messages").document(msg.id)
                val updatedReaders = (msg.readByUids + uid).distinct().take(10)
                batch.update(ref, mapOf("readByUids" to updatedReaders))
            }
            batch.commit().await()
        } catch (_: Exception) {
            unread.forEach { markedReadMessageIds.remove("${conversationId}_${it.id}") }
        }
    }

    suspend fun markMessageSeenById(conversationId: String, messageId: String, notificationId: String = "") {
        val uid = auth.currentUser?.uid ?: return
        if (conversationId.isNotBlank() && messageId.isNotBlank()) {
            val trackKey = "${conversationId}_${messageId}"
            if (markedReadMessageIds.add(trackKey)) {
                try {
                    val msgRef = db.collection("conversations").document(conversationId)
                        .collection("messages").document(messageId)
                    db.runTransaction { tx ->
                        val snap = tx.get(msgRef)
                        if (snap.exists()) {
                            val existing = (snap.get("readByUids") as? List<*>)
                                ?.filterIsInstance<String>()
                                .orEmpty()
                            if (uid !in existing) {
                                val updated = (existing + uid).distinct().take(10)
                                tx.update(msgRef, "readByUids", updated)
                            }
                        }
                    }.await()
                } catch (_: Exception) {
                    markedReadMessageIds.remove(trackKey)
                }
            }
        }
        if (notificationId.isNotBlank()) {
            try {
                db.collection("users").document(uid)
                    .collection("notifications").document(notificationId)
                    .update("read", true)
                    .await()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun toggleMessageReaction(
        conversationId: String,
        messageId: String,
        emoji: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanEmoji = emoji.trim().take(16)
        if (conversationId.isBlank() || messageId.isBlank() || cleanEmoji.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid reaction parameters."))
        }
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val msgRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            db.runTransaction { tx ->
                val snap = tx.get(msgRef)
                if (!snap.exists()) throw IllegalStateException("Message not found.")
                val existingReactions = (snap.get("reactions") as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String
                        val value = v as? String
                        if (!key.isNullOrBlank() && !value.isNullOrBlank()) key to value else null
                    }
                    ?.toMap()
                    .orEmpty()
                    .toMutableMap()
                if (existingReactions[uid] == cleanEmoji) {
                    existingReactions.remove(uid)
                } else {
                    existingReactions[uid] = cleanEmoji
                }
                tx.update(msgRef, "reactions", existingReactions)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Uploads an image or voice note to `/conversations/{convId}/media/{mediaId}` and posts
     * the corresponding chat message.
     *
     * On encrypted chats, media bytes are encrypted on-device with AES-256-GCM (AAD-bound to
     * conversation, media, sender, and kind) and the AES content key + IV + caption are wrapped
     * inside Tink HPKE + Ed25519 `cipherEnvelopes`. Zero plaintext media or metadata reaches
     * Firestore or push notifications.
     */
    suspend fun sendMediaMessage(
        conversation: Conversation,
        senderName: String,
        mediaKind: String,
        rawBytes: ByteArray,
        mimeType: String,
        caption: String = "",
        durationMs: Long = 0L,
        width: Int = 0,
        height: Int = 0,
        clientMessageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(24)}",
        replyTo: ChatMessage? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<String> {
        val path = "conversations/${conversation.id}/media"
        return try {
            val uid = requireUserId()
            require(mediaKind == ChatMediaCrypto.KIND_IMAGE || mediaKind == ChatMediaCrypto.KIND_AUDIO) {
                "Unsupported chat media kind."
            }
            require(rawBytes.isNotEmpty() && rawBytes.size <= ChatMediaCrypto.MAX_MEDIA_PLAIN_BYTES) {
                "Attachment must be between 1 byte and ${ChatMediaCrypto.MAX_MEDIA_PLAIN_BYTES / 1000} KB."
            }
            val safeSender = senderName.trim().take(60).ifBlank { "Member" }
            val safeMsgId = sanitizeFirestoreId(clientMessageId)
            val safeMediaId = sanitizeFirestoreId("med_$safeMsgId")
            val cleanCaption = caption.trim().take(1000)

            onProgress(0.15f)
            val recipientUids = conversation.memberUids.filter { it != uid }
            val manager = e2eeManager
            val recipientBundles = if (manager != null) {
                val collected = mutableListOf<E2eeDevicePublicBundle>()
                recipientUids.forEach { collected.addAll(fetchDeviceBundlesForUser(it)) }
                collected
            } else emptyList()
            val everyPeerHasBundle = manager != null && recipientUids.all { peerId ->
                recipientBundles.any { it.userId == peerId }
            }
            if (conversation.encrypted && !everyPeerHasBundle) {
                return Result.failure(
                    IllegalStateException("Recipient encryption key unavailable — media not sent to avoid downgrade.")
                )
            }

            onProgress(0.35f)
            val mediaRef = db.collection("conversations").document(conversation.id)
                .collection("media").document(safeMediaId)
            val msgRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document(safeMsgId)

            if (everyPeerHasBundle && manager != null) {
                publishOwnE2eeDeviceBundle()
                val encryptedMedia = withContext(Dispatchers.Default) {
                    ChatMediaCrypto.encrypt(
                        plaintext = rawBytes,
                        conversationId = conversation.id,
                        mediaId = safeMediaId,
                        senderUid = uid,
                        mediaKind = mediaKind
                    )
                }
                val b64Cipher = withContext(Dispatchers.Default) {
                    Base64.encodeToString(encryptedMedia.ciphertext, Base64.NO_WRAP)
                }
                onProgress(0.6f)
                mediaRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "conversationId" to conversation.id,
                        "memberUids" to conversation.memberUids,
                        "mediaKind" to mediaKind,
                        "contentType" to ChatMediaCrypto.ENCRYPTED_CONTENT_TYPE,
                        "encrypted" to true,
                        "sizeBytes" to encryptedMedia.ciphertext.size,
                        "dataBase64" to b64Cipher,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                onProgress(0.8f)
                val envelopeMeta = ChatMediaCrypto.ChatMediaEnvelopeMeta(
                    caption = cleanCaption,
                    mediaId = safeMediaId,
                    mediaKind = mediaKind,
                    mimeType = mimeType,
                    contentKeyBase64 = encryptedMedia.contentKeyBase64,
                    ivBase64 = encryptedMedia.ivBase64,
                    durationMs = durationMs,
                    width = width,
                    height = height
                )
                val envelope = manager.encryptForRecipients(
                    plaintext = envelopeMeta.toJsonString(),
                    conversationId = conversation.id,
                    messageId = safeMsgId,
                    senderUid = uid,
                    recipientBundles = recipientBundles
                )
                val placeholder = if (mediaKind == ChatMediaCrypto.KIND_AUDIO) {
                    ChatMediaCrypto.ENCRYPTED_AUDIO_PLACEHOLDER
                } else {
                    ChatMediaCrypto.ENCRYPTED_IMAGE_PLACEHOLDER
                }
                val mediaMsgPayload = mutableMapOf<String, Any>(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to placeholder,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to mediaKind,
                    "mediaId" to safeMediaId,
                    "mediaKind" to mediaKind,
                    "encrypted" to true,
                    "encryptionProtocol" to envelope.protocol,
                    "senderDeviceId" to envelope.senderDeviceId,
                    "senderSigningKeyFp" to envelope.senderSigningKeyFp,
                    "cipherEnvelopes" to envelope.cipherEnvelopes,
                    "signature" to envelope.signatureBase64,
                    "clientMessageId" to safeMsgId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                applyReplyFields(mediaMsgPayload, replyTo, encrypted = true)
                msgRef.set(mediaMsgPayload).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to placeholder,
                    "encrypted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, placeholder, safeMsgId, isEncrypted = true)
            } else {
                val b64Plain = withContext(Dispatchers.Default) {
                    Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                }
                onProgress(0.6f)
                mediaRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "conversationId" to conversation.id,
                        "memberUids" to conversation.memberUids,
                        "mediaKind" to mediaKind,
                        "contentType" to mimeType,
                        "encrypted" to false,
                        "sizeBytes" to rawBytes.size,
                        "dataBase64" to b64Plain,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                onProgress(0.8f)
                val fallbackPreview = when {
                    cleanCaption.isNotBlank() -> cleanCaption.take(160)
                    mediaKind == ChatMediaCrypto.KIND_AUDIO -> "Voice note"
                    else -> "Photo"
                }
                val mediaMsgPayload = mutableMapOf<String, Any>(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to cleanCaption,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to mediaKind,
                    "mediaId" to safeMediaId,
                    "mediaKind" to mediaKind,
                    "mediaMimeType" to mimeType,
                    "mediaDurationMs" to durationMs.coerceAtLeast(0L),
                    "mediaWidth" to width.coerceAtLeast(0),
                    "mediaHeight" to height.coerceAtLeast(0),
                    "encrypted" to false,
                    "clientMessageId" to safeMsgId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                applyReplyFields(mediaMsgPayload, replyTo, encrypted = false)
                msgRef.set(mediaMsgPayload).await()
                val convUpdate = mutableMapOf<String, Any>(
                    "lastMessagePreview" to fallbackPreview,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                applyConversationSendMetadata(convUpdate, conversation, uid)
                db.collection("conversations").document(conversation.id).update(convUpdate).await()
                notifyConversationMembers(conversation, uid, safeSender, fallbackPreview, safeMsgId, isEncrypted = false)
            }
            onProgress(1f)
            Result.success(safeMsgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun loadChatMediaBytes(msg: ChatMessage): ByteArray? {
        if (msg.conversationId.isBlank() || msg.mediaId.isBlank()) return null
        return try {
            val snap = db.collection("conversations").document(msg.conversationId)
                .collection("media").document(msg.mediaId)
                .get()
                .await()
            if (!snap.exists()) return null
            val b64 = snap.getString("dataBase64") ?: return null
            val isEncrypted = snap.getBoolean("encrypted") == true
            val raw = withContext(Dispatchers.Default) { Base64.decode(b64, Base64.NO_WRAP) }
            if (isEncrypted) {
                if (msg.mediaContentKeyB64.isBlank() || msg.mediaIvB64.isBlank()) return null
                withContext(Dispatchers.Default) {
                    ChatMediaCrypto.decrypt(
                        ciphertext = raw,
                        contentKeyBase64 = msg.mediaContentKeyB64,
                        ivBase64 = msg.mediaIvB64,
                        conversationId = msg.conversationId,
                        mediaId = msg.mediaId,
                        senderUid = msg.senderId,
                        mediaKind = msg.mediaKind
                    )
                }
            } else {
                raw
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Chat media decrypt/load failed: ${e.javaClass.simpleName}")
            null
        }
    }

    suspend fun loadChatMediaBitmap(msg: ChatMessage): Bitmap? {
        val cacheKey = "${msg.conversationId}|${msg.mediaId.ifBlank { msg.id }}"
        chatImageBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val bytes = loadChatMediaBytes(msg) ?: return null
        return try {
            val bitmap = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            if (bitmap != null) {
                chatImageBitmapCache.put(cacheKey, bitmap)
            }
            bitmap
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    suspend fun loadChatMediaAudioFile(msg: ChatMessage, cacheDir: File): File? {
        val outDir = File(cacheDir, "momenta_chat_media_tmp").apply { mkdirs() }
        val safeId = sanitizeFirestoreId(msg.mediaId.ifBlank { msg.id })
        val outFile = File(outDir, "$safeId.m4a")
        if (outFile.exists() && outFile.length() > 0L) return outFile
        val bytes = loadChatMediaBytes(msg) ?: return null
        return try {
            withContext(Dispatchers.IO) {
                outFile.writeBytes(bytes)
                outFile
            }
        } catch (_: Exception) {
            outFile.delete()
            null
        }
    }

    suspend fun setConversationPresence(conversationId: String, active: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val safeConvId = sanitizeFirestoreId(conversationId)
        if (safeConvId.isBlank()) return
        try {
            val value: Any = if (active) FieldValue.serverTimestamp() else FieldValue.delete()
            db.collection("conversations").document(safeConvId)
                .update("activeMembers.$uid", value)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Conversation presence update skipped: ${e.javaClass.simpleName}")
        }
    }

    suspend fun clearConversationUnread(conversation: Conversation) {
        val uid = auth.currentUser?.uid ?: return
        if (conversation.id.isBlank() || conversation.unreadCountFor(uid) <= 0L) return
        val safeConvId = sanitizeFirestoreId(conversation.id)
        try {
            db.collection("conversations").document(safeConvId)
                .update("unreadCounts.$uid", 0L)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Clear unread count skipped: ${e.javaClass.simpleName}")
        }
    }

    suspend fun setAppOnlinePresence(online: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val ref = db.collection("users").document(uid)
                .collection("presence").document("status")
            if (online) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "onlineAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Online presence update skipped: ${e.javaClass.simpleName}")
        }
    }

    /**
     * Checks if recipient is actively online in the app so we can skip redundant external FCM
     * pushes while still writing the Firestore notification doc for the live in-app banner.
     * Fails open (returns false) on any error so offline alerts are never lost.
     */
    suspend fun isRecipientActivelyOnline(userId: String): Boolean {
        if (userId.isBlank()) return false
        return try {
            val snap = db.collection("users").document(userId)
                .collection("presence").document("status")
                .get()
                .await()
            if (!snap.exists()) return false
            Conversation.isTimestampFresh(
                ts = snap.getTimestamp("onlineAt"),
                windowMs = Conversation.ONLINE_PRESENCE_WINDOW_MS
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun notifyConversationMembers(
        conversation: Conversation,
        senderId: String,
        senderName: String,
        preview: String,
        messageId: String,
        isEncrypted: Boolean = true
    ) {
        val safeMsgId = sanitizeFirestoreId(messageId)
        val nowMs = System.currentTimeMillis()
        conversation.memberUids
            .filter { recipientId ->
                recipientId != senderId && !conversation.isMemberActivelyViewing(recipientId, nowMs)
            }
            .forEach { recipientId ->
                try {
                    // Unique doc ID per message so push dispatch stays idempotent across retries.
                    val notifId = sanitizeFirestoreId("msg_${safeMsgId}")
                    db.collection("users").document(recipientId)
                        .collection("notifications").document(notifId)
                        .set(
                            mapOf(
                                "userId" to recipientId,
                                "actorId" to senderId,
                                "actorName" to senderName.take(60),
                                "kind" to "MESSAGE",
                                "category" to "MESSAGES",
                                "title" to "Message from $senderName",
                                "body" to if (isEncrypted) MomentaE2eeProtocol.ENCRYPTED_PREVIEW_PLACEHOLDER else preview.take(160),
                                "targetId" to conversation.id.take(128),
                                "messageId" to safeMsgId.take(128),
                                "encrypted" to isEncrypted,
                                "groupKey" to "CONV_${conversation.id}".take(128),
                                "dedupKey" to notifId.take(128),
                                "descendantActivity" to false,
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    if (!isRecipientActivelyOnline(recipientId)) {
                        MomentaPushDispatcher.dispatchAsync(recipientId, notifId)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Message notification write failed: ${e.javaClass.simpleName}")
                }
            }
    }

    private fun applyConversationSendMetadata(
        target: MutableMap<String, Any>,
        conversation: Conversation,
        senderId: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        target["lastMessageSenderId"] = senderId
        if (com.example.core.firebase.ActiveChatTracker.shouldSuppressMessageNotification(conversation.id)) {
            target["activeMembers.$senderId"] = FieldValue.serverTimestamp()
        }
        conversation.memberUids
            .filter { recipientId ->
                recipientId != senderId && !conversation.isMemberActivelyViewing(recipientId, nowMs)
            }
            .forEach { recipientId ->
                target["unreadCounts.$recipientId"] = FieldValue.increment(1L)
            }
    }

    companion object {
        private const val TAG = "MomentaSocialRepo"
        private const val BUNDLE_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val NEGATIVE_BUNDLE_CACHE_TTL_MS = 30 * 1000L

        fun resolveConversationTitle(conversation: Conversation, currentUserId: String): String {
            if (conversation.isGroupConversation) return conversation.title.ifBlank { "Group" }
            val otherIdx = conversation.memberUids.indexOfFirst { it != currentUserId }
            if (otherIdx >= 0 && otherIdx < conversation.memberNames.size) {
                val candidate = conversation.memberNames[otherIdx].trim()
                if (candidate.isNotBlank()) return candidate
            }
            return conversation.title.ifBlank { "Conversation" }
        }
        private fun applyReplyFields(
            target: MutableMap<String, Any>,
            replyTo: ChatMessage?,
            encrypted: Boolean
        ) {
            if (replyTo == null || replyTo.id.isBlank()) return
            target["replyToMessageId"] = replyTo.id.trim().take(128)
            target["replyToSenderName"] = replyTo.senderName.trim().take(60).ifBlank { "Member" }
            val safePreview = if (encrypted || replyTo.encrypted) {
                when {
                    replyTo.isAudioMessage -> ChatMediaCrypto.ENCRYPTED_AUDIO_PLACEHOLDER
                    replyTo.isImageMessage -> ChatMediaCrypto.ENCRYPTED_IMAGE_PLACEHOLDER
                    else -> MomentaE2eeProtocol.ENCRYPTED_PREVIEW_PLACEHOLDER
                }
            } else {
                when {
                    replyTo.body.isNotBlank() -> replyTo.body.trim().replace("\n", " ").take(200)
                    replyTo.isAudioMessage -> "Voice note"
                    replyTo.isImageMessage -> "Photo"
                    replyTo.sharedMomentTitle.isNotBlank() -> replyTo.sharedMomentTitle.take(200)
                    else -> ""
                }
            }
            if (safePreview.isNotBlank()) {
                target["replyToPreview"] = safePreview
            }
        }
    }
}
