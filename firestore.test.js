const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "mytube-rules-test";
let testEnv;

before(async () => {
  const rules = fs.readFileSync("firestore.rules", "utf8");
  const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host,
      port: Number(portStr)
    }
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

function nowTs() {
  return new Date(Date.now() - 1000);
}

function futureTs() {
  return new Date(Date.now() + 3600_000);
}

test("unauthenticated reads and writes are denied on all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.doc("users/alice").get());
  await assertFails(db.doc("users/alice").set({ uid: "alice", displayName: "Alice", createdAt: nowTs(), updatedAt: nowTs() }));
  await assertFails(db.doc("watch_history/alice_dQw4w9WgXcQ").get());
  await assertFails(db.collection("watch_history").where("userId", "==", "alice").get());
  await assertFails(db.doc("saved_videos/alice_dQw4w9WgXcQ").get());
  await assertFails(db.doc("user_preferences/alice").get());
});

test("owner can create, read, update, and delete own user profile; others denied", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const bobDb = testEnv.authenticatedContext("bob").firestore();

  const createdAt = nowTs();
  await assertSucceeds(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice Viewer",
      email: "alice@example.com",
      photoUrl: "https://lh3.googleusercontent.com/a/photo",
      createdAt,
      updatedAt: createdAt
    })
  );

  await assertSucceeds(aliceDb.doc("users/alice").get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.doc("users/alice").get());
  await assertFails(bobDb.doc("users/alice").update({ displayName: "Hacked", updatedAt: nowTs() }));

  await assertSucceeds(
    aliceDb.doc("users/alice").update({
      displayName: "Alice Pro",
      updatedAt: nowTs()
    })
  );

  await assertFails(
    aliceDb.doc("users/alice").update({
      createdAt: new Date(Date.now() - 50000),
      updatedAt: nowTs()
    })
  );

  await assertFails(
    aliceDb.doc("users/alice").update({
      displayName: "Future Alice",
      updatedAt: futureTs()
    })
  );

  await assertSucceeds(aliceDb.doc("users/alice").delete());
});

test("watch_history enforces deterministic IDs, ownership, and filtered list queries", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const bobDb = testEnv.authenticatedContext("bob").firestore();
  const videoId = "dQw4w9WgXcQ";
  const docId = `alice_${videoId}`;

  const payload = {
    userId: "alice",
    videoId,
    title: "Amazing Documentary",
    description: "Full nature doc",
    channelId: "UC12345",
    channelTitle: "Nature Channel",
    thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
    publishedAt: "2026-01-10T12:00:00Z",
    viewCount: 120000,
    durationSeconds: 600,
    categoryId: "27",
    tags: ["nature", "earth"],
    positionSeconds: 120,
    watchCount: 1,
    lastWatchedAt: nowTs()
  };

  await assertFails(aliceDb.doc("watch_history/wrong_doc_id").set(payload));
  await assertSucceeds(aliceDb.doc(`watch_history/${docId}`).set(payload));

  await assertFails(aliceDb.collection("watch_history").get());
  await assertSucceeds(aliceDb.collection("watch_history").where("userId", "==", "alice").get());
  await assertFails(bobDb.collection("watch_history").where("userId", "==", "alice").get());
  await assertFails(bobDb.doc(`watch_history/${docId}`).get());

  await assertSucceeds(
    aliceDb.doc(`watch_history/${docId}`).update({
      positionSeconds: 245,
      lastWatchedAt: nowTs()
    })
  );
  await assertFails(
    bobDb.doc(`watch_history/${docId}`).update({
      positionSeconds: 300,
      lastWatchedAt: nowTs()
    })
  );
  await assertSucceeds(aliceDb.doc(`watch_history/${docId}`).delete());
});

test("saved_videos enforces deterministic IDs, immutable savedAt, and user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const bobDb = testEnv.authenticatedContext("bob").firestore();
  const videoId = "abc123XYZ_-";
  const docId = `alice_${videoId}`;
  const savedAt = nowTs();

  await assertSucceeds(
    aliceDb.doc(`saved_videos/${docId}`).set({
      userId: "alice",
      videoId,
      title: "Space Exploration 4K",
      channelTitle: "Cosmos Lab",
      thumbnailUrl: "https://i.ytimg.com/vi/abc123XYZ_-/hqdefault.jpg",
      durationSeconds: 900,
      isSaved: true,
      isLiked: false,
      savedAt,
      updatedAt: savedAt
    })
  );

  await assertSucceeds(aliceDb.collection("saved_videos").where("userId", "==", "alice").get());
  await assertFails(bobDb.doc(`saved_videos/${docId}`).get());
  await assertFails(bobDb.doc(`saved_videos/${docId}`).delete());

  await assertSucceeds(
    aliceDb.doc(`saved_videos/${docId}`).update({
      isLiked: true,
      updatedAt: nowTs()
    })
  );

  await assertFails(
    aliceDb.doc(`saved_videos/${docId}`).update({
      savedAt: new Date(Date.now() - 120000),
      updatedAt: nowTs()
    })
  );

  await assertSucceeds(aliceDb.doc(`saved_videos/${docId}`).delete());
});

test("user_preferences enforces enum values, bounds, and strict owner access", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const bobDb = testEnv.authenticatedContext("bob").firestore();

  const validPrefs = {
    userId: "alice",
    themeMode: "DARK",
    interfaceMode: "AUTO",
    regionCode: "US",
    displayName: "Alice",
    selectedInterests: ["music", "tech"],
    autoplayEnabled: true,
    reducedMotion: false,
    updatedAt: nowTs()
  };

  await assertSucceeds(aliceDb.doc("user_preferences/alice").set(validPrefs));
  await assertSucceeds(aliceDb.doc("user_preferences/alice").get());
  await assertFails(aliceDb.collection("user_preferences").get());
  await assertFails(bobDb.doc("user_preferences/alice").get());

  await assertFails(
    aliceDb.doc("user_preferences/alice").update({
      themeMode: "NEON_INVALID",
      updatedAt: nowTs()
    })
  );

  await assertSucceeds(
    aliceDb.doc("user_preferences/alice").update({
      themeMode: "LIGHT",
      interfaceMode: "PHONE",
      regionCode: "GB",
      updatedAt: nowTs()
    })
  );

  await assertSucceeds(aliceDb.doc("user_preferences/alice").delete());
});
