import { FieldValue, type DocumentReference } from "firebase-admin/firestore";
import { NextRequest, NextResponse } from "next/server";
import {
  getAdminAuth,
  getAdminMessaging,
  getNamedFirestore,
} from "@/lib/firebase-admin";
import {
  buildSafeNotificationPayload,
  evaluateNotificationDeliveryPolicy,
  extractBearerToken,
  isValidPushId,
  validateDispatchRequestBody,
} from "@/lib/push-dispatch";
import { checkRateLimit, extractClientIp } from "@/lib/rate-limit";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export const maxDuration = 10;

const NO_STORE_HEADERS = { "Cache-Control": "no-store" };

/**
 * Spark-compatible, zero-trust FCM Push Dispatch endpoint (`POST /api/notifications/dispatch`).
 *
 * Security invariants:
 * 1. Requires a valid Firebase Auth ID token (`Authorization: Bearer <token>`).
 * 2. Never trusts notification text/title/sender supplied by the client: reads the
 *    authoritative notification document directly from Firestore and verifies
 *    `notif.actorId === callerUid` and `notif.userId === recipientId`.
 * 3. Enforces bidirectional block checks, recipient notification preferences,
 *    and privacy redaction for E2EE chat / non-public Moments.
 * 4. Atomically stamps `pushDispatchedAt` via Firestore transaction to prevent
 *    duplicate pushes across retries or future Cloud Function triggers.
 */
