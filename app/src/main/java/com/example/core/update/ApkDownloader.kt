package com.example.core.update

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.coroutineContext

data class DownloadOutcome(
    val file: File,
    val reusedExisting: Boolean
)

/**
 * Battery-conscious, resumable HTTPS APK downloader storing strictly in app-specific storage
 * (`filesDir/updates/`). Validates every redirect hop against the allowlisted GitHub Releases hosts.
 * Uses no wake locks and no background polling services.
 */
class ApkDownloader(
    private val context: Context,
    private val allowedApkHosts: Set<String>
) {
    private val updatesDir: File
        get() = File(context.filesDir, "updates").apply { if (!exists()) mkdirs() }

    fun apkFileFor(versionCode: Int): File =
        File(updatesDir, "momenta-update-$versionCode.apk")

    fun partFileFor(versionCode: Int): File =
        File(updatesDir, "momenta-update-$versionCode.apk.part")

    fun cleanupAllExcept(keepVersionCode: Int? = null) {
        val dir = File(context.filesDir, "updates")
        if (!dir.exists()) return
        val keepFinal = keepVersionCode?.let { "momenta-update-$it.apk" }
        val keepPart = keepVersionCode?.let { "momenta-update-$it.apk.part" }
        dir.listFiles()?.forEach { file ->
            if (file.name != keepFinal && file.name != keepPart) {
                runCatching { file.delete() }
            }
        }
    }

    fun cleanupAll() = cleanupAllExcept(keepVersionCode = null)

    suspend fun downloadWithResume(
        manifest: UpdateManifest,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<DownloadOutcome> = withContext(Dispatchers.IO) {
        val finalFile = apkFileFor(manifest.versionCode)
        val partFile = partFileFor(manifest.versionCode)

        // Reuse an already-downloaded file if its SHA-256 already matches (avoids duplicate transfer).
        if (finalFile.exists() && finalFile.length() == manifest.sizeBytes) {
            val existingHash = runCatching { ApkSecurityVerifier.computeFileSha256(finalFile) }.getOrNull()
            if (existingHash != null && existingHash.equals(manifest.sha256, ignoreCase = true)) {
                onProgress(manifest.sizeBytes, manifest.sizeBytes)
                return@withContext Result.success(DownloadOutcome(finalFile, reusedExisting = true))
            } else {
                finalFile.delete()
            }
        }

        if (!UpdateUrlValidator.isAllowedApkUrl(manifest.apkUrl, allowedApkHosts)) {
            return@withContext Result.failure(SecurityException("Blocked untrusted APK download URL."))
        }

        // Remove stale files from older versions
        cleanupAllExcept(keepVersionCode = manifest.versionCode)

        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        if (existingBytes > manifest.sizeBytes) {
            partFile.delete()
            existingBytes = 0L
        }

        try {
            val conn = openValidatedConnection(
                startUrl = manifest.apkUrl,
                rangeStart = existingBytes
            )
            try {
                val code = conn.responseCode
                val append = when (code) {
                    HttpURLConnection.HTTP_PARTIAL -> existingBytes > 0L
                    HttpURLConnection.HTTP_OK -> {
                        existingBytes = 0L
                        false
                    }
                    416 -> {
                        // Range not satisfiable: reset partial file and retry from zero once.
                        partFile.delete()
                        return@withContext downloadFreshFromZero(manifest, partFile, finalFile, onProgress)
                    }
                    else -> {
                        return@withContext Result.failure(IllegalStateException("Download failed with HTTP $code."))
                    }
                }

                val reportedContentLength = conn.contentLengthLong
                val totalExpected = when {
                    append && reportedContentLength > 0L -> existingBytes + reportedContentLength
                    reportedContentLength > 0L -> reportedContentLength
                    else -> manifest.sizeBytes
                }
                if (totalExpected > UpdateManifestParser.MAX_APK_SIZE_BYTES) {
                    return@withContext Result.failure(SecurityException("APK exceeds maximum allowed size."))
                }

                streamToPartFile(
                    conn = conn,
                    partFile = partFile,
                    append = append,
                    startBytes = existingBytes,
                    totalExpected = totalExpected,
                    onProgress = onProgress
                )

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                Result.success(DownloadOutcome(finalFile, reusedExisting = false))
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            // Preserve .part file so the next attempt can resume safely.
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun downloadFreshFromZero(
        manifest: UpdateManifest,
        partFile: File,
        finalFile: File,
        onProgress: (Long, Long) -> Unit
    ): Result<DownloadOutcome> {
        val conn = openValidatedConnection(manifest.apkUrl, rangeStart = 0L)
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                return Result.failure(IllegalStateException("Download restart failed with HTTP ${conn.responseCode}."))
            }
            val totalExpected = if (conn.contentLengthLong > 0L) conn.contentLengthLong else manifest.sizeBytes
            if (totalExpected > UpdateManifestParser.MAX_APK_SIZE_BYTES) {
                return Result.failure(SecurityException("APK exceeds maximum allowed size."))
            }
            streamToPartFile(conn, partFile, append = false, startBytes = 0L, totalExpected = totalExpected, onProgress = onProgress)
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            return Result.success(DownloadOutcome(finalFile, reusedExisting = false))
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun streamToPartFile(
        conn: HttpURLConnection,
        partFile: File,
        append: Boolean,
        startBytes: Long,
        totalExpected: Long,
        onProgress: (Long, Long) -> Unit
    ) {
        var downloaded = startBytes
        var lastReported = 0L
        val buffer = ByteArray(16 * 1024)
        conn.inputStream.use { input ->
            FileOutputStream(partFile, append).use { output ->
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    downloaded += read
                    if (downloaded > UpdateManifestParser.MAX_APK_SIZE_BYTES) {
                        partFile.delete()
                        throw SecurityException("Download aborted: exceeded maximum APK size.")
                    }
                    output.write(buffer, 0, read)
                    if (downloaded - lastReported >= 64 * 1024L || downloaded == totalExpected) {
                        lastReported = downloaded
                        onProgress(downloaded, totalExpected)
                    }
                }
                output.fd.sync()
            }
        }
        onProgress(downloaded, totalExpected.coerceAtLeast(downloaded))
    }

    /**
     * Manually follows up to 5 HTTPS redirects so every hop is checked against the host allowlist.
     * Prevents redirect-based SSRF or untrusted APK host downgrades.
     */
    private fun openValidatedConnection(startUrl: String, rangeStart: Long): HttpURLConnection {
        var currentUrl = startUrl
        repeat(UpdatePolicy.MAX_REDIRECT_HOPS + 1) {
            if (!UpdateUrlValidator.isAllowedApkUrl(currentUrl, allowedApkHosts)) {
                throw SecurityException("Redirected to untrusted APK host.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream")
                if (rangeStart > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStart-")
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header.")
                }
                currentUrl = URI(currentUrl).resolve(location.trim()).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading APK.")
    }
}
