package com.example

import com.example.core.common.AppLanguage
import com.example.core.update.ApkDownloader
import com.example.core.update.ApkSecurityVerifier
import com.example.core.update.ManifestParseResult
import com.example.core.update.ParsedApkMetadata
import com.example.core.update.SilentIneligibilityReason
import com.example.core.update.SilentUpdateInstaller
import com.example.core.update.UpdateManifest
import com.example.core.update.UpdateManifestParser
import com.example.core.update.UpdatePolicy
import com.example.core.update.UpdateRejectReason
import com.example.core.update.UpdateUrlValidator
import com.example.core.update.UpdateVerificationResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MomentaUpdateSystemTest {

    private val pkg = "com.aistudio.momenta.lvngmt"
    private val manifestHosts = UpdateUrlValidator.parseAllowedHosts("a2hmed-cloud.github.io")
    private val apkHosts = UpdateUrlValidator.parseAllowedHosts(
        "github.com,objects.githubusercontent.com,release-assets.githubusercontent.com"
    )
    private val validSha = "a".repeat(64)
    private val certA = "fa5a0ca19b700f07b8fe887bea6d10d49f52a099854e00f0ad9e5c7b6c464bc8"
    private val certB = "05367ddeef5aeb757b3912534c4913e77f57767a4b0a52f42d01c0f99a2d8dfc"
    private val rogueCert = "f".repeat(64)

    private fun validManifestJson(
        packageName: String = pkg,
        versionCode: Long = 10L,
        versionName: String = "1.1.0",
        apkUrl: String = "https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1.0/MOMENTA-v1.1.0.apk",
        sha256: String = validSha,
        sizeBytes: Long = 12_345_678L,
        targetSdk: Int = 37
    ): String = """
        {
          "packageName": "$packageName",
          "versionCode": $versionCode,
          "versionName": "$versionName",
          "minSupportedAndroidApi": 24,
          "targetSdk": $targetSdk,
          "apkUrl": "$apkUrl",
          "sha256": "$sha256",
          "sizeBytes": $sizeBytes,
          "releaseNotes": "English notes",
          "releaseNotesAr": "ملاحظات عربية",
          "releaseNotesArEg": "الجديد بالمصري",
          "publishedAt": "2026-12-28T00:00:00Z"
        }
    """.trimIndent()

    @Test
    fun manifestUrlValidator_acceptsOnlyPinnedHttpsJson() {
        assertTrue(UpdateUrlValidator.isAllowedManifestUrl("https://a2hmed-cloud.github.io/MOMNTA/update.json", manifestHosts))
        assertFalse(UpdateUrlValidator.isAllowedManifestUrl("http://a2hmed-cloud.github.io/MOMNTA/update.json", manifestHosts))
        assertFalse(UpdateUrlValidator.isAllowedManifestUrl("https://evil.example.com/update.json", manifestHosts))
        assertFalse(UpdateUrlValidator.isAllowedManifestUrl("https://a2hmed-cloud.github.io/MOMNTA/update.txt", manifestHosts))
        assertFalse(UpdateUrlValidator.isAllowedManifestUrl("https://a2hmed-cloud.github.io/../update.json", manifestHosts))
        assertFalse(UpdateUrlValidator.isAllowedManifestUrl("https://user@a2hmed-cloud.github.io/MOMNTA/update.json", manifestHosts))
    }

    @Test
    fun apkUrlValidator_enforcesHttpsAllowlistAndGitHubReleasePath() {
        assertTrue(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1/MOMENTA.apk",
                apkHosts
            )
        )
        assertTrue(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345",
                apkHosts
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "http://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1/MOMENTA.apk",
                apkHosts
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://github.com/a2hmed-cloud/MOMNTA/raw/main/MOMENTA.apk",
                apkHosts
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://evil.example.com/releases/download/v1.1/MOMENTA.apk",
                apkHosts
            )
        )
        assertFalse(
            UpdateUrlValidator.isAllowedApkUrl(
                "https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1/../MOMENTA.apk",
                apkHosts
            )
        )
    }

    @Test
    fun manifestParser_validatesSchemaAndRejectsUnsafeInputs() {
        val valid = UpdateManifestParser.parse(validManifestJson(), pkg, apkHosts)
        assertTrue(valid is ManifestParseResult.Valid)
        val manifest = (valid as ManifestParseResult.Valid).manifest
        assertEquals(pkg, manifest.packageName)
        assertEquals(10, manifest.versionCode)
        assertEquals("English notes", manifest.localizedReleaseNotes(AppLanguage.EN))
        assertEquals("ملاحظات عربية", manifest.localizedReleaseNotes(AppLanguage.AR))
        assertEquals("الجديد بالمصري", manifest.localizedReleaseNotes(AppLanguage.AR_EG))

        assertTrue(UpdateManifestParser.parse(validManifestJson(packageName = "com.evil.app"), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(versionCode = 0L), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(versionCode = Int.MAX_VALUE.toLong() + 1L), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(sha256 = "not-a-hash"), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(sizeBytes = 0L), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(sizeBytes = UpdateManifestParser.MAX_APK_SIZE_BYTES + 1L), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(validManifestJson(apkUrl = "https://evil.example.com/app.apk"), pkg, apkHosts) is ManifestParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse("{bad json", pkg, apkHosts) is ManifestParseResult.Invalid)
    }

    @Test
    fun updatePolicy_enforcesCooldownSessionDedupAndNetworkRules() {
        val t0 = 1_000_000_000L
        assertTrue(UpdatePolicy.shouldRunAutoCheck(checkedThisSession = false, lastCheckEpochMs = 0L, nowEpochMs = t0))
        assertFalse(UpdatePolicy.shouldRunAutoCheck(checkedThisSession = true, lastCheckEpochMs = 0L, nowEpochMs = t0))
        assertFalse(
            UpdatePolicy.shouldRunAutoCheck(
                checkedThisSession = false,
                lastCheckEpochMs = t0,
                nowEpochMs = t0 + UpdatePolicy.AUTO_CHECK_COOLDOWN_MS - 1_000L
            )
        )
        assertTrue(
            UpdatePolicy.shouldRunAutoCheck(
                checkedThisSession = false,
                lastCheckEpochMs = t0,
                nowEpochMs = t0 + UpdatePolicy.AUTO_CHECK_COOLDOWN_MS
            )
        )
        // Clock skew backwards allows safe re-evaluation
        assertTrue(UpdatePolicy.shouldRunAutoCheck(checkedThisSession = false, lastCheckEpochMs = t0 + 10_000L, nowEpochMs = t0))

        // Network policy: Wi-Fi default; mobile data toggle overrides metered restriction
        assertFalse(UpdatePolicy.isNetworkAllowedForDownload(hasInternet = false, isUnmeteredWifi = true, allowMobileData = true))
        assertTrue(UpdatePolicy.isNetworkAllowedForDownload(hasInternet = true, isUnmeteredWifi = true, allowMobileData = false))
        assertFalse(UpdatePolicy.isNetworkAllowedForDownload(hasInternet = true, isUnmeteredWifi = false, allowMobileData = false))
        assertTrue(UpdatePolicy.isNetworkAllowedForDownload(hasInternet = true, isUnmeteredWifi = false, allowMobileData = true))
    }

    @Test
    fun securityVerifier_acceptsValidAndRejectsEveryTamperedCondition() {
        val baseParsed = ParsedApkMetadata(
            packageName = pkg,
            versionCode = 12,
            versionName = "1.2",
            targetSdk = 37,
            signingCertSha256List = listOf(certA)
        )
        val allowlist = setOf(certA, certB)

        val ok = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed,
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertTrue(ok is UpdateVerificationResult.Verified)

        val pkgMismatch = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(packageName = "com.attacker.momenta"),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.PACKAGE_MISMATCH, (pkgMismatch as UpdateVerificationResult.Rejected).reason)

        val sameVersion = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(versionCode = 10),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.DOWNGRADE_NOT_ALLOWED, (sameVersion as UpdateVerificationResult.Rejected).reason)

        val downgrade = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(versionCode = 9),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.DOWNGRADE_NOT_ALLOWED, (downgrade as UpdateVerificationResult.Rejected).reason)

        val badChecksum = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed,
            actualFileSha256 = "b".repeat(64),
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.CHECKSUM_MISMATCH, (badChecksum as UpdateVerificationResult.Rejected).reason)

        val missingSig = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(signingCertSha256List = emptyList()),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.SIGNATURE_MISSING, (missingSig as UpdateVerificationResult.Rejected).reason)

        // Cross-key rejection: even if certB is in allowlist, reject if installed app uses certA!
        val crossKeyMismatch = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(signingCertSha256List = listOf(certB)),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(certA),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.SIGNATURE_MISMATCH, (crossKeyMismatch as UpdateVerificationResult.Rejected).reason)

        // Untrusted cert rejection: matches running app cert but NOT pinned BuildConfig allowlist
        val untrusted = ApkSecurityVerifier.verifyParsedApk(
            parsed = baseParsed.copy(signingCertSha256List = listOf(rogueCert)),
            actualFileSha256 = validSha,
            expectedManifestSha256 = validSha,
            expectedPackageName = pkg,
            currentVersionCode = 10,
            installedCertSha256List = listOf(rogueCert),
            trustedCertAllowlist = allowlist
        )
        assertEquals(UpdateRejectReason.UNTRUSTED_CERTIFICATE, (untrusted as UpdateVerificationResult.Rejected).reason)
    }

    @Test
    fun silentEligibility_matrixCoversAllOsVersionAndInstallerRules() {
        val oldApi = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 29,
            hasInstallPackagesPermission = true,
            hasSilentPermission = true,
            incomingTargetSdk = 37,
            installerPackageName = pkg,
            updateOwnerPackageName = pkg,
            isInstallerOrOwnerMatch = true
        )
        assertFalse(oldApi.isEligible)
        assertEquals(SilentIneligibilityReason.ANDROID_VERSION_TOO_OLD, oldApi.reason)

        val noUnknownApps = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 34,
            hasInstallPackagesPermission = false,
            hasSilentPermission = true,
            incomingTargetSdk = 37,
            installerPackageName = pkg,
            updateOwnerPackageName = pkg,
            isInstallerOrOwnerMatch = true
        )
        assertFalse(noUnknownApps.isEligible)
        assertEquals(SilentIneligibilityReason.MISSING_INSTALL_UNKNOWN_APPS, noUnknownApps.reason)

        val noSilentPerm = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 34,
            hasInstallPackagesPermission = true,
            hasSilentPermission = false,
            incomingTargetSdk = 37,
            installerPackageName = pkg,
            updateOwnerPackageName = pkg,
            isInstallerOrOwnerMatch = true
        )
        assertFalse(noSilentPerm.isEligible)
        assertEquals(SilentIneligibilityReason.MISSING_SILENT_PERMISSION, noSilentPerm.reason)

        // Threshold matrix across API 31/33/34/35/36
        assertEquals(29, UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(31))
        assertEquals(30, UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(33))
        assertEquals(31, UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(34))
        assertEquals(33, UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(35))
        assertEquals(34, UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(36))

        val lowTargetSdk = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 35,
            hasInstallPackagesPermission = true,
            hasSilentPermission = true,
            incomingTargetSdk = 32,
            installerPackageName = pkg,
            updateOwnerPackageName = pkg,
            isInstallerOrOwnerMatch = true
        )
        assertFalse(lowTargetSdk.isEligible)
        assertEquals(SilentIneligibilityReason.TARGET_SDK_TOO_LOW, lowTargetSdk.reason)

        val browserInstalled = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 34,
            hasInstallPackagesPermission = true,
            hasSilentPermission = true,
            incomingTargetSdk = 34,
            installerPackageName = "com.android.chrome",
            updateOwnerPackageName = null,
            isInstallerOrOwnerMatch = false
        )
        assertFalse(browserInstalled.isEligible)
        assertEquals(SilentIneligibilityReason.NOT_INSTALLER_OR_UPDATE_OWNER, browserInstalled.reason)

        val eligible = SilentUpdateInstaller.evaluateEligibilityPure(
            androidApi = 34,
            hasInstallPackagesPermission = true,
            hasSilentPermission = true,
            incomingTargetSdk = 34,
            installerPackageName = pkg,
            updateOwnerPackageName = pkg,
            isInstallerOrOwnerMatch = true
        )
        assertTrue(eligible.isEligible)
        assertEquals(SilentIneligibilityReason.ELIGIBLE, eligible.reason)
    }

    @Test
    fun apkDownloader_reusesVerifiedFileCleansStaleVersionsAndBlocksUntrustedUrl() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val downloader = ApkDownloader(context, apkHosts)

        val stale = downloader.apkFileFor(5)
        stale.parentFile?.mkdirs()
        stale.writeText("old-apk")
        val keep = downloader.apkFileFor(10)
        val payload = "verified-apk-bytes".toByteArray()
        keep.writeBytes(payload)
        val payloadHash = ApkSecurityVerifier.sha256Hex(payload)

        downloader.cleanupAllExcept(keepVersionCode = 10)
        assertFalse(stale.exists())
        assertTrue(keep.exists())

        // Reuses matching file without touching the network
        val manifest = UpdateManifest(
            packageName = pkg,
            versionCode = 10,
            versionName = "1.1",
            minSupportedAndroidApi = 24,
            apkUrl = "https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1/MOMENTA.apk",
            sha256 = payloadHash,
            sizeBytes = payload.size.toLong(),
            releaseNotes = "ok",
            releaseNotesAr = "ok",
            releaseNotesArEg = "ok",
            publishedAt = "2026-12-28T00:00:00Z",
            targetSdk = 37
        )
        val reused = downloader.downloadWithResume(manifest) { _, _ -> }
        assertTrue(reused.isSuccess)
        assertTrue(reused.getOrThrow().reusedExisting)
        assertEquals(payloadHash, ApkSecurityVerifier.computeFileSha256(keep))

        // Rejects untrusted download URL before attempting any connection
        val evilManifest = manifest.copy(
            versionCode = 11,
            apkUrl = "https://evil.example.com/MOMENTA.apk"
        )
        val blocked = downloader.downloadWithResume(evilManifest) { _, _ -> }
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull() is SecurityException)

        // Ensure cleanupAll removes everything in updates dir
        downloader.cleanupAll()
        val dir = File(context.filesDir, "updates")
        assertTrue((dir.listFiles()?.isEmpty() ?: true))
    }
}
