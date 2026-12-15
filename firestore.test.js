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
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "newasiamobile06@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

async function seedActiveUser(uid, username, fullName) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(5000);
    await db.collection("users").doc(uid).set({
      userId: uid,
      username,
      fullName,
      bio: "Hello Verve!",
      location: "San Francisco",
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      friendsCount: 0,
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    });
  });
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated requests are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").where("accountStatus", "==", "active").get());
  await assertFails(unauth.collection("posts").where("status", "==", "active").get());
  await assertFails(unauth.collection("reports").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice",
      fullName: "Alice",
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      friendsCount: 0,
      accountStatus: "active",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile creation, PII isolation, shadow updates, and timestamp bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Create profile without PII
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_v",
      fullName: "Alice Vance",
      bio: "Photographer & traveler",
      location: "Seattle",
      privateAccount: false,
      followersCount: 0,
      followingCount: 0,
      friendsCount: 0,
      accountStatus: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Store PII in /private/account
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      darkModeEnabled: false,
      allowFriendRequests: true,
      showActivityStatus: true,
      updatedAt: now,
    })
  );

  // Bob can query active public profiles, but CANNOT read Alice's private PII doc
  await assertSucceeds(
    bobDb.collection("users").where("accountStatus", "==", "active").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );

  // Owner cannot elevate accountStatus or inject @DocumentId 'id'
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Future bio",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Posts, Reels, Likes, Comments, Replies, and Suspended-User Enforcement", async () => {
  await seedActiveUser(ALICE_UID, "alice_v", "Alice Vance");
  await seedActiveUser(BOB_UID, "bob_k", "Bob Kim");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  // Create feed post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      authorUsername: "alice_v",
      content: "Golden hour in SF #photography #sunset",
      mediaType: "image",
      mediaUrl: "https://example.com/photo.jpg",
      hashtags: ["photography", "sunset"],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered list on posts fails; filtered by status == active succeeds
  await assertFails(bobDb.collection("posts").get());
  await assertSucceeds(bobDb.collection("posts").where("status", "==", "active").get());

  // Bob likes Alice's post and increments likesCount by +1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      postId: "post_1",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot inflate likesCount by +50
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 51,
      updatedAt: pastDate(500),
    })
  );

  // Bob comments and Alice replies
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob Kim",
      content: "Amazing shot!",
      status: "active",
      createdAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_2").set({
      postId: "post_1",
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      parentCommentId: "c_1",
      replyToName: "Bob Kim",
      content: "Thank you Bob!",
      status: "active",
      createdAt: pastDate(800),
      updatedAt: pastDate(800),
    })
  );

  // Bob cannot edit or delete Alice's post
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      content: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
});

test("Friend Requests, Messaging, Notifications, and Blocked Users", async () => {
  await seedActiveUser(ALICE_UID, "alice_v", "Alice Vance");
  await seedActiveUser(BOB_UID, "bob_k", "Bob Kim");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(3000);

  // Alice sends friend request to Bob
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc("req_1").set({
      fromUserId: ALICE_UID,
      toUserId: BOB_UID,
      fromName: "Alice Vance",
      toName: "Bob Kim",
      participants: [ALICE_UID, BOB_UID],
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-accept her own outgoing request
  await assertFails(
    aliceDb.collection("friend_requests").doc("req_1").update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );

  // Bob accepts
  await assertSucceeds(
    bobDb.collection("friend_requests").doc("req_1").update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );

  // Participant-filtered query succeeds; Charlie cannot query
  await assertSucceeds(
    bobDb.collection("friend_requests").where("participants", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("friend_requests").where("participants", "array-contains", BOB_UID).get()
  );

  // Conversation & Messages
  const convId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice Vance", [BOB_UID]: "Bob Kim" },
      participantAvatars: {},
      lastMessage: "Hey Bob!",
      lastSenderId: ALICE_UID,
      unreadBy: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Hey Bob!",
      read: false,
      createdAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_2").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob Kim",
      participantIds: [ALICE_UID, BOB_UID],
      text: "",
      imageUrl: "data:image/jpeg;base64,AAAA",
      read: false,
      createdAt: pastDate(1400),
    })
  );
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Notification to Bob (actor must be Alice)
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice Vance",
      type: "message",
      targetId: convId,
      previewText: "Hey Bob!",
      read: false,
      createdAt: pastDate(1200),
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").update({
      read: true,
    })
  );
});

