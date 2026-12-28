# MOMENTA — Security Model

## Core Principles
1. **Default-deny everywhere:** Both `firestore.rules` and `storage.rules` terminate in `match ... { allow read, write: if false; }`.
2. **Authentication is never authorization:** Signing in only identifies `request.auth.uid`; private content requires ownership, explicit invitation, accepted connection edge, or participant membership.
3. **Decoupled Mixed Access:** Viewing a Moment (`PUBLIC`, `CONNECTIONS`, `INVITE_ONLY`, `PRIVATE`) never grants contribution rights (`OPEN`, `APPROVAL_REQUIRED`, `VIEW_ONLY`, `OWNER_AND_MODS`).
4. **Real connection edge verification:** `CONNECTIONS` visibility checks `exists()` and `get()` on `/connections/{canonicalEdgeId(ownerId, uid)}` requiring `status == 'ACCEPTED'`. Random/non-canonical edge IDs and `PENDING` requests are rejected.
5. **Bidirectional blocking:** `isNotBlocked(a, b)` checks both `{a}_{b}` and `{b}_{a}` under `/blocks/`. Blocks override Moment views (non-owners), connection requests, 1:1 conversations, messages, and notifications.
6. **Individual Archive Consent lock:** Only `existing().authorId == request.auth.uid` can update `archiveConsent` on a contribution or `status` on `/archiveRequests/{contributorId}`. Owners and moderators are strictly denied overriding another person's decision.
7. **Terminal `ARCHIVED` immutability:** Once `lifecycle == 'ARCHIVED'`, Moment metadata edits, new contributions, contribution edits, and deletions are blocked.
8. **Server-only consolidated archive:** `/moments/{momentId}/archiveSnapshot/{docId}` has `allow write: if false;` — writable solely by trusted Cloud Functions (`finalizeMomentArchive`) via Admin SDK.
9. **PII & Token Separation:** Email/realName/privacy preferences live in owner-only `/users/{uid}/private/info`. FCM tokens live in owner-only `/users/{uid}/fcmTokens/{sha256Prefix}` so raw tokens are never exposed or used as document paths.
10. **Privacy-safe notifications:** `onNotificationCreated` checks `notificationsEnabled` and redacts titles/bodies whenever the target Moment is not `PUBLIC`. `MomentaMessagingService` uses `VISIBILITY_PRIVATE` lock-screen visibility.
11. **Zero secrets in source:** API keys and Firebase configs are excluded from logs and CI output; GitHub Actions decodes `GOOGLE_SERVICES_JSON_BASE64` securely at build time.

## Automated Verification
All security invariants are verified locally:
```bash
# Firestore Rules Emulator (12/12 passing)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# Storage Rules Emulator (6/6 passing)
firebase emulators:exec --only storage --project gen-lang-client-0450423666 "node --test storage.test.js"

# Cloud Functions helper invariants (7/7 passing)
node --test functions/test/helpers.test.js

# Smart Link Gateway URL, zip-slip, and rate-limit invariants (5/5 passing)
npm --prefix web test
```

## Named-Database Storage & Smart Link Privacy
- `storage.rules` restricts direct reads of `/moments/{momentId}/media/*` and `/users/{userId}/covers/*` strictly to the owner because Storage Rules `firestore.get()` cannot inspect MOMENTA's named Firestore database.
- Trusted non-owner media access is brokered by the Cloud Function `getMomentMediaAccess` (verifies `canViewMoment` + bidirectional blocks + path traversal guard → 15-minute signed read URL).
- `web/src/lib/firebase-admin.ts` enforces strict `PUBLIC`-only projection; non-public Moments return `{ status: "restricted" }` with zero restricted fields in HTML, RSC payloads, Open Graph tags, or Twitter cards.
- `web/src/lib/github-apk.ts` keeps `GITHUB_ACTIONS_TOKEN` strictly server-side, validates artifact expiration, blocks zip-slip paths, restricts extracted entries to `.apk`, and caps archive size at 150 MB.

## End-to-End Encrypted Messaging (`TINK_HPKE_V1`)
- Implemented with **Google Tink (`com.google.crypto.tink:tink-android:1.24.0`, Apache-2.0)** using **HPKE (RFC 9180)** (`DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM`) + **Ed25519** signatures + `AndroidKeysetManager` wrapped by Android Keystore. See `docs/E2EE_ARCHITECTURE.md` for full threat model and limitations (does not claim Signal Double Ratchet).
- `/users/{userId}/e2eDevices/{deviceId}` enforces strict `hasOnly(...)` accepting **public keys and SHA-256 fingerprint only** — private keys are rejected at the rule layer and never leave Android Keystore.
- `firestore.rules` enforces ciphertext-only `body == '[Encrypted message]'` when `encrypted == true`, immutable message envelopes (`update` restricted to `readByUids`), and **anti-downgrade** on encrypted conversations.
- Reports submitted from chat never attach decrypted message plaintext automatically.

## Remaining External Security Steps
- Deploy tightened `storage.rules` (`firebase deploy --only storage`).
- Compile & deploy Cloud Functions (`functions/src/index.ts`) including `getMomentMediaAccess`.
- Configure `DEBUG_KEYSTORE_BASE64`, `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64`, and read-only `GITHUB_ACTIONS_TOKEN` in GitHub/Vercel secrets.