export async function POST(request: NextRequest) {
  const ip = extractClientIp(request.headers);
  const ipLimit = checkRateLimit(`push-ip:${ip}`, 120, 60_000);
  if (!ipLimit.allowed) {
    return NextResponse.json(
      { ok: false, error: "rate_limited" },
      {
        status: 429,
        headers: {
          ...NO_STORE_HEADERS,
          "Retry-After": String(ipLimit.retryAfterSeconds),
        },
      }
    );
  }

  const db = getNamedFirestore();
  const auth = getAdminAuth();
  const messaging = getAdminMessaging();
  if (!db || !auth || !messaging) {
    return NextResponse.json(
      { ok: false, error: "server_unconfigured" },
      { status: 503, headers: NO_STORE_HEADERS }
    );
  }

  const idToken = extractBearerToken(request.headers.get("authorization"));
  if (!idToken) {
    return NextResponse.json(
      { ok: false, error: "unauthorized" },
      { status: 401, headers: NO_STORE_HEADERS }
    );
  }

  let callerUid: string;
  try {
    const decoded = await auth.verifyIdToken(idToken);
    callerUid = decoded.uid;
    if (!isValidPushId(callerUid)) {
      return NextResponse.json(
        { ok: false, error: "unauthorized" },
        { status: 401, headers: NO_STORE_HEADERS }
      );
    }
  } catch {
    return NextResponse.json(
      { ok: false, error: "unauthorized" },
      { status: 401, headers: NO_STORE_HEADERS }
    );
  }

  const userLimit = checkRateLimit(`push-uid:${callerUid}`, 60, 60_000);
  if (!userLimit.allowed) {
    return NextResponse.json(
      { ok: false, error: "rate_limited" },
      {
        status: 429,
        headers: {
          ...NO_STORE_HEADERS,
          "Retry-After": String(userLimit.retryAfterSeconds),
        },
      }
    );
  }

  let rawBody: unknown;
  try {
    rawBody = await request.json();
  } catch {
    return NextResponse.json(
      { ok: false, error: "invalid_json" },
      { status: 400, headers: NO_STORE_HEADERS }
    );
  }

  const validated = validateDispatchRequestBody(rawBody);
  if (!validated.ok) {
    return NextResponse.json(
      { ok: false, error: validated.error },
      { status: 400, headers: NO_STORE_HEADERS }
    );
  }

  const { recipientId, notificationId } = validated;

  if (recipientId === callerUid) {
    return NextResponse.json(
      { ok: true, sent: 0, skipped: true, reason: "SELF_IGNORED" },
      { status: 200, headers: NO_STORE_HEADERS }
    );
  }

  try {
    const notifRef = db
      .collection("users")
      .doc(recipientId)
      .collection("notifications")
      .doc(notificationId);
    const blockEdgeA = db.collection("blocks").doc(`${callerUid}_${recipientId}`);
    const blockEdgeB = db.collection("blocks").doc(`${recipientId}_${callerUid}`);
    const privInfoRef = db.collection("users").doc(recipientId).collection("private").doc("info");
    const prefsRef = db
      .collection("users")
      .doc(recipientId)
      .collection("private")
      .doc("notificationPrefs");
    const tokensRef = db.collection("users").doc(recipientId).collection("fcmTokens");

    const [notifSnap, blockSnapA, blockSnapB, privSnap, prefsSnap, tokenSnap] =
      await Promise.all([
        notifRef.get(),
        blockEdgeA.get(),
        blockEdgeB.get(),
        privInfoRef.get(),
        prefsRef.get(),
        tokensRef.get(),
      ]);

    if (!notifSnap.exists) {
      return NextResponse.json(
        { ok: false, error: "notification_not_found" },
        { status: 404, headers: NO_STORE_HEADERS }
      );
    }

    const notif = notifSnap.data();
    if (!notif || notif.actorId !== callerUid || notif.userId !== recipientId) {
      return NextResponse.json(
        { ok: false, error: "forbidden" },
        { status: 403, headers: NO_STORE_HEADERS }
      );
    }

    if (notif.pushDispatchedAt) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "ALREADY_DISPATCHED" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    if (blockSnapA.exists || blockSnapB.exists) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "BLOCKED" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    if (privSnap.exists && privSnap.data()?.notificationsEnabled === false) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "NOTIFICATIONS_DISABLED" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    const policy = evaluateNotificationDeliveryPolicy({
      kind: notif.kind,
      category: notif.category,
      nowUtcHour: new Date().getUTCHours(),
      prefs: prefsSnap.exists ? (prefsSnap.data() as Record<string, unknown>) : null,
    });

    if (!policy.shouldSendPush) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: policy.reason },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    if (tokenSnap.empty) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "NO_TOKENS" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    const tokenDocRefs = new Map<string, DocumentReference[]>();
    for (const docSnap of tokenSnap.docs) {
      const tok = String(docSnap.data().token ?? "").trim();
      if (!tok) continue;
      const existingRefs = tokenDocRefs.get(tok);
      if (existingRefs) {
        existingRefs.push(docSnap.ref);
      } else {
        tokenDocRefs.set(tok, [docSnap.ref]);
      }
    }
    const tokens = Array.from(tokenDocRefs.keys());
    if (tokens.length === 0) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "NO_TOKENS" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    // Fail-closed privacy verification for non-MESSAGE targets
    const targetId = typeof notif.targetId === "string" ? notif.targetId.trim() : "";
    let isPublicTarget = false;
    if (notif.kind === "CONNECTION_REQUEST") {
      isPublicTarget = true;
    } else if (notif.kind === "MESSAGE") {
      isPublicTarget = false;
    } else if (isValidPushId(targetId)) {
      const momentSnap = await db.collection("moments").doc(targetId).get();
      isPublicTarget = momentSnap.exists && momentSnap.data()?.visibility === "PUBLIC";
    }

    // Atomically claim dispatch right so concurrent retries cannot double-send
    const claimed = await db.runTransaction(async (tx) => {
      const fresh = await tx.get(notifRef);
      if (!fresh.exists) return false;
      if (fresh.data()?.pushDispatchedAt) return false;
      tx.update(notifRef, {
        pushDispatchedAt: FieldValue.serverTimestamp(),
        pushChannel: "VERCEL_GATEWAY",
      });
      return true;
    });

    if (!claimed) {
      return NextResponse.json(
        { ok: true, sent: 0, skipped: true, reason: "ALREADY_DISPATCHED" },
        { status: 200, headers: NO_STORE_HEADERS }
      );
    }

    const derivedMessageId =
      typeof notif.messageId === "string" && notif.messageId.trim()
        ? notif.messageId.trim()
        : typeof notif.dedupKey === "string" && notif.dedupKey.startsWith("msg_")
          ? notif.dedupKey.slice(4)
          : "";

    const basePayload = buildSafeNotificationPayload({
      kind: notif.kind,
      title: notif.title,
      body: notif.body,
      targetId,
      isPublicTarget,
      actorName: notif.actorName,
      messageId: derivedMessageId,
      encrypted: notif.encrypted,
    });
    const groupKey = typeof notif.groupKey === "string" ? notif.groupKey.slice(0, 128) : "";

    // For MESSAGE pushes, send high-priority data-only so Android always invokes
    // MomentaMessagingService.onMessageReceived() to decrypt E2EE ciphertext locally
    // and attach interactive Reply / Make-it-seen / React actions even in background.
    const androidConfig =
      basePayload.kind === "MESSAGE"
        ? { priority: "high" as const }
        : {
            priority: "high" as const,
            notification: {
              channelId: basePayload.channelId,
              title: basePayload.title,
              body: basePayload.body,
              icon: "ic_stat_momenta",
              visibility: "private" as const,
              tag: groupKey || undefined,
            },
          };

    const response = await messaging.sendEachForMulticast({
      tokens,
      data: {
        ...basePayload,
        notificationId,
        groupKey,
      },
      android: androidConfig,
    });

    console.info("[momenta-gateway] FCM dispatch completed", {
      kind: basePayload.kind,
      channelId: basePayload.channelId,
      tokenCount: tokens.length,
      successCount: response.successCount,
      failureCount: response.failureCount,
    });

    const deletePromises: Promise<unknown>[] = [];
    response.responses.forEach((res, idx) => {
      const code = res.error?.code;
      if (code) {
        console.warn("[momenta-gateway] FCM token send failed", { code });
      }
      if (
        code === "messaging/invalid-registration-token" ||
        code === "messaging/registration-token-not-registered"
      ) {
        const refs = tokenDocRefs.get(tokens[idx]) ?? [];
        for (const ref of refs) {
          deletePromises.push(ref.delete());
        }
      }
    });
    await Promise.all(deletePromises);

    return NextResponse.json(
      {
        ok: true,
        sent: response.successCount,
        failed: response.failureCount,
        prunedTokens: deletePromises.length,
      },
      { status: 200, headers: NO_STORE_HEADERS }
    );
  } catch (err) {
    console.error(
      "[momenta-gateway] Push dispatch error:",
      err instanceof Error ? err.name : "UnknownError"
    );
    return NextResponse.json(
      { ok: false, error: "dispatch_failed" },
      { status: 500, headers: NO_STORE_HEADERS }
    );
  }
}
