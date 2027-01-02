import process from "node:process";
import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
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
const SAMPLE_PHOTO_B64 = "A".repeat(120);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write community data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("photo_posts").where("visibility", "==", "community").get()
  );
  await assertFails(
    unauthDb.collection("care_tips").where("visibility", "==", "community").get()
  );
  await assertFails(
    unauthDb.collection("community_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profiles enforce owner-only access and reject extra/ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("community_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Keeper",
      farmName: "Clover Ridge",
      bio: "Raising Nigerian Dwarfs",
      favoriteBreed: "Nigerian Dwarf",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or edit Alice's profile doc
  await assertFails(bobDb.collection("community_users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("community_users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost fields like email/isAdmin
  await assertFails(
    bobDb.collection("community_users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("community_users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      farmName: "Sunny Clover Ridge",
      bio: "Raising Nigerian Dwarfs and Nubians",
      favoriteBreed: "Nubian",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("community_users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Photo posts: community list query alignment, likes batch atomicity, comments, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Alice creates a valid photo post (mirroring CapraRepository payload)
  await assertSucceeds(
    aliceDb.collection("photo_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorFarm: "Clover Ridge",
      goatName: "Pip",
      breed: "Nigerian Dwarf",
      caption: "Morning sunshine in the clover patch!",
      photoBase64: SAMPLE_PHOTO_B64,
      visibility: "community",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject spoofed authorId
  await assertFails(
    bobDb.collection("photo_posts").doc("post_spoof").set({
      authorId: ALICE_UID,
      authorName: "Bob",
      caption: "Spoof attempt",
      photoBase64: SAMPLE_PHOTO_B64,
      visibility: "community",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("photo_posts").doc("post_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Future timestamp",
      photoBase64: SAMPLE_PHOTO_B64,
      visibility: "community",
      likesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Aligned list query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("photo_posts").where("visibility", "==", "community").get()
  );
  await assertFails(bobDb.collection("photo_posts").get());

  // Bob cannot edit or delete Alice's photo
  await assertFails(
    bobDb.collection("photo_posts").doc("post_1").update({
      caption: "Edited by Bob",
      updatedAt: updated,
    })
  );
  await assertFails(bobDb.collection("photo_posts").doc("post_1").delete());

  // Standalone likesCount tamper without atomic marker doc MUST fail
  await assertFails(
    bobDb.collection("photo_posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: updated,
    })
  );

  // Atomic like batch by Bob SUCCEEDS
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("community_users").doc(BOB_UID).collection("liked_posts").doc("post_1"),
    {
      userId: BOB_UID,
      targetId: "post_1",
      createdAt: updated,
    }
  );
  likeBatch.update(bobDb.collection("photo_posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: updated,
  });
  await assertSucceeds(likeBatch.commit());

  // Bob adds a comment and increments commentsCount atomically
  const commentBatch = bobDb.batch();
  commentBatch.set(
    bobDb.collection("photo_posts").doc("post_1").collection("comments").doc("c_1"),
    {
      authorId: BOB_UID,
      authorName: "Bob",
      text: "What an adorable face!",
      visibility: "community",
      createdAt: updated,
    }
  );
  commentBatch.update(bobDb.collection("photo_posts").doc("post_1"), {
    commentsCount: 1,
    updatedAt: updated,
  });
  await assertSucceeds(commentBatch.commit());

  // Aligned comments query succeeds
  await assertSucceeds(
    aliceDb
      .collection("photo_posts")
      .doc("post_1")
      .collection("comments")
      .where("visibility", "==", "community")
      .get()
  );

  // Alice deletes her own photo post
  await assertSucceeds(aliceDb.collection("photo_posts").doc("post_1").delete());
});

test("App Hub tips & Q&A: category/type validation, helpful batch sync, and replies", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("care_tips").doc("tip_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      postType: "QUESTION",
      category: "GOATED_TV",
      title: "Best layout tip for Goated TV watchlist?",
      body: "How do you organize your favorite channels and streams inside Goated TV for quick switching?",
      visibility: "community",
      helpfulCount: 0,
      repliesCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid category or postType rejected
  await assertFails(
    aliceDb.collection("care_tips").doc("tip_bad_cat").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      postType: "ADVICE",
      category: "FEEDING",
      title: "Old category rejected",
      body: "Old livestock category must be denied by updated rules.",
      visibility: "community",
      helpfulCount: 0,
      repliesCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Aligned list query succeeds
  await assertSucceeds(
    bobDb.collection("care_tips").where("visibility", "==", "community").get()
  );

  // Atomic helpful vote by Bob succeeds
  const helpfulBatch = bobDb.batch();
  helpfulBatch.set(
    bobDb.collection("community_users").doc(BOB_UID).collection("helpful_tips").doc("tip_1"),
    {
      userId: BOB_UID,
      targetId: "tip_1",
      createdAt: updated,
    }
  );
  helpfulBatch.update(bobDb.collection("care_tips").doc("tip_1"), {
    helpfulCount: 1,
    updatedAt: updated,
  });
  await assertSucceeds(helpfulBatch.commit());

  // Bob posts a reply atomically
  const replyBatch = bobDb.batch();
  replyBatch.set(
    bobDb.collection("care_tips").doc("tip_1").collection("replies").doc("r_1"),
    {
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Pin your top categories at the top row so you can jump right in!",
      visibility: "community",
      createdAt: updated,
    }
  );
  replyBatch.update(bobDb.collection("care_tips").doc("tip_1"), {
    repliesCount: 1,
    updatedAt: updated,
  });
  await assertSucceeds(replyBatch.commit());

  // Author edits tip
  await assertSucceeds(
    aliceDb.collection("care_tips").doc("tip_1").update({
      postType: "QUESTION",
      category: "APP_STORE",
      title: "Best way to organize apps in Goat App Store?",
      body: "How do you organize your favorite channels and apps across the Goat ecosystem?",
      updatedAt: updated,
    })
  );

  // Bob cannot delete Alice's tip
  await assertFails(bobDb.collection("care_tips").doc("tip_1").delete());
});

test("Member directory allows signed-in search and blocks spoofing or PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("member_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      farmName: "@alicedev",
      bio: "Building themes for Goat Keyboard",
      favoriteBreed: "Goat Keyboard",
      visibility: "community",
      updatedAt: now,
    })
  );

  // Bob can search/list public member directory
  await assertSucceeds(
    bobDb.collection("member_profiles").where("visibility", "==", "community").get()
  );

  // Bob cannot overwrite Alice's public card
  await assertFails(
    bobDb.collection("member_profiles").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: now,
    })
  );

  // Reject private email field
  await assertFails(
    bobDb.collection("member_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@secret.com",
      visibility: "community",
      updatedAt: now,
    })
  );
});

test("Photo post emoji reactions support atomic add, switch, remove, and block tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const t1 = new Date(Date.now() - 3000);
  const t2 = new Date(Date.now() - 2000);
  const t3 = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("photo_posts").doc("post_react").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "New Goat Browser theme!",
      photoBase64: SAMPLE_PHOTO_B64,
      visibility: "community",
      likesCount: 0,
      commentsCount: 0,
      reactFireCount: 0,
      reactGoatCount: 0,
      reactLoveCount: 0,
      reactLaughCount: 0,
      reactClapCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Standalone count tamper without marker fails
  await assertFails(
    bobDb.collection("photo_posts").doc("post_react").update({
      reactFireCount: 1,
      updatedAt: t1,
    })
  );

  // Add fire reaction atomically
  const addBatch = bobDb.batch();
  addBatch.set(
    bobDb.collection("community_users").doc(BOB_UID).collection("post_reactions").doc("post_react"),
    { userId: BOB_UID, targetId: "post_react", emoji: "fire", updatedAt: t1 }
  );
  addBatch.update(bobDb.collection("photo_posts").doc("post_react"), {
    reactFireCount: 1,
    updatedAt: t1,
  });
  await assertSucceeds(addBatch.commit());

  // Switch fire -> goat atomically
  const switchBatch = bobDb.batch();
  switchBatch.set(
    bobDb.collection("community_users").doc(BOB_UID).collection("post_reactions").doc("post_react"),
    { userId: BOB_UID, targetId: "post_react", emoji: "goat", updatedAt: t2 }
  );
  switchBatch.update(bobDb.collection("photo_posts").doc("post_react"), {
    reactFireCount: 0,
    reactGoatCount: 1,
    updatedAt: t2,
  });
  await assertSucceeds(switchBatch.commit());

  // Remove goat reaction atomically
  const removeBatch = bobDb.batch();
  removeBatch.delete(
    bobDb.collection("community_users").doc(BOB_UID).collection("post_reactions").doc("post_react")
  );
  removeBatch.update(bobDb.collection("photo_posts").doc("post_react"), {
    reactGoatCount: 0,
    updatedAt: t3,
  });
  await assertSucceeds(removeBatch.commit());
});

test("Direct messages enforce participant-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_789").firestore();
  const t1 = new Date(Date.now() - 2000);
  const t2 = new Date(Date.now() - 1000);
  const convId = `${ALICE_UID}_${BOB_UID}`;

  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("conversations").doc(convId), {
    participants: [ALICE_UID, BOB_UID],
    participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    participantHandles: { [ALICE_UID]: "@alice", [BOB_UID]: "@bob" },
    lastMessageText: "Hey Bob! Love your Goated TV setup",
    lastSenderId: ALICE_UID,
    lastMessageAt: t1,
    createdAt: t1,
  });
  createBatch.set(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1"),
    {
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hey Bob! Love your Goated TV setup",
      createdAt: t1,
    }
  );
  await assertSucceeds(createBatch.commit());

  // Bob can list & read conversation and messages
  await assertSucceeds(
    bobDb.collection("conversations").where("participants", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").get()
  );

  // Eve (outsider) CANNOT read conversation or messages or send messages
  await assertFails(eveDb.collection("conversations").doc(convId).get());
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages").get()
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages").doc("m_eve").set({
      senderId: "eve_789",
      senderName: "Eve",
      text: "Sneaking in",
      createdAt: t2,
    })
  );

  // Bob replies
  const replyBatch = bobDb.batch();
  replyBatch.set(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_2"),
    {
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Thanks Alice! Happy to share the layout.",
      createdAt: t2,
    }
  );
  replyBatch.update(bobDb.collection("conversations").doc(convId), {
    lastMessageText: "Thanks Alice! Happy to share the layout.",
    lastSenderId: BOB_UID,
    lastMessageAt: t2,
  });
  await assertSucceeds(replyBatch.commit());
});

