import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { getStorage } from "firebase-admin/storage";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import {
  buildSafeNotificationPayload,
  canViewMoment,
  canonicalEdgeId,
  chunkArray,
  evaluateNotificationDeliveryPolicy,
  isAllowedMomentMediaPath,
  isValidId,
  partitionArchiveContributions,
} from "./helpers";

/**
 * MOMENTA Trusted Backend — Cloud Functions (v2)
 *
 * Uses MOMENTA's named Firestore database so trusted operations enforce the same
 * data separation, Mixed Access visibility, and individual consent invariants as Security Rules.
 *
 * Deployment note: NOT deployed automatically. Run `firebase deploy --only functions`
 * after upgrading to Blaze plan and confirming the target Firebase project.
 */
initializeApp();

const DATABASE_ID =
  process.env.MOMENTA_DATABASE_ID ||
  "ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358";

const STORAGE_BUCKET =
  process.env.MOMENTA_STORAGE_BUCKET ||
  "gen-lang-client-0450423666.firebasestorage.app";

const SIGNED_URL_TTL_MS = 15 * 60 * 1000; // 15 minutes
const FIRESTORE_BATCH_SAFE_LIMIT = 400; // stays well under Firestore's 500-op hard limit

const db = getFirestore(DATABASE_ID);

function requireAuth(uid?: string): string {
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return uid;
}

async function isBidirectionallyBlocked(uidA: string, uidB: string): Promise<boolean> {
  if (!uidA || !uidB || uidA === uidB) return false;
  const edgeA = db.collection("blocks").doc(`${uidA}_${uidB}`);
  const edgeB = db.collection("blocks").doc(`${uidB}_${uidA}`);
  const [snapA, snapB] = await db.getAll(edgeA, edgeB);
  return snapA.exists || snapB.exists;
}

async function isAcceptedConnection(uidA: string, uidB: string): Promise<boolean> {
  if (!uidA || !uidB || uidA === uidB) return false;
  const snap = await db.collection("connections").doc(canonicalEdgeId(uidA, uidB)).get();
  return snap.exists && snap.data()?.status === "ACCEPTED";
}

/**
 * Trusted signed-URL broker for Moment media and covers.
 *
 * Because Storage Rules cannot query MOMENTA's named Firestore database via firestore.get(),
 * direct non-owner reads of /moments/{momentId}/media/* and /users/{userId}/covers/* are
 * blocked in storage.rules. Authorized viewers request a short-lived signed read URL here.
 */
export const getMomentMediaAccess = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentIdRaw = request.data?.momentId;
  const objectPathRaw = request.data?.storagePath;

  if (!isValidId(momentIdRaw)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }
  const momentId = momentIdRaw.trim();
  const objectPath = typeof objectPathRaw === "string" ? objectPathRaw.trim() : "";

  const momentSnap = await db.collection("moments").doc(momentId).get();
  if (!momentSnap.exists) {
    throw new HttpsError("not-found", "Moment not found.");
  }

  const moment = momentSnap.data()!;
  const ownerId = String(moment.ownerId ?? "");
  const visibility = String(moment.visibility ?? "PRIVATE");

  if (!isAllowedMomentMediaPath(objectPath, momentId, ownerId)) {
    throw new HttpsError("invalid-argument", "Media path does not belong to this Moment.");
  }

  const [blocked, connected] = await Promise.all([
    isBidirectionallyBlocked(callerUid, ownerId),
    visibility === "CONNECTIONS" ? isAcceptedConnection(callerUid, ownerId) : Promise.resolve(false),
  ]);

  let isParticipantOrInvited = false;
  if (visibility === "INVITE_ONLY" && callerUid !== ownerId) {
    const invitedIds = Array.isArray(moment.invitedIds)
      ? moment.invitedIds.map((v: unknown) => String(v))
      : [];
    if (invitedIds.includes(callerUid)) {
      isParticipantOrInvited = true;
    } else {
      const partSnap = await db
        .collection("moments")
        .doc(momentId)
        .collection("participants")
        .doc(callerUid)
        .get();
      isParticipantOrInvited = partSnap.exists;
    }
  }

  const allowed = canViewMoment({
    callerUid,
    ownerId,
    visibility,
    isConnected: connected,
    isBlocked: blocked,
    isParticipantOrInvited,
  });

  if (!allowed) {
    throw new HttpsError("permission-denied", "You do not have access to this Moment media.");
  }

  const file = getStorage().bucket(STORAGE_BUCKET).file(objectPath);
  const [exists] = await file.exists();
  if (!exists) {
    throw new HttpsError("not-found", "Media object not found in Storage.");
  }

  const expiresAtMs = Date.now() + SIGNED_URL_TTL_MS;
  const [signedUrl] = await file.getSignedUrl({
    action: "read",
    expires: expiresAtMs,
  });

  return { signedUrl, expiresAtMs };
});

