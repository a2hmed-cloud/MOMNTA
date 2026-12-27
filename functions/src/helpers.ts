/**
 * Pure validation, privacy redaction, and authorization helpers for MOMENTA Cloud Functions.
 * Extracted for deterministic unit testing and strict zero-trust invariants.
 */

export const SAFE_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
export const SAFE_MEDIA_FILE_REGEX = /^[a-zA-Z0-9_-]{1,160}\.(jpg|jpeg|png|webp)$/;

export function isValidId(raw: unknown): raw is string {
  return typeof raw === "string" && SAFE_ID_REGEX.test(raw.trim());
}

export function canonicalEdgeId(uidA: string, uidB: string): string {
  const sorted = [uidA, uidB].sort();
  return `${sorted[0]}_${sorted[1]}`;
}

export function chunkArray<T>(items: T[], maxChunkSize: number): T[][] {
  if (maxChunkSize <= 0) {
    throw new Error("maxChunkSize must be positive");
  }
  const result: T[][] = [];
  for (let i = 0; i < items.length; i += maxChunkSize) {
    result.push(items.slice(i, i + maxChunkSize));
  }
  return result;
}

export interface MomentAccessInput {
  callerUid: string;
  ownerId: string;
  visibility: string;
  isConnected: boolean;
  isBlocked: boolean;
  isParticipantOrInvited: boolean;
}

/**
 * Mirrors MOMENTA's Firestore Security Rules for Mixed Access Moment viewing.
 * Fails closed on unknown visibility values or any bidirectional block.
 */
export function canViewMoment(input: MomentAccessInput): boolean {
  if (!input.callerUid || !input.ownerId) return false;
  if (input.callerUid === input.ownerId) return true;
  if (input.isBlocked) return false;

  switch (input.visibility) {
    case "PUBLIC":
      return true;
    case "CONNECTIONS":
      return input.isConnected;
    case "INVITE_ONLY":
      return input.isParticipantOrInvited;
    case "PRIVATE":
      return false;
    default:
      return false;
  }
}

/**
 * Validates that a requested Storage path belongs strictly to the authorized Moment
 * or the Moment owner's cover folder, blocking path traversal and arbitrary bucket reads.
 */
export function isAllowedMomentMediaPath(
  objectPath: string,
  momentId: string,
  ownerId: string
): boolean {
  if (!objectPath || typeof objectPath !== "string") return false;
  if (objectPath.includes("..") || objectPath.startsWith("/") || objectPath.includes("\\")) {
    return false;
  }
  const segments = objectPath.split("/");
  if (
    segments.length === 4 &&
    segments[0] === "moments" &&
    segments[1] === momentId &&
    segments[2] === "media" &&
    SAFE_MEDIA_FILE_REGEX.test(segments[3])
  ) {
    return true;
  }
  if (
    segments.length === 4 &&
    segments[0] === "users" &&
    segments[1] === ownerId &&
    segments[2] === "covers" &&
    SAFE_MEDIA_FILE_REGEX.test(segments[3])
  ) {
    return true;
  }
  return false;
}

export interface NotificationPayloadInput {
  kind: unknown;
  title: unknown;
  body: unknown;
  targetId: unknown;
  isPublicTarget: boolean;
}

/**
 * Privacy-safe FCM payload builder.
 * Always redacts titles and bodies for non-public or unverified Moment targets.
 */
export function buildSafeNotificationPayload(input: NotificationPayloadInput): {
  kind: string;
  momentId: string;
  isPrivate: "true" | "false";
  title: string;
  body: string;
} {
  const kind = typeof input.kind === "string" ? input.kind : "";
  const targetId = typeof input.targetId === "string" ? input.targetId : "";
  const isPrivate = kind !== "CONNECTION_REQUEST" && !input.isPublicTarget;

  return {
    kind,
    momentId: targetId,
    isPrivate: isPrivate ? "true" : "false",
    title: isPrivate
      ? "MOMENTA"
      : String(input.title ?? "MOMENTA").slice(0, 80),
    body: isPrivate
      ? "You have a new update inside a private Moment."
      : String(input.body ?? "").slice(0, 160),
  };
}

export interface ArchiveContributionSummary {
  id: string;
  archiveConsent: unknown;
}

/**
 * Enforces MOMENTA's individual archive consent invariant:
 * ONLY contributions explicitly marked APPROVED enter archiveSnapshot.
 */
export function partitionArchiveContributions(
  contributions: ArchiveContributionSummary[]
): { approvedIds: string[]; excludedCount: number } {
  const approvedIds: string[] = [];
  let excludedCount = 0;
  for (const item of contributions) {
    if (item.archiveConsent === "APPROVED") {
      approvedIds.push(item.id);
    } else {
      excludedCount++;
    }
  }
  return { approvedIds, excludedCount };
}
