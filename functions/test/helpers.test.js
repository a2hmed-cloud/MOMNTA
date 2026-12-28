const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

async function loadHelpers() {
  const builtPath = path.join(__dirname, "..", "lib", "helpers.js");
  if (fs.existsSync(builtPath)) {
    return require(builtPath);
  }
  const srcUrl = require("node:url").pathToFileURL(
    path.join(__dirname, "..", "src", "helpers.ts")
  ).href;
  return import(srcUrl);
}

describe("MOMENTA Cloud Functions helpers", async () => {
  const helpers = await loadHelpers();

  it("validates Firestore and Moment IDs strictly", () => {
    assert.equal(helpers.isValidId("moment_123-abc"), true);
    assert.equal(helpers.isValidId(""), false);
    assert.equal(helpers.isValidId("../secret"), false);
    assert.equal(helpers.isValidId("a/b"), false);
    assert.equal(helpers.isValidId(null), false);
    assert.equal(helpers.isValidId("x".repeat(129)), false);
  });

  it("computes deterministic canonical connection edge IDs", () => {
    assert.equal(
      helpers.canonicalEdgeId("userB", "userA"),
      helpers.canonicalEdgeId("userA", "userB")
    );
    assert.equal(helpers.canonicalEdgeId("userB", "userA"), "userA_userB");
  });

  it("chunks large batch arrays safely under Firestore 500-op limit", () => {
    const items = Array.from({ length: 850 }, (_, i) => i);
    const chunks = helpers.chunkArray(items, 400);
    assert.equal(chunks.length, 3);
    assert.equal(chunks[0].length, 400);
    assert.equal(chunks[1].length, 400);
    assert.equal(chunks[2].length, 50);
    assert.throws(() => helpers.chunkArray([1, 2], 0));
  });

  it("enforces Mixed Access visibility and bidirectional blocks (fail closed)", () => {
    const base = {
      callerUid: "viewer",
      ownerId: "owner",
      visibility: "PUBLIC",
      isConnected: false,
      isBlocked: false,
      isParticipantOrInvited: false,
    };

    assert.equal(helpers.canViewMoment({ ...base, callerUid: "owner", visibility: "PRIVATE" }), true);
    assert.equal(helpers.canViewMoment(base), true);
    assert.equal(helpers.canViewMoment({ ...base, isBlocked: true }), false);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "CONNECTIONS", isConnected: false }), false);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "CONNECTIONS", isConnected: true }), true);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "INVITE_ONLY", isParticipantOrInvited: false }), false);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "INVITE_ONLY", isParticipantOrInvited: true }), true);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "PRIVATE" }), false);
    assert.equal(helpers.canViewMoment({ ...base, visibility: "UNKNOWN" }), false);
  });

  it("validates Moment media and cover storage paths against traversal", () => {
    assert.equal(
      helpers.isAllowedMomentMediaPath("moments/m1/media/u1_abc123.jpg", "m1", "owner1"),
      true
    );
    assert.equal(
      helpers.isAllowedMomentMediaPath("users/owner1/covers/cover_1.webp", "m1", "owner1"),
      true
    );
    assert.equal(
      helpers.isAllowedMomentMediaPath("moments/other/media/u1_abc.jpg", "m1", "owner1"),
      false
    );
    assert.equal(
      helpers.isAllowedMomentMediaPath("users/other/covers/cover_1.jpg", "m1", "owner1"),
      false
    );
    assert.equal(
      helpers.isAllowedMomentMediaPath("moments/m1/media/../secret.jpg", "m1", "owner1"),
      false
    );
    assert.equal(
      helpers.isAllowedMomentMediaPath("moments/m1/media/u1_exec.sh", "m1", "owner1"),
      false
    );
  });

  it("redacts notification title and body for non-public or unverified Moments", () => {
    const privatePayload = helpers.buildSafeNotificationPayload({
      kind: "NEW_CONTRIBUTION",
      title: "Secret Moment Title",
      body: "Sensitive contribution preview",
      targetId: "m_priv",
      isPublicTarget: false,
    });
    assert.equal(privatePayload.isPrivate, "true");
    assert.equal(privatePayload.title, "MOMENTA");
    assert.ok(!privatePayload.body.includes("Sensitive"));

    const publicPayload = helpers.buildSafeNotificationPayload({
      kind: "NEW_CONTRIBUTION",
      title: "Open Sketchbook",
      body: "A new note was added",
      targetId: "m_pub",
      isPublicTarget: true,
    });
    assert.equal(publicPayload.isPrivate, "false");
    assert.equal(publicPayload.title, "Open Sketchbook");
    assert.equal(publicPayload.body, "A new note was added");
    assert.equal(publicPayload.momentId, "m_pub");
    assert.equal(publicPayload.conversationId, "");
    assert.equal(publicPayload.channelId, "momenta_living_moments");

    const messagePayload = helpers.buildSafeNotificationPayload({
      kind: "MESSAGE",
      title: "Message from Alice",
      body: "Secret E2EE message preview",
      targetId: "dm_alice_bob",
      isPublicTarget: true,
      actorName: "Alice",
      messageId: "m_123",
      encrypted: true,
    });
    assert.equal(messagePayload.isPrivate, "true");
    assert.equal(messagePayload.title, "MOMENTA");
    assert.ok(!messagePayload.body.includes("Secret"));
    assert.equal(messagePayload.preview, "");
    assert.equal(messagePayload.encrypted, "true");
    assert.equal(messagePayload.messageId, "m_123");
    assert.equal(messagePayload.senderName, "Alice");
    assert.equal(messagePayload.momentId, "");
    assert.equal(messagePayload.conversationId, "dm_alice_bob");
    assert.equal(messagePayload.channelId, "momenta_messages");
  });

  it("includes ONLY explicitly APPROVED contributions in archiveSnapshot partition", () => {
    const result = helpers.partitionArchiveContributions([
      { id: "c1", archiveConsent: "APPROVED" },
      { id: "c2", archiveConsent: "PENDING" },
      { id: "c3", archiveConsent: "DECLINED" },
      { id: "c4", archiveConsent: undefined },
      { id: "c5", archiveConsent: "APPROVED" },
    ]);
    assert.deepEqual(result.approvedIds, ["c1", "c5"]);
    assert.equal(result.excludedCount, 3);
  });

  it("enforces calm notification delivery policy (quiet hours, toggles, digest, caps)", () => {
    const basePrefs = {
      quietHoursEnabled: true,
      quietStartHour: 22,
      quietEndHour: 7,
      maxDailyInterestPushes: 0,
      rippleActivity: { pushEnabled: false, inAppEnabled: true, frequency: "GROUPED", priority: "NORMAL" },
      contributions: { pushEnabled: true, inAppEnabled: true, frequency: "DIGEST", priority: "NORMAL" },
      interestDiscovery: { pushEnabled: true, inAppEnabled: true, frequency: "INSTANT", priority: "LOW" },
      myMoments: { pushEnabled: true, inAppEnabled: true, frequency: "INSTANT", priority: "NORMAL" },
      system: { pushEnabled: true, inAppEnabled: true, frequency: "INSTANT", priority: "HIGH" },
    };

    assert.equal(helpers.isHourInQuietWindow(23, 22, 7), true);
    assert.equal(helpers.isHourInQuietWindow(3, 22, 7), true);
    assert.equal(helpers.isHourInQuietWindow(14, 22, 7), false);

    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({ kind: "REMIXED", nowUtcHour: 14, prefs: basePrefs }),
      { shouldSendPush: false, reason: "CATEGORY_PUSH_DISABLED" }
    );
    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({ kind: "CONTRIBUTED", nowUtcHour: 14, prefs: basePrefs }),
      { shouldSendPush: false, reason: "DEFERRED_TO_DIGEST" }
    );
    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({
        kind: "CONTRIBUTED",
        nowUtcHour: 14,
        prefs: {
          ...basePrefs,
          contributions: { pushEnabled: true, inAppEnabled: true, frequency: "DAILY_DIGEST", priority: "NORMAL" },
        },
      }),
      { shouldSendPush: false, reason: "DEFERRED_TO_DIGEST" }
    );
    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({ kind: "RESONATED", category: "INTEREST_DISCOVERY", nowUtcHour: 14, prefs: basePrefs }),
      { shouldSendPush: false, reason: "DAILY_INTEREST_CAP_ZERO" }
    );
    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({ kind: "RESONATED", nowUtcHour: 23, prefs: basePrefs }),
      { shouldSendPush: false, reason: "QUIET_HOURS" }
    );
    // Consent requests remain exempt from quiet hours so contributors don't miss archive deadlines
    assert.deepEqual(
      helpers.evaluateNotificationDeliveryPolicy({ kind: "ARCHIVE_CONSENT", nowUtcHour: 23, prefs: basePrefs }),
      { shouldSendPush: true, reason: "ALLOW" }
    );
  });
});

