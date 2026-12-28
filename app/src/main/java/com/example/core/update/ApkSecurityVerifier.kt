package com.example.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

data class ParsedApkMetadata(
    val packageName: String,
    val versionCode: Int,
    val versionName: String,
    val targetSdk: Int,
    val signingCertSha256List: List<String>
)

/**
 * Cryptographic and identity verifier executed BEFORE any APK is handed to Android PackageInstaller.
 * Never trusts manifest metadata alone — reads and hashes the downloaded APK bytes directly.
 */
object ApkSecurityVerifier {

    fun parseTrustedCertAllowlist(csv: String): Set<String> =
        csv.split(',')
            .map { UpdateUrlValidator.normalizeSha256(it) }
            .filter { UpdateUrlValidator.isValidSha256(it) }
            .toSet()

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun getInstalledSigningCertSha256(context: Context): List<String> {
        val pm = context.packageManager
        val pkgName = context.packageName
        val info = getPackageInfoWithSigning(pm, pkgName) ?: return emptyList()
        return extractSigningCertDigests(info)
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        manifest: UpdateManifest,
        currentPackageName: String,
        currentVersionCode: Int,
        deviceApiLevel: Int,
        trustedCertAllowlist: Set<String>
    ): UpdateVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.FILE_MISSING,
                "Downloaded APK file is missing or empty."
            )
        }

        if (deviceApiLevel < manifest.minSupportedAndroidApi) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.ANDROID_VERSION_UNSUPPORTED,
                "Update requires Android API ${manifest.minSupportedAndroidApi}+."
            )
        }

        val actualSize = apkFile.length()
        if (manifest.sizeBytes > 0L && actualSize != manifest.sizeBytes) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.SIZE_MISMATCH,
                "Expected ${manifest.sizeBytes} bytes, got $actualSize bytes."
            )
        }

        val actualSha256 = try {
            computeFileSha256(apkFile)
        } catch (e: Exception) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.CHECKSUM_MISMATCH,
                "Could not hash APK: ${e.message}"
            )
        }

        val expectedSha256 = UpdateUrlValidator.normalizeSha256(manifest.sha256)
        if (!UpdateUrlValidator.isValidSha256(expectedSha256) || !constantTimeEquals(actualSha256, expectedSha256)) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.CHECKSUM_MISMATCH,
                "APK SHA-256 checksum does not match expected manifest digest."
            )
        }

        val parsed = parseApkArchive(context.packageManager, apkFile)
            ?: return UpdateVerificationResult.Rejected(
                UpdateRejectReason.ARCHIVE_UNREADABLE,
                "APK archive could not be parsed by Android PackageManager."
            )

        val installedCerts = getInstalledSigningCertSha256(context)
        return verifyParsedApk(
            parsed = parsed,
            actualFileSha256 = actualSha256,
            expectedManifestSha256 = expectedSha256,
            expectedPackageName = currentPackageName,
            currentVersionCode = currentVersionCode,
            installedCertSha256List = installedCerts,
            trustedCertAllowlist = trustedCertAllowlist
        )
    }

    /**
     * Pure deterministic verification core (unit-testable without APK fixtures on JVM).
     * Requires the incoming APK's signing certificate to match BOTH:
     *  1. The running installed app's OS-verified certificate, AND
     *  2. The pinned trusted SHA-256 allowlist compiled into BuildConfig.
     */
    fun verifyParsedApk(
        parsed: ParsedApkMetadata,
        actualFileSha256: String,
        expectedManifestSha256: String,
        expectedPackageName: String,
        currentVersionCode: Int,
        installedCertSha256List: List<String>,
        trustedCertAllowlist: Set<String>
    ): UpdateVerificationResult {
        val normActual = UpdateUrlValidator.normalizeSha256(actualFileSha256)
        val normExpected = UpdateUrlValidator.normalizeSha256(expectedManifestSha256)
        if (!UpdateUrlValidator.isValidSha256(normExpected) || !constantTimeEquals(normActual, normExpected)) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.CHECKSUM_MISMATCH,
                "SHA-256 checksum mismatch."
            )
        }

        if (parsed.packageName != expectedPackageName) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.PACKAGE_MISMATCH,
                "Package mismatch: expected $expectedPackageName, got ${parsed.packageName}."
            )
        }

        if (parsed.versionCode <= currentVersionCode) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.DOWNGRADE_NOT_ALLOWED,
                "Refusing downgrade or same-version install (${parsed.versionCode} <= $currentVersionCode)."
            )
        }

        val apkCerts = parsed.signingCertSha256List
            .map { UpdateUrlValidator.normalizeSha256(it) }
            .filter { UpdateUrlValidator.isValidSha256(it) }
        if (apkCerts.isEmpty()) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.SIGNATURE_MISSING,
                "Incoming APK has no readable signing certificate."
            )
        }

        val installedNorm = installedCertSha256List
            .map { UpdateUrlValidator.normalizeSha256(it) }
            .filter { UpdateUrlValidator.isValidSha256(it) }
            .toSet()

        if (installedNorm.isEmpty() || apkCerts.none { it in installedNorm }) {
            return UpdateVerificationResult.Rejected(
                UpdateRejectReason.SIGNATURE_MISMATCH,
                "Incoming APK certificate does not match the installed app certificate."
            )
        }

        val pinnedNorm = trustedCertAllowlist
            .map { UpdateUrlValidator.normalizeSha256(it) }
            .filter { UpdateUrlValidator.isValidSha256(it) }
            .toSet()

        val matchedPinned = apkCerts.firstOrNull { it in pinnedNorm && it in installedNorm }
            ?: return UpdateVerificationResult.Rejected(
                UpdateRejectReason.UNTRUSTED_CERTIFICATE,
                "APK signing certificate is not in the pinned trusted certificate list."
            )

        return UpdateVerificationResult.Verified(
            packageName = parsed.packageName,
            versionCode = parsed.versionCode,
            versionName = parsed.versionName,
            targetSdk = parsed.targetSdk,
            fileSha256 = normActual,
            signingCertSha256 = matchedPinned
        )
    }

    private fun parseApkArchive(pm: PackageManager, apkFile: File): ParsedApkMetadata? {
        val info: PackageInfo = try {
            @Suppress("DEPRECATION")
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        } catch (_: Exception) {
            null
        } ?: return null

        val pkgName = info.packageName ?: return null
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
        val targetSdk = info.applicationInfo?.targetSdkVersion ?: 0
        val certs = extractSigningCertDigests(info)
        return ParsedApkMetadata(
            packageName = pkgName,
            versionCode = versionCode,
            versionName = info.versionName.orEmpty(),
            targetSdk = targetSdk,
            signingCertSha256List = certs
        )
    }

    private fun getPackageInfoWithSigning(pm: PackageManager, pkgName: String): PackageInfo? = try {
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkgName, flags)
        }
    } catch (_: Exception) {
        null
    }

    private fun extractSigningCertDigests(info: PackageInfo): List<String> {
        val signatures: Array<out Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptyList()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.orEmpty()
            } else {
                signingInfo.signingCertificateHistory.orEmpty()
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: emptyArray()
        }
        return signatures.map { sig ->
            sha256Hex(sig.toByteArray()).lowercase(Locale.ROOT)
        }.distinct()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
