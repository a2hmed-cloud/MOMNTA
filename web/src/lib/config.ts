/**
 * Centralized configuration & URL builders for MOMENTA Smart Link Gateway.
 * `NEXT_PUBLIC_SITE_URL` is the single source of truth for canonical URLs,
 * Open Graph tags, Twitter cards, App Links, and redirects.
 */

export const DEFAULT_SITE_URL = "https://momnta.vercel.app";
export const DEFAULT_ANDROID_PACKAGE = "com.aistudio.momenta.lvngmt";
export const DEFAULT_DEBUG_SHA256 =
  "FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8";
export const DEFAULT_CI_DEBUG_SHA256 =
  "05:36:7D:DE:EF:5A:EB:75:7B:39:12:53:4C:49:13:E7:7F:57:76:7A:4B:0A:52:F4:2D:01:C0:F9:9A:2D:8D:FC";
export const DEFAULT_DATABASE_ID =
  "ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358";
export const DEFAULT_PROJECT_ID = "gen-lang-client-0450423666";

const SAFE_MOMENT_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
const SHA256_FINGERPRINT_REGEX = /^([0-9A-F]{2}:){31}[0-9A-F]{2}$/i;

export function normalizeSiteUrl(raw?: string): string {
  const candidate = (raw || DEFAULT_SITE_URL).trim().replace(/\/+$/, "");
  try {
    const parsed = new URL(candidate);
    if (parsed.protocol !== "https:") {
      throw new Error("NEXT_PUBLIC_SITE_URL must use HTTPS.");
    }
    return parsed.origin;
  } catch {
    return DEFAULT_SITE_URL;
  }
}

export function getSiteUrl(): string {
  return normalizeSiteUrl(process.env.NEXT_PUBLIC_SITE_URL);
}

export function isValidMomentId(raw: unknown): raw is string {
  return typeof raw === "string" && SAFE_MOMENT_ID_REGEX.test(raw.trim());
}

export function getMomentCanonicalUrl(momentId: string): string {
  return `${getSiteUrl()}/moment/${encodeURIComponent(momentId)}`;
}

export function getMomentAppSchemeUrl(momentId: string): string {
  return `momenta://moment/${encodeURIComponent(momentId)}`;
}

export function getLatestApkDownloadUrl(): string {
  return `${getSiteUrl()}/api/apk/latest`;
}

export function getAndroidPackageName(): string {
  return (process.env.ANDROID_PACKAGE_NAME || DEFAULT_ANDROID_PACKAGE).trim();
}

export function getApprovedSha256Fingerprints(): string[] {
  const candidates = [
    process.env.ANDROID_DEBUG_SHA256 || DEFAULT_DEBUG_SHA256,
    DEFAULT_CI_DEBUG_SHA256,
    process.env.ANDROID_RELEASE_SHA256 || "",
  ];
  const unique = new Set<string>();
  for (const raw of candidates) {
    const normalized = raw.trim().toUpperCase();
    if (SHA256_FINGERPRINT_REGEX.test(normalized)) {
      unique.add(normalized);
    }
  }
  return Array.from(unique);
}

export function getGitHubApkConfig() {
  return {
    token: (process.env.GITHUB_ACTIONS_TOKEN || "").trim(),
    owner: (process.env.GITHUB_REPO_OWNER || "a2hmed-cloud").trim(),
    repo: (process.env.GITHUB_REPO_NAME || "MOMNTA").trim(),
    workflowFile: (process.env.GITHUB_WORKFLOW_FILE || "android-build.yml").trim(),
    branch: (process.env.GITHUB_WORKFLOW_BRANCH || "main").trim(),
    artifactName: (process.env.GITHUB_ARTIFACT_NAME || "MOMENTA-debug-APK").trim(),
  };
}

export function getFirebaseAdminConfig() {
  return {
    projectId: (process.env.FIREBASE_PROJECT_ID || DEFAULT_PROJECT_ID).trim(),
    databaseId: (process.env.FIREBASE_DATABASE_ID || DEFAULT_DATABASE_ID).trim(),
    serviceAccountJson: (process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim(),
    serviceAccountBase64: (process.env.FIREBASE_SERVICE_ACCOUNT_JSON_BASE64 || "").trim(),
    clientEmail: (process.env.FIREBASE_CLIENT_EMAIL || "").trim(),
    privateKey: (process.env.FIREBASE_PRIVATE_KEY || "").replace(/\\n/g, "\n").trim(),
  };
}

export function isFirebaseAdminConfigured(): boolean {
  const cfg = getFirebaseAdminConfig();
  return Boolean(
    cfg.serviceAccountJson ||
      cfg.serviceAccountBase64 ||
      (cfg.clientEmail && cfg.privateKey)
  );
}

export function isApkProxyConfigured(): boolean {
  return Boolean(getGitHubApkConfig().token);
}

export function isSafeHttpImageUrl(raw: unknown): raw is string {
  if (typeof raw !== "string") return false;
  const trimmed = raw.trim();
  if (!trimmed.startsWith("https://")) return false;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === "https:";
  } catch {
    return false;
  }
}

export function isSafeZipEntryPath(entryName: string): boolean {
  if (!entryName || entryName.length > 260) return false;
  if (entryName.startsWith("/") || entryName.startsWith("\\")) return false;
  if (entryName.includes("..") || entryName.includes("\\") || entryName.includes("\0")) {
    return false;
  }
  return entryName.toLowerCase().endsWith(".apk");
}
