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
const START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
const AFTER_E4_FEN = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeWaitingGame(roomCode, creatorUid, creatorPlaysWhite, visibility = "PUBLIC_WAITING") {
  const now = new Date(Date.now() - 2000);
  return {
    roomCode,
    creatorId: creatorUid,
    whiteId: creatorPlaysWhite ? creatorUid : "",
    blackId: creatorPlaysWhite ? "" : creatorUid,
    whiteName: creatorPlaysWhite ? "Alice" : "",
    blackName: creatorPlaysWhite ? "" : "Alice",
    participantIds: [creatorUid],
    visibility,
    status: "WAITING",
    fen: START_FEN,
    turn: "W",
    moveCount: 0,
    movesSan: [],
    lastMoveUci: "",
    inCheck: false,
    winnerId: "",
    drawOfferBy: "",
    timeControlSeconds: 300,
    incrementSeconds: 3,
    whiteTimeMs: 300000,
    blackTimeMs: 300000,
    lastMoveAtMs: Date.now() - 2000,
    rematchGameId: "",
    createdAt: now,
    updatedAt: now,
  };
}

function makeActiveGame(roomCode, whiteUid, blackUid) {
  const now = new Date(Date.now() - 5000);
  return {
    roomCode,
    creatorId: whiteUid,
    whiteId: whiteUid,
    blackId: blackUid,
    whiteName: "Alice",
    blackName: "Bob",
    participantIds: [whiteUid, blackUid],
    visibility: "PRIVATE_ACTIVE",
    status: "ACTIVE",
    fen: START_FEN,
    turn: "W",
    moveCount: 0,
    movesSan: [],
    lastMoveUci: "",
    inCheck: false,
    winnerId: "",
    drawOfferBy: "",
    timeControlSeconds: 300,
    incrementSeconds: 3,
    whiteTimeMs: 300000,
    blackTimeMs: 300000,
    lastMoveAtMs: Date.now() - 5000,
    rematchGameId: "",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write users or games", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("games").where("visibility", "==", "PUBLIC_WAITING").get());
  await assertFails(
    unauthDb.collection("games").doc("ABC123").set(makeWaitingGame("ABC123", ALICE_UID, true))
  );
});

test("User profile isolation and valid create/update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      wins: 0,
      losses: 0,
      draws: 0,
      rating: 1200,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 1,
      rating: 1216,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 2,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Create waiting game rejects invalid id field, extra ghost field, or wrong creator", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("games").doc("K7M2P9").set(makeWaitingGame("K7M2P9", ALICE_UID, true))
  );

  // Reject @DocumentId `id` leaked into body
  await assertFails(
    aliceDb.collection("games").doc("K7M2P8").set({
      ...makeWaitingGame("K7M2P8", ALICE_UID, true),
      id: "K7M2P8",
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("games").doc("K7M2P7").set({
      ...makeWaitingGame("K7M2P7", ALICE_UID, true),
      isAdminGame: true,
    })
  );

  // Reject spoofing creatorId
  await assertFails(
    aliceDb.collection("games").doc("K7M2P6").set(makeWaitingGame("K7M2P6", BOB_UID, true))
  );
});

