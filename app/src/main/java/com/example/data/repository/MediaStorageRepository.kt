package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.UUID

/**
 * Structured error categories for MOMENTA Firebase Storage uploads.
 * Keeps failure diagnostics explicit without exposing tokens, download URLs, or PII.
 */
enum class StorageUploadFailureReason {
    UNAUTHENTICATED,
    INVALID_IMAGE,
    MISSING_BUCKET,
    MISSING_OBJECT,
    PERMISSION_DENIED,
    NETWORK_ERROR,
    UPLOAD_FAILED,
    DOWNLOAD_URL_FAILED
}

class StorageUploadException(
    val reason: StorageUploadFailureReason,
    val storageErrorCode: Int? = null,
    val httpStatusCode: Int? = null,
    userMessage: String,
    cause: Throwable? = null
) : IllegalStateException(userMessage, cause)

internal fun classifyStorageExceptionCode(errorCode: Int, stage: String): Pair<StorageUploadFailureReason, String> {
    return when (errorCode) {
        StorageException.ERROR_BUCKET_NOT_FOUND ->
            StorageUploadFailureReason.MISSING_BUCKET to
                "Firebase Storage bucket is not provisioned or misconfigured."
        StorageException.ERROR_PROJECT_NOT_FOUND ->
            StorageUploadFailureReason.MISSING_BUCKET to
                "Firebase project configuration could not locate the Storage bucket."
        StorageException.ERROR_NOT_AUTHENTICATED ->
            StorageUploadFailureReason.UNAUTHENTICATED to
                "Your session expired. Sign in again to upload media."
        StorageException.ERROR_NOT_AUTHORIZED ->
            StorageUploadFailureReason.PERMISSION_DENIED to
                "Upload blocked by Storage Security Rules. Verify you are signed in and uploading a supported image."
        StorageException.ERROR_OBJECT_NOT_FOUND ->
            if (stage == "download_url") {
                StorageUploadFailureReason.MISSING_OBJECT to
                    "Upload finished, but the stored object was not found when retrieving its URL. Please retry."
            } else {
                StorageUploadFailureReason.MISSING_OBJECT to
                    "Storage object could not be located. Verify bucket configuration and retry."
            }
        StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
            StorageUploadFailureReason.NETWORK_ERROR to
                "Upload timed out due to network issues. Check your connection and retry."
        StorageException.ERROR_QUOTA_EXCEEDED ->
            StorageUploadFailureReason.UPLOAD_FAILED to
                "Storage quota has been reached for this project."
        else ->
            if (stage == "download_url") {
                StorageUploadFailureReason.DOWNLOAD_URL_FAILED to
                    "Media uploaded, but retrieving the download URL failed. Please retry."
            } else {
                StorageUploadFailureReason.UPLOAD_FAILED to
                    "Media upload failed. Please try again."
            }
    }
}

/**
 * Real Firebase Storage media repository for MOMENTA.
 * Enforces client-side MIME allowlist, 10 MB file-size limit, owner-scoped object paths,
 * bucket sanity check, explicit error classification, orphaned-upload cleanup, and
 * non-PII diagnostic logging. Server-side enforcement mirrors storage.rules.
 */
class MediaStorageRepository(private val context: Context) {
    private val auth = Firebase.auth
    // Use the bucket configured by the exact google-services.json packaged into this APK.
    // CI injects that file from GOOGLE_SERVICES_JSON_BASE64; hard-coding a second bucket
    // here can silently send uploads to a different or unprovisioned bucket.
    private val storage by lazy {
        FirebaseStorage.getInstance()
    }

    companion object {
        private const val TAG = "MomentaMediaStorage"
        const val MAX_UPLOAD_BYTES = 10L * 1024L * 1024L
        private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }

    sealed interface UploadOutcome {
        data class Uploaded(
            val storagePath: String,
            val downloadUrl: String,
            val contentType: String = ""
        ) : UploadOutcome
    }

