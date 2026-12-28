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
  actorName?: unknown;
  messageId?: unknown;
  encrypted?: unknown;
}

/**
 * Privacy-safe FCM payload builder.
 * Always redacts titles and bodies for non-public or unverified Moment targets,
 * and never emits plaintext `preview` when a chat message is encrypted.
 */
export function buildSafeNotificationPayload(input: NotificationPayloadInput): {
  kind: string;
  momentId: string;
  conversationId: string;
  messageId: string;
  senderName: string;
  encrypted: "true" | "false";
  preview: string;
  channelId: "momenta_messages" | "momenta_living_moments";
  isPrivate: "true" | "false";
  title: string;
  body: string;
} {
  const kind = typeof input.kind === "string" ? input.kind : "";
  const targetId = typeof input.targetId === "string" ? input.targetId : "";
  const isMessage = kind === "MESSAGE";
  const isEncryptedMessage = isMessage && input.encrypted !== false;
  const isPrivate = isMessage || (kind !== "CONNECTION_REQUEST" && !input.isPublicTarget);

  const messageId =
    isMessage && typeof input.messageId === "string"
      ? input.messageId.trim().slice(0, 128)
      : "";
  const senderName =
    isMessage && typeof input.actorName === "string"
      ? input.actorName.trim().slice(0, 60)
      : "";
  const preview =
    isMessage && !isEncryptedMessage
      ? String(input.body ?? "").slice(0, 160)
      : "";

  return {
    kind,
    momentId: isMessage ? "" : targetId,
    conversationId: isMessage ? targetId : "",
    messageId,
    senderName,
    encrypted: isEncryptedMessage ? "true" : "false",
    preview,
    channelId: isMessage ? "momenta_messages" : "momenta_living_moments",
    isPrivate: isPrivate ? "true" : "false",
    title: isPrivate
      ? "MOMENTA"
      : String(input.title ?? "MOMENTA").slice(0, 80),
    body: isMessage
      ? "You have a new message in MOMENTA."
      : isPrivate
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

export type NotificationPrefKey =
  | "myMoments"
  | "contributions"
  | "rippleActivity"
  | "connections"
  | "messages"
  | "interestDiscovery"
  | "system";

export function mapKindToPrefKey(kind: unknown, category?: unknown): NotificationPrefKey {
  switch (category) {
    case "MY_MOMENTS":
      return "myMoments";
    case "CONTRIBUTIONS":
      return "contributions";
    case "RIPPLE_ACTIVITY":
      return "rippleActivity";
    case "CONNECTIONS":
      return "connections";
    case "MESSAGES":
      return "messages";
    case "INTEREST_DISCOVERY":
      return "interestDiscovery";
    case "SYSTEM":
      return "system";
  }
  switch (kind) {
    case "RESONATED":
    case "JOINED":
      return "myMoments";
    case "CONTRIBUTED":
      return "contributions";
    case "REMIXED":
      return "rippleActivity";
    case "CONNECTION_REQUEST":
      return "connections";
    case "MESSAGE":
      return "messages";
    case "ARCHIVE_CONSENT":
    default:
      return "system";
  }
}

export function isHourInQuietWindow(
  hour: number,
  startHour: number,
  endHour: number
): boolean {
  const h = ((Math.floor(hour) % 24) + 24) % 24;
  const start = ((Math.floor(startHour) % 24) + 24) % 24;
  const end = ((Math.floor(endHour) % 24) + 24) % 24;
  if (start === end) return false;
  if (start < end) {
    return h >= start && h < end;
  }
  return h >= start || h < end;
}

export interface NotificationDeliveryPolicyInput {
  kind: unknown;
  category?: unknown;
  nowUtcHour: number;
  prefs: Record<string, unknown> | null | undefined;
}

export function evaluateNotificationDeliveryPolicy(
  input: NotificationDeliveryPolicyInput
): { shouldSendPush: boolean; reason: string } {
  if (!input.prefs) {
    return { shouldSendPush: true, reason: "DEFAULT_ALLOW" };
  }
  const prefKey = mapKindToPrefKey(input.kind, input.category);
  const catPref = input.prefs[prefKey] as Record<string, unknown> | undefined;

  if (catPref) {
    if (catPref.pushEnabled === false) {
      return { shouldSendPush: false, reason: "CATEGORY_PUSH_DISABLED" };
    }
    if (catPref.frequency === "OFF") {
      return { shouldSendPush: false, reason: "CATEGORY_OFF" };
    }
    if (catPref.frequency === "DIGEST" || catPref.frequency === "DAILY_DIGEST") {
      return { shouldSendPush: false, reason: "DEFERRED_TO_DIGEST" };
    }
  }

  if (prefKey === "interestDiscovery" && input.prefs.maxDailyInterestPushes === 0) {
    return { shouldSendPush: false, reason: "DAILY_INTEREST_CAP_ZERO" };
  }

  if (input.prefs.quietHoursEnabled === true && input.kind !== "ARCHIVE_CONSENT") {
    const start = Number(input.prefs.quietStartHour ?? 22);
    const end = Number(input.prefs.quietEndHour ?? 7);
    if (isHourInQuietWindow(input.nowUtcHour, start, end)) {
      return { shouldSendPush: false, reason: "QUIET_HOURS" };
    }
  }

  return { shouldSendPush: true, reason: "ALLOW" };
}

