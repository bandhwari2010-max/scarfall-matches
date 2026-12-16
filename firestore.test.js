const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_scardrop_1";
const BOB_UID = "bob_scardrop_2";
const CHARLIE_UID = "charlie_scardrop_3";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeUserProfile(uid, overrides = {}) {
  const now = pastDate(5000);
  return {
    userId: uid,
    displayName: "Player One",
    scarfallIgn: "",
    scarfallUid: "",
    region: "Asia",
    coinBalance: 0,
    lockedCoins: 0,
    totalWinnings: 0,
    totalKills: 0,
    totalWins: 0,
    matchesPlayed: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeTournament(hostUid, overrides = {}) {
  const now = pastDate(5000);
  return {
    title: "Midnight ScarFall Scrims",
    hostUid,
    hostIgn: "ApexGhost",
    format: "squad",
    mapName: "Andaman",
    entryFee: 50,
    prizePool: 1500,
    perKillBonus: 15,
    maxSlots: 24,
    filledSlots: 0,
    participantUids: [],
    rulesSummary: "No teaming. Emulator prohibited. Screen recording required for prize claims.",
    startTimeMillis: Date.now() + 3600000,
    status: "open",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("tournaments").where("status", "in", ["open", "live", "completed", "cancelled"]).get());
  await assertFails(unauthDb.collection("leaderboard").where("points", ">=", 0).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID))
  );
});

test("User profile creation enforces zero starting balance, owner isolation, and ScarFall ID linking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject non-zero initial coinBalance (prevents self-minting on signup)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID, { coinBalance: 5000 }))
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...makeUserProfile(ALICE_UID),
      isAdmin: true,
    })
  );

  // Valid creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID))
  );

  // Bob cannot read or update Alice's private profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      scarfallIgn: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Alice can link her ScarFall ID
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      scarfallIgn: "ViperActual",
      scarfallUid: "SF-8892014",
      region: "India",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Wallet transactions are owner-scoped, append-only, and reject oversized deposits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserProfile(ALICE_UID))
  );

  // Bounded top-up + ledger entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 500,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "deposit",
      amount: 500,
      title: "Razorpay Top-Up",
      gateway: "razorpay",
      referenceId: "pay_rzp_99812",
      status: "verified",
      createdAt: pastDate(1000),
    })
  );

  // Reject ledger mutation or deletion
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      amount: 999999,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete()
  );

  // Cross-user transaction read/write rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Unbounded balance jump (> 50,000 in single update) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 100000,
      updatedAt: pastDate(500),
    })
  );
});

