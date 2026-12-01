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

function buildProfile(uid, ts) {
  return {
    userId: uid,
    name: "Arnav Sharma",
    username: "arnav_runs",
    age: 28,
    weightKg: 70.5,
    preferredActivity: "RUNNING",
    fitnessGoalType: "RUN_10K",
    fitnessGoalLabel: "Run 10 km under 50 min",
    weeklyTargetKm: 30.0,
    monthlyTargetKm: 120.0,
    unitSystem: "METRIC",
    autoPauseEnabled: true,
    autoPauseSensitivity: 0.40,
    manualAutoPauseRunningMps: 0.0,
    manualAutoPauseCyclingMps: 0.0,
    manualAutoPauseWalkingMps: 0.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildActivity(uid, ts) {
  return {
    userId: uid,
    sportType: "RUNNING",
    title: "Morning Tempo Run",
    startTimeMs: 1700000000000,
    endTimeMs: 1700001800000,
    distanceMeters: 5200.0,
    elapsedDurationMs: 1800000,
    movingDurationMs: 1750000,
    avgSpeedMps: 2.97,
    maxSpeedMps: 3.85,
    elevationGainMeters: 42.5,
    estimatedCalories: 390,
    encodedPolyline: "[]",
    splitsJson: "[]",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write profiles, activities, routes, or plans", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("activities").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("routes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trainingPlans").get());
});

test("Owner can create and update UserProfile; shadow fields & immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildProfile(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoPauseSensitivity: 0.55,
      weeklyTargetKm: 40.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow/extra field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from Alice's profile, activities, routes, and plans", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").set(buildActivity(ALICE_UID, ts))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("activities").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_2").set(buildActivity(BOB_UID, ts))
  );
});

test("Owner can create, update AI analysis, and delete Activity without @DocumentId id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_100").set(buildActivity(ALICE_UID, ts))
  );

  // Adding forbidden @DocumentId 'id' field in payload fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_101").set({
      ...buildActivity(ALICE_UID, ts),
      id: "act_101",
    })
  );

  // Updating AI analysis succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_100").update({
      aiAnalysisSummary: "Strong negative split on final km.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unsupported sport SWIMMING rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_swim").set({
      ...buildActivity(ALICE_UID, ts),
      sportType: "SWIMMING",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_100").delete()
  );
});

test("Owner can create and toggle favorite SavedRoute and TrainingPlan", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routes").doc("route_1").set({
      userId: ALICE_UID,
      name: "Riverfront Loop",
      sportType: "CYCLING",
      distanceMeters: 15400.0,
      waypointsJson: "[]",
      favorite: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routes").doc("route_1").update({
      favorite: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trainingPlans").doc("plan_1").set({
      userId: ALICE_UID,
      sportType: "RUNNING",
      goalType: "RUN_5K",
      weeklyTargetKm: 25.0,
      availableDaysCsv: "MON,WED,FRI,SUN",
      preferredDurationMin: 40,
      fitnessLevel: "Intermediate",
      planTitle: "5K Speed Build",
      planJson: "{}",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
