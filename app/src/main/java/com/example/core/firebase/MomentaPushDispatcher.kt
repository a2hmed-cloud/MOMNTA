package com.example.core.firebase

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * Dispatches privacy-safe FCM push requests through MOMENTA's Vercel gateway
 * (`POST /api/notifications/dispatch`) so background/closed-app notifications work
 * reliably on Firebase Spark without requiring Blaze Cloud Functions.
 *
 * Security & privacy invariants:
 * - Authenticates with the sender's Firebase Auth ID token (`Authorization: Bearer`).
 * - Sends only `{ recipientId, notificationId }`; the gateway reads and verifies
 *   the authoritative Firestore document server-side (`actorId == callerUid`).
 * - Never sends message bodies, E2EE payloads, or private Moment titles.
 */
object MomentaPushDispatcher {
    private const val TAG = "MomentaPushDispatch"
    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun resolveDispatchEndpoint(rawBaseUrl: String = BuildConfig.APP_LINKS_BASE_URL): String? {
        val trimmed = rawBaseUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        return runCatching {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host?.lowercase().orEmpty()
            if (host.isBlank()) return null
            if (host.endsWith(".firebaseapp.com") ||
                host.endsWith(".web.app") ||
                host.endsWith(".firebaseio.com") ||
                host.endsWith(".googleapis.com")
            ) {
                return null
            }
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            "https://$host$portPart/api/notifications/dispatch"
        }.getOrNull()
    }

    fun buildDispatchPayloadJson(recipientId: String, notificationId: String): String? {
        val safeRecipient = recipientId.trim()
        val safeNotif = notificationId.trim()
        if (!SAFE_ID_REGEX.matches(safeRecipient) || !SAFE_ID_REGEX.matches(safeNotif)) {
            return null
        }
        return JSONObject()
            .put("recipientId", safeRecipient)
            .put("notificationId", safeNotif)
            .toString()
    }

    fun dispatchAsync(recipientId: String, notificationId: String) {
        val endpoint = resolveDispatchEndpoint() ?: return
        val jsonBody = buildDispatchPayloadJson(recipientId, notificationId) ?: return
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (currentUser.uid == recipientId.trim()) return

        scope.launch {
            dispatchInternal(
                endpoint = endpoint,
                jsonBody = jsonBody,
                tokenProvider = {
                    runCatching { currentUser.getIdToken(false).await()?.token }.getOrNull()
                }
            )
        }
    }

    internal suspend fun dispatchInternal(
        endpoint: String,
        jsonBody: String,
        tokenProvider: suspend () -> String?
    ): Boolean {
        return try {
            val idToken = tokenProvider()?.trim().orEmpty()
            if (idToken.isBlank()) return false

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 5_000
                readTimeout = 8_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            try {
                conn.outputStream.use { os ->
                    os.write(jsonBody.toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Push gateway returned HTTP $code")
                    false
                } else {
                    true
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Push gateway dispatch deferred: ${e.javaClass.simpleName}")
            false
        }
    }
}
