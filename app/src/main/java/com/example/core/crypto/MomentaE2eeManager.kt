package com.example.core.crypto

import android.content.Context
import androidx.annotation.Keep
import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.PublicKeySign
import com.google.crypto.tink.PublicKeyVerify
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkJsonProtoKeysetFormat
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.google.crypto.tink.signature.SignatureConfig
import com.google.crypto.tink.subtle.Base64
import com.google.firebase.firestore.IgnoreExtraProperties
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.UUID

/**
 * Protocol identifier stored alongside every encrypted message envelope.
 *
 * Uses Google Tink (`com.google.crypto.tink:tink-android:1.24.0`, Apache-2.0):
 * - Confidentiality: HPKE (RFC 9180) `DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM`
 *   with ephemeral per-message X25519 encapsulation and AES-256-GCM AEAD authentication.
 * - Sender authenticity & non-repudiation of envelope metadata: `ED25519`.
 * - Key protection on device: `AndroidKeysetManager` wrapped by Android Keystore.
 *
 * NOTE: This provides genuine device-side authenticated public-key E2EE with ephemeral
 * per-message encryption and TOFU safety-number verification. It does NOT claim to
 * implement Signal's stateful Double Ratchet post-compromise healing chain.
 */
object MomentaE2eeProtocol {
    const val PROTOCOL_VERSION = "TINK_HPKE_V1"
    const val HPKE_TEMPLATE = "DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM"
    const val SIGNING_TEMPLATE = "ED25519"
    const val MASTER_KEY_URI = "android-keystore://momenta_e2e_master_key"
    const val KEYSET_PREFS_NAME = "momenta_e2e_keysets"
    const val HPKE_KEYSET_PREF = "hpke_private_keyset"
    const val SIGNING_KEYSET_PREF = "signing_private_keyset"
    const val META_PREFS_NAME = "momenta_e2e_meta"
    const val ENCRYPTED_PREVIEW_PLACEHOLDER = "[Encrypted message]"
    const val MAX_PLAINTEXT_BYTES = 16 * 1024
}

/**
 * Public-only device key bundle published to `/users/{userId}/e2eDevices/{deviceId}`.
 * Never contains private key material.
 */
@Keep
@IgnoreExtraProperties
data class E2eeDevicePublicBundle(
    val userId: String = "",
    val deviceId: String = "",
    val hpkePublicKeyBase64: String = "",
    val signingPublicKeyBase64: String = "",
    val signingFingerprint: String = "",
    val protocol: String = MomentaE2eeProtocol.PROTOCOL_VERSION
) {
    val isUsable: Boolean
        get() = deviceId.isNotBlank() &&
            hpkePublicKeyBase64.isNotBlank() &&
            signingPublicKeyBase64.isNotBlank() &&
            signingFingerprint.isNotBlank() &&
            protocol == MomentaE2eeProtocol.PROTOCOL_VERSION

    /** Converts to a strict allowlisted Firestore map containing ONLY public keys. */
    fun toPublicFirestoreMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "deviceId" to deviceId,
        "hpkePublicKeyBase64" to hpkePublicKeyBase64,
        "signingPublicKeyBase64" to signingPublicKeyBase64,
        "signingFingerprint" to signingFingerprint,
        "protocol" to protocol
    )
}

/**
 * Encrypted envelope persisted in Firestore. Contains zero message plaintext.
 */
data class EncryptedChatEnvelope(
    val cipherEnvelopes: Map<String, String>,
    val senderDeviceId: String,
    val senderSigningKeyFp: String,
    val signatureBase64: String,
    val protocol: String = MomentaE2eeProtocol.PROTOCOL_VERSION
)

sealed interface DecryptResult {
    data class Success(val plaintext: String, val keyChangedWarning: Boolean = false) : DecryptResult
    data class KeyChanged(
        val previousFingerprint: String,
        val currentFingerprint: String,
        val plaintext: String
    ) : DecryptResult
    data object MissingSession : DecryptResult
    data object VerificationFailed : DecryptResult
    data object DecryptionFailed : DecryptResult
}

/**
 * Storage abstraction so production Android uses Android Keystore (`AndroidKeysetManager`)
 * while JVM/Robolectric unit tests run deterministically with in-memory keysets.
 */
