const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

const pastTime = () => new Date(Date.now() - 2000);

test("Unauthenticated user is denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("public_profiles")
      .where("discoverable", "==", true)
      .get()
  );
  await assertFails(
    unauthDb.collection("chat_rooms").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("statuses").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("call_logs").get()
  );
});

test("UserPrivate PII isolation: owner succeeds, cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      notificationsEnabled: true,
      cameraPermissionEnabled: false,
      micPermissionEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cameraPermissionEnabled: true,
      fingerprintLockEnabled: true,
      passkeyEnabled: true,
      appLockEnabled: true,
      appLockPin: "1234",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      notificationsEnabled: false,
      updatedAt: pastTime(),
    })
  );
});

test("PublicProfile: owner get before create succeeds, non-owner get before create fails, aligned list succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  // First-time bootstrap: owner can check non-existent profile; non-owner cannot
  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("public_profiles").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_chat",
      bio: "Hello Chat Feed!",
      bannerUrl: "https://example.com/banner.jpg",
      dateOfBirth: "1995-08-08",
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      bannerUrl: "https://example.com/new-banner.jpg",
      dateOfBirth: "1996-01-15",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  const validDataBanner = "data:image/jpeg;base64," + "A".repeat(1200);
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      bannerUrl: validDataBanner,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  const oversizedDataBanner = "data:image/jpeg;base64," + "A".repeat(120001);
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      bannerUrl: oversizedDataBanner,
      updatedAt: new Date(Date.now() - 150),
    })
  );

  await assertSucceeds(
    bobDb.collection("public_profiles").where("discoverable", "==", true).get()
  );
  await assertFails(bobDb.collection("public_profiles").get());

  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastTime(),
    })
  );
});

test("ChatRoom & ChatMessage full CRUD: create, read, sender update, sender delete, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();

  // 1. First-time bootstrap check on non-existent global_community succeeds; private room probe fails
  await assertSucceeds(aliceDb.collection("chat_rooms").doc("global_community").get());
  await assertFails(charlieDb.collection("chat_rooms").doc("dm_alice_bob").get());

  // Public Global Room
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("global_community").set({
      type: "GLOBAL",
      title: "Global Community",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID],
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chat_rooms").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("chat_rooms").get());

  const publicMsgRef = bobDb
    .collection("chat_rooms")
    .doc("global_community")
    .collection("messages")
    .doc("msg_1");

  // Create
  await assertSucceeds(
    publicMsgRef.set({
      roomId: "global_community",
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Hello everyone!",
      messageType: "TEXT",
      edited: false,
      roomVisibility: "PUBLIC",
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update by sender succeeds; update by non-sender fails; immutable field change fails
  await assertSucceeds(
    publicMsgRef.update({
      text: "Hello everyone! (edited)",
      edited: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb
      .collection("chat_rooms")
      .doc("global_community")
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Tampered by Alice",
        edited: true,
        updatedAt: pastTime(),
      })
  );
  await assertFails(
    publicMsgRef.update({
      senderId: ALICE_UID,
      text: "Spoofed",
      edited: true,
      updatedAt: pastTime(),
    })
  );

  // Delete by sender succeeds; delete by non-sender fails
  await assertFails(
    aliceDb
      .collection("chat_rooms")
      .doc("global_community")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
  await assertSucceeds(publicMsgRef.delete());

  // 2. Private Direct Room between Alice & Bob
  const directRoomId = "dm_alice_bob";
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(directRoomId).set({
      type: "DIRECT",
      title: "Alice & Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .doc("msg_dm_1")
      .set({
        roomId: directRoomId,
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Hey Bob!",
        messageType: "TEXT",
        edited: false,
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
  );

  await assertSucceeds(
    bobDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .doc("msg_dm_1")
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .doc("msg_dm_1")
      .update({
        readBy: [BOB_UID],
        updatedAt: new Date(Date.now() - 250),
      })
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .doc("msg_dm_1")
      .update({
        readBy: [BOB_UID, CHARLIE_UID],
        updatedAt: new Date(Date.now() - 150),
      })
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(directRoomId)
      .collection("messages")
      .get()
  );
});

test("StatusUpdate unique story viewCount & CallLog ownership rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "Building Chat Feed!",
      moodTag: "Excited",
      mediaType: "NONE",
      cropZoom: 1.0,
      viewCount: 0,
      viewedBy: [],
      visibility: "PUBLIC",
      createdAt: pastTime(),
    })
  );

  // Story owner cannot inflate their own views
  await assertFails(
    aliceDb.collection("statuses").doc("status_1").update({
      viewedBy: [ALICE_UID],
      viewCount: 1,
    })
  );

  // Bob's 1st unique view succeeds
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_1").update({
      viewedBy: [BOB_UID],
      viewCount: 1,
    })
  );

  // Bob's repeat view fails (cannot re-add or inflate viewCount)
  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({
      viewedBy: [BOB_UID],
      viewCount: 2,
    })
  );
  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({
      viewedBy: [BOB_UID, "fake_uid"],
      viewCount: 2,
    })
  );

  // Charlie's 1st unique view succeeds with count 2
  await assertSucceeds(
    charlieDb.collection("statuses").doc("status_1").update({
      viewedBy: [BOB_UID, CHARLIE_UID],
      viewCount: 2,
    })
  );

  // Cannot modify caption alongside view update
  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({
      caption: "Hijacked",
      viewCount: 3,
    })
  );

  await assertSucceeds(
    bobDb.collection("statuses").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("statuses").doc("status_1").delete());
  await assertSucceeds(aliceDb.collection("statuses").doc("status_1").delete());

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("call_logs")
      .doc("call_1")
      .set({
        userId: ALICE_UID,
        peerId: BOB_UID,
        peerName: "Bob",
        callType: "VOICE",
        direction: "OUTGOING",
        durationSeconds: 120,
        createdAt: pastTime(),
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("call_logs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("call_logs").get()
  );
});

