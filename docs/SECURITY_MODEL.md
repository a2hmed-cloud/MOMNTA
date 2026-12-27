# MOMENTA — Security Model

## Zero-Trust Posture
1. **Default Deny:** Top-level `match /{document=**} { allow read, write: if false; }` safety net.
2. **Authentication Gate:** Every read and write requires `request.auth != null` via Google Sign-In (`GetSignInWithGoogleOption`). No anonymous or unauthenticated access.
3. **PII Split Collection:** `/users/{userId}/private/info` is readable and writable exclusively by `request.auth.uid == userId`. Public hybrid profile (`/users/{userId}`) holds no email, phone, or real legal name.
4. **Mixed Access Enforcement:**
   - Visibility (`PUBLIC`, `CONNECTIONS`, `PRIVATE`, `INVITE_ONLY`) is verified on Moment reads and contribution reads.
   - Participation (`OPEN`, `APPROVAL_REQUIRED`, `VIEW_ONLY`, `OWNER_AND_MODS`) is validated independently of visibility.
   - Queries explicitly filter visibility/ownership (`whereEqualTo` / `whereArrayContains`) because Firestore rules are not filters.
5. **Individual Archive Consent Lock:**
   - Only `resource.data.authorId == request.auth.uid` can update `archiveConsent` on a Contribution or respond to `/archiveRequests/{contributorId}`.
   - Moment owners and moderators are **mathematically blocked** by `firestore.rules` from modifying another contributor's `archiveConsent`.
6. **Terminal Lifecycle Lock:** Once a Moment reaches `ARCHIVED`, `firestore.rules` blocks new Contributions and blocks edits to its lifecycle or core content.
7. **Input Bounds & Immutability:** Every string field enforces `.size()`, every document ID validates `^[a-zA-Z0-9_\-]+$`, `createdAt` / `ownerId` / `authorId` are immutable on update, and timestamps check `is timestamp && <= request.time`.
8. **AI Safety:** App Check protects Firebase AI Logic. AI suggestions are stateless previews and never write to Firestore without explicit user confirmation.
