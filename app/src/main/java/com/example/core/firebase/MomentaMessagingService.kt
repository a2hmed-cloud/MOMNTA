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
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.MomentaContainer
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

/**
 * Handles Firebase Cloud Messaging token registration/refresh and rich, privacy-safe
 * notifications for MOMENTA living Moments and end-to-end encrypted chat.
 *
 * Privacy guarantee: E2EE message plaintext never passes through FCM or Vercel. When a
 * MESSAGE push arrives, this service fetches and decrypts the message on-device, displays
 * it to the unlocked user with Reply / Mark-as-read / React actions, and keeps a redacted
 * `publicVersion` for the locked screen.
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

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!canNotify) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping notification display")
            return
        }

        val data = message.data
        val isPrivate = data["isPrivate"] == "true"
        val kind = data["kind"].orEmpty()
        val targetMomentId = data["momentId"].orEmpty()
        val targetConversationId = data["conversationId"].orEmpty()
        val messageId = data["messageId"].orEmpty()
        val notificationId = data["notificationId"].orEmpty()
        val channelId = data["channelId"]?.takeIf {
            it == FcmTokenManager.CHANNEL_MESSAGES || it == FcmTokenManager.CHANNEL_ID
        } ?: if (kind == "MESSAGE") FcmTokenManager.CHANNEL_MESSAGES else FcmTokenManager.CHANNEL_ID

        Log.d(TAG, "FCM received kind=$kind channel=$channelId hasConv=${targetConversationId.isNotBlank()}")

        if (ActiveChatTracker.isAppInForeground() &&
            (kind == "MESSAGE" || kind == "CONNECTION_REQUEST")
        ) {
            Log.d(TAG, "Suppressing external tray notification while app is in foreground (kind=$kind)")
            return
        }

        if (kind == "MESSAGE" && targetConversationId.isNotBlank() &&
            ActiveChatTracker.shouldSuppressMessageNotification(targetConversationId)
        ) {
            Log.d(TAG, "Suppressing notification for active foreground conversation")
            return
        }

        val groupKey = data["groupKey"]?.takeIf { it.isNotBlank() } ?: "momenta_${kind.ifBlank { "general" }}"
        val notifId = if (kind == "MESSAGE" && targetConversationId.isNotBlank()) {
            ("conv_$targetConversationId").hashCode()
        } else {
            groupKey.hashCode()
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

        if (kind == "MESSAGE" && targetConversationId.isNotBlank()) {
            val senderName = data["senderName"]?.takeIf { it.isNotBlank() }?.take(60)
                ?: data["senderLabel"]?.takeIf { it.isNotBlank() }?.take(60)
                ?: getString(R.string.app_name)
            val isEncrypted = data["encrypted"] != "false"

            val resolvedText = runBlocking {
                withTimeoutOrNull(4500L) {
                    resolveMessageNotificationText(
                        conversationId = targetConversationId,
                        messageId = messageId,
                        isEncrypted = isEncrypted,
                        fallbackPreview = data["preview"].orEmpty()
                    )
                }
            } ?: data["preview"]?.takeIf { !isEncrypted && it.isNotBlank() }?.take(240)
                ?: getString(R.string.notif_new_message_generic)

            val publicVersion = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_stat_momenta)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_new_message_generic))
                .build()

            val builder = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_stat_momenta)
                .setContentTitle(senderName)
                .setContentText(resolvedText)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(resolvedText)
                        .setBigContentTitle(senderName)
                )
                .setGroup(groupKey)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setContentIntent(pendingIntent)

            attachMessageActions(
                builder = builder,
                conversationId = targetConversationId,
                messageId = messageId,
                notificationId = notificationId,
                senderName = senderName,
                notifManagerId = notifId
            )

            NotificationManagerCompat.from(this).notify(notifId, builder.build())
            return
        }

        val title = if (isPrivate) {
            getString(R.string.app_name)
        } else {
            data["title"]?.take(80)
                ?: message.notification?.title?.take(80)
                ?: getString(R.string.app_name)
        }
        val body = when {
            isPrivate -> getString(R.string.notif_redacted_body)
            kind == "ARCHIVE_CONSENT" -> "Your archive consent decision is requested."
            else -> data["body"]?.take(160)
                ?: message.notification?.body?.take(160)
                ?: "Open MOMENTA to see what changed."
        }

        val priority = if (kind == "ARCHIVE_CONSENT") {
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
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(this).notify(notifId, notification)
    }

    private suspend fun resolveMessageNotificationText(
        conversationId: String,
        messageId: String,
        isEncrypted: Boolean,
        fallbackPreview: String
    ): String {
        if (messageId.isNotBlank() && Firebase.auth.currentUser != null) {
            val container = MomentaContainer(applicationContext)
            val msg = container.socialRepository.fetchAndDecryptMessageOnce(conversationId, messageId)
            if (msg != null && !msg.decryptError) {
                return when {
                    msg.isImageMessage -> {
                        val photoLabel = getString(R.string.notif_media_photo)
                        if (msg.body.isNotBlank()) "📷 ${msg.body.take(160)}" else "📷 $photoLabel"
                    }
                    msg.isAudioMessage -> "🎙️ ${getString(R.string.notif_media_voice)}"
                    msg.hasSharedMoment -> {
                        val summary = msg.body.ifBlank {
                            msg.sharedMomentTitle.ifBlank { getString(R.string.notif_shared_moment) }
                        }
                        "✨ ${summary.take(160)}"
                    }
                    msg.body.isNotBlank() -> msg.body.take(240)
                    else -> getString(R.string.notif_new_message_generic)
                }
            }
        }
        return if (!isEncrypted && fallbackPreview.isNotBlank()) {
            fallbackPreview.take(240)
        } else {
            getString(R.string.notif_new_message_generic)
        }
    }

    private fun attachMessageActions(
        builder: NotificationCompat.Builder,
        conversationId: String,
        messageId: String,
        notificationId: String,
        senderName: String,
        notifManagerId: Int
    ) {
        fun baseActionIntent(action: String): Intent =
            Intent(this, MomentaNotificationActionReceiver::class.java).apply {
                this.action = action
                putExtra(MomentaNotificationActionReceiver.EXTRA_CONVERSATION_ID, conversationId)
                putExtra(MomentaNotificationActionReceiver.EXTRA_MESSAGE_ID, messageId)
                putExtra(MomentaNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(MomentaNotificationActionReceiver.EXTRA_SENDER_NAME, senderName)
                putExtra(MomentaNotificationActionReceiver.EXTRA_ANDROID_NOTIF_ID, notifManagerId)
            }

        // 1. Inline Reply
        val remoteInput = RemoteInput.Builder(MomentaNotificationActionReceiver.KEY_TEXT_REPLY)
            .setLabel(getString(R.string.notif_reply_hint))
            .build()
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            this,
            ("${conversationId}_${messageId}_reply").hashCode(),
            baseActionIntent(MomentaNotificationActionReceiver.ACTION_INLINE_REPLY),
            replyFlags
        )
        builder.addAction(
            NotificationCompat.Action.Builder(
                R.drawable.ic_stat_momenta,
                getString(R.string.notif_action_reply),
                replyPendingIntent
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(true)
                .build()
        )

        // 2. Make it seen / Mark as read
        val seenPendingIntent = PendingIntent.getBroadcast(
            this,
            ("${conversationId}_${messageId}_seen").hashCode(),
            baseActionIntent(MomentaNotificationActionReceiver.ACTION_MARK_SEEN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(
            NotificationCompat.Action.Builder(
                R.drawable.ic_stat_momenta,
                getString(R.string.notif_action_mark_seen),
                seenPendingIntent
            ).build()
        )

        // 3. Quick React ❤️ (requires concrete messageId)
        if (messageId.isNotBlank()) {
            val likePendingIntent = PendingIntent.getBroadcast(
                this,
                ("${conversationId}_${messageId}_react").hashCode(),
                baseActionIntent(MomentaNotificationActionReceiver.ACTION_REACT_LIKE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_stat_momenta,
                    getString(R.string.notif_action_react_like),
                    likePendingIntent
                ).build()
            )
        }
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
