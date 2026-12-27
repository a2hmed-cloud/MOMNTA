package com.example.data.repository

import com.example.core.common.sanitizeFirestoreId
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.firebase.isPureCancellation
import com.example.domain.model.BlockRecord
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionEdge
import com.example.domain.model.Conversation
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
                val payload = mutableMapOf<String, Any?>(
                    "memberUids" to sorted,
                    "memberNames" to listOf(myName.take(60), otherUserName.take(60)),
                    "title" to otherUserName.take(100),
                    "lastMessagePreview" to "",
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
            db.collection("conversations").document(conversation.id).collection("messages").document().set(
                mapOf(
                    "conversationId" to conversation.id,
                    "senderId" to uid,
                    "senderName" to senderName.take(60),
                    "body" to cleanBody,
                    "memberUids" to conversation.memberUids,
                    "readByUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessagePreview" to cleanBody.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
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
}
