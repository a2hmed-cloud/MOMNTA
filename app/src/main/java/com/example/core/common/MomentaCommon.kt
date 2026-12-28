package com.example.core.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/**
 * Resolved active UI language. Always one of EN, AR (Standard Arabic), or AR_EG (Egyptian Arabic).
 */
enum class AppLanguage(
    val code: String,
    val firestoreCode: String,
    val localeTag: String,
    val nativeLabel: String,
    val isRtl: Boolean
) {
    EN("EN", "EN", "en", "English", false),
    AR("AR", "AR", "ar", "العربية", true),
    AR_EG("AR_EG", "AR", "ar-EG", "مصري", true);

    val isArabic: Boolean get() = this == AR || this == AR_EG

    fun toLocale(): Locale = Locale.forLanguageTag(localeTag)

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: EN

        /**
         * Resolves language strictly from the device locale/region (NO GPS/location permissions).
         * - Egypt region (EG) or Egyptian Arabic tag (ar-EG) -> AR_EG
         * - Any other Arabic locale (ar, ar-SA, ar-AE, etc.) -> AR
         * - Everything else -> EN
         */
        fun resolveFromSystemLocale(locale: Locale): AppLanguage {
            val lang = locale.language.orEmpty().lowercase(Locale.ROOT)
            val country = locale.country.orEmpty().uppercase(Locale.ROOT)
            return when {
                lang == "ar" && country == "EG" -> AR_EG
                lang == "ar" -> AR
                country == "EG" && lang.isBlank() -> AR_EG
                else -> EN
            }
        }
    }
}

/**
 * User-selectable language preference stored in DataStore.
 * AUTO follows the device locale without overriding user intent.
 */
enum class AppLanguageMode(val code: String, val nativeLabel: String) {
    AUTO("AUTO", "Auto"),
    AR_EG("AR_EG", "مصري"),
    AR("AR", "العربية"),
    EN("EN", "English");

    fun resolve(systemLocale: Locale): AppLanguage = when (this) {
        AUTO -> AppLanguage.resolveFromSystemLocale(systemLocale)
        AR_EG -> AppLanguage.AR_EG
        AR -> AppLanguage.AR
        EN -> AppLanguage.EN
    }

    fun selectorLabel(resolved: AppLanguage): String = when (this) {
        AUTO -> when (resolved) {
            AppLanguage.AR_EG -> "تلقائي"
            AppLanguage.AR -> "تلقائي"
            AppLanguage.EN -> "Automatic"
        }
        AR_EG -> "مصري"
        AR -> "العربية"
        EN -> "English"
    }

    companion object {
        fun fromCode(raw: String?): AppLanguageMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AUTO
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

fun formatLocalizedNumber(value: Long, language: AppLanguage): String =
    NumberFormat.getIntegerInstance(language.toLocale()).format(value)

fun formatLocalizedDate(millis: Long, isArabic: Boolean, language: AppLanguage? = null): String {
    if (millis <= 0L) return ""
    val locale = language?.toLocale() ?: if (isArabic) Locale.forLanguageTag("ar") else Locale.ENGLISH
    return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))
}

