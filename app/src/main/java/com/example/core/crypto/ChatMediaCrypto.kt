package com.example.core.crypto

import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated symmetric content encryption for MOMENTA chat media (images & voice notes).
 *
 * Security model:
 * - Each uploaded media attachment receives a fresh random 256-bit AES key and 96-bit GCM IV.
 * - Associated Data (AAD) binds the ciphertext strictly to
 *   `"momenta_media|v1|<conversationId>|<mediaId>|<senderUid>|<mediaKind>"` so ciphertext
 *   cannot be transplanted across conversations, messages, or media kinds.
 * - Only ciphertext bytes are stored in `/conversations/{conversationId}/media/{mediaId}`.
 * - The random content key, IV, mime type, and caption are wrapped INSIDE the existing
 *   Tink HPKE + Ed25519 `cipherEnvelopes` of the parent chat message.
 */
object ChatMediaCrypto {
    const val MAX_MEDIA_PLAIN_BYTES = 360_000
    const val MAX_MEDIA_CIPHER_BYTES = 500_000
    const val KIND_IMAGE = "IMAGE"
    const val KIND_AUDIO = "AUDIO"
    const val ENCRYPTED_CONTENT_TYPE = "application/octet-stream"
    const val ENCRYPTED_IMAGE_PLACEHOLDER = "[Encrypted image]"
    const val ENCRYPTED_AUDIO_PLACEHOLDER = "[Encrypted voice note]"

    private const val AES_KEY_BYTES = 32
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val secureRandom = SecureRandom()

    data class EncryptedMediaPayload(
        val ciphertext: ByteArray,
        val contentKeyBase64: String,
        val ivBase64: String
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is EncryptedMediaPayload) return false
            return ciphertext.contentEquals(other.ciphertext) &&
                contentKeyBase64 == other.contentKeyBase64 &&
                ivBase64 == other.ivBase64
        }

        override fun hashCode(): Int {
            var result = ciphertext.contentHashCode()
            result = 31 * result + contentKeyBase64.hashCode()
            result = 31 * result + ivBase64.hashCode()
            return result
        }
    }

    data class ChatMediaEnvelopeMeta(
        val caption: String = "",
        val mediaId: String,
        val mediaKind: String,
        val mimeType: String,
        val contentKeyBase64: String = "",
        val ivBase64: String = "",
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0
    ) {
        fun toJsonString(): String = JSONObject().apply {
            put("v", 1)
            put("caption", caption.take(2000))
            put("mediaId", mediaId)
            put("mediaKind", mediaKind)
            put("mimeType", mimeType)
            if (contentKeyBase64.isNotBlank()) put("k", contentKeyBase64)
            if (ivBase64.isNotBlank()) put("iv", ivBase64)
            if (durationMs > 0L) put("dur", durationMs)
            if (width > 0) put("w", width)
            if (height > 0) put("h", height)
        }.toString()

        companion object {
            fun tryParse(raw: String): ChatMediaEnvelopeMeta? {
                if (!raw.trimStart().startsWith("{")) return null
                return try {
                    val obj = JSONObject(raw)
                    val mediaId = obj.optString("mediaId").trim()
                    val mediaKind = obj.optString("mediaKind").trim()
                    if (mediaId.isBlank() || mediaKind !in setOf(KIND_IMAGE, KIND_AUDIO)) return null
                    ChatMediaEnvelopeMeta(
                        caption = obj.optString("caption", ""),
                        mediaId = mediaId,
                        mediaKind = mediaKind,
                        mimeType = obj.optString("mimeType", if (mediaKind == KIND_AUDIO) "audio/mp4" else "image/jpeg"),
                        contentKeyBase64 = obj.optString("k", ""),
                        ivBase64 = obj.optString("iv", ""),
                        durationMs = obj.optLong("dur", 0L).coerceAtLeast(0L),
                        width = obj.optInt("w", 0).coerceAtLeast(0),
                        height = obj.optInt("h", 0).coerceAtLeast(0)
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun buildAad(
        conversationId: String,
        mediaId: String,
        senderUid: String,
        mediaKind: String
    ): ByteArray = "momenta_media|v1|$conversationId|$mediaId|$senderUid|$mediaKind"
        .toByteArray(StandardCharsets.UTF_8)

    fun encrypt(
        plaintext: ByteArray,
        conversationId: String,
        mediaId: String,
        senderUid: String,
        mediaKind: String
    ): EncryptedMediaPayload {
        require(plaintext.isNotEmpty()) { "Media payload cannot be empty." }
        require(plaintext.size <= MAX_MEDIA_PLAIN_BYTES) {
            "Media exceeds safe size limit (${MAX_MEDIA_PLAIN_BYTES / 1000} KB)."
        }
        val keyBytes = ByteArray(AES_KEY_BYTES).also(secureRandom::nextBytes)
        val ivBytes = ByteArray(GCM_IV_BYTES).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, ivBytes)
        )
        cipher.updateAAD(buildAad(conversationId, mediaId, senderUid, mediaKind))
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedMediaPayload(
            ciphertext = ciphertext,
            contentKeyBase64 = Base64.encodeToString(keyBytes, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(ivBytes, Base64.NO_WRAP)
        )
    }

    fun decrypt(
        ciphertext: ByteArray,
        contentKeyBase64: String,
        ivBase64: String,
        conversationId: String,
        mediaId: String,
        senderUid: String,
        mediaKind: String
    ): ByteArray {
        require(ciphertext.isNotEmpty()) { "Ciphertext cannot be empty." }
        val keyBytes = Base64.decode(contentKeyBase64, Base64.NO_WRAP)
        val ivBytes = Base64.decode(ivBase64, Base64.NO_WRAP)
        require(keyBytes.size == AES_KEY_BYTES) { "Invalid AES-256 key length." }
        require(ivBytes.size == GCM_IV_BYTES) { "Invalid GCM IV length." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, ivBytes)
        )
        cipher.updateAAD(buildAad(conversationId, mediaId, senderUid, mediaKind))
        return cipher.doFinal(ciphertext)
    }
}
