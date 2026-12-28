package com.example.data.repository

import com.example.core.common.sanitizeFirestoreId
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.firebase.isPureCancellation
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
import com.example.domain.model.Moment
import com.example.domain.model.MomentVisibility
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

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
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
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

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> = flow {
        if (conversationId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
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
                db.collection("users").document(targetId).collection("notifications").document().set(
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
            // Remove existing connection if present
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
                val sortedPairs = listOf(uid to myName.take(60), otherUserId to otherUserName.take(60))
                    .sortedBy { it.first }
                val payload = mutableMapOf<String, Any?>(
                    "memberUids" to sortedPairs.map { it.first },
                    "memberNames" to sortedPairs.map { it.second },
                    "title" to otherUserName.take(100),
                    "lastMessagePreview" to "",
                    "conversationKind" to "DIRECT",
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

            val docRef = db.collection("conversations").document()
            val payload = mutableMapOf<String, Any?>(
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "title" to cleanTitle,
                "lastMessagePreview" to "",
                "conversationKind" to if (memberUids.size > 2) "GROUP" else "DIRECT",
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

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        body: String
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(2000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty." }
            val safeSender = senderName.trim().take(60).ifBlank { "Member" }
            db.collection("conversations").document(conversation.id).collection("messages").document().set(
                mapOf(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to cleanBody,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to "TEXT",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessagePreview" to cleanBody.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            notifyConversationMembers(conversation, uid, safeSender, cleanBody.take(100))
            Result.success(Unit)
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
        note: String = ""
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            require(moment.visibilityEnum != MomentVisibility.PRIVATE || conversation.memberUids.all { it == uid }) {
                "Private Moments cannot be shared in chat."
            }
            val safeSender = senderName.trim().take(60).ifBlank { "Member" }
            val preview = note.trim().ifBlank {
                if (moment.isRemix) "Shared Ripple: ${moment.title}" else "Shared Moment: ${moment.title}"
            }.take(2000)

            db.collection("conversations").document(conversation.id).collection("messages").document().set(
                mapOf(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to safeSender,
                    "body" to preview,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "messageType" to "MOMENT_SHARE",
                    "sharedMomentId" to moment.id.take(128),
                    "sharedMomentTitle" to moment.title.take(120),
                    "sharedMomentType" to moment.type,
                    "sharedMomentVisibility" to moment.visibility,
                    "sharedRipple" to moment.isRemix,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessagePreview" to preview.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            notifyConversationMembers(conversation, uid, safeSender, "Shared a Moment")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(conversationId: String, messages: List<ChatMessage>) {
        val uid = auth.currentUser?.uid ?: return
        val unread = messages.filter { it.senderId != uid && uid !in it.readByUids }.take(50)
        if (unread.isEmpty()) return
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
        }
    }

    private suspend fun notifyConversationMembers(
        conversation: Conversation,
        senderId: String,
        senderName: String,
        preview: String
    ) {
        val hourBucket = System.currentTimeMillis() / (30L * 60L * 1000L)
        conversation.memberUids.filter { it != senderId }.forEach { recipientId ->
            try {
                val dedupId = sanitizeFirestoreId("msg_${conversation.id}_${senderId}_${hourBucket}")
                db.collection("users").document(recipientId)
                    .collection("notifications").document(dedupId)
                    .set(
                        mapOf(
                            "userId" to recipientId,
                            "actorId" to senderId,
                            "actorName" to senderName.take(60),
                            "kind" to "MESSAGE",
                            "category" to "MESSAGES",
                            "title" to "Message from $senderName",
                            "body" to preview.take(160),
                            "targetId" to conversation.id.take(128),
                            "groupKey" to "CONV_${conversation.id}".take(128),
                            "dedupKey" to dedupId.take(128),
                            "descendantActivity" to false,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        fun resolveConversationTitle(conversation: Conversation, currentUserId: String): String {
            if (conversation.isGroupConversation) return conversation.title.ifBlank { "Group" }
            val otherIdx = conversation.memberUids.indexOfFirst { it != currentUserId }
            if (otherIdx >= 0 && otherIdx < conversation.memberNames.size) {
                val candidate = conversation.memberNames[otherIdx].trim()
                if (candidate.isNotBlank()) return candidate
            }
            return conversation.title.ifBlank { "Conversation" }
        }
    }
}
