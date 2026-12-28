/**
 * Pure notification policy, privacy payload redaction, and request validation helpers
 * for MOMENTA's Spark-compatible Vercel Push Dispatch endpoint.
 *
 * Mirrors `functions/src/helpers.ts` so behavior stays identical whether pushes are
 * dispatched via Vercel (`/api/notifications/dispatch`) or Firebase Blaze Cloud Functions.
 */

export const SAFE_PUSH_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;

export function isValidPushId(raw: unknown): raw is string {
  return typeof raw === "string" && SAFE_PUSH_ID_REGEX.test(raw.trim());
}

export function extractBearerToken(authHeader: string | null): string | null {
  if (!authHeader) return null;
  const match = /^Bearer\s+([A-Za-z0-9\-_.~+/]+=*)$/i.exec(authHeader.trim());
  if (!match || match[1].length < 20) return null;
  return match[1];
}

export type DispatchRequestValidationResult =
  | { ok: true; recipientId: string; notificationId: string }
  | { ok: false; error: string };

export function validateDispatchRequestBody(raw: unknown): DispatchRequestValidationResult {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    return { ok: false, error: "invalid_body" };
  }
  const obj = raw as Record<string, unknown>;
  if (!isValidPushId(obj.recipientId)) {
    return { ok: false, error: "invalid_recipient_id" };
  }
  if (!isValidPushId(obj.notificationId)) {
    return { ok: false, error: "invalid_notification_id" };
  }
  return {
    ok: true,
    recipientId: obj.recipientId.trim(),
    notificationId: obj.notificationId.trim(),
  };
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
 * Always redacts lockscreen titles/bodies for E2EE chat messages or non-public Moment targets.
 * For MESSAGE pushes, emits metadata (`messageId`, `senderName`, `encrypted`) so Android can
 * decrypt locally in `MomentaMessagingService`, and never emits plaintext `preview` when encrypted.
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
  const kind = typeof input.kind === "string" ? input.kind.trim() : "";
  const targetId = typeof input.targetId === "string" ? input.targetId.trim() : "";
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
      : String(input.title || "MOMENTA").slice(0, 80),
    body: isMessage
      ? "You have a new message in MOMENTA."
      : isPrivate
        ? "You have a new update inside a private Moment."
        : String(input.body ?? "").slice(0, 160),
  };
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
