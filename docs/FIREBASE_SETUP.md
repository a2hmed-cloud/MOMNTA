# MOMENTA — Firebase Setup & External Configuration Guide

## Current Provisioned Project
- **Project ID:** `gen-lang-client-0450423666`
- **Named Firestore Database ID:** `ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358`
- **Android Application ID:** `com.aistudio.momenta.lvngmt`
- **Auth Provider (Active):** Google Sign-In (`GetSignInWithGoogleOption` via Credential Manager)

---

## Manual External Steps Required in Firebase Console

### 1. Firebase Storage (Provisioned Bucket — Deploy Tightened Rules)
- Verified bucket in `app/google-services.json`: `gen-lang-client-0450423666.firebasestorage.app`
- Local rules suite verified (`6/6` passing via `firebase emulators:exec --only storage "node --test storage.test.js"`).
- Deploy the tightened `storage.rules` from the repo root:
  ```bash
  firebase deploy --only storage
  ```
- **Private Media Note:** Because MOMENTA uses a named Firestore database (`ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358`), direct reads of `/moments/{momentId}/media/*` and `/users/{userId}/covers/*` are restricted strictly to the owner. Non-owner reads use the trusted Cloud Function `getMomentMediaAccess` (15-minute signed read URL).

### 2. Cloud Functions (Required for Signed Media URLs, Archive Snapshot & Push Dispatch)
1. Ensure the project is on the **Blaze** (pay-as-you-go) plan.
2. Install dependencies, test helpers, and build locally:
   ```bash
   cd functions
   npm install
   npm run build
   npm test
   ```
3. Deploy:
   ```bash
   firebase deploy --only functions
   ```
4. Functions in `functions/src/index.ts`:
   - `getMomentMediaAccess` (signed-URL broker enforcing Mixed Access & bidirectional blocks on named DB)
   - `initiateArchiveWorkflow` (batch-read idempotent closing workflow, chunked under 500 ops)
   - `recordArchiveConsent` (strictly author-scoped consent update)
   - `finalizeMomentArchive` (read-only snapshot containing `APPROVED` contributions only)
   - `onNotificationCreated` (privacy-safe fail-closed FCM dispatch)

### 3. Firebase Cloud Messaging (FCM)
1. Ensure Cloud Messaging API (V1) is enabled in Google Cloud Console for `gen-lang-client-0450423666`.
2. Deploy `onNotificationCreated` Cloud Function (Step 2).
3. Test on a physical Android device (or Play Services emulator) with notifications permitted.

### 4. Composite Firestore Indexes
Create composite indexes if Firestore logs a direct index URL for production queries:
- Collection `moments`: `originMomentId` (ASC) + `visibility` (ASC) — used by `observeRippleBranches`.

### 5. Release App Check & Keystore Fingerprints
- Add your **release** keystore SHA-1 and SHA-256 fingerprints in **Firebase Console -> Project Settings -> Your apps -> Android (`com.aistudio.momenta.lvngmt`)**.
- Configure **Play Integrity** or release **reCAPTCHA Enterprise** site key for release builds (debug builds use App Check Debug Provider automatically).

### 6. Optional Email/Password Authentication
- Currently **disabled** by AI Studio's default provisioning. If you decide to support Email/Password sign-in and password reset outside AI Studio, enable **Email/Password** in **Firebase Console -> Authentication -> Sign-in method** before adding email auth code.