test("Strict Admin-only moderation (ayazbugti100@gmail.com), report workflow, and Ban/Recover rules", async () => {
  const ADMIN_UID = "admin_ayaz_100";
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "ayazbugti100@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "ayazbugti30@gmail.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastTime();

  // Authorized admin ayazbugti100@gmail.com can set verified=true and handle ayaz_bugti
  await assertSucceeds(
    adminDb.collection("public_profiles").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Ayaz Bugti",
      username: "ayaz_bugti",
      verified: true,
      banned: false,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin user (e.g. ayazbugti30@gmail.com) CANNOT claim verified=true or reserved @ayaz_bugti handle
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_chat",
      verified: true,
      banned: false,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "ayaz_bugti",
      verified: false,
      banned: false,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_chat",
      verified: false,
      banned: false,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // User cannot create a profile already marked banned=true
  await assertFails(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      username: "bob_chat",
      verified: false,
      banned: true,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob submits a report; ONLY ayazbugti100@gmail.com can list/read/moderate reports
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterUid: BOB_UID,
      reporterName: "Bob",
      targetUserId: ALICE_UID,
      targetDisplayName: "Alice",
      targetUsername: "alice_chat",
      reason: "Spam links",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(aliceDb.collection("reports").get());
  await assertFails(bobDb.collection("reports").get());
  await assertSucceeds(adminDb.collection("reports").get());

  // Non-admin (ayazbugti30@gmail.com) CANNOT ban Alice or ignore reports
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      banned: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_1").update({
      status: "IGNORED",
      reviewedByEmail: "bob@example.com",
      updatedAt: new Date(Date.now() - 280),
    })
  );

  // Authorized admin bans Alice and updates report
  await assertSucceeds(
    adminDb.collection("public_profiles").doc(ALICE_UID).update({
      banned: true,
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "BANNED",
      reviewedByEmail: "ayazbugti100@gmail.com",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Alice cannot self-unban
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      banned: false,
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Banned Alice cannot post messages to global_community
  await assertSucceeds(
    adminDb.collection("chat_rooms").doc("global_community").set({
      type: "GLOBAL",
      title: "Global Community",
      createdBy: ADMIN_UID,
      memberUids: [ADMIN_UID, ALICE_UID],
      visibility: "PUBLIC",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb
      .collection("chat_rooms")
      .doc("global_community")
      .collection("messages")
      .doc("msg_banned")
      .set({
        roomId: "global_community",
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Should be blocked",
        messageType: "TEXT",
        edited: false,
        roomVisibility: "PUBLIC",
        memberUids: [ADMIN_UID, ALICE_UID],
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
  );

  // Authorized admin recovers Alice
  await assertSucceeds(
    adminDb.collection("public_profiles").doc(ALICE_UID).update({
      banned: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "RECOVERED",
      reviewedByEmail: "ayazbugti100@gmail.com",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Voice messages, VoiceCallSession signaling, usernameVersion, and addedHandles rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();

  // Profiles with usernameVersion
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_v1",
      usernameVersion: 1,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      username: "bob_v1",
      usernameVersion: 1,
      online: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Direct room with addedHandles tracking
  const roomId = "dm_alice_bob";
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      addedHandles: {
        [ALICE_UID]: "bob_v1#1",
        [BOB_UID]: "alice_v1#1",
      },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Voice message with audioBase64 + audioDurationMs
  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("voice_1")
      .set({
        roomId,
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Voice message (0:03)",
        messageType: "VOICE",
        audioBase64: "AAAA",
        audioDurationMs: 3000,
        edited: false,
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob updates username -> v2 -> back to bob_v1 (v3)
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).update({
      username: "bob_temp",
      usernameVersion: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).update({
      username: "bob_v1",
      usernameVersion: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  // Alice re-adds bob_v1 at v3
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).update({
      addedHandles: {
        [ALICE_UID]: "bob_v1#3",
        [BOB_UID]: "alice_v1#1",
      },
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Voice call signaling: Alice calls Bob; Bob accepts; Charlie cannot read or tamper
  const callRef = aliceDb.collection("voice_calls").doc("call_1");
  await assertSucceeds(
    callRef.set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      roomId,
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      speakerOn: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("voice_calls").doc("call_1").update({
      status: "CONNECTED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(charlieDb.collection("voice_calls").doc("call_1").get());
  await assertFails(
    charlieDb.collection("voice_calls").doc("call_1").update({
      status: "ENDED",
      updatedAt: pastTime(),
    })
  );
});

test("Message replies and permanent two-sided delete in private direct rooms", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();
  const roomId = "dm_alice_bob";

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends a voice message
  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("voice_orig")
      .set({
        roomId,
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Voice message (0:05)",
        messageType: "VOICE",
        audioBase64: "AAAA",
        audioDurationMs: 5000,
        edited: false,
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob replies directly to Alice's voice message
  await assertSucceeds(
    bobDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("reply_1")
      .set({
        roomId,
        senderId: BOB_UID,
        senderName: "Bob",
        text: "Got your voice note!",
        messageType: "TEXT",
        replyToMessageId: "voice_orig",
        replyToSenderName: "Alice",
        replyToText: "Voice message (0:05)",
        replyToMessageType: "VOICE",
        edited: false,
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Outsider Charlie cannot delete messages in Alice & Bob's room
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("voice_orig")
      .delete()
  );

  // Receiver Bob CAN permanently delete Alice's voice message so it's gone for both sides
  await assertSucceeds(
    bobDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("voice_orig")
      .delete()
  );

  // Sender Alice CAN permanently delete Bob's reply as well
  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc("reply_1")
      .delete()
  );
});

test("Real-time typingUsers indicator updates: participant-scoped allow and spoof/outsider deny", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();
  const roomId = "dm_alice_bob";

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can mark herself as typing
  const aliceTs = pastTime();
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).update({
      typingUsers: { [ALICE_UID]: aliceTs },
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob can mark himself as typing alongside Alice
  const bobTs = pastTime();
  await assertSucceeds(
    bobDb.collection("chat_rooms").doc(roomId).update({
      typingUsers: { [ALICE_UID]: aliceTs, [BOB_UID]: bobTs },
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Bob CANNOT spoof or clear Alice's typing entry
  await assertFails(
    bobDb.collection("chat_rooms").doc(roomId).update({
      typingUsers: { [BOB_UID]: bobTs },
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Non-member Charlie CANNOT set typing status in Alice & Bob's private room
  await assertFails(
    charlieDb.collection("chat_rooms").doc(roomId).update({
      typingUsers: { [ALICE_UID]: aliceTs, [BOB_UID]: bobTs, [CHARLIE_UID]: pastTime() },
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Alice can clear only her own typing entry
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).update({
      typingUsers: { [BOB_UID]: bobTs },
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Strict ID bans via banned_users block chats, rooms, and stories until recovered", async () => {
  const ADMIN_UID = "admin_ayaz_100";
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "ayazbugti100@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "ayazbugti30@gmail.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  // Unauthenticated and non-admin users cannot write banned_users
  await assertFails(unauthDb.collection("banned_users").get());
  await assertFails(
    unauthDb.collection("banned_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      bannedAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("banned_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      bannedAt: now,
      updatedAt: now,
    })
  );

  // Admin cannot self-ban
  await assertFails(
    adminDb.collection("banned_users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Ayaz Bugti",
      reason: "Self ban",
      bannedAt: now,
      updatedAt: now,
    })
  );

  // Admin creates strict ID ban record for Alice (even without public_profiles doc)
  await assertSucceeds(
    adminDb.collection("banned_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice_chat",
      reason: "Strict ID ban policy",
      bannedBy: "ayazbugti100@gmail.com",
      bannedAt: now,
      updatedAt: now,
    })
  );

  // Signed-in users can read live banned_users list
  await assertSucceeds(bobDb.collection("banned_users").get());
  await assertSucceeds(aliceDb.collection("banned_users").doc(ALICE_UID).get());

  // Strictly banned Alice cannot create a direct room, post a status, or update global room
  await assertFails(
    aliceDb.collection("chat_rooms").doc("dm_alice_bob").set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("status_banned").set({
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "Trying to post while banned",
      mediaType: "NONE",
      cropZoom: 1.0,
      viewCount: 0,
      visibility: "PUBLIC",
      createdAt: now,
    })
  );

  // Admin lifts strict ID ban; Alice can immediately create direct room & post status
  await assertSucceeds(adminDb.collection("banned_users").doc(ALICE_UID).delete());
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("dm_alice_bob").set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_ok").set({
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "Recovered!",
      mediaType: "NONE",
      cropZoom: 1.0,
      viewCount: 0,
      visibility: "PUBLIC",
      createdAt: now,
    })
  );
});

test("MessageReaction subcollection under chat_rooms/{roomId}/messages/{messageId}/reactions", async () => {
  const ADMIN_UID = "admin_ayaz_100";
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "ayazbugti100@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();
  const roomId = "dm_alice_bob";
  const msgId = "msg_react_1";

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .set({
        roomId,
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "React to this message!",
        messageType: "TEXT",
        edited: false,
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob creates a reaction under reactions/{BOB_UID}
  const bobReactionRef = bobDb
    .collection("chat_rooms")
    .doc(roomId)
    .collection("messages")
    .doc(msgId)
    .collection("reactions")
    .doc(BOB_UID);

  await assertSucceeds(
    bobReactionRef.set({
      messageId: msgId,
      roomId,
      userId: BOB_UID,
      userName: "Bob",
      emoji: "❤️",
      roomVisibility: "PRIVATE",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can list member-scoped reactions; outsider Charlie cannot
  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .doc(BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .doc(CHARLIE_UID)
      .set({
        messageId: msgId,
        roomId,
        userId: CHARLIE_UID,
        userName: "Charlie",
        emoji: "😂",
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Alice cannot modify Bob's reaction doc
  await assertFails(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .doc(BOB_UID)
      .update({
        emoji: "👍",
        updatedAt: new Date(Date.now() - 200),
      })
  );

  // Bob updates his emoji reaction
  await assertSucceeds(
    bobReactionRef.update({
      emoji: "🔥",
      userName: "Bob",
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Banned Alice cannot create a new reaction
  await assertSucceeds(
    adminDb.collection("banned_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      reason: "Test reaction ban",
      bannedBy: "ayazbugti100@gmail.com",
      bannedAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .doc(ALICE_UID)
      .set({
        messageId: msgId,
        roomId,
        userId: ALICE_UID,
        userName: "Alice",
        emoji: "😂",
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
  );
  await assertSucceeds(adminDb.collection("banned_users").doc(ALICE_UID).delete());

  // Unbanned Alice reacts and Bob removes his own reaction
  await assertSucceeds(
    aliceDb
      .collection("chat_rooms")
      .doc(roomId)
      .collection("messages")
      .doc(msgId)
      .collection("reactions")
      .doc(ALICE_UID)
      .set({
        messageId: msgId,
        roomId,
        userId: ALICE_UID,
        userName: "Alice",
        emoji: "😂",
        roomVisibility: "PRIVATE",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
  );
  await assertSucceeds(bobReactionRef.delete());
});

test("UserPrivate deletedRoomIds, blockedUserIds, and renamedRooms persistence + isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      notificationsEnabled: true,
      cameraPermissionEnabled: false,
      micPermissionEnabled: false,
      deletedRoomIds: ["old_room_1"],
      blockedUserIds: [CHARLIE_UID],
      renamedRooms: { dm_alice_bob: "Best Friend Bob" },
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      deletedRoomIds: ["old_room_1", "old_room_2"],
      blockedUserIds: [],
      renamedRooms: { dm_alice_bob: "Bob Official" },
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      deletedRoomIds: [],
      updatedAt: pastTime(),
    })
  );
});

test("VoiceCallSession callee answer, mute/speaker toggle, and end lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  const callId = "call_lifecycle_1";
  await assertSucceeds(
    aliceDb.collection("voice_calls").doc(callId).set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      roomId: "dm_alice_bob",
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      speakerOn: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Callee queries incoming calls matching calleeUid or callerUid
  await assertSucceeds(
    bobDb.collection("voice_calls").where("calleeUid", "==", BOB_UID).get()
  );

  // Callee answers call -> CONNECTED
  await assertSucceeds(
    bobDb.collection("voice_calls").doc(callId).update({
      status: "CONNECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Callee toggles mute & speaker
  await assertSucceeds(
    bobDb.collection("voice_calls").doc(callId).update({
      calleeMuted: true,
      speakerOn: true,
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Either participant ends call -> ENDED
  await assertSucceeds(
    aliceDb.collection("voice_calls").doc(callId).update({
      status: "ENDED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("VoiceCallSession seenByCallee can only be set by callee, and CallLog seen flag updates cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();
  const callId = "call_seen_test_1";

  // Caller cannot set seenByCallee = true on create
  await assertFails(
    aliceDb.collection("voice_calls").doc("call_bad_seen").set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      roomId: "dm_alice_bob",
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      speakerOn: false,
      seenByCallee: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Caller starts ringing call with seenByCallee = false
  await assertSucceeds(
    aliceDb.collection("voice_calls").doc(callId).set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      roomId: "dm_alice_bob",
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      speakerOn: false,
      seenByCallee: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Caller cannot forge seenByCallee = true
  await assertFails(
    aliceDb.collection("voice_calls").doc(callId).update({
      seenByCallee: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Callee sets seenByCallee = true upon receiving/answering call
  await assertSucceeds(
    bobDb.collection("voice_calls").doc(callId).update({
      seenByCallee: true,
      status: "CONNECTED",
      updatedAt: new Date(Date.now() - 150),
    })
  );

  // Caller creates CallLog with seen = false, then updates to seen = true after callee sees call
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("call_logs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      peerId: BOB_UID,
      peerName: "Bob",
      callType: "VOICE",
      direction: "OUTGOING",
      durationSeconds: 0,
      seen: false,
      voiceCallId: callId,
      createdAt: now,
    })
  );
  await assertSucceeds(
    logRef.update({
      seen: true,
      durationSeconds: 12,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("call_logs").doc("log_1").update({
      seen: true,
    })
  );
});

test("Multi-Gmail account_credentials: creation, recovery across Gmail UIDs, and scraping block", async () => {
  const gmail1Db = testEnv.authenticatedContext(ALICE_UID, {
    email: "ayazbugti30@gmail.com",
    email_verified: true,
  }).firestore();
  const gmail2Db = testEnv.authenticatedContext(BOB_UID, {
    email: "user.other@gmail.com",
    email_verified: true,
  }).firestore();
  const attackerDb = testEnv.authenticatedContext(CHARLIE_UID, {
    email: "attacker@gmail.com",
    email_verified: true,
  }).firestore();
  const now = pastTime();
  const credId = "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92";

  // Account creation under Gmail #1
  await assertSucceeds(
    gmail1Db.collection("account_credentials").doc(credId).set({
      username: "ayaz_user_30",
      ownerUid: ALICE_UID,
      displayName: "Ayaz User 30",
      dateOfBirth: "1999-05-10",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries are denied to prevent credential enumeration/scraping
  await assertFails(attackerDb.collection("account_credentials").get());

  // Cannot tamper with displayName from a non-owner account
  await assertFails(
    attackerDb.collection("account_credentials").doc(credId).update({
      ownerUid: CHARLIE_UID,
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reserved admin handle cannot be claimed by non-admin
  await assertFails(
    attackerDb.collection("account_credentials").doc("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa").set({
      username: "ayaz_bugti",
      ownerUid: CHARLIE_UID,
      displayName: "Fake Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // User logging in from Gmail #2 with verified credential ID recovers ownership
  await assertSucceeds(
    gmail2Db.collection("account_credentials").doc(credId).update({
      ownerUid: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Direct chat room & messages can be permanently deleted by either participant, but never by outsider", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();
  const roomId = "dm_perm_del_1";

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).set({
      type: "DIRECT",
      title: "Bob",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc(roomId).collection("messages").doc("m1").set({
      roomId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hello permanent delete",
      messageType: "TEXT",
      edited: false,
      readBy: [ALICE_UID],
      roomVisibility: "PRIVATE",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider Charlie cannot delete messages or room
  await assertFails(charlieDb.collection("chat_rooms").doc(roomId).collection("messages").doc("m1").delete());
  await assertFails(charlieDb.collection("chat_rooms").doc(roomId).delete());

  // Participant Bob (even though not createdBy) can permanently delete DM message and DM room
  await assertSucceeds(bobDb.collection("chat_rooms").doc(roomId).collection("messages").doc("m1").delete());
  await assertSucceeds(bobDb.collection("chat_rooms").doc(roomId).delete());
});


