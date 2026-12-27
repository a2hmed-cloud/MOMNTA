# MOMENTA — Testing Strategy

## Layers
1. **Firestore Security Rules (`firestore.test.js`):** Executed against the local Firestore emulator (port `8085`) via `@firebase/rules-unit-testing` and `node:test`. Verifies:
   - Unauthenticated denial across all collections
   - PII isolation on `/users/{userId}/private/info`
   - Moment Mixed Access visibility & owner immutability
   - Archive Consent lock (owner CANNOT override a contributor's `archiveConsent`)
   - Terminal `ARCHIVED` lock (no new Contributions allowed after archiving)
   - Conversation participant isolation & message sender immutability
   - Query filter alignment (`where("visibility", "==", "PUBLIC")`, `where("memberUids", "array-contains", uid)`)
2. **Unit Tests (JUnit):** Validate `PulseRankingEngine` explainable scoring, diversity capping, Moment lifecycle state transition guards, and input bounds aligned with `firestore.rules`.
3. **Compilation & Build Verification:** `./gradlew :app:compileDebugKotlin` and `compile_applet` (debug APK assembly).
4. **Code-to-Rules Parity Audit:** Manual 1:1 check of collection paths, field names, null-omission (`.filterValues { it != null }`), `@DocumentId`, `@Keep`, server timestamps, and `handleFirestoreError`.