interface E2eeKeysetProvider {
    fun getOrCreateDeviceId(userId: String): String
    fun getOrCreateHpkePrivateKeyset(userId: String): KeysetHandle
    fun getOrCreateSigningPrivateKeyset(userId: String): KeysetHandle
    fun getTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String): String?
    fun setTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String, fingerprint: String)
    fun isPeerVerified(peerUserId: String): Boolean
    fun setPeerVerified(peerUserId: String, verified: Boolean, fingerprint: String)
}

/**
 * Production Android Keystore-backed keyset provider.
 * Private keysets are encrypted at rest using Android Keystore master key via Tink `AndroidKeysetManager`.
 * Plaintext private keys are never written to disk, SharedPreferences, logs, or Firestore.
 */
class AndroidKeystoreE2eeProvider(context: Context) : E2eeKeysetProvider {
    private val appContext = context.applicationContext
    private val metaPrefs = appContext.getSharedPreferences(MomentaE2eeProtocol.META_PREFS_NAME, Context.MODE_PRIVATE)

    init {
        ensureTinkRegistered()
    }

    override fun getOrCreateDeviceId(userId: String): String {
        val key = "device_id_${safePrefSuffix(userId)}"
        val existing = metaPrefs.getString(key, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "dev_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        metaPrefs.edit().putString(key, created).apply()
        return created
    }

    override fun getOrCreateHpkePrivateKeyset(userId: String): KeysetHandle {
        val keysetName = "${MomentaE2eeProtocol.HPKE_KEYSET_PREF}_${safePrefSuffix(userId)}"
        return AndroidKeysetManager.Builder()
            .withSharedPref(appContext, keysetName, MomentaE2eeProtocol.KEYSET_PREFS_NAME)
            .withKeyTemplate(KeyTemplates.get(MomentaE2eeProtocol.HPKE_TEMPLATE))
            .withMasterKeyUri(MomentaE2eeProtocol.MASTER_KEY_URI)
            .build()
            .keysetHandle
    }

    override fun getOrCreateSigningPrivateKeyset(userId: String): KeysetHandle {
        val keysetName = "${MomentaE2eeProtocol.SIGNING_KEYSET_PREF}_${safePrefSuffix(userId)}"
        return AndroidKeysetManager.Builder()
            .withSharedPref(appContext, keysetName, MomentaE2eeProtocol.KEYSET_PREFS_NAME)
            .withKeyTemplate(KeyTemplates.get(MomentaE2eeProtocol.SIGNING_TEMPLATE))
            .withMasterKeyUri(MomentaE2eeProtocol.MASTER_KEY_URI)
            .build()
            .keysetHandle
    }

    override fun getTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String): String? =
        metaPrefs.getString("tofu_${safePrefSuffix(peerUserId)}_${safePrefSuffix(peerDeviceId)}", null)

    override fun setTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String, fingerprint: String) {
        metaPrefs.edit()
            .putString("tofu_${safePrefSuffix(peerUserId)}_${safePrefSuffix(peerDeviceId)}", fingerprint)
            .apply()
    }

    override fun isPeerVerified(peerUserId: String): Boolean =
        metaPrefs.getBoolean("verified_${safePrefSuffix(peerUserId)}", false)

    override fun setPeerVerified(peerUserId: String, verified: Boolean, fingerprint: String) {
        metaPrefs.edit()
            .putBoolean("verified_${safePrefSuffix(peerUserId)}", verified)
            .putString("verified_fp_${safePrefSuffix(peerUserId)}", fingerprint)
            .apply()
    }

    private fun safePrefSuffix(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_]"), "_").take(64)
}

/**
 * In-memory provider strictly for local JVM/Robolectric unit tests.
 */
