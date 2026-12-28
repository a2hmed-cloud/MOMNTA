# MOMENTA Silent-Capable Automatic Update Architecture

## Overview

MOMENTA uses a battery-conscious, security-first self-update system distributed via:

- **Manifest host (static JSON):** GitHub Pages (`https://a2hmed-cloud.github.io/MOMNTA/update.json`)
- **APK distribution:** GitHub Releases (`https://github.com/a2hmed-cloud/MOMNTA/releases/download/<tag>/<file>.apk`)
- **NO periodic WorkManager polling, NO background services, NO wake locks.**

Checks run only when the app starts/foregrounds (`MainActivity.onStart()`), strictly limited to:
- **At most once per app session**, and
- **A persisted 6-hour cooldown** stored in DataStore (`update_last_check_epoch_ms`), with HTTP `ETag` / `If-None-Match` conditional requests.
- Manual **"Check for updates"** in Settings bypasses the cooldown and refreshes the manifest immediately.

---

## Manifest Schema (`docs/update.json`)

```json
{
  "packageName": "com.aistudio.momenta.lvngmt",
  "versionCode": 201,
  "versionName": "1.1.0",
  "targetSdk": 37,
  "minSupportedAndroidApi": 24,
  "apkUrl": "https://github.com/a2hmed-cloud/MOMNTA/releases/download/v1.1.0/MOMENTA-v1.1.0.apk",
  "sha256": "<64 lowercase hex chars>",
  "sizeBytes": 12345678,
  "releaseNotes": "...",
  "releaseNotesAr": "...",
  "releaseNotesArEg": "...",
  "publishedAt": "2026-12-28T00:00:00Z"
}
```

Use `scripts/generate_update_manifest.sh` (or `.github/workflows/publish-update.yml`) to generate a verified manifest directly from the signed APK using `aapt2`, `apksigner`, and `sha256sum`. The script fails closed on any package, version, URL, or certificate mismatch.

---

## Mandatory Security Checks (Pre-Install)

Before handing any APK to Android `PackageInstaller`, `ApkSecurityVerifier` verifies the downloaded bytes on disk (never trusting manifest claims alone):

