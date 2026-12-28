package com.example.core.update

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

sealed interface InstallCommitOutcome {
    data class Submitted(val sessionId: Int, val silentRequested: Boolean) : InstallCommitOutcome
    data class PermissionRequired(val reason: String) : InstallCommitOutcome
    data class Failed(val message: String) : InstallCommitOutcome
}

/**
 * Native Android PackageInstaller self-update engine.
 *
 * Uses `PackageInstaller.SessionParams.setRequireUserAction(USER_ACTION_NOT_REQUIRED)` on API 31+
 * ONLY when all OS eligibility prerequisites are met:
 *  - `REQUEST_INSTALL_PACKAGES` granted by user via system settings.
 *  - `UPDATE_PACKAGES_WITHOUT_USER_ACTION` declared/granted.
 *  - Incoming APK `targetSdk` meets the device OS threshold (API 31->29, 33->30, 34->31, 35->33, 36->34).
 *  - MOMENTA is updating itself or holds installer-of-record / update-owner identity.
 *
 * Never bypasses Android security, never uses root, privileged exploits, or device-owner APIs.
 * If the OS still responds with `STATUS_PENDING_USER_ACTION`, the official confirmation Intent is
 * surfaced gracefully through the MOMENTA update UI.
 */
class SilentUpdateInstaller(private val context: Context) {

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }

    fun buildManageUnknownSourcesIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun evaluateEligibility(incomingTargetSdk: Int): SilentUpdateEligibility {
        val pm = context.packageManager
        val pkgName = context.packageName
        val api = Build.VERSION.SDK_INT
        val hasInstallUnknown = canRequestPackageInstalls()
        val hasSilentPerm = if (api >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            false
        }

        val (installerPkg, updateOwnerPkg) = readInstallSource(pm, pkgName)
        // Android allows self-update without prompt when installer-of-record or update owner matches
        // OR when the app is updating itself on devices that permit self-update under API 31+ policy.
        val isInstallerMatch = installerPkg == pkgName || updateOwnerPkg == pkgName

        return evaluateEligibilityPure(
            androidApi = api,
            hasInstallPackagesPermission = hasInstallUnknown,
            hasSilentPermission = hasSilentPerm,
            incomingTargetSdk = incomingTargetSdk,
            installerPackageName = installerPkg,
            updateOwnerPackageName = updateOwnerPkg,
            isInstallerOrOwnerMatch = isInstallerMatch
        )
    }

    suspend fun installVerifiedApk(
        apkFile: File,
        manifest: UpdateManifest,
        verified: UpdateVerificationResult.Verified
    ): InstallCommitOutcome = withContext(Dispatchers.IO) {
        if (!canRequestPackageInstalls()) {
            return@withContext InstallCommitOutcome.PermissionRequired(
                "Allow installing unknown apps for MOMENTA to apply updates."
            )
        }
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return@withContext InstallCommitOutcome.Failed("Verified APK file is missing.")
        }

        val eligibility = evaluateEligibility(verified.targetSdk)
        val packageInstaller = context.packageManager.packageInstaller
        var sessionId = -1
        try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(verified.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setInstallReason(PackageManager.INSTALL_REASON_USER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val mode = if (eligibility.isEligible) {
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                    } else {
                        PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                    }
                    setRequireUserAction(mode)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setRequestUpdateOwnership(true)
                }
            }

            sessionId = packageInstaller.createSession(params)
            packageInstaller.openSession(sessionId).use { session ->
                session.openWrite("momenta_update_${verified.versionCode}.apk", 0, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                    session.fsync(out)
                }

                val callbackIntent = Intent(context, UpdateInstallResultReceiver::class.java).apply {
                    action = UpdateInstallResultReceiver.ACTION_INSTALL_RESULT
                    putExtra(UpdateInstallResultReceiver.EXTRA_VERSION_NAME, manifest.versionName)
                    putExtra(UpdateInstallResultReceiver.EXTRA_VERSION_CODE, manifest.versionCode)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Android PackageInstaller requires FLAG_MUTABLE so the OS can fill EXTRA_STATUS & EXTRA_INTENT.
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
            }
            InstallCommitOutcome.Submitted(sessionId = sessionId, silentRequested = eligibility.isEligible)
        } catch (e: SecurityException) {
            if (sessionId >= 0) runCatching { packageInstaller.abandonSession(sessionId) }
            InstallCommitOutcome.PermissionRequired(e.localizedMessage ?: "Install permission required.")
        } catch (e: Exception) {
            if (sessionId >= 0) runCatching { packageInstaller.abandonSession(sessionId) }
            InstallCommitOutcome.Failed(e.localizedMessage ?: "Could not start package installation.")
        }
    }

    private fun readInstallSource(pm: PackageManager, pkgName: String): Pair<String?, String?> = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val info = pm.getInstallSourceInfo(pkgName)
            val installer = info.installingPackageName
            val owner = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                info.updateOwnerPackageName
            } else {
                null
            }
            installer to owner
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(pkgName) to null
        }
    } catch (_: Exception) {
        null to null
    }

    companion object {
        /**
         * Pure eligibility evaluator shared by runtime and JVM unit tests.
         * Honestly reports why silent self-update is unavailable on devices/installs that don't qualify.
         */
        fun evaluateEligibilityPure(
            androidApi: Int,
            hasInstallPackagesPermission: Boolean,
            hasSilentPermission: Boolean,
            incomingTargetSdk: Int,
            installerPackageName: String?,
            updateOwnerPackageName: String?,
            isInstallerOrOwnerMatch: Boolean
        ): SilentUpdateEligibility {
            val minTargetSdk = UpdatePolicy.requiredIncomingTargetSdkForSilentUpdate(androidApi)
            val targetSdkOk = incomingTargetSdk >= minTargetSdk

            val reason = when {
                androidApi < Build.VERSION_CODES.S -> SilentIneligibilityReason.ANDROID_VERSION_TOO_OLD
                !hasInstallPackagesPermission -> SilentIneligibilityReason.MISSING_INSTALL_UNKNOWN_APPS
                !hasSilentPermission -> SilentIneligibilityReason.MISSING_SILENT_PERMISSION
                !targetSdkOk -> SilentIneligibilityReason.TARGET_SDK_TOO_LOW
                !isInstallerOrOwnerMatch -> SilentIneligibilityReason.NOT_INSTALLER_OR_UPDATE_OWNER
                else -> SilentIneligibilityReason.ELIGIBLE
            }

            return SilentUpdateEligibility(
                isEligible = reason == SilentIneligibilityReason.ELIGIBLE,
                androidApi = androidApi,
                hasInstallPackagesPermission = hasInstallPackagesPermission,
                hasSilentPermission = hasSilentPermission,
                targetSdkMeetsOsThreshold = targetSdkOk,
                isSelfInstallerOrUpdateOwner = isInstallerOrOwnerMatch,
                installerPackageName = installerPackageName,
                updateOwnerPackageName = updateOwnerPackageName,
                reason = reason
            )
        }
    }
}
