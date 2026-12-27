import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";

/**
 * MOMENTA Trusted Backend — Cloud Functions (v2)
 *
 * Uses MOMENTA's named Firestore database so trusted operations enforce the same
 * data separation and consent invariants as Security Rules.
 *
 * Deployment note: NOT deployed automatically. Run `firebase deploy --only functions`
 * after upgrading to Blaze plan and confirming the target Firebase project.
 */
initializeApp();

const DATABASE_ID =
  process.env.MOMENTA_DATABASE_ID ||
  "ai-studio-android-momenta-c9fa2329-bee4-4153-b93a-cc343d6e6358";

const db = getFirestore(DATABASE_ID);

function requireAuth(uid?: string): string {
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return uid;
}

/**
 * Step 1 — Owner initiates Closing and dispatches individual archive consent requests.
 * Runs server-side so consent requests and notifications are created atomically.
 */
export const initiateArchiveWorkflow = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentId = String(request.data?.momentId ?? "").trim();
  if (!momentId || !/^[a-zA-Z0-9_-]{1,128}$/.test(momentId)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }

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

  const batch = db.batch();
  batch.update(momentRef, {
    lifecycle: "CLOSING",
    updatedAt: FieldValue.serverTimestamp(),
  });

  let requestCount = 0;
  for (const [contributorId, contributorName] of contributors.entries()) {
    const reqRef = momentRef.collection("archiveRequests").doc(contributorId);
    const existing = await reqRef.get();
    if (!existing.exists) {
      batch.set(reqRef, {
        momentId,
        momentTitle: String(moment.title ?? "Moment").slice(0, 120),
        momentOwnerId: callerUid,
        contributorId,
        contributorName,
        status: "PENDING",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      requestCount++;
    }

    if (contributorId !== callerUid) {
      const notifRef = db
        .collection("users")
        .doc(contributorId)
        .collection("notifications")
        .doc();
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
      });
    }
  }

  batch.set(momentRef.collection("events").doc(), {
    momentId,
    actorId: callerUid,
    actorName: String(moment.ownerDisplayName ?? "Owner").slice(0, 60),
    eventType: "CLOSING",
    summary: `Initiated closing; dispatched ${requestCount} consent request(s)`,
    createdAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();
  return { status: "CLOSING", requestCount };
});

/**
 * Step 2 — Individual contributor independently approves or declines archiving.
 * Strictly binds updates to request.auth.uid; owners and moderators cannot override.
 */
export const recordArchiveConsent = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentId = String(request.data?.momentId ?? "").trim();
  const decision = String(request.data?.decision ?? "").trim();

  if (!momentId || !/^[a-zA-Z0-9_-]{1,128}$/.test(momentId)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }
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

  const batch = db.batch();
  const reqRef = momentRef.collection("archiveRequests").doc(callerUid);
  const reqSnap = await reqRef.get();
  if (reqSnap.exists) {
    batch.update(reqRef, {
      status: decision,
      updatedAt: FieldValue.serverTimestamp(),
    });
  }
  myContribs.docs.forEach((doc) => {
    batch.update(doc.ref, {
      archiveConsent: decision,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  await batch.commit();
  return { decision, updatedContributions: myContribs.size };
});

/**
 * Step 3 — Finalize read-only archive snapshot containing ONLY APPROVED contributions.
 * Unapproved (PENDING or DECLINED) contributions are strictly excluded from archiveSnapshot.
 */
export const finalizeMomentArchive = onCall(async (request) => {
  const callerUid = requireAuth(request.auth?.uid);
  const momentId = String(request.data?.momentId ?? "").trim();
  if (!momentId || !/^[a-zA-Z0-9_-]{1,128}$/.test(momentId)) {
    throw new HttpsError("invalid-argument", "Invalid momentId.");
  }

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
  const approvedIds: string[] = [];
  let excludedCount = 0;

  contribSnap.docs.forEach((doc) => {
    if (doc.data().archiveConsent === "APPROVED") {
      approvedIds.push(doc.id);
    } else {
      excludedCount++;
    }
  });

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
 * Checks recipient's notificationsEnabled preference, redacts private Moment content,
 * and prunes stale registration tokens.
 */
export const onNotificationCreated = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "users/{userId}/notifications/{notificationId}",
  },
  async (event) => {
    const userId = event.params.userId;
    const notif = event.data?.data();
    if (!notif) return;

    // Respect user notification preference
    const privSnap = await db
      .collection("users")
      .doc(userId)
      .collection("private")
      .doc("info")
      .get();
    if (privSnap.exists && privSnap.data()?.notificationsEnabled === false) {
      return;
    }

    const tokenSnap = await db
      .collection("users")
      .doc(userId)
      .collection("fcmTokens")
      .get();
    if (tokenSnap.empty) return;

    // Redact Moment content if target Moment is not PUBLIC
    let isPrivate = false;
    const targetId = String(notif.targetId ?? "");
    if (targetId && notif.kind !== "CONNECTION_REQUEST") {
      const mSnap = await db.collection("moments").doc(targetId).get();
      if (mSnap.exists && mSnap.data()?.visibility !== "PUBLIC") {
        isPrivate = true;
      }
    }

    const tokens = tokenSnap.docs
      .map((d) => String(d.data().token ?? ""))
      .filter((t) => t.length > 0);
    if (tokens.length === 0) return;

    const response = await getMessaging().sendEachForMulticast({
      tokens,
      data: {
        kind: String(notif.kind ?? ""),
        momentId: targetId,
        isPrivate: isPrivate ? "true" : "false",
        title: isPrivate ? "MOMENTA" : String(notif.title ?? "MOMENTA").slice(0, 80),
        body: isPrivate
          ? "You have a new update inside a private Moment."
          : String(notif.body ?? "").slice(0, 160),
      },
      android: {
        priority: "normal",
      },
    });

    // Clean up invalid tokens
    const deletePromises: Promise<unknown>[] = [];
    response.responses.forEach((res, idx) => {
      const code = res.error?.code;
      if (
        code === "messaging/invalid-registration-token" ||
        code === "messaging/registration-token-not-registered"
      ) {
        deletePromises.push(tokenSnap.docs[idx].ref.delete());
      }
    });
    await Promise.all(deletePromises);
  }
);
