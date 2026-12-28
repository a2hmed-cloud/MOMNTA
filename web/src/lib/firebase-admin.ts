import { cert, getApps, initializeApp, type App, type ServiceAccount } from "firebase-admin/app";
import { getAuth, type Auth } from "firebase-admin/auth";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import { getMessaging, type Messaging } from "firebase-admin/messaging";
import {
  getFirebaseAdminConfig,
  getSiteUrl,
  isFirebaseAdminConfigured,
  isSafeHttpImageUrl,
  isValidMomentId,
} from "./config";

/**
 * Strictly SERVER-ONLY Firebase Admin SDK access for public Moment previews
 * and authenticated FCM notification dispatching.
 * Targets MOMENTA's named Firestore database.
 *
 * SECURITY INVARIANT:
 * Non-public Moments (CONNECTIONS, INVITE_ONLY, PRIVATE) MUST return
 * `{ status: "restricted" }` with ZERO content fields so no sensitive data
 * can ever enter SSR HTML, RSC payloads, Open Graph tags, Twitter cards, or lockscreen pushes.
 */

export interface PublicMomentPreview {
  id: string;
  title: string;
  description: string;
  purpose: string;
  type: string;
  lifecycle: string;
  creatorName: string;
  coverUrl: string | null;
  tags: string[];
  contributionCount: number;
  resonanceCount: number;
}

export type MomentPreviewResult =
  | { status: "public"; moment: PublicMomentPreview }
  | { status: "restricted" }
  | { status: "not_found" }
  | { status: "invalid_id" }
  | { status: "unconfigured" }
  | { status: "error" };

let cachedApp: App | null = null;
let cachedDb: Firestore | null = null;
let cachedAuth: Auth | null = null;
let cachedMessaging: Messaging | null = null;

function parseServiceAccountFromJson(rawJson: string, fallbackProjectId: string): ServiceAccount | null {
  try {
    const parsed = JSON.parse(rawJson) as {
      project_id?: string;
      client_email?: string;
      private_key?: string;
    };
    if (parsed.client_email && parsed.private_key) {
      return {
        projectId: parsed.project_id || fallbackProjectId,
        clientEmail: parsed.client_email,
        privateKey: parsed.private_key.replace(/\\n/g, "\n"),
      };
    }
  } catch {
    return null;
  }
  return null;
}

function parseServiceAccount(): ServiceAccount | null {
  const cfg = getFirebaseAdminConfig();
  if (cfg.serviceAccountJson) {
    const parsed = parseServiceAccountFromJson(cfg.serviceAccountJson, cfg.projectId);
    if (parsed) return parsed;
  }
  if (cfg.serviceAccountBase64) {
    if (cfg.serviceAccountBase64.startsWith("{")) {
      const parsed = parseServiceAccountFromJson(cfg.serviceAccountBase64, cfg.projectId);
      if (parsed) return parsed;
    }
    try {
      const json = Buffer.from(cfg.serviceAccountBase64, "base64").toString("utf8");
      const parsed = parseServiceAccountFromJson(json, cfg.projectId);
      if (parsed) return parsed;
    } catch {
      return null;
    }
  }
  if (cfg.clientEmail && cfg.privateKey) {
    return {
      projectId: cfg.projectId,
      clientEmail: cfg.clientEmail,
      privateKey: cfg.privateKey,
    };
  }
  return null;
}

function getAdminApp(): App | null {
  if (cachedApp) return cachedApp;
  if (!isFirebaseAdminConfigured()) return null;

  const cfg = getFirebaseAdminConfig();
  const existing = getApps()[0];
  const app =
    existing ??
    (() => {
      const sa = parseServiceAccount();
      if (!sa) return null;
      return initializeApp({
        credential: cert(sa),
        projectId: sa.projectId || cfg.projectId,
      });
    })();

  if (!app) return null;
  cachedApp = app;
  return cachedApp;
}

export function getNamedFirestore(): Firestore | null {
  if (cachedDb) return cachedDb;
  const app = getAdminApp();
  if (!app) return null;
  const cfg = getFirebaseAdminConfig();
  cachedDb = getFirestore(app, cfg.databaseId);
  return cachedDb;
}

export function getAdminAuth(): Auth | null {
  if (cachedAuth) return cachedAuth;
  const app = getAdminApp();
  if (!app) return null;
  cachedAuth = getAuth(app);
  return cachedAuth;
}

export function getAdminMessaging(): Messaging | null {
  if (cachedMessaging) return cachedMessaging;
  const app = getAdminApp();
  if (!app) return null;
  cachedMessaging = getMessaging(app);
  return cachedMessaging;
}