test("Public lobby and my-games queries succeed; unfiltered list fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("games").doc("PUB001").set(makeWaitingGame("PUB001", ALICE_UID, true, "PUBLIC_WAITING"));
    await db.collection("games").doc("PRV002").set(makeWaitingGame("PRV002", BOB_UID, true, "PRIVATE_WAITING"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(aliceDb.collection("games").where("visibility", "==", "PUBLIC_WAITING").get());
  await assertSucceeds(aliceDb.collection("games").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(carolDb.collection("games").get());
});

test("Join game action fills empty seat and blocks self-join or third-party join", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("RM1001").set(makeWaitingGame("RM1001", ALICE_UID, true));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 500);

  // Creator cannot join their own room
  await assertFails(
    aliceDb.collection("games").doc("RM1001").update({
      blackId: ALICE_UID,
      blackName: "Alice",
      participantIds: [ALICE_UID, ALICE_UID],
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      lastMoveAtMs: Date.now() - 500,
      updatedAt: now,
    })
  );

  // Bob joins Black seat
  await assertSucceeds(
    bobDb.collection("games").doc("RM1001").update({
      blackId: BOB_UID,
      blackName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      lastMoveAtMs: Date.now() - 500,
      updatedAt: now,
    })
  );

  // Carol cannot read or join active match
  await assertFails(carolDb.collection("games").doc("RM1001").get());
  await assertFails(
    carolDb.collection("games").doc("RM1001").update({
      blackId: CAROL_UID,
      blackName: "Carol",
      participantIds: [ALICE_UID, CAROL_UID],
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      lastMoveAtMs: Date.now() - 200,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Make move enforces turn order, moveCount increment, and resign/draw rules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("ACT100").set(makeActiveGame("ACT100", ALICE_UID, BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 500);

  // Black cannot move on White's turn
  await assertFails(
    bobDb.collection("games").doc("ACT100").update({
      fen: AFTER_E4_FEN,
      turn: "B",
      moveCount: 1,
      movesSan: ["e4"],
      lastMoveUci: "e2e4",
      inCheck: false,
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      winnerId: "",
      drawOfferBy: "",
      whiteTimeMs: 298000,
      blackTimeMs: 300000,
      lastMoveAtMs: Date.now() - 500,
      updatedAt: now,
    })
  );

  // White plays e4
  await assertSucceeds(
    aliceDb.collection("games").doc("ACT100").update({
      fen: AFTER_E4_FEN,
      turn: "B",
      moveCount: 1,
      movesSan: ["e4"],
      lastMoveUci: "e2e4",
      inCheck: false,
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      winnerId: "",
      drawOfferBy: "",
      whiteTimeMs: 298000,
      blackTimeMs: 300000,
      lastMoveAtMs: Date.now() - 500,
      updatedAt: now,
    })
  );

  // Alice offers draw; Alice cannot accept her own draw
  await assertSucceeds(
    aliceDb.collection("games").doc("ACT100").update({
      drawOfferBy: ALICE_UID,
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      winnerId: "",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("games").doc("ACT100").update({
      drawOfferBy: "",
      status: "DRAW_AGREED",
      visibility: "FINISHED",
      winnerId: "DRAW",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob accepts draw -> game becomes terminal
  await assertSucceeds(
    bobDb.collection("games").doc("ACT100").update({
      drawOfferBy: "",
      status: "DRAW_AGREED",
      visibility: "FINISHED",
      winnerId: "DRAW",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Subsequent move on finished game must fail (terminal lock)
  await assertFails(
    bobDb.collection("games").doc("ACT100").update({
      fen: AFTER_E4_FEN,
      turn: "W",
      moveCount: 2,
      movesSan: ["e4", "e5"],
      lastMoveUci: "e7e5",
      inCheck: false,
      status: "ACTIVE",
      visibility: "PRIVATE_ACTIVE",
      winnerId: "",
      drawOfferBy: "",
      whiteTimeMs: 298000,
      blackTimeMs: 297000,
      lastMoveAtMs: Date.now() - 50,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Linking rematch room code succeeds once on terminal game
  await assertSucceeds(
    aliceDb.collection("games").doc("ACT100").update({
      rematchGameId: "REM999",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Resign locks game and sets opponent as winner", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("RSG200").set(makeActiveGame("RSG200", ALICE_UID, BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Alice cannot declare herself winner by resigning
  await assertFails(
    aliceDb.collection("games").doc("RSG200").update({
      status: "RESIGNED",
      visibility: "FINISHED",
      winnerId: ALICE_UID,
      drawOfferBy: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice resigns -> Bob wins
  await assertSucceeds(
    aliceDb.collection("games").doc("RSG200").update({
      status: "RESIGNED",
      visibility: "FINISHED",
      winnerId: BOB_UID,
      drawOfferBy: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
