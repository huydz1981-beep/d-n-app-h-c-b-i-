const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

function validUserProfile(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Minh Anh",
    currentStreak: 3,
    longestStreak: 5,
    totalXp: 340,
    freezeCount: 1,
    lastCompletedDate: "2026-12-12",
    weeklyActiveDates: ["2026-12-10", "2026-12-11", "2026-12-12"],
    questionsAnsweredCount: 30,
    dailyLives: 10,
    livesResetDate: "2026-12-12",
    createdAt: now,
    updatedAt: now,
  };
}

function validAnomalyLog(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    eventType: "suspicious_fast_quiz",
    severity: "high",
    description: "Hoàn thành 10 lượt chỉ trong 4s (trung bình 400ms/câu).",
    detectedDate: "2026-12-12",
    createdAt: now,
  };
}

test("Unauthenticated user cannot read or write user profile or anomalyLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("anomalyLogs").get());
});

test("Owner can create and partially update UserProfile, while tampering fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.set(validUserProfile(ALICE_UID)));
  await assertSucceeds(userRef.get());

  await assertSucceeds(
    userRef.update({
      currentStreak: 4,
      longestStreak: 5,
      totalXp: 460,
      freezeCount: 1,
      lastCompletedDate: "2026-12-13",
      weeklyActiveDates: ["2026-12-10", "2026-12-11", "2026-12-12", "2026-12-13"],
      questionsAnsweredCount: 40,
      dailyLives: 9,
      livesResetDate: "2026-12-13",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range dailyLives (> 10)
  await assertFails(
    userRef.update({
      dailyLives: 15,
      livesResetDate: "2026-12-13",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / password-like field injection
  await assertFails(
    userRef.update({
      currentStreak: 99,
      passwordHash: "hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    userRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create and list anomalyLogs, updates and invalid types are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logsCol = aliceDb.collection("users").doc(ALICE_UID).collection("anomalyLogs");

  await assertSucceeds(logsCol.doc("anom_1").set(validAnomalyLog(ALICE_UID)));
  await assertSucceeds(logsCol.get());

  // Append-only: updates rejected
  await assertFails(logsCol.doc("anom_1").update({ severity: "low" }));

  // Reject unknown eventType
  await assertFails(
    logsCol.doc("anom_2").set({
      ...validAnomalyLog(ALICE_UID),
      eventType: "unknown_hack",
    })
  );

  // Reject extra @DocumentId `id` key
  await assertFails(
    logsCol.doc("anom_3").set({
      id: "anom_3",
      ...validAnomalyLog(ALICE_UID),
    })
  );
});

test("Legacy heavy studyDecks cloud writes are blocked to keep server offloaded", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyDecks").doc("deck_1").set({
      userId: ALICE_UID,
      title: "Heavy deck",
    })
  );
});

test("Cross-user access to another user's profile and anomalyLogs is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("anomalyLogs").doc("bob_anom").set(validAnomalyLog(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("anomalyLogs").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("anomalyLogs").doc("bob_anom").delete());
});