class InMemoryE2eeKeysetProvider(
    private val fixedDeviceId: String? = null
) : E2eeKeysetProvider {
    private val deviceIds = mutableMapOf<String, String>()
    private val hpkeKeysets = mutableMapOf<String, KeysetHandle>()
    private val signingKeysets = mutableMapOf<String, KeysetHandle>()
    private val tofuPins = mutableMapOf<String, String>()
    private val verifiedPeers = mutableMapOf<String, Pair<Boolean, String>>()

    init {
        ensureTinkRegistered()
    }

    override fun getOrCreateDeviceId(userId: String): String =
        deviceIds.getOrPut(userId) {
            fixedDeviceId ?: "dev_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        }

    override fun getOrCreateHpkePrivateKeyset(userId: String): KeysetHandle =
        hpkeKeysets.getOrPut(userId) {
            KeysetHandle.generateNew(KeyTemplates.get(MomentaE2eeProtocol.HPKE_TEMPLATE))
        }

    override fun getOrCreateSigningPrivateKeyset(userId: String): KeysetHandle =
        signingKeysets.getOrPut(userId) {
            KeysetHandle.generateNew(KeyTemplates.get(MomentaE2eeProtocol.SIGNING_TEMPLATE))
        }

    override fun getTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String): String? =
        tofuPins["${peerUserId}_${peerDeviceId}"]

    override fun setTrustedPeerSigningFingerprint(peerUserId: String, peerDeviceId: String, fingerprint: String) {
        tofuPins["${peerUserId}_${peerDeviceId}"] = fingerprint
    }

    override fun isPeerVerified(peerUserId: String): Boolean =
        verifiedPeers[peerUserId]?.first == true

    override fun setPeerVerified(peerUserId: String, verified: Boolean, fingerprint: String) {
        verifiedPeers[peerUserId] = verified to fingerprint
    }

    /** Test helper to simulate identity key rotation / MITM key substitution on a peer device. */
    fun rotateIdentityKeysForTest(userId: String) {
        hpkeKeysets[userId] = KeysetHandle.generateNew(KeyTemplates.get(MomentaE2eeProtocol.HPKE_TEMPLATE))
        signingKeysets[userId] = KeysetHandle.generateNew(KeyTemplates.get(MomentaE2eeProtocol.SIGNING_TEMPLATE))
    }
}

private var tinkConfigsRegistered = false

@Synchronized
private fun ensureTinkRegistered() {
    if (!tinkConfigsRegistered) {
        HybridConfig.register()
        SignatureConfig.register()
        tinkConfigsRegistered = true
    }
}

/**
 * Manages device E2EE identity, HPKE per-recipient encryption/decryption,
 * Ed25519 envelope signatures, TOFU key-change detection, and 60-digit safety numbers.
 *
 * Security invariants:
 * - Zero logging of plaintext, keys, envelopes, or signatures.
 * - Authenticated Associated Data (AAD) binds every ciphertext to conversationId,
 *   messageId, senderUid, and senderDeviceId to prevent cross-context replay.
 * - Public bundles never expose private key material.
 */
