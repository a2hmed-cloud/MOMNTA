const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";
const CHARLIE = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function edgeId(a, b) {
  return a < b ? `${a}_${b}` : `${b}_${a}`;
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validMomentPayload(ownerId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    ownerId,
    ownerDisplayName: "Alice",
    ownerPseudonym: "stillwater",
    title: "Evening Courtyard Notes",
    description: "Share one quiet observation from today.",
    purpose: "Collect human observations",
    type: "EXPRESSION",
    visibility: "PUBLIC",
    participation: "OPEN",
    lifecycle: "ACTIVE",
    tags: ["reflection", "quiet"],
    coverKey: "studio",
    rippleGeneration: 0,
    participantUids: [ownerId],
    invitedUids: [],
    moderatorUids: [],
    resonatedCount: 0,
    contributionCount: 0,
    remixCount: 0,
    participantCount: 1,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write profiles or moments", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("moments").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("moments").doc("m1").set(validMomentPayload(ALICE)));
});

test("PII Split Collection: private info is strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("info").set({
      userId: ALICE,
      email: "alice@example.com",
      realName: "Alice Real",
      activityVisibility: "CONNECTIONS",
      defaultArchiveConsent: "ASK_EVERY_TIME",
      notificationsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("private").doc("info").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("private").doc("info").update({
      email: "hijack@example.com",
      updatedAt: pastDate(1000),
    })
  );
});

test("FCM tokens are strictly owner-only and schema-validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("fcmTokens").doc("tok_hash_1").set({
      userId: ALICE,
      token: "fcm_sample_token_value_1234567890",
      platform: "ANDROID",
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("fcmTokens").doc("tok_hash_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("fcmTokens").doc("tok_hijack").set({
      userId: ALICE,
      token: "fcm_evil_token_value_1234567890",
      platform: "ANDROID",
      updatedAt: ts,
    })
  );
});

test("Notification preferences allow owner save/update with Kotlin enums and block cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate();
  const cat = (pushEnabled, frequency, priority) => ({
    pushEnabled,
    inAppEnabled: true,
    frequency,
    priority,
  });

  const validPrefs = {
    userId: ALICE,
    quietHoursEnabled: true,
    quietStartHour: 22,
    quietEndHour: 8,
    groupingEnabled: true,
    digestHour: 20,
    maxDailyInterestPushes: 2,
    myMoments: cat(false, "GROUPED", "QUIET"),
    contributions: cat(true, "GROUPED", "NORMAL"),
    rippleActivity: cat(true, "GROUPED", "NORMAL"),
    connections: cat(true, "IMMEDIATE", "NORMAL"),
    messages: cat(true, "IMMEDIATE", "HIGH"),
    interestDiscovery: cat(false, "DAILY_DIGEST", "QUIET"),
    system: cat(true, "IMMEDIATE", "HIGH"),
    updatedAt: ts,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set(validPrefs)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set({
      ...validPrefs,
      quietHoursEnabled: false,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write must be denied
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set(validPrefs)
  );

  // Arbitrary invalid enum values must fail validation
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set({
      ...validPrefs,
      messages: cat(true, "EVERY_SECOND", "HIGH"),
    })
  );
});

test("Public hybrid profile blocks self-verification and extra ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice",
      pseudonym: "stillwater",
      bio: "Curator of quiet moments.",
      language: "EN",
      interests: ["Art", "Philosophy"],
      momentsCount: 0,
      contributionsCount: 0,
      remixesCount: 0,
      onboardingComplete: true,
      verified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      verified: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Mixed Access: private moments are invisible to non-owners and unfiltered lists fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    aliceDb.collection("moments").doc("m_priv").set(
      validMomentPayload(ALICE, { visibility: "PRIVATE", participation: "OWNER_AND_MODS" })
    )
  );
  await assertFails(bobDb.collection("moments").doc("m_priv").get());
  await assertFails(bobDb.collection("moments").get());
  await assertSucceeds(
    aliceDb.collection("moments").where("ownerId", "==", ALICE).get()
  );
});

