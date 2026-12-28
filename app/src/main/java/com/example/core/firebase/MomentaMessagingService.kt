package com.example.core.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Handles Firebase Cloud Messaging token registration/refresh and privacy-safe
 * notifications for MOMENTA living Moments.
 *
 * Privacy guarantee: never displays private Moment titles or content on lock-screen previews
 * when payloads are marked redacted or private.
 */
class MomentaMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        serviceScope.launch {
            FcmTokenManager.persistToken(applicationContext, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        FcmTokenManager.ensureNotificationChannels(applicationContext)

        val data = message.data
        val isPrivate = data["isPrivate"] == "true"
        val kind = data["kind"].orEmpty()
        val targetMomentId = data["momentId"].orEmpty()
        val targetConversationId = data["conversationId"].orEmpty()
        val channelId = data["channelId"]?.takeIf {
            it == FcmTokenManager.CHANNEL_MESSAGES || it == FcmTokenManager.CHANNEL_ID
        } ?: if (kind == "MESSAGE") FcmTokenManager.CHANNEL_MESSAGES else FcmTokenManager.CHANNEL_ID

        Log.d(TAG, "FCM received kind=$kind channel=$channelId hasConv=${targetConversationId.isNotBlank()}")

        // Privacy-safe preview: avoid leaking private Moment or E2EE chat contents on lock-screen banners.
        val title = if (isPrivate) {
            getString(R.string.app_name)
        } else {
            data["title"]?.take(80)
                ?: message.notification?.title?.take(80)
                ?: getString(R.string.app_name)
        }
        val body = when {
            kind == "MESSAGE" -> if (data["senderLabel"]?.isNotBlank() == true) {
                "${data["senderLabel"]?.take(40)}: New message"
            } else {
                "You have a new message in MOMENTA."
            }
            isPrivate -> getString(R.string.notif_redacted_body)
            kind == "ARCHIVE_CONSENT" -> "Your archive consent decision is requested."
            else -> data["body"]?.take(160)
                ?: message.notification?.body?.take(160)
                ?: "Open MOMENTA to see what changed."
        }

        val deepLinkUri = when {
            kind == "MESSAGE" && targetConversationId.isNotBlank() ->
                Uri.parse("momenta://conversation/$targetConversationId")
            targetConversationId.isNotBlank() ->
                Uri.parse("momenta://conversation/$targetConversationId")
            targetMomentId.isNotBlank() ->
                Uri.parse("momenta://moment/$targetMomentId")
            else -> null
        }

        val intent = if (deepLinkUri != null) {
            Intent(Intent.ACTION_VIEW, deepLinkUri, this, MainActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetConversationId.isNotBlank()) putExtra("conversationId", targetConversationId)
            if (targetMomentId.isNotBlank()) putExtra("momentId", targetMomentId)
        }

        val requestCode = (targetConversationId.ifBlank { targetMomentId }.ifBlank { kind }).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!canNotify) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping foreground/data notification display")
            return
        }

        val groupKey = data["groupKey"]?.takeIf { it.isNotBlank() } ?: "momenta_${kind.ifBlank { "general" }}"
        val priority = if (kind == "MESSAGE" || kind == "ARCHIVE_CONSENT") {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_momenta)
            .setContentTitle(title)
            .setContentText(body)
            .setGroup(groupKey)
            .setPriority(priority)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(kind != "MESSAGE")
            .setContentIntent(pendingIntent)
            .build()

        val notifId = if (kind == "MESSAGE" && targetConversationId.isNotBlank()) {
            ("conv_$targetConversationId").hashCode()
        } else {
            groupKey.hashCode()
        }
        NotificationManagerCompat.from(this).notify(notifId, notification)
    }

    companion object {
        private const val TAG = "MomentaFCMService"
    }
}

object FcmTokenManager {
    const val CHANNEL_ID = "momenta_living_moments"
    const val CHANNEL_MESSAGES = "momenta_messages"
    private const val TAG = "MomentaFCM"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val momentsChannel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_moments_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Archive consent requests, connection updates, and Moment activity."
                }
                manager.createNotificationChannel(momentsChannel)
            }
            if (manager.getNotificationChannel(CHANNEL_MESSAGES) == null) {
                val messagesChannel = NotificationChannel(
                    CHANNEL_MESSAGES,
                    context.getString(R.string.notif_channel_messages_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Private encrypted conversation alerts."
                    enableVibration(true)
                }
                manager.createNotificationChannel(messagesChannel)
            }
        }
    }

    fun ensureNotificationChannel(context: Context) = ensureNotificationChannels(context)

    suspend fun syncCurrentToken(context: Context) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        try {
            ensureNotificationChannels(context)
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                persistToken(context, token, uid)
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM token sync deferred: ${e.message}")
        }
    }

    suspend fun persistToken(context: Context, token: String, explicitUid: String? = null) {
        val uid = explicitUid ?: Firebase.auth.currentUser?.uid ?: return
        if (token.isBlank()) return
        try {
            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            val docId = sha256Prefix(token)
            db.collection("users").document(uid)
                .collection("fcmTokens").document(docId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "token" to token.take(512),
                        "platform" to "ANDROID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Log.d(TAG, "FCM token synced for doc=${docId.take(8)}")
        } catch (e: Exception) {
            Log.w(TAG, "Could not persist FCM token: ${e.message}")
        }
    }

    suspend fun deleteCurrentToken(context: Context) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isBlank()) return
            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            val docId = sha256Prefix(token)
            db.collection("users").document(uid)
                .collection("fcmTokens").document(docId)
                .delete()
                .await()
            Log.d(TAG, "FCM token removed on sign-out for doc=${docId.take(8)}")
        } catch (e: Exception) {
            Log.w(TAG, "Could not remove FCM token on sign-out: ${e.message}")
        }
    }

    private fun sha256Prefix(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