function resolvePublicCoverUrl(rawCover: unknown): string | null {
  if (typeof rawCover !== "string") return null;
  const trimmed = rawCover.trim();
  if (trimmed.startsWith("fs-media://")) {
    const parts = trimmed.slice("fs-media://".length).split("/");
    if (parts.length === 2 && isValidMomentId(parts[0]) && isValidMomentId(parts[1])) {
      return `${getSiteUrl()}/api/media/${encodeURIComponent(parts[0])}/${encodeURIComponent(parts[1])}`;
    }
    return null;
  }
  return isSafeHttpImageUrl(trimmed) ? trimmed : null;
}

export async function fetchPublicMomentMedia(
  momentId: string,
  mediaId: string
): Promise<
  | { status: "ok"; contentType: string; bytes: Buffer }
  | { status: "restricted" }
  | { status: "not_found" }
  | { status: "unconfigured" }
  | { status: "error" }
> {
  if (!isValidMomentId(momentId) || !isValidMomentId(mediaId)) {
    return { status: "not_found" };
  }
  const db = getNamedFirestore();
  if (!db) return { status: "unconfigured" };
  try {
    const momentSnap = await db.collection("moments").doc(momentId.trim()).get();
    if (!momentSnap.exists) return { status: "not_found" };
    if (momentSnap.data()?.visibility !== "PUBLIC") {
      return { status: "restricted" };
    }
    const mediaSnap = await db
      .collection("moments")
      .doc(momentId.trim())
      .collection("media")
      .doc(mediaId.trim())
      .get();
    if (!mediaSnap.exists) return { status: "not_found" };
    const media = mediaSnap.data();
    const contentType = String(media?.contentType ?? "");
    const base64Data = String(media?.base64Data ?? "");
    if (!["image/jpeg", "image/webp"].includes(contentType) || !base64Data) {
      return { status: "not_found" };
    }
    const bytes = Buffer.from(base64Data, "base64");
    if (bytes.byteLength === 0 || bytes.byteLength > 550_000) {
      return { status: "not_found" };
    }
    return { status: "ok", contentType, bytes };
  } catch {
    return { status: "error" };
  }
}

export async function fetchMomentPreview(momentId: string): Promise<MomentPreviewResult> {
  if (!isValidMomentId(momentId)) {
    return { status: "invalid_id" };
  }

  const db = getNamedFirestore();
  if (!db) {
    return { status: "unconfigured" };
  }

  try {
    const snap = await db.collection("moments").doc(momentId.trim()).get();
    if (!snap.exists) {
      return { status: "not_found" };
    }

    const data = snap.data();
    if (!data || data.visibility !== "PUBLIC") {
      // Zero restricted fields leave this server module.
      return { status: "restricted" };
    }

    // Never leak Storage URLs belonging to private paths; allow safe HTTPS URLs or PUBLIC fs-media:// docs.
    const rawCover = data.coverKey ?? data.coverUrl ?? null;
    const coverUrl = resolvePublicCoverUrl(rawCover);

    const tags = Array.isArray(data.tags)
      ? data.tags
          .filter((t): t is string => typeof t === "string" && t.trim().length > 0)
          .slice(0, 6)
          .map((t) => t.trim().slice(0, 32))
      : [];

    const descriptionText =
      typeof data.description === "string" ? data.description.trim().slice(0, 280) : "";
    const purposeText =
      typeof data.purpose === "string" ? data.purpose.trim().slice(0, 180) : "";

    return {
      status: "public",
      moment: {
        id: snap.id,
        title: String(data.title || "Untitled Moment").trim().slice(0, 120),
        description: descriptionText,
        purpose: purposeText,
        type: String(data.type || "EXPRESSION").toUpperCase(),
        lifecycle: String(data.lifecycle || "ACTIVE").toUpperCase(),
        creatorName: String(data.ownerDisplayName || data.ownerPseudonym || "MOMENTA Member")
          .trim()
          .slice(0, 60),
        coverUrl,
        tags,
        contributionCount: Number.isFinite(data.contributionCount)
          ? Math.max(0, Number(data.contributionCount))
          : 0,
        resonanceCount: Number.isFinite(data.resonanceCount)
          ? Math.max(0, Number(data.resonanceCount))
          : 0,
      },
    };
  } catch (err) {
    // Log only non-PII diagnostic reason
    console.error(
      "[momenta-gateway] Firestore preview lookup failed:",
      err instanceof Error ? err.name : "UnknownError"
    );
    return { status: "error" };
  }
}