class MomentaE2eeManager(
    private val keysetProvider: E2eeKeysetProvider
) {
    init {
        ensureTinkRegistered()
    }

    fun getOrCreateDeviceId(userId: String): String = keysetProvider.getOrCreateDeviceId(userId)

    fun getPublicBundle(userId: String): E2eeDevicePublicBundle {
        val deviceId = keysetProvider.getOrCreateDeviceId(userId)
        val hpkePublicJson = TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
            keysetProvider.getOrCreateHpkePrivateKeyset(userId).publicKeysetHandle
        )
        val signingPublicJson = TinkJsonProtoKeysetFormat.serializeKeysetWithoutSecret(
            keysetProvider.getOrCreateSigningPrivateKeyset(userId).publicKeysetHandle
        )
        val hpkeBase64 = Base64.encode(hpkePublicJson.toByteArray(StandardCharsets.UTF_8))
        val signingBase64 = Base64.encode(signingPublicJson.toByteArray(StandardCharsets.UTF_8))
        val fingerprint = computeSigningFingerprint(userId, deviceId, signingBase64)
        return E2eeDevicePublicBundle(
            userId = userId,
            deviceId = deviceId,
            hpkePublicKeyBase64 = hpkeBase64,
            signingPublicKeyBase64 = signingBase64,
            signingFingerprint = fingerprint,
            protocol = MomentaE2eeProtocol.PROTOCOL_VERSION
        )
    }

    /**
     * Encrypts plaintext independently for each target device bundle (always include sender's own
     * device bundle so the sender can decrypt their own history on this device).
     */
    fun encryptForRecipients(
        plaintext: String,
        conversationId: String,
        messageId: String,
        senderUid: String,
        recipientBundles: List<E2eeDevicePublicBundle>
    ): EncryptedChatEnvelope {
        val plaintextBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        require(plaintextBytes.isNotEmpty()) { "Plaintext cannot be empty." }
        require(plaintextBytes.size <= MomentaE2eeProtocol.MAX_PLAINTEXT_BYTES) {
            "Plaintext exceeds maximum encrypted message size."
        }

        val senderBundle = getPublicBundle(senderUid)
        val targets = (recipientBundles + senderBundle)
            .filter { it.isUsable }
            .distinctBy { it.deviceId }

        require(targets.isNotEmpty()) { "No usable recipient encryption bundles." }

        val aad = buildAssociatedData(conversationId, messageId, senderUid, senderBundle.deviceId)
        val cipherEnvelopes = sortedMapOf<String, String>()

        targets.forEach { target ->
            val publicJson = String(Base64.decode(target.hpkePublicKeyBase64), StandardCharsets.UTF_8)
            val publicHandle = TinkJsonProtoKeysetFormat.parseKeysetWithoutSecret(publicJson)
            val encrypter = publicHandle.getPrimitive(RegistryConfiguration.get(), HybridEncrypt::class.java)
            val ciphertext = encrypter.encrypt(plaintextBytes, aad)
            cipherEnvelopes[target.deviceId] = Base64.encode(ciphertext)
        }

        val canonicalPayload = buildCanonicalSignatureInput(
            conversationId = conversationId,
            messageId = messageId,
            senderUid = senderUid,
            senderDeviceId = senderBundle.deviceId,
            cipherEnvelopes = cipherEnvelopes
        )
        val signer = keysetProvider.getOrCreateSigningPrivateKeyset(senderUid)
            .getPrimitive(RegistryConfiguration.get(), PublicKeySign::class.java)
        val signature = signer.sign(canonicalPayload)

        return EncryptedChatEnvelope(
            cipherEnvelopes = cipherEnvelopes,
            senderDeviceId = senderBundle.deviceId,
            senderSigningKeyFp = senderBundle.signingFingerprint,
            signatureBase64 = Base64.encode(signature),
            protocol = MomentaE2eeProtocol.PROTOCOL_VERSION
        )
    }

    /**
     * Decrypts an incoming or self-authored message envelope on the local device.
     * Verifies sender Ed25519 signature and checks TOFU fingerprint pinning when a sender bundle is supplied.
     */
    fun decryptEnvelope(
        currentUserId: String,
        envelope: EncryptedChatEnvelope,
        conversationId: String,
        messageId: String,
        senderUid: String,
        senderBundle: E2eeDevicePublicBundle?
    ): DecryptResult {
        if (envelope.protocol != MomentaE2eeProtocol.PROTOCOL_VERSION) {
            return DecryptResult.DecryptionFailed
        }

        val myDeviceId = keysetProvider.getOrCreateDeviceId(currentUserId)
        val myCipherBase64 = envelope.cipherEnvelopes[myDeviceId]
            ?: return DecryptResult.MissingSession

        // Verify signature against sender's public signing key when sender != self or bundle provided
        var keyChangedPreviousFp: String? = null
        val verificationBundle = if (senderUid == currentUserId && envelope.senderDeviceId == myDeviceId) {
            getPublicBundle(currentUserId)
        } else {
            senderBundle
        }

        if (verificationBundle == null || !verificationBundle.isUsable) {
            return DecryptResult.VerificationFailed
        }

        // Check that envelope fingerprint matches the sender bundle fingerprint
        if (envelope.senderSigningKeyFp.isNotBlank() &&
            envelope.senderSigningKeyFp != verificationBundle.signingFingerprint
        ) {
            return DecryptResult.VerificationFailed
        }

        // TOFU identity key change detection for remote peers
        if (senderUid != currentUserId) {
            val pinnedFp = keysetProvider.getTrustedPeerSigningFingerprint(senderUid, envelope.senderDeviceId)
            val currentFp = verificationBundle.signingFingerprint
            if (pinnedFp == null) {
                keysetProvider.setTrustedPeerSigningFingerprint(senderUid, envelope.senderDeviceId, currentFp)
            } else if (pinnedFp != currentFp) {
                keyChangedPreviousFp = pinnedFp
            }
        }

        // Verify Ed25519 signature over canonical envelope payload (prevents tampering/swap)
        try {
            val signingJson = String(Base64.decode(verificationBundle.signingPublicKeyBase64), StandardCharsets.UTF_8)
            val signingHandle = TinkJsonProtoKeysetFormat.parseKeysetWithoutSecret(signingJson)
            val verifier = signingHandle.getPrimitive(RegistryConfiguration.get(), PublicKeyVerify::class.java)
            val canonicalPayload = buildCanonicalSignatureInput(
                conversationId = conversationId,
                messageId = messageId,
                senderUid = senderUid,
                senderDeviceId = envelope.senderDeviceId,
                cipherEnvelopes = envelope.cipherEnvelopes
            )
            verifier.verify(Base64.decode(envelope.signatureBase64), canonicalPayload)
        } catch (_: GeneralSecurityException) {
            return DecryptResult.VerificationFailed
        } catch (_: IllegalArgumentException) {
            return DecryptResult.VerificationFailed
        }

        // Decrypt our device's HPKE ciphertext with matching AAD
        return try {
            val aad = buildAssociatedData(conversationId, messageId, senderUid, envelope.senderDeviceId)
            val decrypter = keysetProvider.getOrCreateHpkePrivateKeyset(currentUserId)
                .getPrimitive(RegistryConfiguration.get(), HybridDecrypt::class.java)
            val ciphertextBytes = Base64.decode(myCipherBase64)
            val plaintextBytes = decrypter.decrypt(ciphertextBytes, aad)
            val plaintext = String(plaintextBytes, StandardCharsets.UTF_8)

            if (keyChangedPreviousFp != null) {
                DecryptResult.KeyChanged(
                    previousFingerprint = keyChangedPreviousFp,
                    currentFingerprint = verificationBundle.signingFingerprint,
                    plaintext = plaintext
                )
            } else {
                DecryptResult.Success(plaintext)
            }
        } catch (_: GeneralSecurityException) {
            DecryptResult.DecryptionFailed
        } catch (_: IllegalArgumentException) {
            DecryptResult.DecryptionFailed
        }
    }

    fun isPeerVerified(peerUserId: String): Boolean = keysetProvider.isPeerVerified(peerUserId)

    fun markPeerVerified(peerUserId: String, peerDeviceId: String, peerFingerprint: String, verified: Boolean) {
        if (verified && peerFingerprint.isNotBlank()) {
            keysetProvider.setTrustedPeerSigningFingerprint(peerUserId, peerDeviceId, peerFingerprint)
        }
        keysetProvider.setPeerVerified(peerUserId, verified, peerFingerprint)
    }

    /**
     * Produces a deterministic, symmetric 60-digit safety number formatted as twelve 5-digit groups
     * so both peers see the exact same code regardless of who initiated verification.
     */
    fun computeSafetyNumber(myFingerprint: String, peerFingerprint: String): String {
        val sorted = listOf(myFingerprint.trim(), peerFingerprint.trim()).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
        val block1 = digest.digest("momenta_sn_1|${sorted[0]}|${sorted[1]}".toByteArray(StandardCharsets.UTF_8))
        val block2 = digest.digest("momenta_sn_2|${sorted[0]}|${sorted[1]}".toByteArray(StandardCharsets.UTF_8))
        val combined = block1 + block2
        val digits = StringBuilder(60)
        for (i in 0 until 12) {
            val offset = (i * 5) % (combined.size - 4)
            val value = ((combined[offset].toInt() and 0xFF) shl 24) or
                ((combined[offset + 1].toInt() and 0xFF) shl 16) or
                ((combined[offset + 2].toInt() and 0xFF) shl 8) or
                (combined[offset + 3].toInt() and 0xFF)
            val unsignedLong = value.toLong() and 0xFFFFFFFFL
            val group = (unsignedLong % 100_000L).toString().padStart(5, '0')
            if (i > 0) digits.append(' ')
            digits.append(group)
        }
        return digits.toString()
    }

    companion object {
        fun computeSigningFingerprint(userId: String, deviceId: String, signingPublicKeyBase64: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest("momenta_id_v1|$userId|$deviceId|$signingPublicKeyBase64".toByteArray(StandardCharsets.UTF_8))
            return hash.joinToString("") { "%02x".format(it) }
        }

        private fun buildAssociatedData(
            conversationId: String,
            messageId: String,
            senderUid: String,
            senderDeviceId: String
        ): ByteArray = "momenta|v1|$conversationId|$messageId|$senderUid|$senderDeviceId"
            .toByteArray(StandardCharsets.UTF_8)

        private fun buildCanonicalSignatureInput(
            conversationId: String,
            messageId: String,
            senderUid: String,
            senderDeviceId: String,
            cipherEnvelopes: Map<String, String>
        ): ByteArray {
            val sb = StringBuilder()
            sb.append("momenta_sig_v1|")
                .append(MomentaE2eeProtocol.PROTOCOL_VERSION).append('|')
                .append(conversationId).append('|')
                .append(messageId).append('|')
                .append(senderUid).append('|')
                .append(senderDeviceId)
            cipherEnvelopes.toSortedMap().forEach { (deviceId, cipher) ->
                sb.append('|').append(deviceId).append(':').append(cipher)
            }
            return sb.toString().toByteArray(StandardCharsets.UTF_8)
        }
    }
}
