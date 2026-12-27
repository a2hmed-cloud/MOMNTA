import { cert, getApps, initializeApp, type ServiceAccount } from "firebase-admin/app";
import { getFirestore, type Firestore } from "firebase-admin/firestore";
import {
  getFirebaseAdminConfig,
  isFirebaseAdminConfigured,
  isSafeHttpImageUrl,
  isValidMomentId,
} from "./config";

/**
 * Strictly SERVER-ONLY Firebase Admin SDK access for public Moment previews.
 * Targets MOMENTA's named Firestore database.
 *
 * SECURITY INVARIANT:
 * Non-public Moments (CONNECTIONS, INVITE_ONLY, PRIVATE) MUST return
 * `{ status: "restricted" }` with ZERO content fields so no sensitive data
 * can ever enter SSR HTML, RSC payloads, Open Graph tags, or Twitter cards.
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

let cachedDb: Firestore | null = null;

function parseServiceAccount(): ServiceAccount | null {
  const cfg = getFirebaseAdminConfig();
  if (cfg.serviceAccountBase64) {
    try {
      const json = Buffer.from(cfg.serviceAccountBase64, "base64").toString("utf8");
      const parsed = JSON.parse(json) as {
        project_id?: string;
        client_email?: string;
        private_key?: string;
      };
      if (parsed.client_email && parsed.private_key) {
        return {
          projectId: parsed.project_id || cfg.projectId,
          clientEmail: parsed.client_email,
          privateKey: parsed.private_key.replace(/\\n/g, "\n"),
        };
      }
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

function getNamedFirestore(): Firestore | null {
  if (cachedDb) return cachedDb;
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
  cachedDb = getFirestore(app, cfg.databaseId);
  return cachedDb;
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

    // Never leak Storage URLs belonging to private paths; only allow safe HTTPS URLs.
    const rawCover = data.coverKey ?? data.coverUrl ?? null;
    const coverUrl = isSafeHttpImageUrl(rawCover) ? rawCover : null;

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
