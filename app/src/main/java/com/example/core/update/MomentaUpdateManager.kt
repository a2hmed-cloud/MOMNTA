package com.example.core.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.BuildConfig
import com.example.core.preferences.MomentaPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Battery-friendly orchestrator for MOMENTA's silent-capable automatic APK updater.
 *
 * Design guarantees:
 * - Zero periodic WorkManager polling, zero background services, zero wake locks.
 * - Checks at most once per app session when foregrounded, respecting a 6-hour persisted cooldown.
 * - Uses conditional ETag requests against GitHub Pages static `update.json` and caches the last valid response.
 * - Downloads automatically in the background (Wi-Fi / unmetered preferred by default; mobile data user toggle).
 * - Always executes mandatory SHA-256 + package + anti-downgrade + dual cert verification before install.
 * - Requests `USER_ACTION_NOT_REQUIRED` on Android 12+ when eligible; gracefully falls back to official Android confirmation.
 */
class MomentaUpdateManager(
    context: Context,
    private val preferences: MomentaPreferences
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val allowedManifestHosts = UpdateUrlValidator.parseAllowedHosts(BuildConfig.UPDATE_ALLOWED_MANIFEST_HOSTS)
    private val allowedApkHosts = UpdateUrlValidator.parseAllowedHosts(BuildConfig.UPDATE_ALLOWED_APK_HOSTS)
    private val trustedCertAllowlist = ApkSecurityVerifier.parseTrustedCertAllowlist(BuildConfig.TRUSTED_SIGNING_CERT_SHA256)

    private val downloader = ApkDownloader(appContext, allowedApkHosts)
    private val installer = SilentUpdateInstaller(appContext)

    @Volatile
    private var autoCheckedThisSession = false
    private var activeCheckJob: Job? = null
    private var activeDownloadJob: Job? = null

    private val _uiState = MutableStateFlow(
        UpdateUiState(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            canRequestPackageInstalls = installer.canRequestPackageInstalls(),
            silentEligibility = installer.evaluateEligibility(BuildConfig.TARGET_SDK_INT_COMPAT)
        )
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        // Hydrate cached preferences + last known manifest without touching network.
        scope.launch {
            val allowMobile = preferences.updateAllowMobileData.first()
            val lastCheck = preferences.updateLastCheckEpochMs.first()
            val dismissed = preferences.updateDismissedVersionCode.first()
            val cachedJson = preferences.updateCachedManifestJson.first()
            val parsedCached = cachedJson?.let {
                (UpdateManifestParser.parse(it, appContext.packageName, allowedApkHosts) as? ManifestParseResult.Valid)?.manifest
            }?.takeIf { UpdatePolicy.isNewerVersion(it.versionCode, BuildConfig.VERSION_CODE) }

            _uiState.update { state ->
                state.copy(
                    allowMobileData = allowMobile,
                    lastCheckEpochMs = lastCheck,
                    promptDismissedForVersion = dismissed,
                    availableManifest = parsedCached,
                    canRequestPackageInstalls = installer.canRequestPackageInstalls(),
                    silentEligibility = installer.evaluateEligibility(
                        parsedCached?.targetSdk ?: Build.VERSION.SDK_INT.coerceAtMost(BuildConfig.TARGET_SDK_INT_COMPAT)
                    ),
                    status = if (parsedCached != null) UpdateStatus.Available(parsedCached) else state.status
                )
            }
        }

        // Listen for PackageInstaller session callbacks.
        scope.launch {
            UpdateInstallEventBus.events.collect { event ->
                val manifest = _uiState.value.availableManifest
                when (event) {
                    is PackageInstallEvent.PendingUserAction -> {
                        if (manifest != null) {
                            _uiState.update {
                                it.copy(
                                    status = UpdateStatus.NeedsUserConfirmation(
                                        manifest = manifest,
                                        confirmationIntent = event.confirmationIntent,
                                        explanation = "Android requires your confirmation to finish installing this update."
                                    )
                                )
                            }
                        }
                    }
                    is PackageInstallEvent.Succeeded -> {
                        downloader.cleanupAll()
                        _uiState.update {
                            it.copy(status = UpdateStatus.Installed(event.versionName.ifBlank { manifest?.versionName.orEmpty() }))
                        }
                    }
                    is PackageInstallEvent.Failed -> {
                        _uiState.update {
                            it.copy(
                                status = UpdateStatus.Failed(
                                    message = event.message,
                                    retryable = true
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Called from MainActivity.onStart(). Strictly bounded by once-per-session flag and 6-hour cooldown.
     */
    fun onAppForegrounded() {
        refreshPermissionSnapshot()
        if (autoCheckedThisSession) return
        if (activeCheckJob?.isActive == true || activeDownloadJob?.isActive == true) return

        scope.launch {
            val lastCheck = preferences.updateLastCheckEpochMs.first()
            val now = System.currentTimeMillis()
            if (!UpdatePolicy.shouldRunAutoCheck(autoCheckedThisSession, lastCheck, now)) {
                return@launch
            }
            if (!hasInternetConnection()) return@launch
            autoCheckedThisSession = true
            performCheck(isManual = false)
        }
    }

    fun checkForUpdatesManually() {
        refreshPermissionSnapshot()
        if (activeCheckJob?.isActive == true) return
        activeCheckJob = scope.launch {
            performCheck(isManual = true)
        }
    }

    fun setAllowMobileData(allow: Boolean) {
        scope.launch {
            preferences.setUpdateAllowMobileData(allow)
            _uiState.update { it.copy(allowMobileData = allow) }
            val current = _uiState.value.status
            if (allow && current is UpdateStatus.WaitingForWifi) {
                downloadAndVerify(current.manifest, autoStartInstall = true)
            }
        }
    }

    fun startOrRetryDownload(autoStartInstall: Boolean = false) {
        val manifest = _uiState.value.availableManifest ?: return
        if (activeDownloadJob?.isActive == true) return
        activeDownloadJob = scope.launch {
            downloadAndVerify(manifest, autoStartInstall = autoStartInstall)
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        val manifest = _uiState.value.availableManifest
        _uiState.update {
            it.copy(
                status = if (manifest != null) UpdateStatus.Available(manifest) else UpdateStatus.Idle
            )
        }
    }

    fun dismissUpdatePrompt() {
        val manifest = _uiState.value.availableManifest ?: return
        scope.launch {
            preferences.setUpdateDismissedVersionCode(manifest.versionCode)
            _uiState.update { it.copy(promptDismissedForVersion = manifest.versionCode) }
        }
    }

    fun refreshPermissionSnapshot() {
        val manifest = _uiState.value.availableManifest
        val verifiedTargetSdk = (_uiState.value.verification as? UpdateVerificationResult.Verified)?.targetSdk
            ?: manifest?.targetSdk
            ?: BuildConfig.TARGET_SDK_INT_COMPAT
        _uiState.update {
            it.copy(
                canRequestPackageInstalls = installer.canRequestPackageInstalls(),
                silentEligibility = installer.evaluateEligibility(verifiedTargetSdk)
            )
        }
    }

    fun getManageUnknownSourcesIntent() = installer.buildManageUnknownSourcesIntent()

    fun installVerifiedUpdateNow() {
        val manifest = _uiState.value.availableManifest ?: return
        val verified = _uiState.value.verification as? UpdateVerificationResult.Verified ?: run {
            startOrRetryDownload(autoStartInstall = true)
            return
        }
        val apkFile = downloader.apkFileFor(manifest.versionCode)
        scope.launch {
            // Re-verify quickly before committing session in case file changed on disk.
            val recheck = ApkSecurityVerifier.verifyDownloadedApk(
                context = appContext,
                apkFile = apkFile,
                manifest = manifest,
                currentPackageName = appContext.packageName,
                currentVersionCode = BuildConfig.VERSION_CODE,
                deviceApiLevel = Build.VERSION.SDK_INT,
                trustedCertAllowlist = trustedCertAllowlist
            )
            if (recheck !is UpdateVerificationResult.Verified) {
                val rejected = recheck as UpdateVerificationResult.Rejected
                runCatching { apkFile.delete() }
                _uiState.update {
                    it.copy(
                        verification = rejected,
                        status = UpdateStatus.Failed(rejected.detail, retryable = true, rejectReason = rejected.reason)
                    )
                }
                return@launch
            }
            attemptInstallCommit(apkFile, manifest, recheck)
        }
    }

    private suspend fun performCheck(isManual: Boolean) {
        if (!hasInternetConnection()) {
            if (isManual) {
                _uiState.update { it.copy(status = UpdateStatus.Failed("No internet connection.", retryable = true)) }
            }
            return
        }

        val manifestUrl = BuildConfig.UPDATE_MANIFEST_URL
        if (!UpdateUrlValidator.isAllowedManifestUrl(manifestUrl, allowedManifestHosts)) {
            _uiState.update {
                it.copy(status = UpdateStatus.Failed("Update manifest URL is not trusted.", retryable = false))
            }
            return
        }

        _uiState.update { it.copy(status = UpdateStatus.Checking) }

        val now = System.currentTimeMillis()
        try {
            val cachedEtag = if (!isManual) preferences.getUpdateCachedEtag() else null
            val fetchResult = withContext(Dispatchers.IO) { fetchManifest(manifestUrl, cachedEtag) }

            val rawJson = when (fetchResult) {
                is ManifestFetchResult.NotModified -> {
                    preferences.setUpdateCheckResult(now, null, null)
                    _uiState.update { it.copy(lastCheckEpochMs = now) }
                    preferences.updateCachedManifestJson.first()
                }
                is ManifestFetchResult.Success -> {
                    preferences.setUpdateCheckResult(now, fetchResult.body, fetchResult.etag)
                    _uiState.update { it.copy(lastCheckEpochMs = now) }
                    fetchResult.body
                }
                is ManifestFetchResult.HttpError -> {
                    if (isManual) {
                        _uiState.update {
                            it.copy(
                                lastCheckEpochMs = now,
                                status = UpdateStatus.Failed("Update server returned HTTP ${fetchResult.code}.", retryable = true)
                            )
                        }
                    } else {
                        _uiState.update { it.copy(status = UpdateStatus.Idle) }
                    }
                    return
                }
            }

            if (rawJson.isNullOrBlank()) {
                _uiState.update { it.copy(status = UpdateStatus.UpToDate) }
                return
            }

            when (val parsed = UpdateManifestParser.parse(rawJson, appContext.packageName, allowedApkHosts)) {
                is ManifestParseResult.Invalid -> {
                    if (isManual) {
                        _uiState.update {
                            it.copy(status = UpdateStatus.Failed(parsed.reason, retryable = true))
                        }
                    } else {
                        _uiState.update { it.copy(status = UpdateStatus.Idle) }
                    }
                }
                is ManifestParseResult.Valid -> {
                    val manifest = parsed.manifest
                    if (!UpdatePolicy.isNewerVersion(manifest.versionCode, BuildConfig.VERSION_CODE)) {
                        downloader.cleanupAll()
                        _uiState.update {
                            it.copy(
                                availableManifest = null,
                                verification = null,
                                status = UpdateStatus.UpToDate
                            )
                        }
                        return
                    }

                    val eligibility = installer.evaluateEligibility(
                        manifest.targetSdk ?: BuildConfig.TARGET_SDK_INT_COMPAT
                    )
                    _uiState.update {
                        it.copy(
                            availableManifest = manifest,
                            silentEligibility = eligibility,
                            status = UpdateStatus.Available(manifest)
                        )
                    }

                    val allowMobile = preferences.updateAllowMobileData.first()
                    val canDownloadNow = UpdatePolicy.isNetworkAllowedForDownload(
                        hasInternet = hasInternetConnection(),
                        isUnmeteredWifi = isUnmeteredWifi(),
                        allowMobileData = allowMobile
                    )
                    if (canDownloadNow) {
                        activeDownloadJob?.cancel()
                        activeDownloadJob = scope.launch {
                            downloadAndVerify(manifest, autoStartInstall = !isManual && eligibility.isEligible)
                        }
                    } else {
                        _uiState.update { it.copy(status = UpdateStatus.WaitingForWifi(manifest)) }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isManual) {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.Failed(
                            e.localizedMessage ?: "Could not check for updates.",
                            retryable = true
                        )
                    )
                }
            } else {
                _uiState.update { it.copy(status = UpdateStatus.Idle) }
            }
        }
    }

    private suspend fun downloadAndVerify(manifest: UpdateManifest, autoStartInstall: Boolean) {
        _uiState.update {
            it.copy(status = UpdateStatus.Downloading(manifest, 0L, manifest.sizeBytes))
        }

        val downloadResult = downloader.downloadWithResume(manifest) { done, total ->
            _uiState.update {
                it.copy(status = UpdateStatus.Downloading(manifest, done, total))
            }
        }

        val outcome = downloadResult.getOrElse { err ->
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Failed(
                        err.localizedMessage ?: "Update download interrupted. Tap retry to resume.",
                        retryable = true
                    )
                )
            }
            return
        }

        _uiState.update { it.copy(status = UpdateStatus.Verifying(manifest)) }

        val verification = withContext(Dispatchers.IO) {
            ApkSecurityVerifier.verifyDownloadedApk(
                context = appContext,
                apkFile = outcome.file,
                manifest = manifest,
                currentPackageName = appContext.packageName,
                currentVersionCode = BuildConfig.VERSION_CODE,
                deviceApiLevel = Build.VERSION.SDK_INT,
                trustedCertAllowlist = trustedCertAllowlist
            )
        }

        when (verification) {
            is UpdateVerificationResult.Rejected -> {
                runCatching { outcome.file.delete() }
                _uiState.update {
                    it.copy(
                        verification = verification,
                        status = UpdateStatus.Failed(
                            message = verification.detail,
                            retryable = verification.reason == UpdateRejectReason.CHECKSUM_MISMATCH ||
                                verification.reason == UpdateRejectReason.SIZE_MISMATCH ||
                                verification.reason == UpdateRejectReason.FILE_MISSING,
                            rejectReason = verification.reason
                        )
                    )
                }
            }
            is UpdateVerificationResult.Verified -> {
                val eligibility = installer.evaluateEligibility(verification.targetSdk)
                _uiState.update {
                    it.copy(
                        verification = verification,
                        silentEligibility = eligibility,
                        canRequestPackageInstalls = eligibility.hasInstallPackagesPermission,
                        status = UpdateStatus.VerifiedReady(manifest, verification, eligibility)
                    )
                }
                // Only auto-commit installation silently when the OS reports eligibility.
                // Never interrupt the user's current activity with a surprise system prompt.
                if (autoStartInstall && eligibility.isEligible) {
                    attemptInstallCommit(outcome.file, manifest, verification)
                }
            }
        }
    }

    private suspend fun attemptInstallCommit(
        apkFile: File,
        manifest: UpdateManifest,
        verified: UpdateVerificationResult.Verified
    ) {
        val eligibility = installer.evaluateEligibility(verified.targetSdk)
        _uiState.update {
            it.copy(status = UpdateStatus.Installing(manifest, silentRequested = eligibility.isEligible))
        }
        when (val outcome = installer.installVerifiedApk(apkFile, manifest, verified)) {
            is InstallCommitOutcome.Submitted -> {
                // Keep Installing state until UpdateInstallResultReceiver emits Succeeded/PendingUserAction/Failed.
            }
            is InstallCommitOutcome.PermissionRequired -> {
                _uiState.update {
                    it.copy(
                        canRequestPackageInstalls = false,
                        status = UpdateStatus.NeedsUserConfirmation(
                            manifest = manifest,
                            confirmationIntent = null,
                            explanation = outcome.reason
                        )
                    )
                }
            }
            is InstallCommitOutcome.Failed -> {
                _uiState.update {
                    it.copy(status = UpdateStatus.Failed(outcome.message, retryable = true))
                }
            }
        }
    }

    private sealed interface ManifestFetchResult {
        data class Success(val body: String, val etag: String?) : ManifestFetchResult
        data object NotModified : ManifestFetchResult
        data class HttpError(val code: Int) : ManifestFetchResult
    }

    private fun fetchManifest(urlStr: String, etag: String?): ManifestFetchResult {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            if (!etag.isNullOrBlank()) {
                setRequestProperty("If-None-Match", etag)
            }
        }
        return try {
            when (val code = conn.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> ManifestFetchResult.NotModified
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val sb = StringBuilder()
                        val buf = CharArray(2048)
                        while (true) {
                            val read = reader.read(buf)
                            if (read <= 0) break
                            sb.append(buf, 0, read)
                            if (sb.length > 64 * 1024) throw SecurityException("Manifest too large.")
                        }
                        sb.toString()
                    }
                    ManifestFetchResult.Success(body, conn.getHeaderField("ETag"))
                }
                else -> ManifestFetchResult.HttpError(code)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun hasInternetConnection(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun isUnmeteredWifi(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
