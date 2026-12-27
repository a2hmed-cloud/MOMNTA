import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  isSafeHttpImageUrl,
  isSafeZipEntryPath,
  isValidMomentId,
  normalizeSiteUrl,
} from "../src/lib/config.ts";
import { checkRateLimit } from "../src/lib/rate-limit.ts";

describe("MOMENTA Smart Link Gateway helpers", () => {
  it("normalizes HTTPS site URLs and rejects insecure HTTP origins", () => {
    assert.equal(
      normalizeSiteUrl("https://momenta-gateway.vercel.app///"),
      "https://momenta-gateway.vercel.app"
    );
    assert.equal(
      normalizeSiteUrl("http://insecure.example.com"),
      "https://momenta-gateway.vercel.app"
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
