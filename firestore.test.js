const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_pomodoro_123";
const BOB_UID = "bob_pomodoro_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatePayload(dateKey = "2026-11-28", offsetMs = 2000) {
  const [year, month, day] = dateKey.split("-").map((v) => parseInt(v, 10));
  const ts = new Date(Date.now() - offsetMs);
  return {
    dateKey,
    year,
    month,
    dayOfMonth: day,
    focusSessions: 1,
    completedCycles: 0,
    focusMinutes: 25,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user: cannot read, list, create, update, or delete dailyProgress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("dailyProgress");

  await assertFails(col.get());
  await assertFails(col.doc("2026-11-28").get());
  await assertFails(col.doc("2026-11-28").set(validCreatePayload("2026-11-28")));
  await assertFails(col.doc("2026-11-28").delete());
});

test("Authenticated owner: valid Kotlin create, partial update, list, get, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("dailyProgress");

  // Empty subcollection list must succeed without undefined property errors
  await assertSucceeds(col.get());

  // Mirror DailyProgressRepository create payload (no @DocumentId "id" key)
  await assertSucceeds(col.doc("2026-11-28").set(validCreatePayload("2026-11-28", 5000)));
  await assertSucceeds(col.doc("2026-11-28").get());
  await assertSucceeds(col.get());

  // Mirror DailyProgressRepository partial update payload (mutable counters + updatedAt)
  await assertSucceeds(
    col.doc("2026-11-28").update({
      focusSessions: 4,
      completedCycles: 1,
      focusMinutes: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can reset/delete today's progress doc
  await assertSucceeds(col.doc("2026-11-28").delete());
});

test("Cross-user isolation: Bob cannot list, read, create, update, or delete Alice's dailyProgress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("dailyProgress")
      .doc("2026-11-28")
      .set(validCreatePayload("2026-11-28", 5000));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb.collection("users").doc(ALICE_UID).collection("dailyProgress");

  await assertFails(aliceCol.get());
  await assertFails(aliceCol.doc("2026-11-28").get());
  await assertFails(aliceCol.doc("2026-11-29").set(validCreatePayload("2026-11-29")));
  await assertFails(
    aliceCol.doc("2026-11-28").update({
      focusSessions: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceCol.doc("2026-11-28").delete());
});

test("Schema & Red Team guards: rejects @DocumentId id key, ghost fields, immutable mutation, future timestamps, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("dailyProgress");

  // Reject @DocumentId "id" key inside document body
  await assertFails(
    col.doc("2026-11-28").set({
      ...validCreatePayload("2026-11-28"),
      id: "2026-11-28",
    })
  );

  // Reject ghost / shadow field
  await assertFails(
    col.doc("2026-11-28").set({
      ...validCreatePayload("2026-11-28"),
      isAdmin: true,
    })
  );

  // Reject mismatched dateKey vs document ID
  await assertFails(col.doc("2026-11-27").set(validCreatePayload("2026-11-28")));

  // Reject invalid dateKey format
  await assertFails(
    col.doc("invalid-id").set({
      ...validCreatePayload("2026-11-28"),
      dateKey: "invalid-id",
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    col.doc("2026-11-28").set({
      ...validCreatePayload("2026-11-28"),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Reject out-of-bounds focusMinutes (> 1440)
  await assertFails(
    col.doc("2026-11-28").set({
      ...validCreatePayload("2026-11-28"),
      focusMinutes: 2000,
    })
  );

  // Seed valid doc then verify update guards
  await assertSucceeds(col.doc("2026-11-28").set(validCreatePayload("2026-11-28", 5000)));

  // Reject mutating immutable createdAt
  await assertFails(
    col.doc("2026-11-28").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable year
  await assertFails(
    col.doc("2026-11-28").update({
      year: 2025,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject value poisoning (negative focusSessions)
  await assertFails(
    col.doc("2026-11-28").update({
      focusSessions: -5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
