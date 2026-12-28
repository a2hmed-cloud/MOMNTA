# MOMENTA End-to-End Encryption Architecture (`TINK_HPKE_V1`)

## 1. Library Selection & License Audit

| Candidate | License | Status | Decision |
| --- | --- | --- | --- |
| `org.signal:libsignal-android:0.86.5` | AGPL-3.0 | Official README states *"Use outside of Signal is unsupported. All APIs and implementations are subject to change without notice"* (Rust/JNI wrapper). | **Rejected** — unsupported third-party API stability & AGPL-3.0 copyleft licensing conflicts. |
| `com.google.crypto.tink:tink-android:1.24.0` | **Apache-2.0** | Actively maintained Google cryptographic library, pure Java/Kotlin APIs, audited RFC 9180 HPKE + Ed25519 + Android Keystore integration. | **Selected** — standards-based, zero custom cryptography, clean Android lifecycle support. |

## 2. Cryptographic Primitives

- **Confidentiality:** Hybrid Public Key Encryption (**HPKE, RFC 9180**) via Tink template `DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM`.
  - Generates a fresh ephemeral X25519 key pair per recipient device per message.
  - Encrypts plaintext under AES-256-GCM AEAD.
- **Sender Authentication & Integrity:** **Ed25519** (`ED25519`) signature over canonical metadata:
  - `momenta_sig_v1|TINK_HPKE_V1|<conversationId>|<messageId>|<senderUid>|<senderDeviceId>|<sorted deviceId:ciphertext...>`
- **Context Binding (AAD):**
  - `momenta|v1|<conversationId>|<messageId>|<senderUid>|<senderDeviceId>`
  - Prevents cross-conversation replay or message-ID swapping.
- **Identity Verification:**
  - SHA-256 fingerprint of `momenta_id_v1|<userId>|<deviceId>|<signingPublicKeyBase64>`.
  - Deterministic symmetric **60-digit Safety Number** (twelve 5-digit groups) computed from sorted peer fingerprints.

## 3. Key Lifecycle & Device Storage

1. **Key Generation:** Each signed-in user/device lazily generates an HPKE keyset and an Ed25519 signing keyset via Tink `AndroidKeysetManager`.
2. **At-Rest Protection:** Private keysets are encrypted using an Android Keystore master key (`android-keystore://momenta_e2e_master_key`) in `MODE_PRIVATE` SharedPreferences (`momenta_e2e_keysets`). Plaintext private keys are **never** written to disk, logs, Crashlytics, or Firestore.
3. **Public Key Distribution:** Only public keys and fingerprints are uploaded to `/users/{uid}/e2eDevices/{deviceId}`. Strict Firestore security rules (`hasOnly(...)`) reject any extra or private key field.
4. **Device Revocation / Reinstall:** Removing or overwriting a device document changes the fingerprint, triggering a **TOFU key-change warning banner** on peers' devices until re-verified.

## 4. Message Flow & Anti-Downgrade Rules

1. **Sending:**
   - Generates a deterministic `clientMessageId` used as the Firestore document ID (idempotent retries never create duplicates).
   - Fetches every recipient's public device bundles from `/users/{uid}/e2eDevices/`.
   - When all peers have bundles, encrypts the message independently for every target device plus the sender's own device.
   - Writes `body = "[Encrypted message]"`, `encrypted = true`, `encryptionProtocol = "TINK_HPKE_V1"`, `cipherEnvelopes`, and `signature` to Firestore.
   - Updates `lastMessagePreview = "Encrypted message"` and sends a redacted notification preview (`"Encrypted message"`).
   - **Anti-Downgrade:** Once a conversation is marked `encrypted = true`, both client code and `firestore.rules` block downgrading `encrypted` back to `false` or storing plaintext in an encrypted message.
2. **Receiving:**
   - Fetches the sender's public device bundle (cached in memory; refreshed once on verification mismatch).
   - Verifies the Ed25519 signature and checks TOFU fingerprint pinning.
   - Decrypts this device's HPKE ciphertext with matching AAD.
   - If the sender's identity key changed since the last pinned message, surfaces `KeyChanged` warning banner.
   - If decryption fails or this device lacks an envelope, shows `e2ee_decrypt_error` safely without crashing or leaking raw ciphertext.
4. **Encrypted Chat Media (`IMAGE` / `AUDIO`):**
   - Media bytes (compressed JPEG images and 32 kbps AAC voice notes, `<= 360 KB` plaintext) are encrypted on-device with a fresh random **256-bit AES key** and **96-bit GCM IV** via `ChatMediaCrypto` (`AES/GCM/NoPadding`) with AAD `"momenta_media|v1|<conversationId>|<mediaId>|<senderUid>|<mediaKind>"`.
   - Ciphertext bytes (`application/octet-stream`) are stored in `/conversations/{conversationId}/media/{mediaId}` (size-capped `<= 500 KB`, member-gated, no listing).
   - The AES content key, IV, mime type, duration/dimensions, and optional caption are serialized into `ChatMediaEnvelopeMeta` JSON and wrapped INSIDE the existing `TINK_HPKE_V1` `cipherEnvelopes` + Ed25519 `signature`. Parent messages carry only `[Encrypted image]` or `[Encrypted voice note]` placeholders so Firestore and FCM never receive media keys or captions.

## 5. Threat Model & Honest Limitations

- **Protected against:** Passive Firestore database inspection, leaked push notification previews, unauthorized third-party accounts reading envelopes, ciphertext tampering, cross-conversation replay, accidental downgrade to plaintext.
- **Honest limitations:**
  - `TINK_HPKE_V1` uses ephemeral per-message X25519 encapsulation with static recipient device keys. It does **not** implement Signal's stateful **Double Ratchet** (per-message symmetric key ratcheting with post-compromise healing if a device's Keystore-wrapped private key is later extracted).
  - Messages sent before a new device publishes its public bundle cannot be decrypted on that new device (`MissingSession`) because the server has no plaintext copy.
  - Shared Moment cards (`MOMENT_SHARE`) share public/non-private Moment metadata references while encrypting any accompanying note text; `PRIVATE` Moments cannot be shared in chat.
  - Chat media attachments use Spark-free Firestore media subcollection documents capped at `360 KB` plaintext (`500 KB` ciphertext) rather than multi-megabyte Cloud Storage blobs until Blaze Storage is provisioned.

