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
        serviceScope.launch {
            FcmTokenManager.persistToken(applicationContext, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        FcmTokenManager.ensureNotificationChannel(applicationContext)

        val data = message.data
        val isPrivate = data["isPrivate"] == "true"
        val kind = data["kind"].orEmpty()
        val targetMomentId = data["momentId"].orEmpty()

        // Privacy-safe preview: avoid leaking private Moment details via notification banner.
        val title = if (isPrivate) {
            getString(R.string.app_name)
        } else {
            data["title"]?.take(80)
                ?: message.notification?.title?.take(80)
                ?: getString(R.string.app_name)
        }
        val body = when {
            isPrivate -> "You have a new update inside a private Moment."
            kind == "ARCHIVE_CONSENT" -> "Your archive consent decision is requested."
            else -> data["body"]?.take(160)
                ?: message.notification?.body?.take(160)
                ?: "Open MOMENTA to see what changed."
        }

        val intent = if (targetMomentId.isNotBlank()) {
            Intent(Intent.ACTION_VIEW, Uri.parse("momenta://moment/$targetMomentId"), this, MainActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            targetMomentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!canNotify) return

        val groupKey = data["groupKey"]?.takeIf { it.isNotBlank() } ?: "momenta_${kind.ifBlank { "general" }}"
        val notification = NotificationCompat.Builder(this, FcmTokenManager.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setGroup(groupKey)
            .setPriority(if (kind == "ARCHIVE_CONSENT" || kind == "MESSAGE") NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        val notifId = groupKey.hashCode()
        NotificationManagerCompat.from(this).notify(notifId, notification)
    }
}

object FcmTokenManager {
    const val CHANNEL_ID = "momenta_living_moments"
    private const val TAG = "MomentaFCM"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Living Moments",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Archive consent requests, connection updates, and Moment activity."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    suspend fun syncCurrentToken(context: Context) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        try {
            ensureNotificationChannel(context)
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
        } catch (e: Exception) {
            Log.w(TAG, "Could not persist FCM token: ${e.message}")
        }
    }

    private fun sha256Prefix(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
