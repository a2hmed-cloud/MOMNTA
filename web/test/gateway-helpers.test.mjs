import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  getApprovedSha256Fingerprints,
  getMomentCanonicalUrl,
  isSafeHttpImageUrl,
  isSafeZipEntryPath,
  isValidMomentId,
  normalizeSiteUrl,
} from "../src/lib/config.ts";
import { checkRateLimit } from "../src/lib/rate-limit.ts";

describe("MOMENTA Smart Link Gateway helpers", () => {
  it("normalizes HTTPS site URLs and rejects insecure HTTP origins", () => {
    assert.equal(
      normalizeSiteUrl("https://momnta.vercel.app///"),
      "https://momnta.vercel.app"
    );
    assert.equal(
      normalizeSiteUrl("http://insecure.example.com"),
      "https://momnta.vercel.app"
    );
    assert.equal(
      getMomentCanonicalUrl("moment_42"),
      "https://momnta.vercel.app/moment/moment_42"
    );
  });

  it("includes both local and CI debug SHA-256 fingerprints for assetlinks.json", () => {
    const fps = getApprovedSha256Fingerprints();
    assert.equal(fps.length >= 2, true);
    assert.equal(
      fps.includes("FA:5A:0C:A1:9B:70:0F:07:B8:FE:88:7B:EA:6D:10:D4:9F:52:A0:99:85:4E:00:F0:AD:9E:5C:7B:6C:46:4B:C8"),
      true
    );
    assert.equal(
      fps.includes("05:36:7D:DE:EF:5A:EB:75:7B:39:12:53:4C:49:13:E7:7F:57:76:7A:4B:0A:52:F4:2D:01:C0:F9:9A:2D:8D:FC"),
      true
    );
  });

  it("validates Moment IDs strictly", () => {
    assert.equal(isValidMomentId("m_123-abc"), true);
    assert.equal(isValidMomentId("../etc/passwd"), false);
    assert.equal(isValidMomentId(""), false);
    assert.equal(isValidMomentId("a/b"), false);
  });

  it("accepts only safe HTTPS cover image URLs", () => {
    assert.equal(isSafeHttpImageUrl("https://example.com/cover.jpg"), true);
    assert.equal(isSafeHttpImageUrl("http://example.com/cover.jpg"), false);
    assert.equal(isSafeHttpImageUrl("javascript:alert(1)"), false);
    assert.equal(isSafeHttpImageUrl("content://media/123"), false);
  });

  it("blocks zip-slip and non-APK entries during artifact extraction", () => {
    assert.equal(isSafeZipEntryPath("app-debug.apk"), true);
    assert.equal(isSafeZipEntryPath("output/MOMENTA-debug.apk"), true);
    assert.equal(isSafeZipEntryPath("../evil.apk"), false);
    assert.equal(isSafeZipEntryPath("/absolute/path.apk"), false);
    assert.equal(isSafeZipEntryPath("nested/payload.exe"), false);
    assert.equal(isSafeZipEntryPath("a\\b.apk"), false);
  });

  it("enforces sliding-window rate limits per key", () => {
    const key = `test-${Date.now()}`;
    assert.equal(checkRateLimit(key, 2, 10_000).allowed, true);
    assert.equal(checkRateLimit(key, 2, 10_000).allowed, true);
    const blocked = checkRateLimit(key, 2, 10_000);
    assert.equal(blocked.allowed, false);
    assert.ok(blocked.retryAfterSeconds >= 1);
  });
});