test("Direct messages support validated image and voice notes and reject invalid media", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t1 = new Date(Date.now() - 3000);
  const t2 = new Date(Date.now() - 2000);
  const t3 = new Date(Date.now() - 1000);
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const sampleAudio = "B".repeat(160);

  // Create conversation with an IMAGE message (no caption allowed)
  const imgBatch = aliceDb.batch();
  imgBatch.set(aliceDb.collection("conversations").doc(convId), {
    participants: [ALICE_UID, BOB_UID],
    participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    participantHandles: { [ALICE_UID]: "@alice", [BOB_UID]: "@bob" },
    lastMessageText: "📷 Photo",
    lastSenderId: ALICE_UID,
    lastMessageAt: t1,
    createdAt: t1,
  });
  imgBatch.set(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_img"),
    {
      senderId: ALICE_UID,
      senderName: "Alice",
      messageType: "IMAGE",
      text: "",
      imageBase64: SAMPLE_PHOTO_B64,
      createdAt: t1,
    }
  );
  await assertSucceeds(imgBatch.commit());

  // Valid VOICE message by Bob
  const voiceBatch = bobDb.batch();
  voiceBatch.set(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_voice"),
    {
      senderId: BOB_UID,
      senderName: "Bob",
      messageType: "VOICE",
      text: "",
      audioBase64: sampleAudio,
      audioDurationSec: 12,
      createdAt: t2,
    }
  );
  voiceBatch.update(bobDb.collection("conversations").doc(convId), {
    lastMessageText: "🎤 Voice note (0:12)",
    lastSenderId: BOB_UID,
    lastMessageAt: t2,
  });
  await assertSucceeds(voiceBatch.commit());

  // Reject VOICE message exceeding 600s (10 min)
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_bad_dur").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      messageType: "VOICE",
      text: "",
      audioBase64: sampleAudio,
      audioDurationSec: 601,
      createdAt: t3,
    })
  );

  // Valid 10-minute chunked VOICE note stored across audio_chunks subcollection
  const chunkBatch = aliceDb.batch();
  const longMsgRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_voice_long");
  chunkBatch.set(longMsgRef, {
    senderId: ALICE_UID,
    senderName: "Alice",
    messageType: "VOICE",
    text: "",
    audioDurationSec: 540,
    audioChunkCount: 2,
    createdAt: t3,
  });
  chunkBatch.set(longMsgRef.collection("audio_chunks").doc("0"), { index: 0, data: sampleAudio });
  chunkBatch.set(longMsgRef.collection("audio_chunks").doc("1"), { index: 1, data: sampleAudio });
  chunkBatch.update(aliceDb.collection("conversations").doc(convId), {
    lastMessageText: "🎤 Voice note (9:00)",
    lastSenderId: ALICE_UID,
    lastMessageAt: t3,
  });
  await assertSucceeds(chunkBatch.commit());

  // Bob (participant) can read audio_chunks; outsider Eve CANNOT
  const eveDb = testEnv.authenticatedContext("eve_789").firestore();
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_voice_long").collection("audio_chunks").get()
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages").doc("m_voice_long").collection("audio_chunks").get()
  );

  // Reject IMAGE message without imageBase64
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_missing_img").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      messageType: "IMAGE",
      text: "Check this out",
      createdAt: t3,
    })
  );

  // Reject TEXT message with empty text
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_empty_txt").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      messageType: "TEXT",
      text: "",
      createdAt: t3,
    })
  );

  // Reject mixed IMAGE + VOICE fields
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_mixed").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      messageType: "IMAGE",
      text: "",
      imageBase64: SAMPLE_PHOTO_B64,
      audioBase64: sampleAudio,
      createdAt: t3,
    })
  );
});


