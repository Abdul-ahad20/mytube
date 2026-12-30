const { test, before, after, beforeEach } = require("node:test");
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

function staleTs() {
  return new Date(Date.now() - 3600_000); // 1 hour ago (beyond 5-minute window)
}

function aliceCtx() {
  return testEnv.authenticatedContext("alice", {
    email: "alice@example.com",
    firebase: { sign_in_provider: "google.com" }
  });
}

function bobCtx() {
  return testEnv.authenticatedContext("bob", {
    email: "bob@example.com",
    firebase: { sign_in_provider: "google.com" }
  });
}

test("unauthenticated and anonymous users are denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const anonDb = testEnv.authenticatedContext("anon1", {
    firebase: { sign_in_provider: "anonymous" }
  }).firestore();

  for (const db of [unauthDb, anonDb]) {
    await assertFails(db.doc("users/alice").get());
    await assertFails(db.doc("users/anon1").set({ uid: "anon1", displayName: "Anon", createdAt: nowTs(), updatedAt: nowTs() }));
    await assertFails(db.doc("watch_history/alice_dQw4w9WgXcQ").get());
    await assertFails(db.collection("watch_history").where("userId", "==", "alice").get());
    await assertFails(db.doc("saved_videos/alice_dQw4w9WgXcQ").get());
    await assertFails(db.doc("user_preferences/alice").get());
    await assertFails(db.doc("secret_admin/config").get());
  }
});

test("unknown collections and nested subcollections are denied even for authenticated users", async () => {
  const aliceDb = aliceCtx().firestore();
  await assertFails(aliceDb.doc("admin_roles/alice").set({ role: "admin" }));
  await assertFails(aliceDb.doc("admin_roles/alice").get());
  await assertFails(aliceDb.doc("users/alice/private_tokens/tok1").set({ token: "abc" }));
  await assertFails(aliceDb.doc("system_config/global").get());
});

test("owner can manage user profile; spoofing, extra fields, bad URLs, and backdated timestamps denied", async () => {
  const aliceDb = aliceCtx().firestore();
  const bobDb = bobCtx().firestore();

  // Reject email spoofing (doesn't match auth token)
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice",
      email: "admin@evil.com",
      createdAt: nowTs(),
      updatedAt: nowTs()
    })
  );

  // Reject javascript: or http:// photoUrl
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice",
      email: "alice@example.com",
      photoUrl: "javascript:alert(1)",
      createdAt: nowTs(),
      updatedAt: nowTs()
    })
  );
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice",
      email: "alice@example.com",
      photoUrl: "http://insecure.example.com/a.jpg",
      createdAt: nowTs(),
      updatedAt: nowTs()
    })
  );

  // Reject whitespace-only displayName
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "   ",
      createdAt: nowTs(),
      updatedAt: nowTs()
    })
  );

  // Reject injected extra privilege field
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice",
      isAdmin: true,
      createdAt: nowTs(),
      updatedAt: nowTs()
    })
  );

  // Reject stale backdated createdAt
  await assertFails(
    aliceDb.doc("users/alice").set({
      uid: "alice",
      displayName: "Alice",
      createdAt: staleTs(),
      updatedAt: nowTs()
    })
  );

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
  await assertFails(bobDb.doc("users/alice").delete());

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

  await assertFails(
    aliceDb.doc("users/alice").update({
      displayName: "Stale Alice",
      updatedAt: staleTs()
    })
  );

  await assertSucceeds(aliceDb.doc("users/alice").delete());
});

