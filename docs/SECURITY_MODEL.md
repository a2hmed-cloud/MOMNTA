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
All Firestore invariants are tested in `firestore.test.js` against the local Firebase Firestore Emulator (12/12 passing):
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## Known Security Follow-Ups
- Deploy `storage.rules` and implement signed-URL gating for private Moment media because MOMENTA uses a named Firestore database.
- Add automated Storage Rules emulator tests.
- Deploy Cloud Functions (`functions/src/index.ts`) and test callable functions with `firebase-functions-test`.
