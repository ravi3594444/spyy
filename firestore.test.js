const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_friend_456";
const CHARLIE_UID = "charlie_stranger_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function validSessionPayload(hostUid = ALICE_UID, overrides = {}) {
  const ts = pastDate(5000);
  return {
    hostUid,
    hostDisplayName: "Alice",
    senderUid: "",
    senderDeviceName: "",
    participantUids: [hostUid],
    title: "Living Room CCTV",
    mode: "CCTV",
    allowCamera: true,
    allowScreen: true,
    allowMic: true,
    coverPhotoBase64: "",
    status: "WAITING",
    activeSource: "NONE",
    requestedSource: "CAMERA",
    cameraFacing: "BACK",
    torchEnabled: false,
    cameraGranted: false,
    screenGranted: false,
    micGranted: false,
    qualityMode: "BALANCED",
    frameCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validFramePayload(hostUid = ALICE_UID, senderUid = BOB_UID, participantUids = [ALICE_UID, BOB_UID], overrides = {}) {
  return {
    hostUid,
    senderUid,
    participantUids,
    frameSeq: 1,
    sourceType: "CAMERA",
    cameraFacing: "BACK",
    imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
    audioBase64: "AAAAAQIDBAU=",
    width: 480,
    height: 360,
    capturedAt: pastDate(1000),
    ...overrides,
  };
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

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("stream_sessions").get());
  await assertFails(
    unauthDb.collection("stream_sessions").doc("LL8K4M9P2Q").set(validSessionPayload())
  );
  await assertFails(
    unauthDb.collection("stream_sessions").doc("LL8K4M9P2Q").collection("frames").doc("latest").get()
  );
});

// --- 2. USER PREFERENCES ISOLATION ---

test("UserPreferences: owner CRUD succeeds; cross-user and tampered writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      defaultQuality: "BALANCED",
      cctvDimEnabled: true,
      keepAwakeEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultQuality: "SMOOTH",
      cctvDimEnabled: false,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read or update Alice's preferences
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // List users denied
  await assertFails(aliceDb.collection("users").get());
});

// --- 3. STREAM SESSION CREATION, QUERIES & SECURITY BOUNDS ---

test("StreamSession: host creates valid invite; invalid payloads & unfiltered queries fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc("LL8K4M9P2Q").set(validSessionPayload(ALICE_UID))
  );

  // Scoped query matching Kotlin repository succeeds
  await assertSucceeds(
    aliceDb.collection("stream_sessions").where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered list query MUST fail
  await assertFails(aliceDb.collection("stream_sessions").get());

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("stream_sessions").doc("LL9X2M5Q8R").set({
      id: "LL9X2M5Q8R",
      ...validSessionPayload(ALICE_UID),
    })
  );

  // Reject short session ID (< 8 chars)
  await assertFails(
    aliceDb.collection("stream_sessions").doc("SHORT").set(validSessionPayload(ALICE_UID))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("stream_sessions").doc("LLFUTURE99").set(
      validSessionPayload(ALICE_UID, { createdAt: futureDate(), updatedAt: futureDate() })
    )
  );

  // Reject spoofed hostUid
  await assertFails(
    aliceDb.collection("stream_sessions").doc("LLSPOOF123").set(validSessionPayload(BOB_UID))
  );
});

// --- 4. FRIEND INVITE ACCEPTANCE, REMOTE CONTROLS, LIVE FRAMES & TERMINAL LOCK ---

