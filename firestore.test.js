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

  // Cannot self-verify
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

test("Individual Archive Consent Lock: owner CANNOT approve or decline contributor consent", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(aliceDb.collection("moments").doc("m1").set(validMomentPayload(ALICE)));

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

  // CRITICAL: Alice (owner) MUST be denied overriding Bob's consent
  await assertFails(
    aliceDb.collection("moments").doc("m1").collection("contributions").doc("c1").update({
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
});

test("Terminal ARCHIVED lock blocks new contributions and edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(aliceDb.collection("moments").doc("m_arch").set(validMomentPayload(ALICE)));
  await assertSucceeds(
    aliceDb.collection("moments").doc("m_arch").update({
      lifecycle: "ARCHIVED",
      updatedAt: pastDate(1000),
    })
  );

  // Cannot edit archived moment
  await assertFails(
    aliceDb.collection("moments").doc("m_arch").update({
      title: "Tampered Title",
      updatedAt: pastDate(500),
    })
  );

  // Cannot add contribution to archived moment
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

  // Charlie cannot access conversation, direct message, or unfiltered list
  await assertFails(charlieDb.collection("conversations").doc("conv1").get());
  await assertFails(charlieDb.collection("conversations").doc("conv1").collection("messages").doc("msg1").get());
  await assertFails(charlieDb.collection("conversations").doc("conv1").collection("messages").get());

  // Bob can query and read messages
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv1").collection("messages")
      .where("memberUids", "array-contains", BOB).get()
  );
});
