package com.example.data.repository

import com.example.core.firebase.MomentaPushDispatcher
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.firebase.isPureCancellation
import com.example.domain.model.ArchiveConsentState
import com.example.domain.model.ArchiveRequest
import com.example.domain.model.Contribution
import com.example.domain.model.ContributionContentType
import com.example.domain.model.Moment
import com.example.domain.model.MomentEvent
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.MomentType
import com.example.domain.model.MomentVisibility
import com.example.domain.model.ParticipationPermission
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.example.core.common.sanitizeFirestoreId

class MomentRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observePublicMoments(limit: Long = 12L): Flow<List<Moment>> = flow {
        val uid = requireUserId()
        val path = "moments"
        val boundedLimit = limit.coerceIn(6L, 200L)
        emitAll(
            db.collection("moments")
                .whereEqualTo("visibility", MomentVisibility.PUBLIC.name)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyMoments(userId: String, limit: Long = 15L): Flow<List<Moment>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "moments"
        val boundedLimit = limit.coerceIn(6L, 200L)
        emitAll(
            db.collection("moments")
                .whereEqualTo("ownerId", userId)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserMoments(ownerId: String, currentUserId: String, limit: Long = 12L): Flow<List<Moment>> {
        if (ownerId.isBlank()) return flow { emit(emptyList()) }
        if (ownerId == currentUserId) return observeMyMoments(ownerId, limit)
        return flow {
            val path = "moments"
            val boundedLimit = limit.coerceIn(6L, 100L)
            emitAll(
                db.collection("moments")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("visibility", MomentVisibility.PUBLIC.name)
                    .limit(boundedLimit)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    }
                    .catch { error ->
                        if (error.isPureCancellation()) throw error
                        if (auth.currentUser?.uid != null) {
                            handleFirestoreError(error, OperationType.LIST, path)
                        }
                        emit(emptyList())
                    }
            )
        }
    }

    fun observeMoment(momentId: String): Flow<Moment?> = flow {
        if (momentId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "moments/$momentId"
        emitAll(
            db.collection("moments").document(momentId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeContributions(momentId: String, limit: Long = 10L): Flow<List<Contribution>> = flow {
        if (momentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "moments/$momentId/contributions"
        val boundedLimit = limit.coerceIn(5L, 200L)
        emitAll(
            db.collection("moments").document(momentId).collection("contributions")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Contribution::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEvents(momentId: String, limit: Long = 10L): Flow<List<MomentEvent>> = flow {
        if (momentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "moments/$momentId/events"
        val boundedLimit = limit.coerceIn(5L, 150L)
        emitAll(
            db.collection("moments").document(momentId).collection("events")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MomentEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Queries public downstream Ripple / Remix Moments linked to [originMomentId].
     */
    fun observeRippleBranches(originMomentId: String): Flow<List<Moment>> = flow {
        if (originMomentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "moments"
        emitAll(
            db.collection("moments")
                .whereEqualTo("originMomentId", originMomentId)
                .whereEqualTo("visibility", MomentVisibility.PUBLIC.name)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Incrementally observes the full accessible Ripple lineage for [rootMomentId].
     * Combines modern `rootMomentId`-indexed descendants with legacy direct `originMomentId`
     * branches so pre-existing Ripples remain connected without requiring manual migration.
     */
    fun observeRippleLineage(rootMomentId: String, pageSize: Long = 40L): Flow<List<Moment>> = flow {
        if (rootMomentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        val path = "moments"
        val boundedLimit = pageSize.coerceIn(10L, 200L)

        val byRootFlow = db.collection("moments")
            .whereEqualTo("rootMomentId", rootMomentId)
            .whereEqualTo("visibility", MomentVisibility.PUBLIC.name)
            .limit(boundedLimit)
            .snapshots()
            .map { snap ->
                snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error.isPureCancellation()) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                emit(emptyList())
            }

        val byOriginLegacyFlow = db.collection("moments")
            .whereEqualTo("originMomentId", rootMomentId)
            .whereEqualTo("visibility", MomentVisibility.PUBLIC.name)
            .limit(boundedLimit)
            .snapshots()
            .map { snap ->
                snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error.isPureCancellation()) throw error
                emit(emptyList())
            }

        val ownRipplesFlow = db.collection("moments")
            .whereEqualTo("ownerId", uid)
            .limit(40L)
            .snapshots()
            .map { snap ->
                snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.rootMomentId == rootMomentId || it.originMomentId == rootMomentId }
            }
            .catch { error ->
                if (error.isPureCancellation()) throw error
                emit(emptyList())
            }

        emitAll(
            combine(byRootFlow, byOriginLegacyFlow, ownRipplesFlow) { rooted, legacy, mine ->
                val merged = LinkedHashMap<String, Moment>()
                (rooted + legacy + mine).forEach { m ->
                    if (m.id.isNotBlank() && m.id != rootMomentId) {
                        merged[m.id] = m
                    }
                }
                merged.values.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
        )
    }

    fun observeIsResonated(momentId: String, userId: String): Flow<Boolean> = flow {
        if (momentId.isBlank() || userId.isBlank()) {
            emit(false)
            return@flow
        }
        val path = "moments/$momentId/resonances/$userId"
        emitAll(
            db.collection("moments").document(momentId).collection("resonances").document(userId).snapshots()
                .map { it.exists() }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    emit(false)
                }
        )
    }

    fun observeArchiveRequests(momentId: String, viewerId: String, isOwner: Boolean): Flow<List<ArchiveRequest>> = flow {
        if (momentId.isBlank() || viewerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "moments/$momentId/archiveRequests"
        val query = if (isOwner) {
            db.collection("moments").document(momentId).collection("archiveRequests")
                .whereEqualTo("momentOwnerId", viewerId)
        } else {
            db.collection("moments").document(momentId).collection("archiveRequests")
                .whereEqualTo("contributorId", viewerId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ArchiveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == viewerId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMoment(
        ownerDisplayName: String,
        ownerPseudonym: String,
        title: String,
        description: String,
        purpose: String,
        type: MomentType,
        visibility: MomentVisibility,
        participation: ParticipationPermission,
        tags: List<String>,
        coverKey: String,
        originMoment: Moment? = null
    ): Result<String> {
        var docPath = "moments"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanDesc = description.trim().take(1500)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            require(cleanDesc.isNotEmpty()) { "Description is required." }

            val docRef = db.collection("moments").document()
            docPath = docRef.path
            val boundedTags = tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(8)
            val generation = if (originMoment != null) (originMoment.rippleGeneration + 1L).coerceAtMost(50L) else 0L

            val payload = mutableMapOf<String, Any?>(
                "ownerId" to uid,
                "ownerDisplayName" to ownerDisplayName.trim().take(60).ifBlank { "Member" },
                "ownerPseudonym" to ownerPseudonym.trim().take(40),
                "title" to cleanTitle,
                "description" to cleanDesc,
                "purpose" to purpose.trim().take(280),
                "type" to type.name,
                "visibility" to visibility.name,
                "participation" to participation.name,
                "lifecycle" to MomentLifecycle.ACTIVE.name,
                "tags" to boundedTags,
                "coverKey" to coverKey.take(600),
                "originMomentId" to originMoment?.id?.take(128),
                "originTitle" to originMoment?.title?.take(120),
                "originOwnerId" to originMoment?.ownerId?.take(128),
                "rootMomentId" to originMoment?.effectiveRootMomentId?.take(128),
                "rippleGeneration" to generation,
                "participantUids" to listOf(uid),
                "invitedUids" to emptyList<String>(),
                "moderatorUids" to emptyList<String>(),
                "resonatedCount" to 0L,
                "contributionCount" to 0L,
                "remixCount" to 0L,
                "participantCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            val safeActorName = ownerDisplayName.trim().take(60).ifBlank { "Member" }
            // Record initial event history best-effort so a transient event write failure cannot orphan the Moment
            try {
                docRef.collection("events").document().set(
                    mapOf(
                        "momentId" to docRef.id,
                        "actorId" to uid,
                        "actorName" to safeActorName,
                        "eventType" to if (originMoment != null) "REMIXED" else "CREATED",
                        "summary" to if (originMoment != null) "Created as a Ripple from \"${originMoment.title.take(60)}\"" else "Moment entered Active lifecycle",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "${docRef.path}/events")
            }

            // Update origin Moment remix counter & dispatch calm attributed Ripple notifications
            if (originMoment != null && originMoment.id.isNotBlank()) {
                if (originMoment.lifecycleEnum != MomentLifecycle.ARCHIVED) {
                    try {
                        db.collection("moments").document(originMoment.id).update(
                            mapOf(
                                "remixCount" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (_: Exception) {
                        // Do not fail newly created Ripple if origin counter update is race-blocked
                    }
                }
                val safeActor = ownerDisplayName.trim().take(60).ifBlank { "Member" }
                val rootId = originMoment.effectiveRootMomentId
                if (originMoment.ownerId.isNotBlank() && originMoment.ownerId != uid) {
                    sendQuietNotification(
                        recipientId = originMoment.ownerId,
                        actorId = uid,
                        actorName = safeActor,
                        kind = "REMIXED",
                        category = "RIPPLE_ACTIVITY",
                        title = "$safeActor created a Ripple",
                        body = "Branched from \"${originMoment.title.take(50)}\": ${cleanTitle.take(60)}",
                        targetId = docRef.id,
                        groupKey = "RIPPLE_${originMoment.id}",
                        dedupKey = "ripple_${originMoment.id}_${docRef.id}",
                        descendantActivity = false
                    )
                }
                // Notify root owner distinctly when a descendant Ripple branches deeper in the tree
                if (rootId.isNotBlank() && rootId != originMoment.id) {
                    try {
                        val rootSnap = db.collection("moments").document(rootId).get().await()
                        val rootOwnerId = rootSnap.getString("ownerId").orEmpty()
                        val rootTitle = rootSnap.getString("title").orEmpty()
                        if (rootOwnerId.isNotBlank() && rootOwnerId != uid && rootOwnerId != originMoment.ownerId) {
                            sendQuietNotification(
                                recipientId = rootOwnerId,
                                actorId = uid,
                                actorName = safeActor,
                                kind = "REMIXED",
                                category = "RIPPLE_ACTIVITY",
                                title = "Descendant Ripple in your lineage",
                                body = "$safeActor branched from a Ripple of \"${rootTitle.take(50)}\".",
                                targetId = docRef.id,
                                groupKey = "RIPPLE_TREE_$rootId",
                                dedupKey = "ripple_desc_${rootId}_${docRef.id}",
                                descendantActivity = true
                            )
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            // Increment user profile stat
            val statField = if (originMoment != null) "remixesCount" else "momentsCount"
            try {
                db.collection("users").document(uid).update(
                    mapOf(
                        statField to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMomentCover(momentId: String, coverKey: String): Result<Unit> {
        val path = "moments/$momentId"
        return try {
            requireUserId()
            db.collection("moments").document(momentId).update(
                mapOf(
                    "coverKey" to coverKey.take(600),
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

    suspend fun toggleResonance(moment: Moment, currentlyResonated: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}/resonances/$uid"
        return try {
            val resRef = db.collection("moments").document(moment.id).collection("resonances").document(uid)
            val momentRef = db.collection("moments").document(moment.id)
            if (currentlyResonated) {
                resRef.delete().await()
                if (moment.lifecycleEnum != MomentLifecycle.ARCHIVED && moment.resonatedCount > 0L) {
                    momentRef.update(
                        mapOf(
                            "resonatedCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(false)
            } else {
                resRef.set(
                    mapOf(
                        "userId" to uid,
                        "momentId" to moment.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (moment.lifecycleEnum != MomentLifecycle.ARCHIVED) {
                    momentRef.update(
                        mapOf(
                            "resonatedCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (moment.ownerId.isNotBlank() && moment.ownerId != uid) {
                    sendQuietNotification(
                        recipientId = moment.ownerId,
                        actorId = uid,
                        actorName = auth.currentUser?.displayName?.take(60) ?: "Someone",
                        kind = "RESONATED",
                        category = "MY_MOMENTS",
                        title = "Resonance on your Moment",
                        body = "Your Moment \"${moment.title.take(60)}\" resonated with someone.",
                        targetId = moment.id,
                        groupKey = "RESONATE_${moment.id}",
                        dedupKey = "resonate_${moment.id}_${uid}",
                        descendantActivity = false
                    )
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Checks live resonance document existence before toggling so Pulse/Explore quick taps
     * never double-increment counters.
     */
    suspend fun toggleResonanceAuto(moment: Moment): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val exists = try {
            db.collection("moments").document(moment.id)
                .collection("resonances").document(uid)
                .get().await().exists()
        } catch (_: Exception) {
            false
        }
        return toggleResonance(moment, exists)
    }

    /**
     * Owner-only metadata and Mixed Access update while Moment is not permanently ARCHIVED.
     */
    suspend fun updateMoment(
        moment: Moment,
        title: String,
        description: String,
        purpose: String,
        visibility: MomentVisibility,
        participation: ParticipationPermission,
        tags: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}"
        return try {
            require(moment.ownerId == uid) { "Only the Moment owner can edit this Moment." }
            require(moment.lifecycleEnum != MomentLifecycle.ARCHIVED) { "Archived Moments are read-only." }
            val cleanTitle = title.trim().take(120)
            val cleanDesc = description.trim().take(1500)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            require(cleanDesc.isNotEmpty()) { "Description is required." }
            val boundedTags = tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(8)

            db.collection("moments").document(moment.id).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "purpose" to purpose.trim().take(280),
                    "visibility" to visibility.name,
                    "participation" to participation.name,
                    "tags" to boundedTags,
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

    /**
     * Author-only edit of an existing contribution prior to CLOSING/ARCHIVED.
     */
    suspend fun updateContribution(
        moment: Moment,
        contribution: Contribution,
        body: String,
        linkUrl: String,
        structuredAnswer: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}/contributions/${contribution.id}"
        return try {
            require(contribution.authorId == uid) { "Only the author can edit this contribution." }
            require(moment.lifecycleEnum in listOf(MomentLifecycle.CREATED, MomentLifecycle.ACTIVE, MomentLifecycle.EVOLVING)) {
                "Contributions cannot be edited once closing or archived."
            }
            require(body.trim().isNotEmpty() || structuredAnswer.trim().isNotEmpty()) {
                "Contribution content cannot be empty."
            }
            db.collection("moments").document(moment.id)
                .collection("contributions").document(contribution.id)
                .update(
                    mapOf(
                        "body" to body.trim().take(2000),
                        "linkUrl" to linkUrl.trim().take(500),
                        "structuredAnswer" to structuredAnswer.trim().take(1000),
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

    /**
     * Author-only deletion of a contribution prior to ARCHIVED state.
     */
    suspend fun deleteContribution(moment: Moment, contribution: Contribution): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}/contributions/${contribution.id}"
        return try {
            require(contribution.authorId == uid) { "Only the author can delete this contribution." }
            require(moment.lifecycleEnum != MomentLifecycle.ARCHIVED) { "Archived Moments are read-only." }
            db.collection("moments").document(moment.id)
                .collection("contributions").document(contribution.id)
                .delete().await()

            // Best-effort cleanup of orphaned Spark-free Firestore media document
            parseFirestoreMediaUri(contribution.imageUri)?.let { mediaRef ->
                if (mediaRef.momentId == moment.id) {
                    try {
                        db.collection("moments").document(mediaRef.momentId)
                            .collection("media").document(mediaRef.mediaId)
                            .delete().await()
                    } catch (_: Exception) {
                    }
                }
            }

            if (moment.lifecycleEnum in listOf(MomentLifecycle.CREATED, MomentLifecycle.ACTIVE, MomentLifecycle.EVOLVING) &&
                moment.contributionCount > 0L
            ) {
                try {
                    db.collection("moments").document(moment.id).update(
                        mapOf(
                            "contributionCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSaveMoment(moment: Moment, currentlySaved: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/saved/${moment.id}"
        return try {
            val ref = db.collection("users").document(uid).collection("saved").document(moment.id)
            if (currentlySaved) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "momentId" to moment.id,
                        "title" to moment.title.take(140),
                        "momentType" to moment.type,
                        "ownerDisplayName" to moment.ownerDisplayName.take(60),
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMoment(moment: Moment): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}"
        return try {
            if (uid in moment.participantUids) return Result.success(Unit)
            val updatedParticipants = (moment.participantUids + uid).distinct().take(100)
            db.collection("moments").document(moment.id).update(
                mapOf(
                    "participantUids" to updatedParticipants,
                    "participantCount" to updatedParticipants.size.toLong(),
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

    suspend fun addContribution(
        moment: Moment,
        authorName: String,
        authorPseudonym: String,
        contentType: ContributionContentType,
        body: String,
        linkUrl: String = "",
        imageUri: String = "",
        structuredPrompt: String = "",
        structuredAnswer: String = ""
    ): Result<Unit> {
        val path = "moments/${moment.id}/contributions"
        return try {
            val uid = requireUserId()
            val safeMomentId = moment.id.trim()
            require(safeMomentId.isNotBlank()) { "Invalid Moment ID." }
            require(body.trim().isNotEmpty() || structuredAnswer.trim().isNotEmpty() || imageUri.isNotBlank()) {
                "Contribution content cannot be empty."
            }
            val safeAuthorName = authorName.trim().take(60).ifBlank { "Member" }
            val contribRef = db.collection("moments").document(safeMomentId).collection("contributions").document()
            val payload = mutableMapOf<String, Any?>(
                "momentId" to safeMomentId,
                "momentOwnerId" to moment.ownerId,
                "authorId" to uid,
                "authorName" to safeAuthorName,
                "authorPseudonym" to authorPseudonym.trim().take(40),
                "contentType" to contentType.name,
                "body" to body.trim().take(2000),
                "linkUrl" to linkUrl.trim().take(500).ifBlank { null },
                "imageUri" to imageUri.trim().take(800).ifBlank { null },
                "structuredPrompt" to structuredPrompt.trim().take(200).ifBlank { null },
                "structuredAnswer" to structuredAnswer.trim().take(1000).ifBlank { null },
                "archiveConsent" to ArchiveConsentState.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            contribRef.set(payload).await()

            val nextLifecycle = if (moment.lifecycleEnum == MomentLifecycle.ACTIVE) {
                MomentLifecycle.EVOLVING.name
            } else {
                moment.lifecycle
            }
            try {
                db.collection("moments").document(safeMomentId).update(
                    mapOf(
                        "contributionCount" to FieldValue.increment(1L),
                        "lifecycle" to nextLifecycle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "moments/$safeMomentId")
            }

            try {
                db.collection("moments").document(safeMomentId).collection("events").document().set(
                    mapOf(
                        "momentId" to safeMomentId,
                        "actorId" to uid,
                        "actorName" to safeAuthorName,
                        "eventType" to "CONTRIBUTED",
                        "summary" to "Added a ${contentType.labelEn.lowercase()} contribution",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "moments/$safeMomentId/events")
            }

            try {
                db.collection("users").document(uid).update(
                    mapOf(
                        "contributionsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }

            if (moment.ownerId.isNotBlank() && moment.ownerId != uid) {
                val hourBucket = System.currentTimeMillis() / (60L * 60L * 1000L)
                sendQuietNotification(
                    recipientId = moment.ownerId,
                    actorId = uid,
                    actorName = authorName.trim().take(60).ifBlank { "Member" },
                    kind = "CONTRIBUTED",
                    category = "CONTRIBUTIONS",
                    title = "${authorName.trim().take(40).ifBlank { "Someone" }} contributed",
                    body = "New ${contentType.labelEn.lowercase()} in \"${moment.title.take(55)}\".",
                    targetId = moment.id,
                    groupKey = "CONTRIB_${moment.id}",
                    dedupKey = "contrib_${moment.id}_${uid}_${hourBucket}",
                    descendantActivity = false
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Step 1 of Consent-Based Archiving: Owner initiates Closing and dispatches individual
     * consent requests to every distinct contributor. Owners CANNOT approve on their behalf.
     */
    suspend fun initiateClosingWorkflow(moment: Moment, contributors: List<Pair<String, String>>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}"
        return try {
            require(moment.ownerId == uid) { "Only the Moment owner can initiate closing." }
            db.collection("moments").document(moment.id).update(
                mapOf(
                    "lifecycle" to MomentLifecycle.CLOSING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val safeMomentTitle = moment.title.trim().take(120).ifBlank { "Untitled Moment" }
            val safeOwnerName = moment.ownerDisplayName.trim().take(60).ifBlank { "Member" }
            contributors.distinctBy { it.first }.filter { it.first.isNotBlank() }.forEach { (contributorId, contributorName) ->
                val reqRef = db.collection("moments").document(moment.id)
                    .collection("archiveRequests").document(contributorId)
                val reqSnap = try {
                    reqRef.get().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (reqSnap == null || !reqSnap.exists()) {
                    reqRef.set(
                        mapOf(
                            "momentId" to moment.id,
                            "momentTitle" to safeMomentTitle,
                            "momentOwnerId" to uid,
                            "contributorId" to contributorId,
                            "contributorName" to contributorName.trim().take(60).ifBlank { "Member" },
                            "status" to ArchiveConsentState.PENDING.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                // Notify contributor if different from owner
                if (contributorId != uid) {
                    try {
                        val notifRef = db.collection("users").document(contributorId)
                            .collection("notifications").document()
                        notifRef.set(
                            mapOf(
                                "userId" to contributorId,
                                "actorId" to uid,
                                "actorName" to safeOwnerName,
                                "kind" to "ARCHIVE_CONSENT",
                                "category" to "SYSTEM",
                                "title" to "Archive consent requested",
                                "body" to "Choose whether your contribution enters the archive for \"${safeMomentTitle.take(60)}\".",
                                "targetId" to moment.id,
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        MomentaPushDispatcher.dispatchAsync(contributorId, notifRef.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }

            db.collection("moments").document(moment.id).collection("events").document().set(
                mapOf(
                    "momentId" to moment.id,
                    "actorId" to uid,
                    "actorName" to safeOwnerName,
                    "eventType" to "CLOSING",
                    "summary" to "Initiated closing and requested individual archive consent",
                    "createdAt" to FieldValue.serverTimestamp()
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

    /**
     * Individual contributor decision: ONLY the author themselves can execute this (enforced by firestore.rules).
     */
    suspend fun respondToArchiveConsent(
        momentId: String,
        contributionIds: List<String>,
        decision: ArchiveConsentState
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeMomentId = momentId.trim()
        val path = "moments/$safeMomentId/archiveRequests/$uid"
        return try {
            require(safeMomentId.isNotBlank()) { "Invalid Moment ID." }
            val momentRef = db.collection("moments").document(safeMomentId)
            val momentSnap = momentRef.get().await()
            if (momentSnap.exists() && momentSnap.getString("lifecycle") == MomentLifecycle.ARCHIVED.name) {
                return Result.failure(IllegalStateException("This Moment is already archived and read-only."))
            }

            val targetContribIds = buildSet {
                contributionIds.filter { it.isNotBlank() }.forEach { add(it.trim()) }
                // Fallback query ensures all of this contributor's entries are updated even if paginated.
                val ownContribs = momentRef.collection("contributions")
                    .whereEqualTo("authorId", uid)
                    .get()
                    .await()
                ownContribs.documents.forEach { add(it.id) }
            }

            val reqRef = momentRef.collection("archiveRequests").document(uid)
            val reqSnap = reqRef.get().await()
            if (reqSnap.exists()) {
                reqRef.update(
                    mapOf(
                        "status" to decision.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (targetContribIds.isNotEmpty()) {
                val batch = db.batch()
                targetContribIds.forEach { cid ->
                    batch.update(
                        momentRef.collection("contributions").document(cid),
                        mapOf(
                            "archiveConsent" to decision.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Finalize Moment into read-only ARCHIVED state. Only APPROVED contributions display in the archive view.
     */
    suspend fun finalizeArchive(moment: Moment): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}"
        return try {
            require(moment.ownerId == uid) { "Only the Moment owner can finalize archiving." }
            db.collection("moments").document(moment.id).update(
                mapOf(
                    "lifecycle" to MomentLifecycle.ARCHIVED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("moments").document(moment.id).collection("events").document().set(
                mapOf(
                    "momentId" to moment.id,
                    "actorId" to uid,
                    "actorName" to moment.ownerDisplayName.take(60),
                    "eventType" to "ARCHIVED",
                    "summary" to "Archived permanently (approved contributions only)",
                    "createdAt" to FieldValue.serverTimestamp()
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

    /**
     * Deletes an owner's non-archived Moment or Ripple.
     * - Cleans up owned media subcollection documents first (while parent Moment still exists for rules check).
     * - Safely decrements origin's remixCount if deleting a Ripple (origin Moment and unrelated descendants remain intact).
     * - Decrements owner profile counter best-effort.
     */
    suspend fun deleteMoment(moment: Moment): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/${moment.id}"
        return try {
            require(moment.ownerId == uid) { "Only the owner can delete this Moment." }
            require(moment.lifecycleEnum != MomentLifecycle.ARCHIVED) {
                "Archived Moments cannot be deleted."
            }

            // Best-effort cleanup of owned media documents BEFORE deleting the parent Moment doc
            try {
                val mediaDocs = db.collection("moments").document(moment.id)
                    .collection("media")
                    .get()
                    .await()
                mediaDocs.documents.forEach { doc ->
                    try {
                        doc.reference.delete().await()
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }

            // Delete the Moment / Ripple document itself (enforced by firestore.rules owner + !ARCHIVED)
            db.collection("moments").document(moment.id).delete().await()

            // If this was a Ripple, safely decrement the origin's remixCount without corrupting origin
            if (moment.originMomentId.isNotBlank()) {
                try {
                    val originRef = db.collection("moments").document(moment.originMomentId)
                    db.runTransaction { tx ->
                        val snap = tx.get(originRef)
                        if (snap.exists()) {
                            val currentCount = snap.getLong("remixCount") ?: 0L
                            if (currentCount > 0L) {
                                tx.update(
                                    originRef,
                                    mapOf(
                                        "remixCount" to (currentCount - 1L),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }
                    }.await()
                } catch (_: Exception) {
                }
            }

            // Decrement owner profile counter best-effort (never fail deletion if profile doc differs)
            try {
                val profileRef = db.collection("users").document(uid)
                val countField = if (moment.isRemix) "remixesCount" else "momentsCount"
                db.runTransaction { tx ->
                    val snap = tx.get(profileRef)
                    if (snap.exists()) {
                        val current = snap.getLong(countField) ?: 0L
                        if (current > 0L) {
                            tx.update(profileRef, countField, current - 1L)
                        }
                    }
                }.await()
            } catch (_: Exception) {
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendQuietNotification(
        recipientId: String,
        actorId: String,
        actorName: String,
        kind: String,
        category: String,
        title: String,
        body: String,
        targetId: String,
        groupKey: String,
        dedupKey: String,
        descendantActivity: Boolean,
        reason: String = ""
    ) {
        try {
            val safeId = sanitizeFirestoreId(dedupKey).ifBlank {
                db.collection("users").document(recipientId).collection("notifications").document().id
            }
            val payload = mutableMapOf<String, Any?>(
                "userId" to recipientId,
                "actorId" to actorId,
                "actorName" to actorName.take(60),
                "kind" to kind,
                "category" to category,
                "title" to title.take(120),
                "body" to body.take(280),
                "targetId" to targetId.take(128),
                "groupKey" to groupKey.take(128),
                "dedupKey" to dedupKey.take(128),
                "descendantActivity" to descendantActivity,
                "reason" to reason.take(200).ifBlank { null },
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(recipientId)
                .collection("notifications").document(safeId)
                .set(payload)
                .await()
            MomentaPushDispatcher.dispatchAsync(recipientId, safeId)
        } catch (_: Exception) {
            // Notifications are best-effort and must never fail core Moment actions or leak block state
        }
    }
}