test("CONNECTIONS visibility enforces real ACCEPTED connection edge", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("moments").doc("m_conn").set(
      validMomentPayload(ALICE, { visibility: "CONNECTIONS", participation: "OPEN" })
    )
  );

  // Neither Bob nor Charlie can view before connection
  await assertFails(bobDb.collection("moments").doc("m_conn").get());
  await assertFails(charlieDb.collection("moments").doc("m_conn").get());

  // Non-canonical connection ID must fail
  await assertFails(
    aliceDb.collection("connections").doc("random_edge_id").set({
      requesterId: ALICE,
      targetId: BOB,
      memberUids: [ALICE, BOB],
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Canonical PENDING connection MUST NOT grant access yet
  const abEdge = edgeId(ALICE, BOB);
  await assertSucceeds(
    aliceDb.collection("connections").doc(abEdge).set({
      requesterId: ALICE,
      targetId: BOB,
      memberUids: [ALICE, BOB].sort(),
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("moments").doc("m_conn").get());

  // Only target (Bob) can accept connection
  await assertFails(
    aliceDb.collection("connections").doc(abEdge).update({ status: "ACCEPTED", updatedAt: pastDate(2000) })
  );
  await assertSucceeds(
    bobDb.collection("connections").doc(abEdge).update({ status: "ACCEPTED", updatedAt: pastDate(2000) })
  );

  // Now Bob CAN view the CONNECTIONS Moment; Charlie STILL cannot
  await assertSucceeds(bobDb.collection("moments").doc("m_conn").get());
  await assertFails(charlieDb.collection("moments").doc("m_conn").get());
});

test("Bidirectional blocking denies moment access, connection requests, and DMs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(aliceDb.collection("moments").doc("m_pub").set(validMomentPayload(ALICE)));
  await assertSucceeds(bobDb.collection("moments").doc("m_pub").get());

  // Alice blocks Bob
  await assertSucceeds(
    aliceDb.collection("blocks").doc(`${ALICE}_${BOB}`).set({
      blockerId: ALICE,
      blockedId: BOB,
      createdAt: ts,
    })
  );

  // Bob can no longer view Alice's Moment, request connection, or start DM
  await assertFails(bobDb.collection("moments").doc("m_pub").get());
  await assertFails(
    bobDb.collection("connections").doc(edgeId(ALICE, BOB)).set({
      requesterId: BOB,
      targetId: ALICE,
      memberUids: [ALICE, BOB].sort(),
      status: "PENDING",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc("dm_blocked").set({
      memberUids: [ALICE, BOB].sort(),
      title: "Blocked chat",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Individual Archive Consent Lock: owner & moderator CANNOT override contributor consent", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("moments").doc("m1").set(
      validMomentPayload(ALICE, { moderatorUids: [CHARLIE] })
    )
  );

  // Bob contributes
  await assertSucceeds(
    bobDb.collection("moments").doc("m1").collection("contributions").doc("c1").set({
      momentId: "m1",
      momentOwnerId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      authorPseudonym: "lantern",
      contentType: "TEXT",
      body: "Light moved slowly across the wall.",
      archiveConsent: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice initiates closing and creates archive consent request for Bob
  await assertSucceeds(
    aliceDb.collection("moments").doc("m1").update({
      lifecycle: "CLOSING",
      updatedAt: pastDate(3000),
    })
  );
  // Owner and contributor can safely check existence of missing archiveRequests doc; others cannot.
  await assertSucceeds(
    aliceDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).get()
  );
  await assertSucceeds(
    bobDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).get()
  );
  await assertFails(
    charlieDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).get()
  );

  await assertSucceeds(
    aliceDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).set({
      momentId: "m1",
      momentTitle: "Evening Courtyard Notes",
      momentOwnerId: ALICE,
      contributorId: BOB,
      contributorName: "Bob",
      status: "PENDING",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // CRITICAL: Alice (owner) and Charlie (moderator) MUST be denied overriding Bob's consent
  await assertFails(
    aliceDb.collection("moments").doc("m1").collection("contributions").doc("c1").update({
      archiveConsent: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("moments").doc("m1").collection("contributions").doc("c1").update({
      archiveConsent: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // Bob (author) CAN approve or decline his own consent
  await assertSucceeds(
    bobDb.collection("moments").doc("m1").collection("contributions").doc("c1").update({
      archiveConsent: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("moments").doc("m1").collection("archiveRequests").doc(BOB).update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // archiveSnapshot is Cloud Functions Admin SDK ONLY
  await assertFails(
    aliceDb.collection("moments").doc("m1").collection("archiveSnapshot").doc("final").set({
      approvedCount: 1,
    })
  );
});

test("VIEW_ONLY participation never grants contribution rights", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("moments").doc("m_view").set(
      validMomentPayload(ALICE, { visibility: "PUBLIC", participation: "VIEW_ONLY" })
    )
  );
  await assertSucceeds(bobDb.collection("moments").doc("m_view").get());
  await assertFails(
    bobDb.collection("moments").doc("m_view").collection("contributions").doc("c_denied").set({
      momentId: "m_view",
      momentOwnerId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      contentType: "TEXT",
      body: "Should be rejected",
      archiveConsent: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Terminal ARCHIVED lock blocks new contributions, edits, and deletions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(6000);

  await assertSucceeds(aliceDb.collection("moments").doc("m_arch").set(validMomentPayload(ALICE)));
  await assertSucceeds(
    bobDb.collection("moments").doc("m_arch").collection("contributions").doc("c_existing").set({
      momentId: "m_arch",
      momentOwnerId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      contentType: "TEXT",
      body: "Earlier note",
      archiveConsent: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_arch").update({
      lifecycle: "ARCHIVED",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("moments").doc("m_arch").update({
      title: "Tampered Title",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("moments").doc("m_arch").collection("contributions").doc("c_existing").delete()
  );
  await assertFails(
    bobDb.collection("moments").doc("m_arch").collection("contributions").doc("c_late").set({
      momentId: "m_arch",
      momentOwnerId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      contentType: "TEXT",
      body: "Too late",
      archiveConsent: "PENDING",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Connections & Conversations: isolated to memberUids and independent of moments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").set({
      memberUids: [ALICE, BOB],
      memberNames: ["Alice", "Bob"],
      title: "Follow-up on Evening Notes",
      lastMessagePreview: "Let's continue talking.",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").set({
      conversationId: "conv1",
      senderId: ALICE,
      senderName: "Alice",
      body: "Thank you for joining.",
      memberUids: [ALICE, BOB],
      readByUids: [ALICE],
      createdAt: pastDate(2000),
    })
  );

  await assertFails(charlieDb.collection("conversations").doc("conv1").get());
  await assertFails(charlieDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").get());
  await assertFails(charlieDb.collection("conversations").doc("conv1").collection("messages").get());

  await assertSucceeds(
    bobDb.collection("conversations").doc("conv1").collection("messages")
      .where("memberUids", "array-contains", BOB).get()
  );

  // Descending createdAt paginated query without composite index works for members and fails for non-members
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv1").collection("messages")
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv1").collection("messages")
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  // Per-user reactions & readByUids updates succeed for own UID and reject forging another member's reaction
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").update({
      readByUids: [ALICE, BOB],
      reactions: { [BOB]: "❤️" },
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").update({
      reactions: { [BOB]: "😂", [ALICE]: "👍" },
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").update({
      reactions: { [BOB]: "❤️", [ALICE]: "👍" },
    })
  );

  // Per-user activeMembers presence: member can update/clear only their own UID
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").update({
      [`activeMembers.${ALICE}`]: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("conv1").update({
      [`activeMembers.${BOB}`]: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").update({
      activeMembers: {},
    })
  );

  // Per-user unreadCounts: sender increments peer by +1, recipient resets own count to 0
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv1").update({
      lastMessageSenderId: ALICE,
      [`unreadCounts.${BOB}`]: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("conv1").update({
      lastMessageSenderId: ALICE,
      [`unreadCounts.${BOB}`]: 5,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("conv1").update({
      [`unreadCounts.${BOB}`]: 0,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv1").update({
      [`unreadCounts.${BOB}`]: 0,
    })
  );

  // User foreground online presence: owner-only write/delete, signed-in get, list forbidden
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("presence").doc("status").set({
      userId: ALICE,
      onlineAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE).collection("presence").doc("status").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("presence").doc("status").set({
      userId: ALICE,
      onlineAt: pastDate(200),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("presence").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("presence").doc("status").delete()
  );

  // Notification with messageId + encrypted flag allowed from sender to recipient
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc("msg_msg1").set({
      userId: BOB,
      actorId: ALICE,
      actorName: "Alice",
      kind: "MESSAGE",
      category: "MESSAGES",
      title: "Message from Alice",
      body: "Encrypted message",
      targetId: "conv1",
      messageId: "msg1",
      encrypted: true,
      groupKey: "CONV_conv1",
      dedupKey: "msg_msg1",
      descendantActivity: false,
      read: false,
      createdAt: ts,
    })
  );
});

test("Moment updates: owner edit, append-only join, resonance, and remix counters succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(aliceDb.collection("moments").doc("m_upd").set(validMomentPayload(ALICE)));

  // Action 1: Owner edits title/description
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_upd").update({
      title: "Updated Courtyard Notes",
      description: "Edited context for clarity.",
      updatedAt: pastDate(5000),
    })
  );

  // Action 2: Bob self-joins OPEN Moment (append-only)
  await assertSucceeds(
    bobDb.collection("moments").doc("m_upd").update({
      participantUids: [ALICE, BOB],
      participantCount: 2,
      updatedAt: pastDate(4000),
    })
  );

  // Action 2 negative: Bob cannot remove Alice while joining
  await assertFails(
    bobDb.collection("moments").doc("m_upd").update({
      participantUids: [BOB],
      participantCount: 1,
      updatedAt: pastDate(3500),
    })
  );

  // Action 3: Resonance +1
  await assertSucceeds(
    bobDb.collection("moments").doc("m_upd").update({
      resonatedCount: 1,
      updatedAt: pastDate(3000),
    })
  );

  // Action 6: Remix +1
  await assertSucceeds(
    bobDb.collection("moments").doc("m_upd").update({
      remixCount: 1,
      updatedAt: pastDate(2000),
    })
  );
});

test("Firestore Media subcollection enforces Mixed Access, blocking, size cap, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = pastDate(5000);

  const validMedia = (overrides = {}) => ({
    ownerId: ALICE,
    momentId: "m_pub_media",
    scope: "COVER",
    contentType: "image/jpeg",
    width: 800,
    height: 600,
    sizeBytes: 1200,
    base64Data: "AAAA".repeat(100),
    createdAt: ts,
    ...overrides,
  });

  await assertSucceeds(
    aliceDb.collection("moments").doc("m_pub_media").set(
      validMomentPayload(ALICE, { visibility: "PUBLIC", participation: "OPEN" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_priv_media").set(
      validMomentPayload(ALICE, { visibility: "PRIVATE", participation: "VIEW_ONLY" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_vo_media").set(
      validMomentPayload(ALICE, { visibility: "PUBLIC", participation: "VIEW_ONLY" })
    )
  );

  // Owner uploads COVER on own public Moment; Bob cannot upload COVER on Alice's Moment
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_pub_media").collection("media").doc("cover1").set(validMedia())
  );
  await assertFails(
    bobDb.collection("moments").doc("m_pub_media").collection("media").doc("cover_evil").set(
      validMedia({ ownerId: BOB })
    )
  );

  // Bob can read PUBLIC media; listing media is forbidden; updates are immutable
  await assertSucceeds(
    bobDb.collection("moments").doc("m_pub_media").collection("media").doc("cover1").get()
  );
  await assertFails(
    bobDb.collection("moments").doc("m_pub_media").collection("media").get()
  );
  await assertFails(
    aliceDb.collection("moments").doc("m_pub_media").collection("media").doc("cover1").update({
      base64Data: "BBBB",
    })
  );

  // Owner uploads COVER on PRIVATE Moment; Bob is strictly DENIED reading it
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_priv_media").collection("media").doc("priv1").set(
      validMedia({ momentId: "m_priv_media" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_priv_media").collection("media").doc("priv1").get()
  );
  await assertFails(
    bobDb.collection("moments").doc("m_priv_media").collection("media").doc("priv1").get()
  );

  // OPEN participant can upload CONTRIBUTION media; VIEW_ONLY participant is DENIED
  await assertSucceeds(
    bobDb.collection("moments").doc("m_pub_media").collection("media").doc("contrib1").set(
      validMedia({ ownerId: BOB, scope: "CONTRIBUTION" })
    )
  );
  await assertFails(
    bobDb.collection("moments").doc("m_vo_media").collection("media").doc("contrib_denied").set(
      validMedia({ ownerId: BOB, momentId: "m_vo_media", scope: "CONTRIBUTION" })
    )
  );

  // Blocked user cannot read even PUBLIC Moment media
  await assertSucceeds(
    aliceDb.collection("blocks").doc(`${ALICE}_${CHARLIE}`).set({
      blockerId: ALICE,
      blockedId: CHARLIE,
      createdAt: ts,
    })
  );
  await assertFails(
    charlieDb.collection("moments").doc("m_pub_media").collection("media").doc("cover1").get()
  );

  // Invalid MIME & oversized payload denied
  await assertFails(
    aliceDb.collection("moments").doc("m_pub_media").collection("media").doc("bad_mime").set(
      validMedia({ contentType: "image/svg+xml" })
    )
  );
  await assertFails(
    aliceDb.collection("moments").doc("m_pub_media").collection("media").doc("too_big").set(
      validMedia({ sizeBytes: 500001 })
    )
  );
});

test("Notification preferences, interest signals, rootMomentId, group chat & shared Moments obey zero-trust rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(5000);

  const catPref = { pushEnabled: true, inAppEnabled: true, frequency: "GROUPED", priority: "NORMAL" };
  const validPrefs = {
    userId: ALICE,
    quietHoursEnabled: true,
    quietStartHour: 22,
    quietEndHour: 7,
    groupingEnabled: true,
    digestHour: 20,
    maxDailyInterestPushes: 2,
    myMoments: catPref,
    contributions: catPref,
    rippleActivity: catPref,
    connections: catPref,
    messages: catPref,
    interestDiscovery: { pushEnabled: false, inAppEnabled: true, frequency: "DIGEST", priority: "LOW" },
    system: { pushEnabled: true, inAppEnabled: true, frequency: "INSTANT", priority: "HIGH" },
    updatedAt: ts,
  };

  // Owner can write/read own notificationPrefs; other users strictly denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set(validPrefs)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("notificationPrefs").set({
      ...validPrefs,
      quietStartHour: 25,
    })
  );

  // Owner-only interestSignals isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("interestSignals").doc("architecture").set({
      userId: ALICE,
      topic: "Architecture",
      weightedScore: 4.5,
      eventCount: 2,
      lastSignalType: "SAVE",
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("interestSignals").doc("architecture").get()
  );

  // Ripple Moment with rootMomentId allowed
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_ripple_rooted").set(
      validMomentPayload(ALICE, {
        originMomentId: "m_root",
        rootMomentId: "m_root",
        rippleGeneration: 1,
      })
    )
  );

  // Group conversation + MOMENT_SHARE message allowed for non-private, denied for PRIVATE
  await assertSucceeds(
    aliceDb.collection("conversations").doc("grp_1").set({
      memberUids: [ALICE, BOB, CHARLIE].sort(),
      memberNames: ["Alice", "Bob", "Charlie"],
      title: "Studio Circle",
      lastMessagePreview: "",
      conversationKind: "GROUP",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("grp_1").collection("messages").doc("msg_share_pub").set({
      conversationId: "grp_1",
      senderId: ALICE,
      senderName: "Alice",
      body: "Check this Moment",
      memberUids: [ALICE, BOB, CHARLIE].sort(),
      readByUids: [ALICE],
      messageType: "MOMENT_SHARE",
      sharedMomentId: "m_root",
      sharedMomentTitle: "Open Studio",
      sharedMomentType: "CREATION",
      sharedMomentVisibility: "PUBLIC",
      sharedRipple: false,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("grp_1").collection("messages").doc("msg_share_priv").set({
      conversationId: "grp_1",
      senderId: ALICE,
      senderName: "Alice",
      body: "Secret leak attempt",
      memberUids: [ALICE, BOB, CHARLIE].sort(),
      readByUids: [ALICE],
      messageType: "MOMENT_SHARE",
      sharedMomentId: "m_secret",
      sharedMomentTitle: "Secret",
      sharedMomentType: "EXPRESSION",
      sharedMomentVisibility: "PRIVATE",
      sharedRipple: false,
      createdAt: ts,
    })
  );
});

test("E2EE device bundles allow public keys only, reject private keys, enforce ciphertext-only messages and block downgrade", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(5000);
  const validPub = "A".repeat(80);
  const validFp = "a".repeat(64);
  const validSig = "s".repeat(88);

  // Owner publishes public bundle; peers can read; other users CANNOT overwrite
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("e2eDevices").doc("dev_alice_1").set({
      userId: ALICE,
      deviceId: "dev_alice_1",
      hpkePublicKeyBase64: validPub,
      signingPublicKeyBase64: validPub,
      signingFingerprint: validFp,
      protocol: "TINK_HPKE_V1",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE).collection("e2eDevices").doc("dev_alice_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("e2eDevices").doc("dev_evil").set({
      userId: ALICE,
      deviceId: "dev_evil",
      hpkePublicKeyBase64: validPub,
      signingPublicKeyBase64: validPub,
      signingFingerprint: validFp,
      protocol: "TINK_HPKE_V1",
      updatedAt: ts,
    })
  );

  // Strict hasOnly rejects any extra/private key field
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("e2eDevices").doc("dev_alice_bad").set({
      userId: ALICE,
      deviceId: "dev_alice_bad",
      hpkePublicKeyBase64: validPub,
      signingPublicKeyBase64: validPub,
      signingFingerprint: validFp,
      protocol: "TINK_HPKE_V1",
      privateKey: "NEVER_ALLOWED",
      updatedAt: ts,
    })
  );

  // Encrypted conversation anti-downgrade
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_e2ee").set({
      memberUids: [ALICE, BOB].sort(),
      memberNames: ["Alice", "Bob"],
      title: "Encrypted Chat",
      lastMessagePreview: "",
      conversationKind: "DIRECT",
      encrypted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("dm_e2ee").update({
      encrypted: false,
      updatedAt: pastDate(1000),
    })
  );

  // Encrypted message MUST contain placeholder body & valid Tink envelope; plaintext rejected
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_e2ee").collection("messages").doc("msg_enc_1").set({
      conversationId: "dm_e2ee",
      senderId: ALICE,
      senderName: "Alice",
      body: "[Encrypted message]",
      memberUids: [ALICE, BOB].sort(),
      readByUids: [ALICE],
      messageType: "TEXT",
      encrypted: true,
      encryptionProtocol: "TINK_HPKE_V1",
      senderDeviceId: "dev_alice_1",
      senderSigningKeyFp: validFp,
      cipherEnvelopes: { dev_alice_1: validPub, dev_bob_1: validPub },
      signature: validSig,
      clientMessageId: "msg_enc_1",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("dm_e2ee").collection("messages").doc("msg_enc_leak").set({
      conversationId: "dm_e2ee",
      senderId: ALICE,
      senderName: "Alice",
      body: "ACCIDENTAL_PLAINTEXT_LEAK",
      memberUids: [ALICE, BOB].sort(),
      readByUids: [ALICE],
      messageType: "TEXT",
      encrypted: true,
      encryptionProtocol: "TINK_HPKE_V1",
      senderDeviceId: "dev_alice_1",
      senderSigningKeyFp: validFp,
      cipherEnvelopes: { dev_alice_1: validPub, dev_bob_1: validPub },
      signature: validSig,
      clientMessageId: "msg_enc_leak",
      createdAt: ts,
    })
  );

  // Encrypted image & voice messages + /conversations/{id}/media subcollection
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_e2ee").collection("media").doc("med_img_1").set({
      ownerId: ALICE,
      conversationId: "dm_e2ee",
      memberUids: [ALICE, BOB].sort(),
      mediaKind: "IMAGE",
      contentType: "application/octet-stream",
      encrypted: true,
      sizeBytes: 12000,
      dataBase64: "AAAA",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc("dm_e2ee").collection("media").doc("med_img_1").get()
  );
  await assertFails(
    testEnv.authenticatedContext(CHARLIE).firestore()
      .collection("conversations").doc("dm_e2ee").collection("media").doc("med_img_1").get()
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_e2ee").collection("messages").doc("msg_enc_img_1").set({
      conversationId: "dm_e2ee",
      senderId: ALICE,
      senderName: "Alice",
      body: "[Encrypted image]",
      memberUids: [ALICE, BOB].sort(),
      readByUids: [ALICE],
      messageType: "IMAGE",
      mediaId: "med_img_1",
      mediaKind: "IMAGE",
      encrypted: true,
      encryptionProtocol: "TINK_HPKE_V1",
      senderDeviceId: "dev_alice_1",
      senderSigningKeyFp: validFp,
      cipherEnvelopes: { dev_alice_1: validPub, dev_bob_1: validPub },
      signature: validSig,
      clientMessageId: "msg_enc_img_1",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_e2ee").collection("messages").doc("msg_enc_audio_1").set({
      conversationId: "dm_e2ee",
      senderId: ALICE,
      senderName: "Alice",
      body: "[Encrypted voice note]",
      memberUids: [ALICE, BOB].sort(),
      readByUids: [ALICE],
      messageType: "AUDIO",
      mediaId: "med_aud_1",
      mediaKind: "AUDIO",
      encrypted: true,
      encryptionProtocol: "TINK_HPKE_V1",
      senderDeviceId: "dev_alice_1",
      senderSigningKeyFp: validFp,
      cipherEnvelopes: { dev_alice_1: validPub, dev_bob_1: validPub },
      signature: validSig,
      clientMessageId: "msg_enc_audio_1",
      createdAt: ts,
    })
  );
});

test("Legacy follows deny new creates while preserving owner delete, and remixCount safely decrements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(5000);

  // New Follow creates are disabled (replaced by mutual /connections)
  await assertFails(
    aliceDb.collection("follows").doc(`${ALICE}_${BOB}`).set({
      followerId: ALICE,
      targetId: BOB,
      followerName: "Alice",
      targetName: "Bob",
      createdAt: ts,
    })
  );

  // Legacy follow doc seeded directly can still be deleted only by followerId
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("follows").doc(`${ALICE}_${BOB}`).set({
      followerId: ALICE,
      targetId: BOB,
      followerName: "Alice",
      targetName: "Bob",
      createdAt: ts,
    });
  });
  await assertFails(
    bobDb.collection("follows").doc(`${ALICE}_${BOB}`).delete()
  );
  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE}_${BOB}`).delete()
  );

  // Blocking prevents mutual connection request as well
  await assertSucceeds(
    bobDb.collection("blocks").doc(`${BOB}_${ALICE}`).set({
      blockerId: BOB,
      blockedId: ALICE,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("connections").doc(edgeId(ALICE, BOB)).set({
      requesterId: ALICE,
      targetId: BOB,
      memberUids: [ALICE, BOB].sort(),
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Origin Moment remixCount increment and safe decrement
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_origin_del").set(validMomentPayload(ALICE))
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_origin_del").update({
      remixCount: 1,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_origin_del").update({
      remixCount: 0,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("moments").doc("m_origin_del").update({
      remixCount: -1,
      updatedAt: pastDate(500),
    })
  );
});