1. **HTTPS & Host Allowlist:** Only allowlisted HTTPS hosts (`a2hmed-cloud.github.io` for manifest; `github.com/*/releases/download/*.apk`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com` for APKs). Every HTTP redirect hop (max 5) is validated manually (`instanceFollowRedirects = false`).
2. **Exact File Size:** Rejects mismatches and caps total download size at 250 MB.
3. **Streaming SHA-256 Checksum:** Constant-time comparison against the manifest SHA-256 digest.
4. **Package Identity:** Parsed archive `packageName` must equal `com.aistudio.momenta.lvngmt`.
5. **Anti-Downgrade:** Incoming `versionCode` must be strictly greater than installed `BuildConfig.VERSION_CODE`.
6. **Dual Certificate Pinning:** The incoming APK signing certificate SHA-256 must match **BOTH**:
   - The running installed app's OS-verified signing certificate, **AND**
   - The pinned allowlist in `BuildConfig.TRUSTED_SIGNING_CERT_SHA256`.
   This strictly prevents cross-key acceptance, tampered APKs, and downgrade attacks.
7. **Re-Verification Before Session Commit:** `MomentaUpdateManager.installVerifiedUpdateNow()` re-verifies the APK on disk immediately before opening the `PackageInstaller` session.
8. **Cleanup:** `UpdateReplacedReceiver` cleans `filesDir/updates/` after `ACTION_MY_PACKAGE_REPLACED`.

---

## Critical Signing Certificate Discrepancy (Action Required)

During implementation, two different signing certificate SHA-256 digests were found in this repository:

| Source | SHA-1 | SHA-256 |
| --- | --- | --- |
| Local `debug.keystore`, `app/google-services.json`, `docs/SIGNING_AND_UPDATES.md` | `AF:CA:FC:F9:85:CB:3C:4E:57:A5:B4:4E:08:CB:24:52:CC:0E:43:25` | `FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8` |
| `.github/workflows/android-build.yml` (`EXPECTED_SHA1` / `EXPECTED_SHA256`) | `61:00:1A:B8:B1:90:EC:B0:91:6A:2B:1C:92:25:07:DD:F3:9B:83:3D` | `05:36:7D:DE:EF:5A:EB:75:7B:39:12:53:4C:49:13:E7:7F:57:76:7A:4B:0A:52:F4:2D:01:C0:F9:9A:2D:8D:FC` |

Because `ApkSecurityVerifier.verifyParsedApk()` requires the APK to match **both** the installed app's running certificate and the pinned allowlist, cross-key updates are **always rejected**. Before publishing releases, confirm which single permanent keystore is installed on your users' devices and set:
- GitHub repository variable `MOMENTA_EXPECTED_CERT_SHA256` to that single digest.
- Gradle property `MOMENTA_TRUSTED_CERT_SHA256` (optional override) to that single digest.
- `app/google-services.json` SHA-1/SHA-256 in Firebase Console if using Google Sign-In.

---

## Silent-Capable Installation & OS Limitations

MOMENTA uses Android's native `PackageInstaller` API with `SessionParams.setRequireUserAction(USER_ACTION_NOT_REQUIRED)` on API 31+ and `setRequestUpdateOwnership(true)` on API 34+.

- `UPDATE_PACKAGES_WITHOUT_USER_ACTION` has protection level `normal` in AOSP (granted at install time), **not** `signature|privileged`.
- Android **still enforces** strict OS rules before allowing prompt-free updates:
  1. Device runs **Android 12 (API 31) or higher**.
  2. User grants **"Install unknown apps"** (`REQUEST_INSTALL_PACKAGES`) for MOMENTA.
  3. Incoming APK `targetSdk` meets the OS threshold:
     - Android 12 (API 31–32): `targetSdk >= 29`
     - Android 13 (API 33): `targetSdk >= 30`
     - Android 14 (API 34): `targetSdk >= 31`
     - Android 15 (API 35): `targetSdk >= 33`
     - Android 16+ (API 36+): `targetSdk >= 34`
  4. **Installer-of-record / update owner identity:** When MOMENTA is first sideloaded from a browser or file manager, that browser/file manager is recorded as the installer-of-record — **not MOMENTA**. Therefore, the first update will typically return `STATUS_PENDING_USER_ACTION` and show Android's official confirmation prompt.
- MOMENTA **never** uses root, exploits, hidden APIs, or device-owner privileges. When Android returns `STATUS_PENDING_USER_ACTION`, the UI gracefully displays the official Android confirmation flow without losing data.

---

## Google Play Policy Warning

`REQUEST_INSTALL_PACKAGES` is a **restricted, high-risk permission** under Google Play Developer Program policies. This direct APK self-updater is strictly intended for **sideloaded / GitHub Releases distribution**. If you ever publish MOMENTA on Google Play, remove `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, and the self-updater from the Play Store build (use Play In-App Updates instead).

---

## Battery & Network Policy

- Zero periodic `WorkManager` jobs, zero foreground/background services, zero wake locks.
- Resumable HTTP `Range` downloads stored inside `filesDir/updates/` (`momenta-update-<versionCode>.apk.part`).
- Skips re-downloading if a matching verified APK already exists on disk.
- Unmetered Wi-Fi is required by default; users may opt into mobile data in **Settings -> App Updates**.

---

## Physical-Device Verification Checklist

Because this container has no physical Android device or emulator/ADB, run these checks on real hardware before releasing to users:

1. Install base signed APK (v1) via browser/file manager and verify `pm dump com.aistudio.momenta.lvngmt` install source.
2. Host valid `update.json` on GitHub Pages pointing to v2 APK signed with the **same** keystore.
3. Launch MOMENTA; verify single check on start and no repeated network calls when switching apps inside 6 hours.
4. Confirm Settings -> **Check for updates** bypasses cooldown and displays release notes in English, Standard Arabic (RTL), and Egyptian Arabic (RTL).
5. Toggle mobile data off on cellular: verify status shows **Waiting for Wi-Fi**; toggle on: verify download resumes cleanly.
6. Interrupt Wi-Fi mid-download, restore Wi-Fi, tap **Resume / Retry**, and verify partial `.part` file resumes without restarting from 0%.
7. Verify first update from browser-installed v1 surfaces Android confirmation (`STATUS_PENDING_USER_ACTION`) when installer-of-record doesn't match, then preserves all app data/login after update.
8. Verify subsequent update (v2 -> v3) behavior with `setRequireUserAction(USER_ACTION_NOT_REQUIRED)` on Android 12, 13, 14, and 15+ devices.
9. Test rejection of a tampered APK (1 flipped byte), a lower `versionCode` APK, and a mismatched signing key APK — confirm all fail closed and delete the bad file.
10. Verify `filesDir/updates/` is cleaned automatically after `ACTION_MY_PACKAGE_REPLACED`.