test("Admin Dashboard authorization, Email Spoofing Protection, and Moderation", async () => {
  await seedActiveUser(ALICE_UID, "alice_v", "Alice Vance");
  await seedActiveUser(BOB_UID, "bob_k", "Bob Kim");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(3000);
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_bad").set({
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      authorUsername: "alice_v",
      content: "Spam link",
      mediaType: "text",
      hashtags: [],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob files report
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      reporterName: "Bob Kim",
      targetType: "post",
      targetId: "post_bad",
      targetOwnerId: ALICE_UID,
      reason: "Spam",
      details: "Looks like spam",
      status: "pending",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Spoofed admin (email_verified: false) is rejected!
  await assertFails(
    spoofedAdminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      reviewedBy: "spoof_1",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(1000),
    })
  );

  // Verified bootstrapped admin succeeds!
  await assertSucceeds(
    verifiedAdminDb.collection("posts").doc("post_bad").update({
      status: "removed",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      reviewedBy: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Suspended Alice can no longer create new posts
  await assertFails(
    aliceDb.collection("posts").doc("post_blocked").set({
      authorId: ALICE_UID,
      authorName: "Alice Vance",
      authorUsername: "alice_v",
      content: "Can I still post?",
      mediaType: "text",
      hashtags: [],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      status: "active",
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Regular users cannot self-promote to admin or moderate others, while participants can mark messages read", async () => {
  await seedActiveUser(ALICE_UID, "alice_v", "Alice Vance");
  await seedActiveUser(BOB_UID, "bob_k", "Bob Kim");
  await seedActiveUser(CHARLIE_UID, "charlie_d", "Charlie Diaz");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(3000);

  // Regular user cannot grant themselves admin privileges in /admins/{uid}
  await assertFails(
    bobDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      role: "admin",
    })
  );

  // Regular user cannot suspend/ban another user
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "banned",
      updatedAt: pastDate(1000),
    })
  );

  // Seed conversation & message from Alice to Bob
  const convId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice Vance", [BOB_UID]: "Bob Kim" },
      participantAvatars: {},
      lastMessage: "Hi Bob",
      lastSenderId: ALICE_UID,
      unreadBy: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_read_test").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice Vance",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Hi Bob",
      read: false,
      createdAt: pastDate(2000),
    })
  );

  // Bob (recipient participant) can mark the message read = true
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_read_test").update({
      read: true,
    })
  );

  // Bob cannot tamper with message text during a read update
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_read_test").update({
      read: true,
      text: "Tampered",
    })
  );

  // Non-participant Charlie cannot mark messages read or inject messages
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("m_read_test").update({
      read: true,
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("m_hack").set({
      conversationId: convId,
      senderId: CHARLIE_UID,
      senderName: "Charlie Diaz",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Intruder",
      read: false,
      createdAt: pastDate(1000),
    })
  );

  // Share ("system") notification from Alice to Bob succeeds; spoofed actorId fails
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_share").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice Vance",
      type: "system",
      targetId: "post_shared_1",
      previewText: "Alice Vance shared your post",
      read: false,
      createdAt: pastDate(900),
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_spoof").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice Vance",
      type: "system",
      targetId: "post_shared_1",
      previewText: "Spoofed notification",
      read: false,
      createdAt: pastDate(900),
    })
  );
});