fun formatRelativeMomentTime(millis: Long, isArabic: Boolean, language: AppLanguage? = null): String {
    val active = language ?: if (isArabic) AppLanguage.AR else AppLanguage.EN
    if (millis <= 0L) return when (active) {
        AppLanguage.AR_EG -> "دلوقتي"
        AppLanguage.AR -> "الآن"
        AppLanguage.EN -> "Now"
    }
    val diffSec = ((System.currentTimeMillis() - millis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> when (active) {
            AppLanguage.AR_EG -> "دلوقتي"
            AppLanguage.AR -> "الآن"
            AppLanguage.EN -> "Just now"
        }
        diffSec < 3600 -> {
            val m = diffSec / 60
            when (active) {
                AppLanguage.AR_EG -> "من $m د"
                AppLanguage.AR -> "منذ $m د"
                AppLanguage.EN -> "${m}m ago"
            }
        }
        diffSec < 86400 -> {
            val h = diffSec / 3600
            when (active) {
                AppLanguage.AR_EG -> "من $h س"
                AppLanguage.AR -> "منذ $h س"
                AppLanguage.EN -> "${h}h ago"
            }
        }
        diffSec < 604800 -> {
            val d = diffSec / 86400
            when (active) {
                AppLanguage.AR_EG -> "من $d ي"
                AppLanguage.AR -> "منذ $d ي"
                AppLanguage.EN -> "${d}d ago"
            }
        }
        else -> formatLocalizedDate(millis, isArabic, active)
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

sealed interface MomentaDeepLinkTarget {
    data class MomentTarget(val momentId: String) : MomentaDeepLinkTarget
    data class ConversationTarget(val conversationId: String) : MomentaDeepLinkTarget
}

fun extractDeepLinkTarget(
    scheme: String?,
    host: String?,
    pathSegments: List<String>?,
    expectedHost: String
): MomentaDeepLinkTarget? {
    if (scheme.isNullOrBlank() || host.isNullOrBlank()) return null
    val segments = pathSegments.orEmpty()
    val momentCandidate = extractMomentIdFromDeepLinkUri(scheme, host, pathSegments, expectedHost)
    if (momentCandidate != null) {
        return MomentaDeepLinkTarget.MomentTarget(momentCandidate)
    }
    val convCandidate = when {
        scheme.equals("momenta", ignoreCase = true) && host.equals("conversation", ignoreCase = true) ->
            segments.firstOrNull()
        scheme.equals("https", ignoreCase = true) &&
            host.equals(expectedHost, ignoreCase = true) &&
            segments.size >= 2 &&
            segments[0] == "conversation" ->
            segments[1]
        else -> null
    }?.trim()?.takeIf { SAFE_MOMENT_ID_REGEX.matches(it) }
    return convCandidate?.let { MomentaDeepLinkTarget.ConversationTarget(it) }
}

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

const val CANONICAL_APP_LINKS_BASE_URL = "https://momnta.vercel.app"

/**
 * Builds the canonical HTTPS Smart Link URL for sharing a Moment externally.
 * Always produces `https://momnta.vercel.app/moment/{id}` (or an explicit valid
 * non-Firebase HTTPS gateway origin), refusing insecure or Firebase-internal URLs.
 */
fun buildMomentShareUrl(
    momentId: String,
    baseUrl: String = CANONICAL_APP_LINKS_BASE_URL
): String {
    val trimmedBase = baseUrl.trim().trimEnd('/')
    val cleanBase = try {
        val parsed = java.net.URI(trimmedBase)
        val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
        val isForbiddenHost = host.contains("firebase") ||
            host.contains("firestore") ||
            host.endsWith(".appspot.com") ||
            host.endsWith(".web.app")
        if (parsed.scheme.equals("https", ignoreCase = true) && host.isNotBlank() && !isForbiddenHost) {
            "https://$host${if (parsed.port > 0) ":${parsed.port}" else ""}"
        } else {
            CANONICAL_APP_LINKS_BASE_URL
        }
    } catch (_: Exception) {
        CANONICAL_APP_LINKS_BASE_URL
    }
    val safeId = momentId.trim().takeIf { SAFE_MOMENT_ID_REGEX.matches(it) }.orEmpty()
    return if (safeId.isNotEmpty()) "$cleanBase/moment/$safeId" else cleanBase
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
        var copiedOk = false
        try {
            stream.use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            return null
                        }
                        output.write(buffer, 0, read)
                    }
                    if (total <= 0L) {
                        return null
                    }
                }
            }
            copiedOk = true
            android.net.Uri.fromFile(destFile)
        } finally {
            if (!copiedOk) destFile.delete()
        }
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Deduplicates items that have duplicate non-blank Firestore IDs while keeping blank-ID items
 * intact so callers can pair them with index-based fallback LazyColumn keys without crashing.
 */
fun <T> List<T>.distinctByNonBlankId(idOf: (T) -> String): List<T> {
    if (size <= 1) return this
    val seen = HashSet<String>(size)
    return filter { item ->
        val id = idOf(item)
        id.isBlank() || seen.add(id)
    }
}
