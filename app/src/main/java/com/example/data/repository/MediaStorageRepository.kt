package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Real Firebase Storage media repository for MOMENTA.
 * Enforces client-side MIME allowlist, 10 MB file-size limit, owner-scoped object paths,
 * and upload progress reporting. Server-side enforcement mirrors storage.rules.
 *
 * NOTE: Requires Firebase Storage bucket provisioning & rules deployment in Firebase Console
 * before live uploads succeed. Errors are surfaced gracefully without faking success.
 */
class MediaStorageRepository(private val context: Context) {
    private val auth = Firebase.auth

    companion object {
        const val MAX_UPLOAD_BYTES = 10L * 1024L * 1024L
        private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }

    sealed interface UploadOutcome {
        data class Uploaded(val storagePath: String, val downloadUrl: String) : UploadOutcome
    }

    private fun validateAndResolveImage(uri: Uri): Pair<String, String> {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase()
            ?: throw IllegalArgumentException("Could not detect image type. Choose a JPG, PNG, or WebP file.")
        require(mime in ALLOWED_MIME_TYPES) {
            "Unsupported image format ($mime). Use JPG, PNG, or WebP."
        }
        val size = queryFileSize(uri)
        if (size != null && size > MAX_UPLOAD_BYTES) {
            throw IllegalArgumentException("Image exceeds the 10 MB limit.")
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
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required to upload media."))
        return try {
            val (mime, ext) = validateAndResolveImage(localUri)
            val objectPath = "users/$uid/covers/${UUID.randomUUID().toString().replace("-", "")}.$ext"
            uploadToPath(localUri, objectPath, mime, onProgress)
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
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required to upload media."))
        return try {
            val (mime, ext) = validateAndResolveImage(localUri)
            val safeMomentId = momentId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(80)
            require(safeMomentId.isNotEmpty()) { "Invalid Moment ID." }
            val objectPath = "moments/$safeMomentId/media/${uid}_${UUID.randomUUID().toString().replace("-", "")}.$ext"
            uploadToPath(localUri, objectPath, mime, onProgress)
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
        onProgress: (Float) -> Unit
    ): Result<UploadOutcome.Uploaded> {
        return try {
            val ref = Firebase.storage.reference.child(objectPath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .setCustomMetadata("ownerUid", auth.currentUser?.uid.orEmpty())
                .build()

            val task = ref.putFile(localUri, metadata)
            task.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0L) {
                    val fraction = snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                    onProgress(fraction.coerceIn(0f, 1f))
                }
            }
            task.await()
            val url = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(UploadOutcome.Uploaded(storagePath = objectPath, downloadUrl = url))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage
                        ?: "Media upload unavailable. Verify Firebase Storage is enabled in Firebase Console.",
                    e
                )
            )
        }
    }
}
