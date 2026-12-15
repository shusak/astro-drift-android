const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_pilot_01";
const BOB_UID = "bob_pilot_02";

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

test("Unauthenticated user cannot read or write profiles or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Rogue",
      highScore: 100,
      highestLevel: 1,
      totalRuns: 1,
      totalPowerUpsCaptured: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create and update PilotProfile with valid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Commander Alice",
      highScore: 0,
      highestLevel: 1,
      totalRuns: 0,
      totalPowerUpsCaptured: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update mirroring PilotRepository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highScore: 4250,
      highestLevel: 4,
      totalRuns: 1,
      totalPowerUpsCaptured: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highScore: 9999,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost/shadow field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highScore: 5000,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner can create and list MissionRuns; updates and @DocumentId id writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);

  // Valid mission run mirroring PilotRepository (no "id" field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_001")
      .set({
        userId: ALICE_UID,
        score: 4250,
        levelReached: 4,
        asteroidsDodged: 68,
        powerUpsCaptured: 3,
        createdAt: created,
      })
  );

  // Query alignment test on empty or populated subcollection
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .orderBy("createdAt", "desc")
      .limit(20)
      .get()
  );

  // Mission runs are immutable
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_001")
      .update({ score: 999999 })
  );

  // Reject writing explicit "id" field that would break @DocumentId
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_002")
      .set({
        id: "run_002",
        userId: ALICE_UID,
        score: 1200,
        levelReached: 2,
        asteroidsDodged: 20,
        powerUpsCaptured: 1,
        createdAt: created,
      })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's profile or runs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Commander Alice",
      highScore: 1500,
      highestLevel: 2,
      totalRuns: 1,
      totalPowerUpsCaptured: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ highScore: 0 })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("bob_inject")
      .set({
        userId: BOB_UID,
        score: 100,
        levelReached: 1,
        asteroidsDodged: 5,
        powerUpsCaptured: 0,
        createdAt: created,
      })
  );
});
