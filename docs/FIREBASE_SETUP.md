# MOMENTA — Firebase Setup & External Configuration Guide

## Current Provisioned Project
- **Project ID:** `gen-lang-client-0450423666`
- **Named Firestore Database ID:** `ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358`
- **Android Application ID:** `com.aistudio.momenta.lvngmt`
- **Auth Provider (Active):** Google Sign-In (`GetSignInWithGoogleOption` via Credential Manager)

---

## Manual External Steps Required in Firebase Console

### 1. Firebase Storage (Required for Photo Covers & Image Contributions)
1. Open Firebase Console -> **Storage** -> **Get started**.
2. Choose a region matching your Firestore database.
3. Deploy rules from the repo root:
   ```bash
   firebase deploy --only storage
   ```
4. **Private Media Note:** MOMENTA uses a named Firestore database (`ai-studio-android-momenta-...`). Standard `storage.rules` cross-service `firestore.get()` targets `(default)`. For strict per-Moment private media access control in production, route downloads through a Cloud Function issuing short-lived signed URLs after verifying `canViewMomentData`.

### 2. Cloud Functions (Required for Server-Side Archive Snapshot & Push Dispatch)
1. Ensure the project is on the **Blaze** (pay-as-you-go) plan.
2. Install dependencies & build locally:
   ```bash
   cd functions
   npm install
   npm run build
   ```
3. Deploy:
   ```bash
   firebase deploy --only functions
   ```
4. Deployed functions:
   - `initiateArchiveWorkflow`
   - `recordArchiveConsent`
   - `finalizeMomentArchive`
   - `onNotificationCreated`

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
