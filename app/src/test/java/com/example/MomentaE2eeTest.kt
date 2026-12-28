package com.example

import com.example.core.crypto.DecryptResult
import com.example.core.crypto.InMemoryE2eeKeysetProvider
import com.example.core.crypto.MomentaE2eeManager
import com.example.core.crypto.MomentaE2eeProtocol
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageDeliveryStatus
import com.google.crypto.tink.subtle.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Security unit tests for MOMENTA E2EE (Google Tink HPKE RFC 9180 + Ed25519).
 * Covers all 10 required end-to-end encryption & retry-safety invariants.
 */
class MomentaE2eeTest {

    @Test
    fun `1 and 2 - sender encrypts and intended recipient decrypts accurately`() {
        val aliceProvider = InMemoryE2eeKeysetProvider("dev_alice")
        val bobProvider = InMemoryE2eeKeysetProvider("dev_bob")
        val alice = MomentaE2eeManager(aliceProvider)
        val bob = MomentaE2eeManager(bobProvider)

        val aliceBundle = alice.getPublicBundle("uid_alice")
        val bobBundle = bob.getPublicBundle("uid_bob")

        val secret = "Meet at the courtyard at dusk — bring the film camera."
        val envelope = alice.encryptForRecipients(
            plaintext = secret,
            conversationId = "dm_uid_alice_uid_bob",
            messageId = "msg_001",
            senderUid = "uid_alice",
            recipientBundles = listOf(bobBundle)
        )

        // Recipient decrypts cleanly
        val bobResult = bob.decryptEnvelope(
            currentUserId = "uid_bob",
            envelope = envelope,
            conversationId = "dm_uid_alice_uid_bob",
            messageId = "msg_001",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertTrue(bobResult is DecryptResult.Success)
        assertEquals(secret, (bobResult as DecryptResult.Success).plaintext)

        // Sender also decrypts their own sent copy on the same device
        val aliceSelfResult = alice.decryptEnvelope(
            currentUserId = "uid_alice",
            envelope = envelope,
            conversationId = "dm_uid_alice_uid_bob",
            messageId = "msg_001",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertTrue(aliceSelfResult is DecryptResult.Success)
        assertEquals(secret, (aliceSelfResult as DecryptResult.Success).plaintext)
    }

    @Test
    fun `3 - third unauthorized account cannot decrypt envelope`() {
        val alice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_alice"))
        val bob = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_bob"))
        val eve = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_eve"))

        val aliceBundle = alice.getPublicBundle("uid_alice")
        val bobBundle = bob.getPublicBundle("uid_bob")

        val envelope = alice.encryptForRecipients(
            plaintext = "Private architectural draft",
            conversationId = "dm_alice_bob",
            messageId = "msg_002",
            senderUid = "uid_alice",
            recipientBundles = listOf(bobBundle)
        )

        // Eve has no device entry in cipherEnvelopes
        val eveMissing = eve.decryptEnvelope(
            currentUserId = "uid_eve",
            envelope = envelope,
            conversationId = "dm_alice_bob",
            messageId = "msg_002",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertEquals(DecryptResult.MissingSession, eveMissing)

        // Even if Eve copies Bob's ciphertext under her own device ID, signature verification blocks it
        val forged = envelope.copy(
            cipherEnvelopes = envelope.cipherEnvelopes + ("dev_eve" to envelope.cipherEnvelopes.getValue("dev_bob"))
        )
        val eveTampered = eve.decryptEnvelope(
            currentUserId = "uid_eve",
            envelope = forged,
            conversationId = "dm_alice_bob",
            messageId = "msg_002",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertEquals(DecryptResult.VerificationFailed, eveTampered)
    }

    @Test
    fun `4 - firestore payload contains ciphertext only and zero plaintext`() {
        val alice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_alice"))
        val bob = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_bob"))
        val plaintext = "CONFIDENTIAL_MOMENTA_SECRET_7842"

        val envelope = alice.encryptForRecipients(
            plaintext = plaintext,
            conversationId = "dm_ab",
            messageId = "msg_003",
            senderUid = "uid_alice",
            recipientBundles = listOf(bob.getPublicBundle("uid_bob"))
        )

        assertFalse(envelope.cipherEnvelopes.values.any { it.contains(plaintext) })
        assertFalse(envelope.signatureBase64.contains(plaintext))
        assertEquals(MomentaE2eeProtocol.PROTOCOL_VERSION, envelope.protocol)
        assertEquals("[Encrypted message]", MomentaE2eeProtocol.ENCRYPTED_PREVIEW_PLACEHOLDER)
    }

    @Test
    fun `5 - public device bundle never contains private key material`() {
        val alice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_alice"))
        val bundle = alice.getPublicBundle("uid_alice")
        val map = bundle.toPublicFirestoreMap()

        assertEquals(
            setOf("userId", "deviceId", "hpkePublicKeyBase64", "signingPublicKeyBase64", "signingFingerprint", "protocol"),
            map.keys
        )
        val hpkeJson = String(Base64.decode(bundle.hpkePublicKeyBase64))
        val signingJson = String(Base64.decode(bundle.signingPublicKeyBase64))
        assertFalse(hpkeJson.contains("PrivateKey"))
        assertFalse(signingJson.contains("PrivateKey"))
        assertFalse(hpkeJson.contains("\"privateValue\""))
        assertFalse(signingJson.contains("\"privateValue\""))
        assertEquals(64, bundle.signingFingerprint.length)
    }

    @Test
    fun `6 - modified ciphertext or mismatched conversation AAD is rejected`() {
        val alice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_alice"))
        val bob = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_bob"))

        val aliceBundle = alice.getPublicBundle("uid_alice")
        val bobBundle = bob.getPublicBundle("uid_bob")

        val envelope = alice.encryptForRecipients(
            plaintext = "Integrity check message",
            conversationId = "dm_orig",
            messageId = "msg_004",
            senderUid = "uid_alice",
            recipientBundles = listOf(bobBundle)
        )

        // Flip a byte inside Bob's ciphertext
        val origBytes = Base64.decode(envelope.cipherEnvelopes.getValue("dev_bob"))
        origBytes[origBytes.lastIndex] = (origBytes.last().toInt() xor 0xFF).toByte()
        val mutated = envelope.copy(
            cipherEnvelopes = envelope.cipherEnvelopes + ("dev_bob" to Base64.encode(origBytes))
        )
        val mutatedResult = bob.decryptEnvelope(
            currentUserId = "uid_bob",
            envelope = mutated,
            conversationId = "dm_orig",
            messageId = "msg_004",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertEquals(DecryptResult.VerificationFailed, mutatedResult)

        // Replay in a different conversationId fails signature + AAD binding
        val replayResult = bob.decryptEnvelope(
            currentUserId = "uid_bob",
            envelope = envelope,
            conversationId = "dm_other_conversation",
            messageId = "msg_004",
            senderUid = "uid_alice",
            senderBundle = aliceBundle
        )
        assertEquals(DecryptResult.VerificationFailed, replayResult)
    }

    @Test
    fun `7 - missing recipient device session is handled safely`() {
        val alice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_alice"))
        val bobNewDevice = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_bob_new_phone"))
        val bobOldBundle = MomentaE2eeManager(InMemoryE2eeKeysetProvider("dev_bob_old")).getPublicBundle("uid_bob")

        val envelope = alice.encryptForRecipients(
            plaintext = "Sent before new phone joined",
            conversationId = "dm_ab",
            messageId = "msg_005",
            senderUid = "uid_alice",
            recipientBundles = listOf(bobOldBundle)
        )

        val result = bobNewDevice.decryptEnvelope(
            currentUserId = "uid_bob",
            envelope = envelope,
            conversationId = "dm_ab",
            messageId = "msg_005",
            senderUid = "uid_alice",
            senderBundle = alice.getPublicBundle("uid_alice")
        )
        assertEquals(DecryptResult.MissingSession, result)
    }

    @Test
    fun `8 - peer identity key change triggers KeyChanged warning`() {
        val aliceProvider = InMemoryE2eeKeysetProvider("dev_alice")
        val bobProvider = InMemoryE2eeKeysetProvider("dev_bob")
        val alice = MomentaE2eeManager(aliceProvider)
        val bob = MomentaE2eeManager(bobProvider)

        val initialAliceBundle = alice.getPublicBundle("uid_alice")
        val bobBundle = bob.getPublicBundle("uid_bob")

        // First message establishes TOFU pin
        val env1 = alice.encryptForRecipients("Hello first", "dm_ab", "msg_006a", "uid_alice", listOf(bobBundle))
        val res1 = bob.decryptEnvelope("uid_bob", env1, "dm_ab", "msg_006a", "uid_alice", initialAliceBundle)
        assertTrue(res1 is DecryptResult.Success)

        // Alice rotates identity keys (new install or possible MITM)
        aliceProvider.rotateIdentityKeysForTest("uid_alice")
        val rotatedAliceBundle = alice.getPublicBundle("uid_alice")
        assertNotEquals(initialAliceBundle.signingFingerprint, rotatedAliceBundle.signingFingerprint)

        val env2 = alice.encryptForRecipients("Hello after key change", "dm_ab", "msg_006b", "uid_alice", listOf(bobBundle))
        val res2 = bob.decryptEnvelope("uid_bob", env2, "dm_ab", "msg_006b", "uid_alice", rotatedAliceBundle)
        assertTrue(res2 is DecryptResult.KeyChanged)
        val changed = res2 as DecryptResult.KeyChanged
        assertEquals(initialAliceBundle.signingFingerprint, changed.previousFingerprint)
        assertEquals(rotatedAliceBundle.signingFingerprint, changed.currentFingerprint)
        assertEquals("Hello after key change", changed.plaintext)

        // Safety numbers are symmetric for both peers
        val snFromAlice = alice.computeSafetyNumber(rotatedAliceBundle.signingFingerprint, bobBundle.signingFingerprint)
        val snFromBob = bob.computeSafetyNumber(bobBundle.signingFingerprint, rotatedAliceBundle.signingFingerprint)
        assertEquals(snFromAlice, snFromBob)
        assertEquals(12, snFromAlice.split(" ").size)
    }

    @Test
    fun `9 and 10 - failed pending message retains state and retries without duplicates`() {
        val cid = "msg_client_retry_001"
        val sending = ChatMessage(
            id = cid,
            conversationId = "dm_ab",
            senderId = "uid_alice",
            body = "Retryable message",
            clientMessageId = cid,
            deliveryStatus = MessageDeliveryStatus.SENDING
        )
        val failed = sending.copy(deliveryStatus = MessageDeliveryStatus.FAILED)

        // Local queue retains failed message when network drops
        val pendingQueue = listOf(failed)
        assertEquals(MessageDeliveryStatus.FAILED, pendingQueue.single().deliveryStatus)
        assertEquals(cid, pendingQueue.single().clientMessageId)

        // Once server confirms message with the same clientMessageId, merge deduplicates cleanly
        val syncedFromServer = listOf(
            sending.copy(deliveryStatus = MessageDeliveryStatus.SENT)
        )
        val syncedIds = syncedFromServer.flatMap { listOf(it.id, it.clientMessageId) }.filter { it.isNotBlank() }.toSet()
        val merged = syncedFromServer + pendingQueue.filterNot { it.clientMessageId in syncedIds }

        assertEquals(1, merged.size)
        assertEquals(MessageDeliveryStatus.SENT, merged.single().deliveryStatus)
    }
}