test("watch_history enforces deterministic IDs, monotonic watchCount, position bounds, and strict isolation", async () => {
  const aliceDb = aliceCtx().firestore();
  const bobDb = bobCtx().firestore();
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

  // Reject wrong docId, invalid videoId, negative position, position > duration, inflated watchCount, bad tag types
  await assertFails(aliceDb.doc("watch_history/wrong_doc_id").set(payload));
  await assertFails(aliceDb.doc("watch_history/alice_short").set({ ...payload, videoId: "short" }));
  await assertFails(aliceDb.doc(`watch_history/${docId}`).set({ ...payload, positionSeconds: -10 }));
  await assertFails(aliceDb.doc(`watch_history/${docId}`).set({ ...payload, positionSeconds: 9999 }));
  await assertFails(aliceDb.doc(`watch_history/${docId}`).set({ ...payload, watchCount: 500 }));
  await assertFails(aliceDb.doc(`watch_history/${docId}`).set({ ...payload, tags: [12345] }));
  await assertFails(aliceDb.doc(`watch_history/${docId}`).set({ ...payload, thumbnailUrl: "http://evil.com/x.jpg" }));

  // Valid create
  await assertSucceeds(aliceDb.doc(`watch_history/${docId}`).set(payload));

  // Unfiltered collection scan denied; scoped query succeeds only for owner
  await assertFails(aliceDb.collection("watch_history").get());
  await assertSucceeds(aliceDb.collection("watch_history").where("userId", "==", "alice").get());
  await assertFails(bobDb.collection("watch_history").where("userId", "==", "alice").get());
  await assertFails(bobDb.doc(`watch_history/${docId}`).get());

  // Valid progress update + monotonic watchCount increment
  await assertSucceeds(
    aliceDb.doc(`watch_history/${docId}`).update({
      positionSeconds: 245,
      lastWatchedAt: nowTs()
    })
  );
  await assertSucceeds(
    aliceDb.doc(`watch_history/${docId}`).update({
      watchCount: 2,
      lastWatchedAt: nowTs()
    })
  );

  // Reject watchCount rollback or jump > +1
  await assertFails(
    aliceDb.doc(`watch_history/${docId}`).update({
      watchCount: 1,
      lastWatchedAt: nowTs()
    })
  );
  await assertFails(
    aliceDb.doc(`watch_history/${docId}`).update({
      watchCount: 10,
      lastWatchedAt: nowTs()
    })
  );

  // Reject userId hijacking or cross-user update/delete
  await assertFails(
    aliceDb.doc(`watch_history/${docId}`).update({
      userId: "bob",
      lastWatchedAt: nowTs()
    })
  );
  await assertFails(
    bobDb.doc(`watch_history/${docId}`).update({
      positionSeconds: 300,
      lastWatchedAt: nowTs()
    })
  );
  await assertFails(bobDb.doc(`watch_history/${docId}`).delete());

  await assertSucceeds(aliceDb.doc(`watch_history/${docId}`).delete());
});

test("saved_videos enforces deterministic IDs, non-empty save/like on create, immutable savedAt, and isolation", async () => {
  const aliceDb = aliceCtx().firestore();
  const bobDb = bobCtx().firestore();
  const videoId = "abc123XYZ_-";
  const docId = `alice_${videoId}`;
  const savedAt = nowTs();

  // Reject empty tombstone record where both isSaved and isLiked are false
  await assertFails(
    aliceDb.doc(`saved_videos/${docId}`).set({
      userId: "alice",
      videoId,
      title: "Space Exploration 4K",
      isSaved: false,
      isLiked: false,
      savedAt,
      updatedAt: savedAt
    })
  );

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
  await assertFails(bobDb.collection("saved_videos").where("userId", "==", "alice").get());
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

test("user_preferences enforces ISO region codes, enums, list bounds, and owner-only access", async () => {
  const aliceDb = aliceCtx().firestore();
  const bobDb = bobCtx().firestore();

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

  // Reject lowercase or malformed regionCode, oversized interests list, invalid enum
  await assertFails(aliceDb.doc("user_preferences/alice").set({ ...validPrefs, regionCode: "us123" }));
  await assertFails(aliceDb.doc("user_preferences/alice").set({ ...validPrefs, selectedInterests: Array(25).fill("music") }));
  await assertFails(aliceDb.doc("user_preferences/alice").set({ ...validPrefs, selectedInterests: [{ $gt: "" }] }));

  await assertSucceeds(aliceDb.doc("user_preferences/alice").set(validPrefs));
  await assertSucceeds(aliceDb.doc("user_preferences/alice").get());
  await assertFails(aliceDb.collection("user_preferences").get());
  await assertFails(bobDb.doc("user_preferences/alice").get());
  await assertFails(bobDb.doc("user_preferences/alice").update({ themeMode: "LIGHT", updatedAt: nowTs() }));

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
      regionCode: "PK",
      updatedAt: nowTs()
    })
  );

  await assertSucceeds(aliceDb.doc("user_preferences/alice").delete());
});
