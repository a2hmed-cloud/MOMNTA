package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Structured error categories for MOMENTA media uploads.
 * Keeps failure diagnostics explicit without exposing tokens, raw data, or PII.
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

data class FirestoreMediaRef(val momentId: String, val mediaId: String)

private val SAFE_MEDIA_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")

const val FS_MEDIA_SCHEME = "fs-media://"

fun buildFirestoreMediaUri(momentId: String, mediaId: String): String =
    "$FS_MEDIA_SCHEME$momentId/$mediaId"

fun parseFirestoreMediaUri(raw: String?): FirestoreMediaRef? {
    if (raw.isNullOrBlank() || !raw.startsWith(FS_MEDIA_SCHEME)) return null
    val remainder = raw.removePrefix(FS_MEDIA_SCHEME)
    val parts = remainder.split("/")
    if (parts.size != 2) return null
    val momentId = parts[0].trim()
    val mediaId = parts[1].trim()
    if (!SAFE_MEDIA_ID_REGEX.matches(momentId) || !SAFE_MEDIA_ID_REGEX.matches(mediaId)) {
        return null
    }
    return FirestoreMediaRef(momentId = momentId, mediaId = mediaId)
}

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
                "Upload blocked by Security Rules. Verify you are signed in and have permission."
        StorageException.ERROR_OBJECT_NOT_FOUND ->
            if (stage == "download_url") {
                StorageUploadFailureReason.MISSING_OBJECT to
                    "Upload finished, but the stored object was not found when retrieving its URL. Please retry."
            } else {
                StorageUploadFailureReason.MISSING_OBJECT to
                    "Storage object could not be located. Verify configuration and retry."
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
 * Spark-Free (No Blaze / No Credit Card Required) Firestore-backed Media Repository.
 *
 * Compresses selected images client-side (EXIF-aware, resized, iterative JPEG <= 420 KB)
 * and stores them in dedicated subcollection documents `/moments/{momentId}/media/{mediaId}`
 * so main `/moments/{id}` documents stay lightweight for Pulse scrolling.
 *
 * Read & write privacy is enforced directly by MOMENTA's deployed `firestore.rules`
 * (`canViewMomentData` / `canContributeToMoment` / bidirectional blocks), requiring zero
 * Cloud Functions or Firebase Storage Blaze billing.
 *
 * Backwards-compatible: callers can still swap in a Firebase Storage/CDN backend later
 * without changing any Compose UI screens.
 */
class MediaStorageRepository(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val fetchLock = Mutex()

    companion object {
        private const val TAG = "MomentaMediaStore"
        private const val MAX_CACHE_BYTES = 24 * 1024 * 1024 // 24 MB decoded bitmap cache
        private const val MAX_RAW_UPLOAD_BYTES = 420 * 1024 // ~560 KB base64 -> safe under 1 MiB doc cap
        private const val PRIMARY_MAX_DIMENSION = 1024
        private const val FALLBACK_MAX_DIMENSION = 720
        private val ALLOWED_SOURCE_MIMES = buildSet {
            add("image/jpeg")
            add("image/png")
            add("image/webp")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                add("image/heic")
                add("image/heif")
            }
        }
        private val QUALITY_STEPS = intArrayOf(80, 70, 60, 50, 42, 35)
    }

    sealed interface UploadOutcome {
        data class Uploaded(
            val storagePath: String,
            val downloadUrl: String,
            val contentType: String = "image/jpeg"
        ) : UploadOutcome
    }

    private data class CompressedImage(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
        val contentType: String = "image/jpeg"
    )

    suspend fun uploadMomentCover(
        momentId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadOutcome.Uploaded> = uploadToFirestoreMedia(
        momentId = momentId,
        scope = "COVER",
        localUri = localUri,
        onProgress = onProgress
    )

    suspend fun uploadContributionImage(
        momentId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadOutcome.Uploaded> = uploadToFirestoreMedia(
        momentId = momentId,
        scope = "CONTRIBUTION",
        localUri = localUri,
        onProgress = onProgress
    )

    private suspend fun uploadToFirestoreMedia(
        momentId: String,
        scope: String,
        localUri: Uri,
        onProgress: (Float) -> Unit
    ): Result<UploadOutcome.Uploaded> {
        val uid = auth.currentUser?.uid ?: return Result.failure(
            StorageUploadException(
                reason = StorageUploadFailureReason.UNAUTHENTICATED,
                userMessage = "Sign in required to upload media."
            )
        )
        val safeMomentId = momentId.trim()
        if (!SAFE_MEDIA_ID_REGEX.matches(safeMomentId)) {
            return Result.failure(
                StorageUploadException(
                    reason = StorageUploadFailureReason.INVALID_IMAGE,
                    userMessage = "Invalid Moment ID for media upload."
                )
            )
        }

        return try {
            onProgress(0.15f)
            val compressed = withContext(Dispatchers.IO) {
                compressImage(localUri)
            }
            onProgress(0.55f)

            val base64Data = Base64.encodeToString(compressed.bytes, Base64.NO_WRAP)
            if (base64Data.length > 700_000) {
                throw StorageUploadException(
                    reason = StorageUploadFailureReason.INVALID_IMAGE,
                    userMessage = "Compressed image is still too large. Please choose a smaller photo."
                )
            }

            val mediaId = UUID.randomUUID().toString().replace("-", "").take(28)
            val docRef = db.collection("moments")
                .document(safeMomentId)
                .collection("media")
                .document(mediaId)

            val payload = mapOf(
                "ownerId" to uid,
                "momentId" to safeMomentId,
                "scope" to scope,
                "contentType" to compressed.contentType,
                "width" to compressed.width,
                "height" to compressed.height,
                "sizeBytes" to compressed.bytes.size,
                "base64Data" to base64Data,
                "createdAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload).await()

            val fsUri = buildFirestoreMediaUri(safeMomentId, mediaId)
            // Warm in-memory LRU cache immediately so the newly posted image renders instantaneously
            runCatching {
                BitmapFactory.decodeByteArray(compressed.bytes, 0, compressed.bytes.size)?.let { bmp ->
                    memoryCache.put(fsUri, bmp)
                }
            }
            cleanupPickedCacheFile(localUri)
            onProgress(1f)

            Result.success(
                UploadOutcome.Uploaded(
                    storagePath = "moments/$safeMomentId/media/$mediaId",
                    downloadUrl = fsUri,
                    contentType = compressed.contentType
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageUploadException) {
            Log.w(TAG, "Media upload failed scope=$scope reason=${e.reason}")
            Result.failure(e)
        } catch (e: SecurityException) {
            val wrapped = StorageUploadException(
                reason = StorageUploadFailureReason.PERMISSION_DENIED,
                userMessage = "Selected photo is no longer accessible. Please choose it again.",
                cause = e
            )
            Log.w(TAG, "Media upload failed scope=$scope reason=${wrapped.reason}")
            Result.failure(wrapped)
        } catch (e: IOException) {
            val wrapped = StorageUploadException(
                reason = StorageUploadFailureReason.NETWORK_ERROR,
                userMessage = "Could not read or upload the image. Please check your connection and retry.",
                cause = e
            )
            Log.w(TAG, "Media upload failed scope=$scope reason=${wrapped.reason}")
            Result.failure(wrapped)
        } catch (e: Exception) {
            val wrapped = StorageUploadException(
                reason = StorageUploadFailureReason.UPLOAD_FAILED,
                userMessage = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Image could not be saved. Verify your connection and try again.",
                cause = e
            )
            Log.w(TAG, "Media upload failed scope=$scope reason=${wrapped.reason}")
            Result.failure(wrapped)
        }
    }

    /**
     * Fetches and decodes a `fs-media://{momentId}/{mediaId}` image from Firestore,
     * caching the decoded Bitmap in memory to avoid repeated document reads while scrolling.
     */
    suspend fun loadMediaBitmap(fsUri: String): Bitmap? {
        memoryCache.get(fsUri)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val ref = parseFirestoreMediaUri(fsUri) ?: return null
        return fetchLock.withLock {
            memoryCache.get(fsUri)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            try {
                val snap = db.collection("moments")
                    .document(ref.momentId)
                    .collection("media")
                    .document(ref.mediaId)
                    .get()
                    .await()
                if (!snap.exists()) return@withLock null
                val b64 = snap.getString("base64Data") ?: return@withLock null
                val bitmap = withContext(Dispatchers.Default) {
                    val raw = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(raw, 0, raw.size)
                } ?: return@withLock null
                memoryCache.put(fsUri, bitmap)
                bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun readImageBytes(uri: Uri): ByteArray {
        val maxSourceBytes = 25 * 1024 * 1024 // 25 MB safety cap before downsampling
        val stream = when {
            uri.scheme == "file" && !uri.path.isNullOrBlank() -> {
                val file = java.io.File(uri.path!!)
                if (!file.exists() || !file.canRead()) {
                    throw StorageUploadException(
                        reason = StorageUploadFailureReason.INVALID_IMAGE,
                        userMessage = "Selected image file is no longer available. Please pick it again."
                    )
                }
                file.inputStream()
            }
            else -> {
                val resolver = context.contentResolver
                try {
                    resolver.openInputStream(uri)
                } catch (e: SecurityException) {
                    throw StorageUploadException(
                        reason = StorageUploadFailureReason.PERMISSION_DENIED,
                        userMessage = "Selected photo permission expired. Please choose it again.",
                        cause = e
                    )
                } ?: try {
                    resolver.openAssetFileDescriptor(uri, "r")?.createInputStream()
                } catch (e: SecurityException) {
                    throw StorageUploadException(
                        reason = StorageUploadFailureReason.PERMISSION_DENIED,
                        userMessage = "Selected photo permission expired. Please choose it again.",
                        cause = e
                    )
                } catch (_: Exception) {
                    null
                }
            }
        } ?: throw StorageUploadException(
            reason = StorageUploadFailureReason.INVALID_IMAGE,
            userMessage = "Unable to open the selected image. Try choosing a different photo from Gallery."
        )

        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxSourceBytes) {
                    throw StorageUploadException(
                        reason = StorageUploadFailureReason.INVALID_IMAGE,
                        userMessage = "Image file is too large (max 25 MB before compression)."
                    )
                }
                out.write(buffer, 0, read)
            }
            val bytes = out.toByteArray()
            if (bytes.isEmpty()) {
                throw StorageUploadException(
                    reason = StorageUploadFailureReason.INVALID_IMAGE,
                    userMessage = "Selected image appears to be empty."
                )
            }
            bytes
        }
    }

    private fun cleanupPickedCacheFile(uri: Uri) {
        try {
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val file = java.io.File(uri.path!!)
                val picksDir = java.io.File(context.cacheDir, "momenta_picks").canonicalPath
                if (file.canonicalPath.startsWith(picksDir)) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun compressImage(uri: Uri): CompressedImage {
        val rawBytes = readImageBytes(uri)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Selected file is not a valid image."
            )
        }

        // Fall back to BitmapFactory-detected MIME (essential for file:// URIs & some Gallery providers)
        val detectedMime = (
            try { context.contentResolver.getType(uri)?.lowercase() } catch (_: Exception) { null }
                ?: bounds.outMimeType?.lowercase()
        )
        if (detectedMime != null && detectedMime !in ALLOWED_SOURCE_MIMES) {
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Unsupported image format ($detectedMime). Use JPG, PNG, or WebP."
            )
        }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, PRIMARY_MAX_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Unable to decode the selected image."
            )

        val rotationDegrees = readExifRotation(rawBytes)
        val oriented = rotateIfNeeded(decoded, rotationDegrees)

        try {
            val attempts = listOf(PRIMARY_MAX_DIMENSION, FALLBACK_MAX_DIMENSION)
            for (maxEdge in attempts) {
                val scaled = scaleToMaxEdge(oriented, maxEdge)
                try {
                    for (quality in QUALITY_STEPS) {
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        val bytes = out.toByteArray()
                        if (bytes.size in 1..MAX_RAW_UPLOAD_BYTES) {
                            return CompressedImage(
                                bytes = bytes,
                                width = scaled.width,
                                height = scaled.height,
                                contentType = "image/jpeg"
                            )
                        }
                    }
                } finally {
                    if (scaled !== oriented && !scaled.isRecycled) {
                        scaled.recycle()
                    }
                }
            }
            throw StorageUploadException(
                reason = StorageUploadFailureReason.INVALID_IMAGE,
                userMessage = "Image could not be compressed small enough for free Firestore storage. Try another photo."
            )
        } finally {
            if (!oriented.isRecycled) oriented.recycle()
            if (decoded !== oriented && !decoded.isRecycled) decoded.recycle()
        }
    }

    private fun readExifRotation(rawBytes: ByteArray): Float {
        return try {
            java.io.ByteArrayInputStream(rawBytes).use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        } catch (_: Exception) {
            0f
        }
    }

    private fun rotateIfNeeded(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, targetMaxEdge: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while ((largest / inSampleSize) > targetMaxEdge * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
