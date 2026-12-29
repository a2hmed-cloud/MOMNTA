package com.example.core.firebase

import android.content.Context
import androidx.core.app.NotificationManagerCompat

/**
 * Lightweight, lock-free process tracker for the currently visible conversation.
 *
 * Used by [MomentaMessagingService] to immediately suppress push notifications
 * for messages arriving in the exact chat the user is already viewing in the foreground,
 * and by `ConversationScreen` to clear any stale tray notification on entry.
 */
object ActiveChatTracker {
    @Volatile
    private var appInForeground: Boolean = false

    @Volatile
    private var activeConversationId: String? = null

    fun setAppForeground(inForeground: Boolean) {
        appInForeground = inForeground
    }

    fun isAppInForeground(): Boolean = appInForeground

    fun setActiveConversation(conversationId: String?) {
        activeConversationId = conversationId?.trim()?.takeIf { it.isNotBlank() }
    }

    fun clearActiveConversation(conversationId: String?) {
        val target = conversationId?.trim().orEmpty()
        if (target.isEmpty() || activeConversationId == target) {
            activeConversationId = null
        }
    }

    fun getActiveConversationId(): String? = activeConversationId

    fun shouldSuppressMessageNotification(conversationId: String?): Boolean {
        val target = conversationId?.trim().orEmpty()
        if (target.isBlank()) return false
        return appInForeground && activeConversationId == target
    }

    fun notificationIdForConversation(conversationId: String): Int =
        ("conv_${conversationId.trim()}").hashCode()

    fun cancelConversationNotification(context: Context, conversationId: String) {
        val clean = conversationId.trim()
        if (clean.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdForConversation(clean))
        }
    }
}
