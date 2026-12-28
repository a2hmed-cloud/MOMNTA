package com.example.core.update

import android.content.Intent
import com.example.core.common.AppLanguage
import org.json.JSONObject
import java.net.URI
import java.util.Locale

data class UpdateManifest(
    val packageName: String,
    val versionCode: Int,
    val versionName: String,
    val minSupportedAndroidApi: Int,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val releaseNotes: String,
    val releaseNotesAr: String,
    val releaseNotesArEg: String,
    val publishedAt: String,
    val targetSdk: Int? = null
) {
    fun localizedReleaseNotes(language: AppLanguage): String = when (language) {
        AppLanguage.AR_EG -> releaseNotesArEg.ifBlank { releaseNotesAr.ifBlank { releaseNotes } }
        AppLanguage.AR -> releaseNotesAr.ifBlank { releaseNotes }
        AppLanguage.EN -> releaseNotes
    }
}

sealed interface ManifestParseResult {
    data class Valid(val manifest: UpdateManifest) : ManifestParseResult
    data class Invalid(val reason: String) : ManifestParseResult
}

object UpdateUrlValidator {
    private val HEX_64 = Regex("^[0-9a-f]{64}$")

    fun normalizeSha256(raw: String?): String =
        raw.orEmpty().trim().lowercase(Locale.ROOT).replace(":", "")

    fun isValidSha256(raw: String?): Boolean = HEX_64.matches(normalizeSha256(raw))

    fun parseAllowedHosts(csv: String): Set<String> =
        csv.split(',')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .toSet()

    fun isAllowedManifestUrl(rawUrl: String, allowedHosts: Set<String>): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host !in allowedHosts) return false
        val path = uri.path.orEmpty()
        return path.endsWith(".json", ignoreCase = true) && !path.contains("..")
    }

    fun isAllowedApkUrl(rawUrl: String, allowedHosts: Set<String>): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host !in allowedHosts) return false
        val path = uri.path.orEmpty()
        if (path.contains("..")) return false
        // If served directly from github.com, restrict strictly to GitHub Releases download paths.
        if (host == "github.com") {
            return path.contains("/releases/download/") && path.endsWith(".apk", ignoreCase = true)
        }
        return true
    }

    private fun parseHttpsUri(rawUrl: String): URI? {
        if (rawUrl.isBlank() || rawUrl.length > 2048) return null
        return try {
            val uri = URI(rawUrl.trim())
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.userInfo != null) return null
            if (uri.host.isNullOrBlank()) return null
            uri
        } catch (_: Exception) {
            null
        }
    }
}

object UpdateManifestParser {
    const val MAX_APK_SIZE_BYTES = 250L * 1024L * 1024L

    fun parse(
        jsonRaw: String,
        expectedPackageName: String,
        allowedApkHosts: Set<String>
    ): ManifestParseResult {
        if (jsonRaw.isBlank() || jsonRaw.length > 64 * 1024) {
            return ManifestParseResult.Invalid("Empty or oversized manifest.")
        }
        return try {
            val obj = JSONObject(jsonRaw)
            val pkg = obj.optString("packageName", "").trim()
            if (pkg != expectedPackageName) {
                return ManifestParseResult.Invalid("Manifest package mismatch: $pkg")
            }

            val rawVersionCode = obj.optLong("versionCode", -1L)
            if (rawVersionCode < 1L || rawVersionCode > Int.MAX_VALUE.toLong()) {
                return ManifestParseResult.Invalid("Invalid versionCode: $rawVersionCode")
            }

            val versionName = obj.optString("versionName", "").trim().take(64)
            if (versionName.isBlank()) {
                return ManifestParseResult.Invalid("Missing versionName.")
            }

            val minApi = obj.optInt("minSupportedAndroidApi", 24).coerceIn(21, 99)
            val apkUrl = obj.optString("apkUrl", "").trim()
            if (!UpdateUrlValidator.isAllowedApkUrl(apkUrl, allowedApkHosts)) {
                return ManifestParseResult.Invalid("APK URL is not HTTPS or not on an allowlisted host.")
            }

            val sha256 = UpdateUrlValidator.normalizeSha256(obj.optString("sha256", ""))
            if (!UpdateUrlValidator.isValidSha256(sha256)) {
                return ManifestParseResult.Invalid("Invalid SHA-256 digest format.")
            }

            val sizeBytes = obj.optLong("sizeBytes", 0L)
            if (sizeBytes <= 0L || sizeBytes > MAX_APK_SIZE_BYTES) {
                return ManifestParseResult.Invalid("Invalid APK sizeBytes: $sizeBytes")
            }

            val targetSdk = if (obj.has("targetSdk") && !obj.isNull("targetSdk")) {
                obj.optInt("targetSdk").takeIf { it in 21..99 }
            } else {
                null
            }

            ManifestParseResult.Valid(
                UpdateManifest(
                    packageName = pkg,
                    versionCode = rawVersionCode.toInt(),
                    versionName = versionName,
                    minSupportedAndroidApi = minApi,
                    apkUrl = apkUrl,
                    sha256 = sha256,
                    sizeBytes = sizeBytes,
                    releaseNotes = obj.optString("releaseNotes", "").trim().take(2000),
                    releaseNotesAr = obj.optString("releaseNotesAr", "").trim().take(2000),
                    releaseNotesArEg = obj.optString("releaseNotesArEg", "").trim().take(2000),
                    publishedAt = obj.optString("publishedAt", "").trim().take(64),
                    targetSdk = targetSdk
                )
            )
        } catch (e: Exception) {
            ManifestParseResult.Invalid("Malformed JSON manifest: ${e.message}")
        }
    }
}