    private fun validateAndResolveImage(uri: Uri): Pair<String, String> {
        val resolver = context.contentResolver
        val mime = try {
            resolver.getType(uri)?.lowercase()
        } catch (e: SecurityException) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.PERMISSION_DENIED,
                userMessage = "Selected photo is no longer accessible. Please choose it again.",
                cause = e
            )
        } ?: throw StorageUploadException(
            reason = StorageUploadFailureReason.INVALID_IMAGE,
            userMessage = "Could not detect image type. Choose a JPG, PNG, or WebP file."
        )

        if (mime !in ALLOWED_MIME_TYPES) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Unsupported image format ($mime). Use JPG, PNG, or WebP."
            )
        }

        val size = queryFileSize(uri)
        if (size != null && size <= 0L) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Selected image appears to be empty."
            )
        }
        if (size != null && size > MAX_UPLOAD_BYTES) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Image exceeds the 10 MB limit."
            )
        }

        val ext = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        return mime to ext
    }

    private fun queryFileSize(uri: Uri): Long? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadMomentCover(
        localUri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadOutcome.Uploaded> {
        val uid = auth.currentUser?.uid ?: return Result.failure(
            StorageUploadException(
                reason = StorageUploadFailureReason.UNAUTHENTICATED,
                userMessage = "Sign in required to upload media."
            )
        )
        return try {
            val (mime, ext) = validateAndResolveImage(localUri)
            val objectPath = "users/$uid/covers/${UUID.randomUUID().toString().replace("-", "")}.$ext"
            uploadToPath(localUri, objectPath, mime, scopeLabel = "moment_cover", onProgress = onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadContributionImage(
        momentId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadOutcome.Uploaded> {
        val uid = auth.currentUser?.uid ?: return Result.failure(
            StorageUploadException(
                reason = StorageUploadFailureReason.UNAUTHENTICATED,
                userMessage = "Sign in required to upload media."
            )
        )
        return try {
            val (mime, ext) = validateAndResolveImage(localUri)
            val safeMomentId = momentId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(80)
            if (safeMomentId.isEmpty()) {
                throw StorageUploadException(
                    reason = StorageUploadFailureReason.INVALID_IMAGE,
                    userMessage = "Invalid Moment ID."
                )
            }
            val objectPath = "moments/$safeMomentId/media/${uid}_${UUID.randomUUID().toString().replace("-", "")}.$ext"
            uploadToPath(localUri, objectPath, mime, scopeLabel = "moment_media", onProgress = onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun uploadToPath(
        localUri: Uri,
        objectPath: String,
        mimeType: String,
        scopeLabel: String,
        onProgress: (Float) -> Unit
    ): Result<UploadOutcome.Uploaded> {
        val storageRef = try {
            val rootRef = storage.reference
            if (rootRef.bucket.isBlank()) {
                throw StorageUploadException(
                    reason = StorageUploadFailureReason.MISSING_BUCKET,
                    userMessage = "Firebase Storage bucket is not configured."
                )
            }
            rootRef.child(objectPath)
        } catch (e: StorageUploadException) {
            logDiagnostic(scopeLabel, "bucket_check", e.reason, null, null)
            return Result.failure(e)
        } catch (e: Exception) {
            val err = StorageUploadException(
                reason = StorageUploadFailureReason.MISSING_BUCKET,
                userMessage = "Unable to initialize Firebase Storage. Check app configuration.",
                cause = e
            )
            logDiagnostic(scopeLabel, "bucket_check", err.reason, null, null)
            return Result.failure(err)
        }

        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .setCustomMetadata("ownerUid", auth.currentUser?.uid.orEmpty())
            .build()

        var uploadCompleted = false
        return try {
            val task = storageRef.putFile(localUri, metadata)
            task.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0L) {
                    val fraction = snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                    onProgress(fraction.coerceIn(0f, 1f))
                }
            }
            task.await()
            uploadCompleted = true

            val url = try {
                storageRef.downloadUrl.await().toString()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Prevent orphaned objects when URL lookup fails after a successful upload
                runCatching { storageRef.delete().await() }
                throw wrapException(e, stage = "download_url")
            }

            onProgress(1f)
            Result.success(
                UploadOutcome.Uploaded(
                    storagePath = objectPath,
                    downloadUrl = url,
                    contentType = mimeType
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val stage = if (uploadCompleted) "download_url" else "put_file"
            val wrapped = e as? StorageUploadException ?: wrapException(e, stage = stage)
            logDiagnostic(
                scopeLabel = scopeLabel,
                stage = stage,
                reason = wrapped.reason,
                storageErrorCode = wrapped.storageErrorCode,
                httpStatusCode = wrapped.httpStatusCode
            )
            Result.failure(wrapped)
        }
    }

    private fun wrapException(e: Exception, stage: String): StorageUploadException {
        return when (e) {
            is StorageUploadException -> e
            is StorageException -> {
                val (reason, msg) = classifyStorageExceptionCode(e.errorCode, stage)
                StorageUploadException(
                    reason = reason,
                    storageErrorCode = e.errorCode,
                    httpStatusCode = e.httpResultCode,
                    userMessage = msg,
                    cause = e
                )
            }
            is SecurityException -> StorageUploadException(
                reason = StorageUploadFailureReason.PERMISSION_DENIED,
                userMessage = "Selected photo permission expired. Please choose the image again.",
                cause = e
            )
            is IOException -> StorageUploadException(
                reason = StorageUploadFailureReason.NETWORK_ERROR,
                userMessage = "Network or file read error during upload. Check connection and retry.",
                cause = e
            )
            else -> StorageUploadException(
                reason = if (stage == "download_url") {
                    StorageUploadFailureReason.DOWNLOAD_URL_FAILED
                } else {
                    StorageUploadFailureReason.UPLOAD_FAILED
                },
                userMessage = "Media upload unavailable. Verify Firebase Storage is enabled and retry.",
                cause = e
            )
        }
    }

    private fun logDiagnostic(
        scopeLabel: String,
        stage: String,
        reason: StorageUploadFailureReason,
        storageErrorCode: Int?,
        httpStatusCode: Int?
    ) {
        // Safe structured diagnostic log: never includes tokens, download URLs, URIs, or PII.
        Log.w(
            TAG,
            "Upload failure scope=$scopeLabel stage=$stage reason=$reason storageCode=${storageErrorCode ?: "none"} http=${httpStatusCode ?: "none"}"
        )
    }
}