test("Two-account Mutual Friends, Follow System, Reels, and Notification flows", async () => {
  await seedActiveUser(ALICE_UID, "alice_v", "Alice Vance");
  await seedActiveUser(BOB_UID, "bob_k", "Bob Kim");
  await seedActiveUser(CHARLIE_UID, "charlie_d", "Charlie Diaz");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(4000);

  // 1. Mutual Friends: Alice & Charlie are friends, Bob & Charlie are friends
  const reqAliceCharlie = `${ALICE_UID}_${CHARLIE_UID}`;
  const reqBobCharlie = `${BOB_UID}_${CHARLIE_UID}`;

  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(reqAliceCharlie).set({
      fromUserId: ALICE_UID,
      toUserId: CHARLIE_UID,
      fromName: "Alice Vance",
      toName: "Charlie Diaz",
      participants: [ALICE_UID, CHARLIE_UID],
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Cannot create friend edge BEFORE friend_request is accepted
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(CHARLIE_UID).set({
      userId: ALICE_UID,
      friendId: CHARLIE_UID,
      friendName: "Charlie Diaz",
      createdAt: pastDate(3000),
    })
  );

  // Charlie accepts Alice's request -> friend edges succeed
  await assertSucceeds(
    charlieDb.collection("friend_requests").doc(reqAliceCharlie).update({
      status: "accepted",
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(ALICE_UID).collection("friends").doc(CHARLIE_UID).set({
      userId: ALICE_UID,
      friendId: CHARLIE_UID,
      friendName: "Charlie Diaz",
      createdAt: pastDate(2400),
    })
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).collection("friends").doc(ALICE_UID).set({
      userId: CHARLIE_UID,
      friendId: ALICE_UID,
      friendName: "Alice Vance",
      createdAt: pastDate(2400),
    })
  );

  // Bob & Charlie become friends
  await assertSucceeds(
    bobDb.collection("friend_requests").doc(reqBobCharlie).set({
      fromUserId: BOB_UID,
      toUserId: CHARLIE_UID,
      fromName: "Bob Kim",
      toName: "Charlie Diaz",
      participants: [BOB_UID, CHARLIE_UID],
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    charlieDb.collection("friend_requests").doc(reqBobCharlie).update({
      status: "accepted",
      updatedAt: pastDate(2300),
    })
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(BOB_UID).collection("friends").doc(CHARLIE_UID).set({
      userId: BOB_UID,
      friendId: CHARLIE_UID,
      friendName: "Charlie Diaz",
      createdAt: pastDate(2200),
    })
  );

  // Alice can read Bob's /friends subcollection to compute Mutual Friends (Charlie)
  const bobFriendsSnap = await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("friends").get()
  );
  const bobFriendIds = bobFriendsSnap.docs.map((d) => d.data().friendId);
  if (!bobFriendIds.includes(CHARLIE_UID)) {
    throw new Error("Expected Charlie to appear in Bob's friends list for mutual lookup");
  }

  // Alice & Charlie remove friendship -> Alice deletes friend edge
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(reqAliceCharlie).delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(CHARLIE_UID).delete()
  );

  // 2. Follow System: Alice follows Bob, counts update by +1, Bob cannot forge follow from Alice
  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).set({
      followerId: ALICE_UID,
      targetId: BOB_UID,
      participants: [ALICE_UID, BOB_UID],
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      followingCount: 1,
      updatedAt: pastDate(1900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 1,
      updatedAt: pastDate(1900),
    })
  );
  // Counter inflation (+5) is rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 6,
      updatedAt: pastDate(1800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_follow").set({
      recipientId: BOB_UID,
      actorId: ALICE_UID,
      actorName: "Alice Vance",
      type: "follow",
      targetId: ALICE_UID,
      previewText: "Alice Vance started following you",
      read: false,
      createdAt: pastDate(1800),
    })
  );

  // 3. Reels: Bob uploads a Reel, Alice likes, comments, and shares; Alice cannot edit Bob's Reel
  await assertSucceeds(
    bobDb.collection("posts").doc("reel_1").set({
      authorId: BOB_UID,
      authorName: "Bob Kim",
      authorUsername: "bob_k",
      content: "Night timelapse #elifes #reels",
      mediaType: "reel",
      mediaUrl: "https://example.com/reel.mp4",
      hashtags: ["elifes", "reels"],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      status: "active",
      createdAt: pastDate(1700),
      updatedAt: pastDate(1700),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("reel_1").collection("likes").doc(ALICE_UID).set({
      userId: ALICE_UID,
      postId: "reel_1",
      createdAt: pastDate(1600),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("reel_1").update({
      likesCount: 1,
      updatedAt: pastDate(1600),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("reel_1").update({
      content: "Unauthorized edit",
      updatedAt: pastDate(1500),
    })
  );
});


