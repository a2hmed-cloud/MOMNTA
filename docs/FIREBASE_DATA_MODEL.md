# MOMENTA — Firestore Data Model

Database ID: resolved exclusively from `R.string.firestore_database_id` (named Firestore Enterprise database).

## Collection Hierarchy & Access Patterns

1. **`/users/{userId}`** — Public/hybrid profile visible to signed-in members (displayName, pseudonym, bio, interests, language, avatarUrl, stats counts, createdAt, updatedAt). No PII (email, real legal name, phone) is stored here.
2. **`/users/{userId}/private/info`** — Strict owner-only PII document (email, realName, activityVisibility, archiveDefaults, notificationPrefs).
3. **`/users/{userId}/saved/{momentId}`** — Owner-only saved Moments collection.
4. **`/users/{userId}/notifications/{notificationId}`** — Owner-only notifications (consent requests, connection requests, ripple attributions, messages).
5. **`/moments/{momentId}`** — Core living Moment document:
   - `ownerId`, `ownerDisplayName`, `ownerPseudonym`, `title`, `description`, `purpose`
   - `type`: `EXPRESSION | QUESTION | CREATION | DISCOVERY | CHALLENGE | GATHERING`
   - `visibility`: `PUBLIC | CONNECTIONS | PRIVATE | INVITE_ONLY`
   - `participation`: `OPEN | APPROVAL_REQUIRED | VIEW_ONLY | OWNER_AND_MODS`
   - `lifecycle`: `CREATED | ACTIVE | EVOLVING | CLOSING | ARCHIVED`
   - `tags` (bounded <= 8), `coverKey` (optional editorial art key / picked URI reference)
   - `originMomentId`, `originTitle`, `originOwnerId`, `rippleGeneration` (Ripple lineage)
   - `participantUids` (bounded <= 100 for query alignment; production scale migrates to subcollection + Cloud Functions)
   - `invitedUids` (bounded <= 50), `moderatorUids` (bounded <= 10)
   - `resonatedCount`, `contributionCount`, `remixCount`, `participantCount`
   - `createdAt`, `updatedAt` (server timestamps)
6. **`/moments/{momentId}/contributions/{contributionId}`** — Individual Contributions with owner-controlled archive consent:
   - `momentId`, `momentOwnerId`, `authorId`, `authorName`, `authorPseudonym`
   - `contentType`: `TEXT | STRUCTURED_ANSWER | LINK | IMAGE`
   - `body`, `linkUrl`, `imageUri`, `structuredPrompt`, `structuredAnswer`
   - `archiveConsent`: `PENDING | APPROVED | DECLINED`
   - `createdAt`, `updatedAt`
7. **`/moments/{momentId}/events/{eventId}`** — Chronological Moment lifecycle & activity history (created, evolved, closing, archived, remix).
8. **`/moments/{momentId}/resonances/{userId}`** — Per-user Resonance record (`userId`, `momentId`, `createdAt`).
9. **`/moments/{momentId}/archiveRequests/{contributorId}`** — Individual consent request created when owner initiates Closing (`momentId`, `momentOwnerId`, `contributorId`, `status`: `PENDING | APPROVED | DECLINED`, `createdAt`, `updatedAt`).
10. **`/connections/{connectionId}`** — Bidirectional connection request/edge (`requesterId`, `targetId`, `memberUids` [2 elements], `status`: `PENDING | ACCEPTED`, `createdAt`, `updatedAt`).
11. **`/blocks/{blockId}`** — Directional block record (`blockerId`, `blockedId`, `createdAt`). Document ID: `{blockerId}_{blockedId}`.
12. **`/reports/{reportId}`** — Write-only safety report (`reporterId`, `targetType`, `targetId`, `reason`, `status`, `createdAt`).
13. **`/conversations/{conversationId}`** — Independent of Moment lifecycle (`memberUids` [2..10], `title`, `lastMessagePreview`, `originMomentId`, `createdAt`, `updatedAt`).
14. **`/conversations/{conversationId}/messages/{messageId}`** — Direct messages with denormalized `memberUids` for rule-safe flat evaluation (`senderId`, `senderName`, `body`, `memberUids`, `readByUids`, `createdAt`).

## Denormalization & Cost Notes
- Subcollection `messages` denormalizes `memberUids` to avoid transitive `get()` lookups on every list/send.
- `users/{userId}` omits all PII; private email/settings live strictly in `users/{userId}/private/info`.
- All timestamps use `FieldValue.serverTimestamp()` on write and `ServerTimestampBehavior.ESTIMATE` on read.
- No unbounded arrays or raw JSON string blobs.
