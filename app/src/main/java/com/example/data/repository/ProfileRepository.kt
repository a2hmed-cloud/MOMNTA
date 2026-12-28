package com.example.data.repository

import com.example.core.common.sanitizeFirestoreId
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.firebase.isPureCancellation
import com.example.domain.model.AppNotification
import com.example.domain.model.SavedMoment
import com.example.domain.model.UserPrivateInfo
import com.example.domain.model.UserProfile
import com.example.domain.notifications.InterestSignalRecord
import com.example.domain.notifications.InterestSignalType
import com.example.domain.notifications.NotificationIntelligenceEngine
import com.example.domain.notifications.NotificationPreferences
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

class ProfileRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/private/info"
        emitAll(
            db.collection("users").document(userId).collection("private").document("info").snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDirectoryProfiles(limit: Long = 15L): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        val boundedLimit = limit.coerceIn(8L, 200L)
        emitAll(
            db.collection("users")
                .whereEqualTo("onboardingComplete", true)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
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

    fun observeSavedMoments(userId: String): Flow<List<SavedMoment>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/saved"
        emitAll(
            db.collection("users").document(userId).collection("saved")
                .orderBy("savedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedMoment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeNotifications(userId: String, limit: Long = 15L): Flow<List<AppNotification>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/notifications"
        val boundedLimit = limit.coerceIn(8L, 200L)
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun completeOnboarding(
        displayName: String,
        pseudonym: String,
        bio: String,
        languageCode: String,
        interests: List<String>,
        email: String?,
        realName: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profilePath = "users/$uid"
        return try {
            val cleanDisplay = displayName.trim().take(60).ifBlank { "Member" }
            val cleanPseudo = pseudonym.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "").take(40)
            val cleanBio = bio.trim().take(280)
            val lang = if (languageCode.equals("AR", true)) "AR" else "EN"
            val boundedInterests = interests.distinct().take(16)

            val docRef = db.collection("users").document(uid)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanDisplay,
                        "pseudonym" to cleanPseudo,
                        "bio" to cleanBio,
                        "language" to lang,
                        "interests" to boundedInterests,
                        "onboardingComplete" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanDisplay,
                    "pseudonym" to cleanPseudo,
                    "bio" to cleanBio,
                    "language" to lang,
                    "interests" to boundedInterests,
                    "momentsCount" to 0L,
                    "contributionsCount" to 0L,
                    "remixesCount" to 0L,
                    "onboardingComplete" to true,
                    "verified" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }

            val privRef = docRef.collection("private").document("info")
            val privExists = privRef.get().await().exists()
            if (!privExists) {
                val privPayload = mapOf(
                    "userId" to uid,
                    "email" to (email ?: "").take(160),
                    "realName" to (realName ?: cleanDisplay).take(100),
                    "activityVisibility" to "CONNECTIONS",
                    "defaultArchiveConsent" to "ASK_EVERY_TIME",
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                privRef.set(privPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        pseudonym: String,
        bio: String,
        languageCode: String,
        interests: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().take(60).ifBlank { "Member" },
                    "pseudonym" to pseudonym.trim().take(40),
                    "bio" to bio.trim().take(280),
                    "language" to if (languageCode.equals("AR", true)) "AR" else "EN",
                    "interests" to interests.distinct().take(16),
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

    suspend fun updatePrivacySettings(
        activityVisibility: String,
        defaultArchiveConsent: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/info"
        return try {
            val privRef = db.collection("users").document(uid).collection("private").document("info")
            val exists = privRef.get().await().exists()
            if (exists) {
                privRef.update(
                    mapOf(
                        "activityVisibility" to activityVisibility,
                        "defaultArchiveConsent" to defaultArchiveConsent,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (auth.currentUser?.email ?: "").take(160),
                        "realName" to (auth.currentUser?.displayName ?: "").take(100),
                        "activityVisibility" to activityVisibility,
                        "defaultArchiveConsent" to defaultArchiveConsent,
                        "notificationsEnabled" to notificationsEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (notificationIds.isEmpty()) return Result.success(Unit)
        val path = "users/$uid/notifications"
        return try {
            val batch = db.batch()
            notificationIds.take(400).forEach { id ->
                val ref = db.collection("users").document(uid).collection("notifications").document(id)
                batch.update(ref, mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeNotificationPrefs(userId: String): Flow<NotificationPreferences> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(NotificationPreferences())
            return@flow
        }
        val path = "users/$userId/private/notificationPrefs"
        emitAll(
            db.collection("users").document(userId).collection("private").document("notificationPrefs")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(NotificationPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: NotificationPreferences(userId = userId)
                    } else {
                        NotificationPreferences(userId = userId)
                    }
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    emit(NotificationPreferences(userId = userId))
                }
        )
    }

    suspend fun saveNotificationPrefs(prefs: NotificationPreferences): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/notificationPrefs"
        return try {
            fun catMap(p: com.example.domain.notifications.NotificationCategoryPref) = mapOf(
                "pushEnabled" to p.pushEnabled,
                "inAppEnabled" to p.inAppEnabled,
                "frequency" to p.frequency,
                "priority" to p.priority
            )
            val payload = mapOf(
                "userId" to uid,
                "quietHoursEnabled" to prefs.quietHoursEnabled,
                "quietStartHour" to prefs.quietStartHour.coerceIn(0L, 23L),
                "quietEndHour" to prefs.quietEndHour.coerceIn(0L, 23L),
                "groupingEnabled" to prefs.groupingEnabled,
                "digestHour" to prefs.digestHour.coerceIn(0L, 23L),
                "maxDailyInterestPushes" to prefs.maxDailyInterestPushes.coerceIn(0L, 10L),
                "myMoments" to catMap(prefs.myMoments),
                "contributions" to catMap(prefs.contributions),
                "rippleActivity" to catMap(prefs.rippleActivity),
                "connections" to catMap(prefs.connections),
                "messages" to catMap(prefs.messages),
                "interestDiscovery" to catMap(prefs.interestDiscovery),
                "system" to catMap(prefs.system),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("private").document("notificationPrefs")
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeInterestSignals(userId: String): Flow<List<InterestSignalRecord>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/interestSignals"
        emitAll(
            db.collection("users").document(userId).collection("interestSignals")
                .snapshots()
                .map { snap ->
                    snap.toObjects(InterestSignalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.weightedScore }
                }
                .catch { error ->
                    if (error.isPureCancellation()) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Records a lightweight owner-only behavioral signal with exponential time decay.
     * Single accidental OPENs stay below notification thresholds.
     */
    suspend fun recordInterestSignal(topic: String, signalType: InterestSignalType) {
        val uid = auth.currentUser?.uid ?: return
        val cleanTopic = topic.trim().take(48)
        if (cleanTopic.isBlank()) return
        val signalId = sanitizeFirestoreId(cleanTopic.lowercase())
        if (signalId.isBlank()) return
        try {
            val ref = db.collection("users").document(uid).collection("interestSignals").document(signalId)
            val snap = ref.get().await()
            val prevScore = snap.getDouble("weightedScore") ?: 0.0
            val prevCount = (snap.get("eventCount") as? Number)?.toLong() ?: 0L
            val prevUpdatedMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val (nextScore, nextCount) = NotificationIntelligenceEngine.applySignal(
                previousScore = prevScore,
                previousCount = prevCount,
                previousUpdatedMs = prevUpdatedMs,
                signal = signalType,
                nowMs = System.currentTimeMillis()
            )
            ref.set(
                mapOf(
                    "userId" to uid,
                    "topic" to cleanTopic,
                    "weightedScore" to nextScore.coerceIn(0.0, 500.0),
                    "eventCount" to nextCount.coerceAtLeast(1L),
                    "lastSignalType" to signalType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Silent telemetry failure must never interrupt reading or participating
        }
    }
}