object UpdatePolicy {
    const val AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours
    const val MAX_REDIRECT_HOPS = 5

    fun shouldRunAutoCheck(
        checkedThisSession: Boolean,
        lastCheckEpochMs: Long,
        nowEpochMs: Long,
        cooldownMs: Long = AUTO_CHECK_COOLDOWN_MS
    ): Boolean {
        if (checkedThisSession) return false
        if (lastCheckEpochMs <= 0L) return true
        val elapsed = nowEpochMs - lastCheckEpochMs
        return elapsed < 0L || elapsed >= cooldownMs
    }

    fun isNetworkAllowedForDownload(
        hasInternet: Boolean,
        isUnmeteredWifi: Boolean,
        allowMobileData: Boolean
    ): Boolean {
        if (!hasInternet) return false
        return isUnmeteredWifi || allowMobileData
    }

    /**
     * Conservative minimum targetSdk required of the INCOMING APK for Android's
     * USER_ACTION_NOT_REQUIRED silent-update path (OS always remains authoritative).
     */
    fun requiredIncomingTargetSdkForSilentUpdate(deviceApiLevel: Int): Int = when {
        deviceApiLevel >= 36 -> 34
        deviceApiLevel >= 35 -> 33
        deviceApiLevel >= 34 -> 31
        deviceApiLevel >= 33 -> 30
        deviceApiLevel >= 31 -> 29
        else -> Int.MAX_VALUE // Not supported below Android 12 (API 31)
    }

    fun isNewerVersion(manifestVersionCode: Int, currentVersionCode: Int): Boolean =
        manifestVersionCode > currentVersionCode
}

enum class SilentIneligibilityReason {
    ELIGIBLE,
    ANDROID_VERSION_TOO_OLD,
    MISSING_INSTALL_UNKNOWN_APPS,
    MISSING_SILENT_PERMISSION,
    TARGET_SDK_TOO_LOW,
    NOT_INSTALLER_OR_UPDATE_OWNER
}

data class SilentUpdateEligibility(
    val isEligible: Boolean,
    val androidApi: Int,
    val hasInstallPackagesPermission: Boolean,
    val hasSilentPermission: Boolean,
    val targetSdkMeetsOsThreshold: Boolean,
    val isSelfInstallerOrUpdateOwner: Boolean,
    val installerPackageName: String?,
    val updateOwnerPackageName: String?,
    val reason: SilentIneligibilityReason
)

enum class UpdateRejectReason {
    FILE_MISSING,
    SIZE_MISMATCH,
    CHECKSUM_MISMATCH,
    ARCHIVE_UNREADABLE,
    PACKAGE_MISMATCH,
    DOWNGRADE_NOT_ALLOWED,
    SIGNATURE_MISSING,
    SIGNATURE_MISMATCH,
    UNTRUSTED_CERTIFICATE,
    ANDROID_VERSION_UNSUPPORTED
}

sealed interface UpdateVerificationResult {
    data class Verified(
        val packageName: String,
        val versionCode: Int,
        val versionName: String,
        val targetSdk: Int,
        val fileSha256: String,
        val signingCertSha256: String
    ) : UpdateVerificationResult

    data class Rejected(
        val reason: UpdateRejectReason,
        val detail: String
    ) : UpdateVerificationResult
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val manifest: UpdateManifest) : UpdateStatus
    data class WaitingForWifi(val manifest: UpdateManifest) : UpdateStatus
    data class Downloading(
        val manifest: UpdateManifest,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus {
        val progressFraction: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class Verifying(val manifest: UpdateManifest) : UpdateStatus
    data class VerifiedReady(
        val manifest: UpdateManifest,
        val verification: UpdateVerificationResult.Verified,
        val silentEligibility: SilentUpdateEligibility
    ) : UpdateStatus
    data class Installing(
        val manifest: UpdateManifest,
        val silentRequested: Boolean
    ) : UpdateStatus
    data class NeedsUserConfirmation(
        val manifest: UpdateManifest,
        val confirmationIntent: Intent?,
        val explanation: String
    ) : UpdateStatus
    data class Installed(val versionName: String) : UpdateStatus
    data class Failed(
        val message: String,
        val retryable: Boolean = true,
        val rejectReason: UpdateRejectReason? = null
    ) : UpdateStatus
}

data class UpdateUiState(
    val currentVersionCode: Int,
    val currentVersionName: String,
    val allowMobileData: Boolean = false,
    val lastCheckEpochMs: Long = 0L,
    val availableManifest: UpdateManifest? = null,
    val canRequestPackageInstalls: Boolean = false,
    val silentEligibility: SilentUpdateEligibility? = null,
    val verification: UpdateVerificationResult? = null,
    val status: UpdateStatus = UpdateStatus.Idle,
    val promptDismissedForVersion: Int = 0
)
