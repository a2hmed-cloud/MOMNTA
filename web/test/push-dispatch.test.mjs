import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  buildSafeNotificationPayload,
  evaluateNotificationDeliveryPolicy,
  extractBearerToken,
  isValidPushId,
  validateDispatchRequestBody,
} from "../src/lib/push-dispatch.ts";

describe("MOMENTA Vercel Spark push dispatch helpers", () => {
  it("extracts valid Bearer tokens and rejects malformed headers", () => {
    assert.equal(
      extractBearerToken("Bearer eyJhbGciOiJSUzI1NiIsImtpZCI6IjEyMzQ1In0.payload.sig"),
      "eyJhbGciOiJSUzI1NiIsImtpZCI6IjEyMzQ1In0.payload.sig"
    );
    assert.equal(extractBearerToken(null), null);
    assert.equal(extractBearerToken("Basic abc123"), null);
    assert.equal(extractBearerToken("Bearer short"), null);
    assert.equal(extractBearerToken("Bearer bad token with spaces"), null);
  });

  it("validates dispatch bodies strictly without trusting client-supplied copy", () => {
    assert.deepEqual(
      validateDispatchRequestBody({
        recipientId: "uid_recipient_2",
        notificationId: "msg_abc123",
        title: "Spoofed Title",
        body: "Spoofed Body",
      }),
      {
        ok: true,
        recipientId: "uid_recipient_2",
        notificationId: "msg_abc123",
      }
    );
    assert.equal(validateDispatchRequestBody(null).ok, false);
    assert.equal(
      validateDispatchRequestBody({ recipientId: "../bad", notificationId: "ok_1" }).ok,
      false
    );
    assert.equal(
      validateDispatchRequestBody({ recipientId: "uid_2", notificationId: "a/b" }).ok,
      false
    );
    assert.equal(isValidPushId("archive_consent_m1"), true);
    assert.equal(isValidPushId(""), false);
  });

  it("redacts E2EE chat and non-public Moment notification payloads", () => {
    const chatPayload = buildSafeNotificationPayload({
      kind: "MESSAGE",
      title: "Message from Nadia",
      body: "Secret chat text should never appear on lockscreen",
      targetId: "dm_u1_u2",
      isPublicTarget: true,
      actorName: "Nadia",
      messageId: "msg_enc_77",
      encrypted: true,
    });
    assert.equal(chatPayload.channelId, "momenta_messages");
    assert.equal(chatPayload.isPrivate, "true");
    assert.equal(chatPayload.title, "MOMENTA");
    assert.equal(chatPayload.body, "You have a new message in MOMENTA.");
    assert.equal(chatPayload.conversationId, "dm_u1_u2");
    assert.equal(chatPayload.messageId, "msg_enc_77");
    assert.equal(chatPayload.senderName, "Nadia");
    assert.equal(chatPayload.encrypted, "true");
    assert.equal(chatPayload.preview, "");
    assert.equal(chatPayload.momentId, "");

    const plainChatPayload = buildSafeNotificationPayload({
      kind: "MESSAGE",
      title: "Message from Nadia",
      body: "Hey, are we meeting at 6?",
      targetId: "grp_1",
      isPublicTarget: false,
      actorName: "Nadia",
      messageId: "msg_plain_1",
      encrypted: false,
    });
    assert.equal(plainChatPayload.encrypted, "false");
    assert.equal(plainChatPayload.preview, "Hey, are we meeting at 6?");
    assert.equal(plainChatPayload.senderName, "Nadia");
    assert.equal(plainChatPayload.messageId, "msg_plain_1");

    const privateMomentPayload = buildSafeNotificationPayload({
      kind: "CONTRIBUTED",
      title: "Private Secret Title",
      body: "Private entry body",
      targetId: "moment_99",
      isPublicTarget: false,
    });
    assert.equal(privateMomentPayload.channelId, "momenta_living_moments");
    assert.equal(privateMomentPayload.isPrivate, "true");
    assert.equal(privateMomentPayload.title, "MOMENTA");
    assert.equal(privateMomentPayload.momentId, "moment_99");

    const publicMomentPayload = buildSafeNotificationPayload({
      kind: "RESONATED",
      title: "Sunrise Walk resonated",
      body: "Karim resonated with Sunrise Walk",
      targetId: "moment_public_1",
      isPublicTarget: true,
    });
    assert.equal(publicMomentPayload.isPrivate, "false");
    assert.equal(publicMomentPayload.title, "Sunrise Walk resonated");
    assert.equal(publicMomentPayload.body, "Karim resonated with Sunrise Walk");

    const connectionPayload = buildSafeNotificationPayload({
      kind: "CONNECTION_REQUEST",
      title: "New connection request",
      body: "Nadia would like to connect on MOMENTA.",
      targetId: "uid_nadia",
      isPublicTarget: false,
    });
    assert.equal(connectionPayload.isPrivate, "false");
    assert.equal(connectionPayload.title, "New connection request");
  });

  it("enforces category frequencies, quiet hours, and ARCHIVE_CONSENT bypass", () => {
    assert.deepEqual(
      evaluateNotificationDeliveryPolicy({
        kind: "MESSAGE",
        category: "MESSAGES",
        nowUtcHour: 12,
        prefs: {
          messages: { pushEnabled: true, frequency: "IMMEDIATE" },
        },
      }),
      { shouldSendPush: true, reason: "ALLOW" }
    );

    assert.deepEqual(
      evaluateNotificationDeliveryPolicy({
        kind: "RESONATED",
        category: "MY_MOMENTS",
        nowUtcHour: 12,
        prefs: {
          myMoments: { pushEnabled: true, frequency: "DAILY_DIGEST" },
        },
      }),
      { shouldSendPush: false, reason: "DEFERRED_TO_DIGEST" }
    );

    assert.deepEqual(
      evaluateNotificationDeliveryPolicy({
        kind: "CONTRIBUTED",
        category: "CONTRIBUTIONS",
        nowUtcHour: 23,
        prefs: {
          quietHoursEnabled: true,
          quietStartHour: 22,
          quietEndHour: 7,
          contributions: { pushEnabled: true, frequency: "IMMEDIATE" },
        },
      }),
      { shouldSendPush: false, reason: "QUIET_HOURS" }
    );

    assert.deepEqual(
      evaluateNotificationDeliveryPolicy({
        kind: "ARCHIVE_CONSENT",
        category: "SYSTEM",
        nowUtcHour: 23,
        prefs: {
          quietHoursEnabled: true,
          quietStartHour: 22,
          quietEndHour: 7,
        },
      }),
      { shouldSendPush: true, reason: "ALLOW" }
    );
  });
});