test("StreamSession & Frames: friend joins link, streams frames, host controls & ends session", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const sessionId = "LL7K4M9P2Q";

  // 1. Alice creates invite link
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).set(validSessionPayload(ALICE_UID))
  );

  // Alice can observe frames/latest even BEFORE first frame exists
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).collection("frames").doc("latest").get()
  );

  // 2. Bob receives secret link and inspects WAITING invite
  await assertSucceeds(bobDb.collection("stream_sessions").doc(sessionId).get());

  // 3. Bob accepts link & grants permissions (Action 1: Join)
  await assertSucceeds(
    bobDb.collection("stream_sessions").doc(sessionId).update({
      senderUid: BOB_UID,
      senderDeviceName: "Pixel 8 Pro",
      participantUids: [ALICE_UID, BOB_UID],
      status: "LIVE",
      activeSource: "CAMERA",
      cameraGranted: true,
      screenGranted: false,
      cameraFacing: "BACK",
      updatedAt: pastDate(1000),
    })
  );

  // 4. Stranger Charlie CANNOT read or update once claimed
  await assertFails(charlieDb.collection("stream_sessions").doc(sessionId).get());
  await assertFails(
    charlieDb.collection("stream_sessions").doc(sessionId).update({
      status: "ENDED",
      updatedAt: pastDate(500),
    })
  );

  // 5. Bob pushes live frame #1 (create) and frame #2 (update)
  const frameRefBob = bobDb.collection("stream_sessions").doc(sessionId).collection("frames").doc("latest");
  await assertSucceeds(frameRefBob.set(validFramePayload(ALICE_UID, BOB_UID, [ALICE_UID, BOB_UID], { frameSeq: 1 })));
  await assertSucceeds(frameRefBob.set(validFramePayload(ALICE_UID, BOB_UID, [ALICE_UID, BOB_UID], { frameSeq: 2, sourceType: "SCREEN" })));

  // Alice can read live frame; Charlie cannot
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).collection("frames").doc("latest").get()
  );
  await assertFails(
    charlieDb.collection("stream_sessions").doc(sessionId).collection("frames").doc("latest").get()
  );

  // Listing frames subcollection is always denied
  await assertFails(
    aliceDb.collection("stream_sessions").doc(sessionId).collection("frames").get()
  );

  // 6. Alice sends remote controls (Action 2: flip camera, torch, pause)
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).update({
      cameraFacing: "FRONT",
      torchEnabled: true,
      requestedSource: "SCREEN",
      status: "PAUSED",
      updatedAt: pastDate(500),
    })
  );

  // 7. Bob updates live telemetry (Action 3)
  await assertSucceeds(
    bobDb.collection("stream_sessions").doc(sessionId).update({
      status: "LIVE",
      activeSource: "SCREEN",
      screenGranted: true,
      frameCount: 42,
      updatedAt: pastDate(400),
    })
  );

  // 8. Alice turns off / ends the session remotely (Action 4: Terminal State)
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).update({
      status: "ENDED",
      activeSource: "NONE",
      torchEnabled: false,
      updatedAt: pastDate(300),
    })
  );

  // 9. Terminal State Lock: no further updates allowed after ENDED
  await assertFails(
    aliceDb.collection("stream_sessions").doc(sessionId).update({
      status: "LIVE",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    bobDb.collection("stream_sessions").doc(sessionId).update({
      frameCount: 43,
      updatedAt: pastDate(200),
    })
  );

  // 10. Non-host Bob cannot delete; Host Alice can delete
  await assertFails(bobDb.collection("stream_sessions").doc(sessionId).delete());
  await assertSucceeds(aliceDb.collection("stream_sessions").doc(sessionId).delete());
});

// --- 5. SAME-ACCOUNT 2ND-HAND PHONE CCTV SCENARIO ---

test("Same-Account CCTV: host pairs their own 2nd phone as sender and streams frames", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sessionId = "LLCCTV2026";

  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).set(validSessionPayload(ALICE_UID))
  );

  // Same account accepts as sender (participantUids remains [ALICE_UID])
  await assertSucceeds(
    aliceDb.collection("stream_sessions").doc(sessionId).update({
      senderUid: ALICE_UID,
      senderDeviceName: "Spare Phone CCTV",
      participantUids: [ALICE_UID],
      status: "LIVE",
      activeSource: "CAMERA",
      cameraGranted: true,
      screenGranted: false,
      cameraFacing: "BACK",
      updatedAt: pastDate(1000),
    })
  );

  // Same account pushes frames
  await assertSucceeds(
    aliceDb
      .collection("stream_sessions")
      .doc(sessionId)
      .collection("frames")
      .doc("latest")
      .set(validFramePayload(ALICE_UID, ALICE_UID, [ALICE_UID], { frameSeq: 1 }))
  );
});
