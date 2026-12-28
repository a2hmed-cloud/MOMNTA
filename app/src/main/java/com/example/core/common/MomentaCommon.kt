package com.example.core.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.text.DateFormat
import java.util.Date
import java.util.Locale

enum class AppLanguage(val code: String, val nativeLabel: String, val isRtl: Boolean) {
    EN("EN", "English", false),
    AR("AR", "العربية", true);

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: EN
    }
}

val MOMENTA_INTEREST_TOPICS = listOf(
    "Architecture",
    "Literature",
    "Photography",
    "Philosophy",
    "Craft & Design",
    "Music & Sound",
    "Slow Travel",
    "Science & Nature",
    "Community",
    "Poetry",
    "Film & Cinema",
    "Urban Life"
)

fun formatLocalizedDate(millis: Long, isArabic: Boolean): String {
    if (millis <= 0L) return ""
    val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.ENGLISH
    return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))
}

fun formatRelativeMomentTime(millis: Long, isArabic: Boolean): String {
    if (millis <= 0L) return if (isArabic) "الآن" else "Now"
    val diffSec = ((System.currentTimeMillis() - millis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> if (isArabic) "الآن" else "Just now"
        diffSec < 3600 -> {
            val m = diffSec / 60
            if (isArabic) "منذ $m د" else "${m}m ago"
        }
        diffSec < 86400 -> {
            val h = diffSec / 3600
            if (isArabic) "منذ $h س" else "${h}h ago"
        }
        diffSec < 604800 -> {
            val d = diffSec / 86400
            if (isArabic) "منذ $d ي" else "${d}d ago"
        }
        else -> formatLocalizedDate(millis, isArabic)
    }
}

fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

fun sanitizeFirestoreId(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)

private val SAFE_MOMENT_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

/**
 * Parses both MOMENTA custom-scheme deep links (momenta://moment/{id}) and
 * verified HTTPS Smart Links (https://{expectedHost}/moment/{id}).
 * Rejects unrelated hosts, paths, blank IDs, or unsafe characters.
 */
fun extractMomentIdFromDeepLinkUri(
    scheme: String?,
    host: String?,
    pathSegments: List<String>?,
    expectedHost: String
): String? {
    if (scheme.isNullOrBlank() || host.isNullOrBlank()) return null
    val segments = pathSegments.orEmpty()
    val candidate = when {
        scheme.equals("momenta", ignoreCase = true) && host.equals("moment", ignoreCase = true) ->
            segments.firstOrNull()
        scheme.equals("https", ignoreCase = true) &&
            host.equals(expectedHost, ignoreCase = true) &&
            segments.size >= 2 &&
            segments[0] == "moment" ->
            segments[1]
        else -> null
    }?.trim()

    return candidate?.takeIf { SAFE_MOMENT_ID_REGEX.matches(it) }
}

/**
 * Builds the canonical HTTPS Smart Link URL for sharing a Moment externally.
 */
fun buildMomentShareUrl(momentId: String, baseUrl: String): String {
    val cleanBase = baseUrl.trimEnd('/')
    val safeId = momentId.trim().takeIf { SAFE_MOMENT_ID_REGEX.matches(it) }.orEmpty()
    return "$cleanBase/moment/$safeId"
}

/**
 * Returns true if the given string points to a local picked image (`content://` or `file://`)
 * that needs compression and upload before saving to Firestore.
 */
fun isLocalPickedImageUri(raw: String?): Boolean =
    !raw.isNullOrBlank() && (raw.startsWith("content://") || raw.startsWith("file://"))

/**
 * Copies a Photo Picker URI immediately into the app's private cache directory so temporary
 * `FLAG_GRANT_READ_URI_PERMISSION` grants cannot expire while the user fills out a form.
 * Falls back to `openAssetFileDescriptor` when providers return null from `openInputStream`.
 */
fun cachePickedImageToLocalFile(context: Context, uri: android.net.Uri): android.net.Uri? {
    val maxBytes = 25L * 1024L * 1024L
    return try {
        val resolver = context.contentResolver
        val stream = try {
            resolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        } ?: try {
            resolver.openAssetFileDescriptor(uri, "r")?.createInputStream()
        } catch (_: Exception) {
            null
        } ?: return null

        val picksDir = java.io.File(context.cacheDir, "momenta_picks").apply { mkdirs() }
        val ext = when (resolver.getType(uri)?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val destFile = java.io.File(picksDir, "${java.util.UUID.randomUUID()}.$ext")
        stream.use { input ->
            destFile.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        destFile.delete()
                        return null
                    }
                    output.write(buffer, 0, read)
                }
                if (total <= 0L) {
                    destFile.delete()
                    return null
                }
            }
        }
        android.net.Uri.fromFile(destFile)
    } catch (_: Exception) {
        null
    }
}
