package com.example.core.firebase

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.example.R
import com.example.data.repository.MomentaContainer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles interactive notification actions directly from the system shade:
 * - Inline Reply (via [RemoteInput])
 * - Mark as Read ("Make it seen")
 * - Quick React ("❤️")
 */
class MomentaNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)?.trim().orEmpty()
        val messageId = intent.getStringExtra(EXTRA_MESSAGE_ID)?.trim().orEmpty()
        val notificationId = intent.getStringExtra(EXTRA_NOTIFICATION_ID)?.trim().orEmpty()
        val senderName = intent.getStringExtra(EXTRA_SENDER_NAME)?.trim().orEmpty()
        val notifManagerId = intent.getIntExtra(
            EXTRA_ANDROID_NOTIF_ID,
            ("conv_$conversationId").hashCode()
        )
        if (conversationId.isBlank()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val container = MomentaContainer(appContext)
                val repo = container.socialRepository
                val notifManager = NotificationManagerCompat.from(appContext)

                when (action) {
                    ACTION_INLINE_REPLY -> {
                        val replyText = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_TEXT_REPLY)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        if (replyText.isBlank()) return@launch

                        val conversation = repo.getConversationOnce(conversationId) ?: return@launch
                        val myName = repo.getMemberDisplayNameOnce(uid)
                        val sendResult = repo.sendMessage(
                            conversation = conversation,
                            senderName = myName,
                            body = replyText
                        )
                        if (sendResult.isSuccess) {
                            if (messageId.isNotBlank() || notificationId.isNotBlank()) {
                                repo.markMessageSeenById(conversationId, messageId, notificationId)
                            }
                            runCatching {
                                val confirm = NotificationCompat.Builder(
                                    appContext,
                                    FcmTokenManager.CHANNEL_MESSAGES
                                )
                                    .setSmallIcon(R.drawable.ic_stat_momenta)
                                    .setContentTitle(
                                        senderName.ifBlank { appContext.getString(R.string.app_name) }
                                    )
                                    .setContentText(
                                        "${appContext.getString(R.string.notif_replied_confirmation)}: ${replyText.take(80)}"
                                    )
                                    .setAutoCancel(true)
                                    .setTimeoutAfter(2500L)
                                    .build()
                                notifManager.notify(notifManagerId, confirm)
                            }
                        }
                    }

                    ACTION_MARK_SEEN -> {
                        if (messageId.isNotBlank() || notificationId.isNotBlank()) {
                            repo.markMessageSeenById(conversationId, messageId, notificationId)
                        }
                        runCatching { notifManager.cancel(notifManagerId) }
                    }

                    ACTION_REACT_LIKE -> {
                        if (messageId.isNotBlank()) {
                            repo.toggleMessageReaction(conversationId, messageId, "❤️")
                            repo.markMessageSeenById(conversationId, messageId, notificationId)
                        } else if (notificationId.isNotBlank()) {
                            repo.markMessageSeenById(conversationId, "", notificationId)
                        }
                        runCatching {
                            val confirm = NotificationCompat.Builder(
                                appContext,
                                FcmTokenManager.CHANNEL_MESSAGES
                            )
                                .setSmallIcon(R.drawable.ic_stat_momenta)
                                .setContentTitle(
                                    senderName.ifBlank { appContext.getString(R.string.app_name) }
                                )
                                .setContentText(appContext.getString(R.string.notif_liked_confirmation))
                                .setAutoCancel(true)
                                .setTimeoutAfter(2000L)
                                .build()
                            notifManager.notify(notifManagerId, confirm)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Notification action $action failed: ${e.javaClass.simpleName}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "MomentaNotifAction"
        const val ACTION_INLINE_REPLY = "com.example.action.NOTIFICATION_INLINE_REPLY"
        const val ACTION_MARK_SEEN = "com.example.action.NOTIFICATION_MARK_SEEN"
        const val ACTION_REACT_LIKE = "com.example.action.NOTIFICATION_REACT_LIKE"

        const val KEY_TEXT_REPLY = "key_momenta_reply_text"
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SENDER_NAME = "extra_sender_name"
        const val EXTRA_ANDROID_NOTIF_ID = "extra_android_notif_id"
    }
}