/**
 * Step 1 — Owner initiates Closing and dispatches individual archive consent requests.
 * Batch-reads existing archiveRequests in one round-trip and chunks writes under 500 ops.
 */
export const initiateArchiveWorkflow = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentIdRaw = request.data?.momentId;
  if (!isValidId(momentIdRaw)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }
  const momentId = momentIdRaw.trim();

  const momentRef = db.collection("moments").doc(momentId);
  const momentSnap = await momentRef.get();
  if (!momentSnap.exists) {
    throw new HttpsError("not-found", "Moment not found.");
  }

  const moment = momentSnap.data()!;
  if (moment.ownerId !== callerUid) {
    throw new HttpsError("permission-denied", "Only the Moment owner can initiate closing.");
  }
  if (moment.lifecycle === "ARCHIVED") {
    throw new HttpsError("failed-precondition", "Moment is already permanently archived.");
  }

  const contribSnap = await momentRef.collection("contributions").get();
  const contributors = new Map<string, string>();
  contribSnap.docs.forEach((doc) => {
    const c = doc.data();
    if (c.authorId) {
      contributors.set(String(c.authorId), String(c.authorName ?? "Participant").slice(0, 60));
    }
  });

  // Batch-read existing archiveRequests to preserve idempotency without N+1 reads
  const contributorIds = Array.from(contributors.keys());
  const existingRequestIds = new Set<string>();
  if (contributorIds.length > 0) {
    const reqRefs = contributorIds.map((uid) =>
      momentRef.collection("archiveRequests").doc(uid)
    );
    const existingSnaps = await db.getAll(...reqRefs);
    existingSnaps.forEach((snap) => {
      if (snap.exists) existingRequestIds.add(snap.id);
    });
  }

  const operations: Array<(batch: FirebaseFirestore.WriteBatch) => void> = [];
  operations.push((batch) =>
    batch.update(momentRef, {
      lifecycle: "CLOSING",
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  let requestCount = 0;
  for (const [contributorId, contributorName] of contributors.entries()) {
    if (!existingRequestIds.has(contributorId)) {
      const reqRef = momentRef.collection("archiveRequests").doc(contributorId);
      operations.push((batch) =>
        batch.set(reqRef, {
          momentId,
          momentTitle: String(moment.title ?? "Moment").slice(0, 120),
          momentOwnerId: callerUid,
          contributorId,
          contributorName,
          status: "PENDING",
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        })
      );
      requestCount++;

      if (contributorId !== callerUid) {
        // Deterministic ID per (momentId, contributorId) guarantees idempotent notifications on retries
        const notifRef = db
          .collection("users")
          .doc(contributorId)
          .collection("notifications")
          .doc(`archive_consent_${momentId}`);
        operations.push((batch) =>
          batch.set(notifRef, {
            userId: contributorId,
            actorId: callerUid,
            actorName: String(moment.ownerDisplayName ?? "Owner").slice(0, 60),
            kind: "ARCHIVE_CONSENT",
            title: "Archive consent requested",
            body: "Review whether your contribution should be preserved in the archive.",
            targetId: momentId,
            read: false,
            createdAt: FieldValue.serverTimestamp(),
          })
        );
      }
    }
  }

  operations.push((batch) =>
    batch.set(momentRef.collection("events").doc(), {
      momentId,
      actorId: callerUid,
      actorName: String(moment.ownerDisplayName ?? "Owner").slice(0, 60),
      eventType: "CLOSING",
      summary: `Initiated closing; dispatched ${requestCount} consent request(s)`,
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  for (const opChunk of chunkArray(operations, FIRESTORE_BATCH_SAFE_LIMIT)) {
    const batch = db.batch();
    opChunk.forEach((apply) => apply(batch));
    await batch.commit();
  }

  return { status: "CLOSING", requestCount };
});

/**
 * Step 2 — Individual contributor independently approves or declines archiving.
 * Strictly binds updates to request.auth.uid; owners and moderators cannot override.
 */
export const recordArchiveConsent = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentIdRaw = request.data?.momentId;
  const decision = String(request.data?.decision ?? "").trim();

  if (!isValidId(momentIdRaw)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }
  const momentId = momentIdRaw.trim();
  if (decision !== "APPROVED" && decision !== "DECLINED") {
    throw new HttpsError("invalid-argument", "Decision must be APPROVED or DECLINED.");
  }

  const momentRef = db.collection("moments").doc(momentId);
  const momentSnap = await momentRef.get();
  if (!momentSnap.exists) {
    throw new HttpsError("not-found", "Moment not found.");
  }
  if (momentSnap.data()!.lifecycle === "ARCHIVED") {
    throw new HttpsError("failed-precondition", "Archive is finalized and read-only.");
  }

  const myContribs = await momentRef
    .collection("contributions")
    .where("authorId", "==", callerUid)
    .get();
  if (myContribs.empty) {
    throw new HttpsError("not-found", "No contributions authored by you in this Moment.");
  }

  const operations: Array<(batch: FirebaseFirestore.WriteBatch) => void> = [];
  const reqRef = momentRef.collection("archiveRequests").doc(callerUid);
  const reqSnap = await reqRef.get();
  if (reqSnap.exists) {
    operations.push((batch) =>
      batch.update(reqRef, {
        status: decision,
        updatedAt: FieldValue.serverTimestamp(),
      })
    );
  }
  myContribs.docs.forEach((doc) => {
    operations.push((batch) =>
      batch.update(doc.ref, {
        archiveConsent: decision,
        updatedAt: FieldValue.serverTimestamp(),
      })
    );
  });

  for (const opChunk of chunkArray(operations, FIRESTORE_BATCH_SAFE_LIMIT)) {
    const batch = db.batch();
    opChunk.forEach((apply) => apply(batch));
    await batch.commit();
  }

  return { decision, updatedContributions: myContribs.size };
});

/**
 * Step 3 — Finalize read-only archive snapshot containing ONLY APPROVED contributions.
 * Unapproved (PENDING or DECLINED) contributions are strictly excluded from archiveSnapshot.
 */
export const finalizeMomentArchive = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentIdRaw = request.data?.momentId;
  if (!isValidId(momentIdRaw)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }
  const momentId = momentIdRaw.trim();

  const momentRef = db.collection("moments").doc(momentId);
  const momentSnap = await momentRef.get();
  if (!momentSnap.exists) {
    throw new HttpsError("not-found", "Moment not found.");
  }
  const moment = momentSnap.data()!;
  if (moment.ownerId !== callerUid) {
    throw new HttpsError("permission-denied", "Only the Moment owner can finalize archiving.");
  }
  if (moment.lifecycle === "ARCHIVED") {
    throw new HttpsError("failed-precondition", "Moment is already archived.");
  }

  const contribSnap = await momentRef.collection("contributions").get();
  const { approvedIds, excludedCount } = partitionArchiveContributions(
    contribSnap.docs.map((doc) => ({
      id: doc.id,
      archiveConsent: doc.data().archiveConsent,
    }))
  );

  const batch = db.batch();
  batch.set(momentRef.collection("archiveSnapshot").doc("final"), {
    momentId,
    momentTitle: String(moment.title ?? "Moment").slice(0, 120),
    ownerId: callerUid,
    approvedCount: approvedIds.length,
    excludedCount,
    approvedContributionIds: approvedIds,
    finalizedAt: FieldValue.serverTimestamp(),
  });
  batch.update(momentRef, {
    lifecycle: "ARCHIVED",
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(momentRef.collection("events").doc(), {
    momentId,
    actorId: callerUid,
    actorName: String(moment.ownerDisplayName ?? "Owner").slice(0, 60),
    eventType: "ARCHIVED",
    summary: `Archived permanently (${approvedIds.length} approved, ${excludedCount} excluded)`,
    createdAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();
  return { approvedCount: approvedIds.length, excludedCount };
});

/**
 * Privacy-safe FCM push dispatch triggered on notification creation.
 * Checks recipient's notificationsEnabled preference, redacts private/unverified Moment content,
 * and prunes stale registration tokens.
 */
export const onNotificationCreated = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "users/{userId}/notifications/{notificationId}",
  },
  async (event) => {
    const userId = event.params.userId;
    const notifRef = event.data?.ref;
    const notif = event.data?.data();
    if (!notif || !notifRef || !isValidId(userId)) return;

    // Skip if already dispatched via the Vercel Spark push gateway.
    if (notif.pushDispatchedAt) {
      return;
    }

    // Never push notifications triggered by the recipient's own action.
    if (typeof notif.actorId === "string" && notif.actorId === userId) {
      return;
    }

    const [privSnap, prefsSnap] = await Promise.all([
      db.collection("users").doc(userId).collection("private").doc("info").get(),
      db.collection("users").doc(userId).collection("private").doc("notificationPrefs").get(),
    ]);
    if (privSnap.exists && privSnap.data()?.notificationsEnabled === false) {
      console.info("FCM push skipped: recipient disabled notifications", {
        kind: String(notif.kind ?? ""),
      });
      return;
    }

    const policy = evaluateNotificationDeliveryPolicy({
      kind: notif.kind,
      category: notif.category,
      nowUtcHour: new Date().getUTCHours(),
      prefs: prefsSnap.exists ? prefsSnap.data() : null,
    });
    if (!policy.shouldSendPush) {
      console.info("FCM push suppressed by delivery policy", {
        kind: String(notif.kind ?? ""),
        reason: policy.reason,
      });
      return;
    }

    const tokenSnap = await db
      .collection("users")
      .doc(userId)
      .collection("fcmTokens")
      .get();
    if (tokenSnap.empty) {
      console.info("FCM push skipped: no registered device tokens", {
        kind: String(notif.kind ?? ""),
      });
      return;
    }

    // Fail-closed privacy check: assume non-public unless target Moment is confirmed PUBLIC
    const targetId = typeof notif.targetId === "string" ? notif.targetId.trim() : "";
    let isPublicTarget = false;
    if (notif.kind === "CONNECTION_REQUEST") {
      isPublicTarget = true;
    } else if (notif.kind === "MESSAGE") {
      // Never leak message bodies in lockscreen push payloads
      isPublicTarget = false;
    } else if (isValidId(targetId)) {
      const mSnap = await db.collection("moments").doc(targetId).get();
      isPublicTarget = mSnap.exists && mSnap.data()?.visibility === "PUBLIC";
    }

    const tokenDocRefs = new Map<string, FirebaseFirestore.DocumentReference[]>();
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
    if (tokens.length === 0) return;

    const basePayload = buildSafeNotificationPayload({
      kind: notif.kind,
      title: notif.title,
      body: notif.body,
      targetId,
      isPublicTarget,
    });
    const groupKey = typeof notif.groupKey === "string" ? notif.groupKey.slice(0, 128) : "";
    const payload = {
      ...basePayload,
      groupKey,
    };

    const claimed = await db.runTransaction(async (tx) => {
      const fresh = await tx.get(notifRef);
      if (!fresh.exists || fresh.data()?.pushDispatchedAt) return false;
      tx.update(notifRef, {
        pushDispatchedAt: FieldValue.serverTimestamp(),
        pushChannel: "CLOUD_FUNCTION",
      });
      return true;
    });
    if (!claimed) {
      console.info("FCM push skipped: already dispatched by gateway", {
        kind: String(notif.kind ?? ""),
      });
      return;
    }

    const response = await getMessaging().sendEachForMulticast({
      tokens,
      data: payload,
      android: {
        priority: "high",
        notification: {
          channelId: basePayload.channelId,
          title: basePayload.title,
          body: basePayload.body,
          icon: "ic_stat_momenta",
          visibility: "private",
          tag: basePayload.conversationId
            ? `conv_${basePayload.conversationId}`
            : groupKey || undefined,
        },
      },
    });

    console.info("FCM dispatch completed", {
      kind: basePayload.kind,
      channelId: basePayload.channelId,
      tokenCount: tokens.length,
      successCount: response.successCount,
      failureCount: response.failureCount,
    });

    // Clean up invalid registration tokens across any duplicate docs
    const deletePromises: Promise<unknown>[] = [];
    response.responses.forEach((res, idx) => {
      const code = res.error?.code;
      if (code) {
        console.warn("FCM token send failed", { code });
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
  }
);
