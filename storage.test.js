/**
 * MOMENTA Firebase Storage Security Rules Test Suite
 *
 * Run against the Firebase Storage Emulator:
 *   firebase emulators:exec --only storage "node --test storage.test.js"
 *
 * Verifies:
 * - Default deny for unauthenticated users and arbitrary paths
 * - Owner-scoped write & delete isolation for Moment media, covers, and avatars
 * - Cross-user direct READ denial for Moment media & covers (must use getMomentMediaAccess)
 * - Signed-in read allowance for public hybrid identity avatars
 * - Strict MIME allowlist (image/jpeg, image/png, image/webp) and 10 MB size limit
 * - Invalid filename rejection (path traversal, executables)
 */
const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const HAS_RULES_TESTING = (() => {
  try {
    require.resolve("@firebase/rules-unit-testing");
    return true;
  } catch {
    return false;
  }
})();

const HAS_STORAGE_EMULATOR = Boolean(process.env.FIREBASE_STORAGE_EMULATOR_HOST);

if (!HAS_RULES_TESTING || !HAS_STORAGE_EMULATOR) {
  describe("MOMENTA storage.rules (emulator prerequisite check)", () => {
    it("skips live emulator execution when Storage Emulator host or rules-unit-testing is unavailable", (t) => {
      t.skip(
        `Missing prerequisite: emulator=${HAS_STORAGE_EMULATOR}, @firebase/rules-unit-testing=${HAS_RULES_TESTING}`
      );
    });
  });
} else {
  const {
    initializeTestEnvironment,
    assertFails,
    assertSucceeds,
  } = require("@firebase/rules-unit-testing");

  let testEnv;
  const smallJpg = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]);

  describe("MOMENTA Storage Security Rules", () => {
    before(async () => {
      const [host, portStr] = process.env.FIREBASE_STORAGE_EMULATOR_HOST.split(":");
      testEnv = await initializeTestEnvironment({
        projectId: "gen-lang-client-0450423666",
        storage: {
          host,
          port: Number(portStr),
          rules: fs.readFileSync(path.join(__dirname, "storage.rules"), "utf8"),
        },
      });
    });

    beforeEach(async () => {
      await testEnv.clearStorage();
    });

    after(async () => {
      if (testEnv) await testEnv.cleanup();
    });

    it("denies unauthenticated uploads and reads everywhere", async () => {
      const unauth = testEnv.unauthenticatedContext().storage();
      await assertFails(
        unauth.ref("moments/m1/media/alice_img1.jpg").put(smallJpg, {
          contentType: "image/jpeg",
        })
      );
      await assertFails(unauth.ref("users/alice/avatar/pic.jpg").getDownloadURL());
    });

    it("denies arbitrary paths outside allowed prefixes", async () => {
      const alice = testEnv.authenticatedContext("alice").storage();
      await assertFails(
        alice.ref("misc/random.jpg").put(smallJpg, {
          contentType: "image/jpeg",
        })
      );
    });

    it("allows owner-prefixed image upload and read on Moment media, denies cross-user read & delete", async () => {
      const alice = testEnv.authenticatedContext("alice").storage();
      const bob = testEnv.authenticatedContext("bob").storage();
      const mediaPath = "moments/m1/media/alice_sample123.jpg";

      await assertSucceeds(
        alice.ref(mediaPath).put(smallJpg, { contentType: "image/jpeg" })
      );
      await assertSucceeds(alice.ref(mediaPath).getDownloadURL());
      // Bob cannot read directly because Storage Rules cannot query MOMENTA's named Firestore DB
      await assertFails(bob.ref(mediaPath).getDownloadURL());
      await assertFails(
        bob.ref(mediaPath).put(smallJpg, { contentType: "image/jpeg" })
      );
      await assertFails(bob.ref(mediaPath).delete());
      await assertSucceeds(alice.ref(mediaPath).delete());
    });

    it("rejects non-image MIME types and filenames without valid extension", async () => {
      const alice = testEnv.authenticatedContext("alice").storage();
      await assertFails(
        alice.ref("moments/m1/media/alice_doc.jpg").put(smallJpg, {
          contentType: "application/pdf",
        })
      );
      await assertFails(
        alice.ref("moments/m1/media/alice_payload.sh").put(smallJpg, {
          contentType: "image/jpeg",
        })
      );
    });

    it("restricts user covers to owner only while allowing signed-in reads for avatars", async () => {
      const alice = testEnv.authenticatedContext("alice").storage();
      const bob = testEnv.authenticatedContext("bob").storage();

      await assertSucceeds(
        alice.ref("users/alice/covers/cover1.webp").put(smallJpg, {
          contentType: "image/webp",
        })
      );
      await assertSucceeds(alice.ref("users/alice/covers/cover1.webp").getDownloadURL());
      await assertFails(bob.ref("users/alice/covers/cover1.webp").getDownloadURL());

      await assertSucceeds(
        alice.ref("users/alice/avatar/avatar1.png").put(smallJpg, {
          contentType: "image/png",
        })
      );
      await assertSucceeds(bob.ref("users/alice/avatar/avatar1.png").getDownloadURL());
      await assertFails(bob.ref("users/alice/avatar/avatar1.png").delete());
    });

    it("enforces 10 MB maximum file size", async () => {
      const alice = testEnv.authenticatedContext("alice").storage();
      const oversized = new Uint8Array(10 * 1024 * 1024 + 1);
      await assertFails(
        alice.ref("users/alice/covers/huge.jpg").put(oversized, {
          contentType: "image/jpeg",
        })
      );
    });
  });
}
