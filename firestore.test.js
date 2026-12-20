const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CAROL_UID = "carol_uid_003";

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

test("Unauthenticated users cannot read or write any Phase 4 collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("rooms").doc("ABC123").get());
  await assertFails(
    unauth.collection("rooms").where("status", "==", "WAITING").where("publicRoom", "==", true).get()
  );
  await assertFails(unauth.collection("matchmaking_queue").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("leaderboards").doc("tsoro_four_row_all_time").collection("entries").get()
  );
  await assertFails(unauth.collection("seasons").doc("2026_s4").get());
});

test("Owner can create/update profile with Elo ratings and immutable match log; others denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      gamesPlayed: 0,
      gamesWon: 0,
      gamesLost: 0,
      gamesDrawn: 0,
      totalCaptured: 0,
      eloTsoro: 1200,
      eloDraft: 1200,
      eloYematatu: 1200,
      eloYemutwelve: 1200,
      seasonId: "2026_s4",
      seasonPoints: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamesPlayed: 1,
      gamesWon: 1,
      eloTsoro: 1216,
      seasonPoints: 30,
      totalCaptured: 14,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      gamesWon: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Match record subcollection (immutable & owner isolated)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("m1").set({
      mode: "ONLINE",
      gameId: "TSORO_FOUR_ROW",
      roomCode: "TSORO1",
      opponentName: "Bob",
      playerCaptured: 14,
      opponentCaptured: 8,
      outcome: "WIN",
      ratingBefore: 1200,
      ratingAfter: 1216,
      seasonId: "2026_s4",
      endedReason: "NORMAL",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("m1").update({
      outcome: "LOSS",
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("matches").get()
  );
});

test("Room concurrency: versioned moves, duplicate moveId denial, immutable move log, heartbeats, ready toggle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 10000);
  const initialPits = Array(12).fill(2);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("TSORO1").set({
      roomCode: "TSORO1",
      gameId: "TSORO_FOUR_ROW",
      hostId: ALICE_UID,
      hostName: "Alice",
      hostRating: 1200,
      memberUids: [ALICE_UID],
      status: "WAITING",
      publicRoom: true,
      hostReady: true,
      guestReady: false,
      hostLastSeenAt: now,
      hostRematchRequested: false,
      guestRematchRequested: false,
      pitsPerRow: 6,
      startingStones: 2,
      hostPits: initialPits,
      guestPits: initialPits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: ALICE_UID,
      moveCount: 0,
      stateVersion: 0,
      lastMoveId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public lobby query allowed; unfiltered list denied
  await assertSucceeds(
    bobDb.collection("rooms").where("status", "==", "WAITING").where("publicRoom", "==", true).get()
  );
  await assertFails(bobDb.collection("rooms").get());

  // Host cannot join own room
  await assertFails(
    aliceDb.collection("rooms").doc("TSORO1").update({
      guestId: ALICE_UID,
      guestName: "Alice",
      memberUids: [ALICE_UID, ALICE_UID],
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Bob joins
  await assertSucceeds(
    bobDb.collection("rooms").doc("TSORO1").update({
      guestId: BOB_UID,
      guestName: "Bob",
      guestRating: 1200,
      guestReady: true,
      guestLastSeenAt: new Date(Date.now() - 5000),
      memberUids: [ALICE_UID, BOB_UID],
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 4500),
    })
  );

  // Carol cannot read playing room
  await assertFails(carolDb.collection("rooms").doc("TSORO1").get());

  // Heartbeat ownership: Bob cannot spoof Alice's heartbeat
  await assertFails(
    bobDb.collection("rooms").doc("TSORO1").update({
      hostLastSeenAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("TSORO1").update({
      guestLastSeenAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice cannot jump stateVersion from 0 to 2 (non-monotonic concurrency check)
  const nextPits = [0, 3, 3, 2, 2, 2, 2, 2, 2, 2, 2, 2];
  await assertFails(
    aliceDb.collection("rooms").doc("TSORO1").update({
      hostPits: nextPits,
      guestPits: initialPits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: BOB_UID,
      lastMovePitIdx: 0,
      lastMoveByUid: ALICE_UID,
      lastMoveId: "m_1_bad",
      moveCount: 1,
      stateVersion: 2,
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice submits valid versioned move 1 + immutable move record
  await assertSucceeds(
    aliceDb.collection("rooms").doc("TSORO1").update({
      hostPits: nextPits,
      guestPits: initialPits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: BOB_UID,
      lastMovePitIdx: 0,
      lastMoveByUid: ALICE_UID,
      lastMoveId: "m_1_ok",
      moveCount: 1,
      stateVersion: 1,
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("TSORO1").collection("moves").doc("m_1_ok").set({
      moveId: "m_1_ok",
      roomCode: "TSORO1",
      actorUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      pitIdx: 0,
      expectedStateVersion: 0,
      resultingStateVersion: 1,
      moveNumber: 1,
      capturedCount: 0,
      nextTurnUid: BOB_UID,
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Immutable move log: update/delete/non-member read all fail
  await assertFails(
    aliceDb.collection("rooms").doc("TSORO1").collection("moves").doc("m_1_ok").update({ pitIdx: 3 })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("TSORO1").collection("moves").doc("m_1_ok").delete()
  );
  await assertFails(
    carolDb.collection("rooms").doc("TSORO1").collection("moves").doc("m_1_ok").get()
  );

  // Bob CANNOT replay Alice's duplicate moveId
  await assertFails(
    bobDb.collection("rooms").doc("TSORO1").update({
      hostPits: nextPits,
      guestPits: nextPits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: ALICE_UID,
      lastMovePitIdx: 0,
      lastMoveByUid: BOB_UID,
      lastMoveId: "m_1_ok",
      moveCount: 2,
      stateVersion: 2,
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob CANNOT claim abandonment timeout while Alice's heartbeat is fresh (< 60s)
  await assertFails(
    bobDb.collection("rooms").doc("TSORO1").update({
      status: "FINISHED",
      winnerUid: BOB_UID,
      endReason: "ABANDON_TIMEOUT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT award himself a win via TAMPER_DETECTED
  await assertFails(
    bobDb.collection("rooms").doc("TSORO1").update({
      status: "FINISHED",
      winnerUid: BOB_UID,
      endReason: "TAMPER_DETECTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob forfeits -> Alice wins -> Rematch toggle allowed on FINISHED, winner locked
  await assertSucceeds(
    bobDb.collection("rooms").doc("TSORO1").update({
      status: "FINISHED",
      winnerUid: ALICE_UID,
      endReason: "FORFEIT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rooms").doc("TSORO1").update({
      hostRematchRequested: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("TSORO1").update({
      winnerUid: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Abandonment timeout claim enforces 90s threshold (denies 65s, allows 95s)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const tooSoon = new Date(Date.now() - 65_000);
  const stale = new Date(Date.now() - 95_000);
  const fresh = new Date(Date.now() - 5_000);
  const pits = Array(12).fill(2);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rooms").doc("TIMEO0").set({
      roomCode: "TIMEO0",
      gameId: "TSORO_FOUR_ROW",
      hostId: ALICE_UID,
      hostName: "Alice",
      guestId: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "PLAYING",
      publicRoom: false,
      hostLastSeenAt: tooSoon,
      guestLastSeenAt: fresh,
      pitsPerRow: 6,
      startingStones: 2,
      hostPits: pits,
      guestPits: pits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: ALICE_UID,
      moveCount: 0,
      stateVersion: 0,
      lastMoveId: "",
      createdAt: tooSoon,
      updatedAt: fresh,
    });
    await ctx.firestore().collection("rooms").doc("TIMEO1").set({
      roomCode: "TIMEO1",
      gameId: "TSORO_FOUR_ROW",
      hostId: ALICE_UID,
      hostName: "Alice",
      guestId: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "PLAYING",
      publicRoom: false,
      hostLastSeenAt: stale,
      guestLastSeenAt: fresh,
      pitsPerRow: 6,
      startingStones: 2,
      hostPits: pits,
      guestPits: pits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: ALICE_UID,
      moveCount: 0,
      stateVersion: 0,
      lastMoveId: "",
      createdAt: stale,
      updatedAt: fresh,
    });
  });

  // 65s stale MUST fail under hardened 90s rule
  await assertFails(
    bobDb.collection("rooms").doc("TIMEO0").update({
      status: "FINISHED",
      winnerUid: BOB_UID,
      endReason: "ABANDON_TIMEOUT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot claim Bob timed out (Bob's heartbeat is fresh)
  await assertFails(
    aliceDb.collection("rooms").doc("TIMEO1").update({
      status: "FINISHED",
      winnerUid: ALICE_UID,
      endReason: "ABANDON_TIMEOUT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Negative pit array value MUST fail
  await assertFails(
    aliceDb.collection("rooms").doc("TIMEO1").update({
      hostPits: [-1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2],
      guestPits: pits,
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: BOB_UID,
      lastMovePitIdx: 0,
      lastMoveByUid: ALICE_UID,
      lastMoveId: "m_neg_bad",
      moveCount: 1,
      stateVersion: 1,
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob CAN claim Alice timed out (Alice's heartbeat is 95s stale)
  await assertSucceeds(
    bobDb.collection("rooms").doc("TIMEO1").update({
      status: "FINISHED",
      winnerUid: BOB_UID,
      endReason: "ABANDON_TIMEOUT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Matchmaking queue: create, search, atomic match claim, cancel isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("matchmaking_queue").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      gameId: "TSORO_FOUR_ROW",
      pitsPerRow: 8,
      startingStones: 2,
      rating: 1200,
      status: "SEARCHING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("matchmaking_queue").where("status", "==", "SEARCHING").get()
  );

  // Carol cannot delete Alice's queue ticket
  await assertFails(carolDb.collection("matchmaking_queue").doc(ALICE_UID).delete());

  // Bob CANNOT claim Alice's ticket pointing to a nonexistent/unowned room code
  await assertFails(
    bobDb.collection("matchmaking_queue").doc(ALICE_UID).update({
      status: "MATCHED",
      matchedRoomCode: "NOPE99",
      matchedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create real WAITING room hosted by Bob
  await assertSucceeds(
    bobDb.collection("rooms").doc("MATCH9").set({
      roomCode: "MATCH9",
      gameId: "TSORO_FOUR_ROW",
      hostId: BOB_UID,
      hostName: "Bob",
      hostRating: 1200,
      memberUids: [BOB_UID],
      status: "WAITING",
      publicRoom: false,
      hostReady: true,
      guestReady: false,
      hostLastSeenAt: now,
      hostRematchRequested: false,
      guestRematchRequested: false,
      pitsPerRow: 8,
      startingStones: 2,
      hostPits: Array(16).fill(2),
      guestPits: Array(16).fill(2),
      hostCaptured: 0,
      guestCaptured: 0,
      currentTurnUid: BOB_UID,
      moveCount: 0,
      stateVersion: 0,
      lastMoveId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob claims Alice's ticket atomically into MATCHED with his verified WAITING room
  await assertSucceeds(
    bobDb.collection("matchmaking_queue").doc(ALICE_UID).update({
      status: "MATCHED",
      matchedRoomCode: "MATCH9",
      matchedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can delete her own ticket
  await assertSucceeds(aliceDb.collection("matchmaking_queue").doc(ALICE_UID).delete());
});

test("Leaderboards enforce bounded Elo jumps, WLD sums, and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const board = "tsoro_four_row_all_time";

  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(board).collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      boardKey: board,
      gameId: "TSORO_FOUR_ROW",
      displayName: "Alice",
      rating: 1216,
      gamesPlayed: 1,
      wins: 1,
      losses: 0,
      draws: 0,
      seasonId: "2026_s4",
      seasonPoints: 30,
      updatedAt: now,
    })
  );

  // Bob can read leaderboard, cannot overwrite Alice's entry
  await assertSucceeds(bobDb.collection("leaderboards").doc(board).collection("entries").get());
  await assertFails(
    bobDb.collection("leaderboards").doc(board).collection("entries").doc(ALICE_UID).update({
      rating: 1100,
      updatedAt: now,
    })
  );

  // Alice cannot fabricate a +500 Elo spike in one update
  await assertFails(
    aliceDb.collection("leaderboards").doc(board).collection("entries").doc(ALICE_UID).update({
      rating: 1716,
      gamesPlayed: 2,
      wins: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid bounded update (+15 Elo, WLD sums to gamesPlayed)
  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(board).collection("entries").doc(ALICE_UID).update({
      rating: 1231,
      gamesPlayed: 2,
      wins: 2,
      seasonPoints: 60,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