test("Custom rooms isolate Room ID/Password to host and joined participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Alice hosts room + writes protected credentials atomically in batch
  const batch = aliceDb.batch();
  const tourRef = aliceDb.collection("tournaments").doc("room_1");
  const credRef = tourRef.collection("roomAccess").doc("credentials");

  batch.set(tourRef, makeTournament(ALICE_UID));
  batch.set(credRef, {
    tournamentId: "room_1",
    hostUid: ALICE_UID,
    roomCode: "SF-49201",
    roomPassword: "DROP99",
    updatedAt: pastDate(4000),
  });
  await assertSucceeds(batch.commit());

  // Unfiltered query on tournaments must fail; status-filtered query succeeds
  await assertFails(bobDb.collection("tournaments").get());
  await assertSucceeds(
    bobDb.collection("tournaments").where("status", "in", ["open", "live", "completed", "cancelled"]).get()
  );

  // Non-participant Charlie CANNOT read room credentials
  await assertFails(charlieDb.collection("tournaments").doc("room_1").collection("roomAccess").doc("credentials").get());
  // Listing roomAccess is always denied
  await assertFails(aliceDb.collection("tournaments").doc("room_1").collection("roomAccess").get());

  // Bob joins the room atomically (tournament update + entry doc)
  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("tournaments").doc("room_1"), {
    participantUids: [BOB_UID],
    filledSlots: 1,
    updatedAt: pastDate(2000),
  });
  joinBatch.set(bobDb.collection("tournaments").doc("room_1").collection("entries").doc(BOB_UID), {
    userId: BOB_UID,
    hostUid: ALICE_UID,
    tournamentId: "room_1",
    scarfallIgn: "BobSniper",
    scarfallUid: "SF-442100",
    teammates: ["DuoMate"],
    kills: 0,
    placement: 0,
    prizeAwarded: 0,
    prizeClaimed: false,
    refundClaimed: false,
    joinedAt: pastDate(2000),
  });
  await assertSucceeds(joinBatch.commit());

  // Now Bob (participant) CAN read credentials, Charlie STILL cannot
  await assertSucceeds(bobDb.collection("tournaments").doc("room_1").collection("roomAccess").doc("credentials").get());
  await assertFails(charlieDb.collection("tournaments").doc("room_1").collection("roomAccess").doc("credentials").get());

  // Entries list query aligned with rule
  await assertSucceeds(
    bobDb.collection("tournaments").doc("room_1").collection("entries").where("tournamentId", "==", "room_1").get()
  );

  // Host awards prize to Bob and marks room completed
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("room_1").collection("entries").doc(BOB_UID).update({
      kills: 8,
      placement: 1,
      prizeAwarded: 750,
    })
  );
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("room_1").update({
      status: "completed",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: host cannot re-open completed tournament
  await assertFails(
    aliceDb.collection("tournaments").doc("room_1").update({
      status: "open",
      updatedAt: pastDate(500),
    })
  );

  // Bob claims awarded prize (and cannot claim twice)
  await assertSucceeds(
    bobDb.collection("tournaments").doc("room_1").collection("entries").doc(BOB_UID).update({
      prizeClaimed: true,
    })
  );
  await assertFails(
    bobDb.collection("tournaments").doc("room_1").collection("entries").doc(BOB_UID).update({
      prizeClaimed: true,
    })
  );
});

test("Leaderboard allows authenticated filtered reads and owner-only updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      scarfallIgn: "ViperActual",
      scarfallUid: "SF-8892014",
      region: "India",
      points: 1240,
      kills: 42,
      wins: 6,
      matchesPlayed: 18,
      totalEarnings: 1800,
      updatedAt: pastDate(1000),
    })
  );

  // Bob can query leaderboard with points >= 0, cannot overwrite Alice's rank
  await assertSucceeds(bobDb.collection("leaderboard").where("points", ">=", 0).get());
  await assertFails(bobDb.collection("leaderboard").get());
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      points: 0,
      updatedAt: pastDate(500),
    })
  );
});

test("Verified Moderators and Bootstrapped Admin can sync live room telemetry while unverified/regular users are denied", async () => {
  const ADMIN_UID = "admin_scardrop_0";
  const SPOOF_UID = "spoof_admin_9";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bandhwari2010@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext(SPOOF_UID, {
    email: "bandhwari2010@gmail.com",
    email_verified: false,
  }).firestore();

  // Alice creates a room and Bob joins
  const batch = aliceDb.batch();
  const tourRef = aliceDb.collection("tournaments").doc("room_sync_1");
  const credRef = tourRef.collection("roomAccess").doc("credentials");
  batch.set(tourRef, makeTournament(ALICE_UID));
  batch.set(credRef, {
    tournamentId: "room_sync_1",
    hostUid: ALICE_UID,
    roomCode: "OLD-111",
    roomPassword: "OLD",
    updatedAt: pastDate(4000),
  });
  await assertSucceeds(batch.commit());

  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("tournaments").doc("room_sync_1"), {
    participantUids: [BOB_UID],
    filledSlots: 1,
    updatedAt: pastDate(3000),
  });
  joinBatch.set(bobDb.collection("tournaments").doc("room_sync_1").collection("entries").doc(BOB_UID), {
    userId: BOB_UID,
    hostUid: ALICE_UID,
    tournamentId: "room_sync_1",
    scarfallIgn: "BobSniper",
    scarfallUid: "SF-442100",
    teammates: [],
    kills: 0,
    placement: 0,
    prizeAwarded: 0,
    prizeClaimed: false,
    refundClaimed: false,
    joinedAt: pastDate(3000),
  });
  await assertSucceeds(joinBatch.commit());

  // Spoofed unverified admin email MUST fail moderator checks & roster writes
  await assertFails(
    spoofAdminDb.collection("moderators").doc(BOB_UID).set({
      userId: BOB_UID,
      label: "Fake Mod",
      addedByUid: SPOOF_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertFails(
    spoofAdminDb.collection("tournaments").doc("room_sync_1").update({
      filledSlots: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Regular user Charlie cannot add moderators, update Alice's room, read credentials, or write botSyncLogs
  await assertFails(
    charlieDb.collection("moderators").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      label: "Self Mod",
      addedByUid: CHARLIE_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertFails(
    charlieDb.collection("tournaments").doc("room_sync_1").update({
      filledSlots: 10,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("botSyncLogs").doc("log_charlie").set({
      moderatorUid: CHARLIE_UID,
      tournamentId: "room_sync_1",
      source: "ocr_screenshot",
      summary: "Unauthorized",
      createdAt: pastDate(1000),
    })
  );

  // Bootstrapped Admin (verified email) adds Bob as verified Moderator
  await assertSucceeds(
    adminDb.collection("moderators").doc(BOB_UID).set({
      userId: BOB_UID,
      label: "Lobby Bot Operator",
      addedByUid: ADMIN_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(adminDb.collection("moderators").where("userId", ">=", "").get());
  await assertSucceeds(bobDb.collection("moderators").doc(BOB_UID).get());
  await assertFails(bobDb.collection("moderators").where("userId", ">=", "").get());

  // Now verified Moderator Bob can push live telemetry to Alice's tournament, credentials, and entries
  const syncBatch = bobDb.batch();
  syncBatch.update(bobDb.collection("tournaments").doc("room_sync_1"), {
    status: "live",
    filledSlots: 18,
    updatedAt: pastDate(1000),
  });
  syncBatch.update(bobDb.collection("tournaments").doc("room_sync_1").collection("roomAccess").doc("credentials"), {
    roomCode: "SF-88241",
    roomPassword: "DROP77",
    updatedAt: pastDate(1000),
  });
  syncBatch.update(bobDb.collection("tournaments").doc("room_sync_1").collection("entries").doc(BOB_UID), {
    kills: 6,
    placement: 2,
    prizeAwarded: 250,
  });
  syncBatch.set(bobDb.collection("botSyncLogs").doc("log_1"), {
    moderatorUid: BOB_UID,
    tournamentId: "room_sync_1",
    source: "bot_webhook",
    summary: "Synced room credentials, 18 slots & 1 scoreboard row",
    createdAt: pastDate(1000),
  });
  await assertSucceeds(syncBatch.commit());

  // Moderator can query botSyncLogs using source allowlist; unfiltered fails; Charlie denied
  await assertFails(bobDb.collection("botSyncLogs").get());
  await assertSucceeds(
    bobDb.collection("botSyncLogs").where("source", "in", ["ocr_screenshot", "bot_webhook", "manual_json"]).get()
  );
  await assertFails(
    charlieDb.collection("botSyncLogs").where("source", "in", ["ocr_screenshot", "bot_webhook", "manual_json"]).get()
  );

  // Bootstrapped Admin can remove Bob from moderators; afterwards Bob loses moderator access
  await assertSucceeds(adminDb.collection("moderators").doc(BOB_UID).delete());
  await assertFails(
    bobDb.collection("botSyncLogs").where("source", "in", ["ocr_screenshot", "bot_webhook", "manual_json"]).get()
  );
});

