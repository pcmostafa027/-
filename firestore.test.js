const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_aquaos";
const BOB_UID = "bob_aquaos";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any AquaOS collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("alarms").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("proSheets").get());
});

test("WorkoutSession and WorkoutExercise: owner CRUD succeeds, cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const workoutRef = aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1");
  await assertSucceeds(
    workoutRef.set({
      title: "Upper Body Depth",
      focusArea: "Push",
      dateEpochDay: 20436,
      durationMinutes: 45,
      notes: "Focus on eccentric tempo",
      completed: false,
      exerciseCount: 0,
      totalVolumeKg: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    workoutRef.update({
      completed: true,
      exerciseCount: 1,
      totalVolumeKg: 1200,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    workoutRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost field or @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_2").set({
      id: "w_2",
      title: "Bad",
      focusArea: "Pull",
      dateEpochDay: 20436,
      durationMinutes: 30,
      notes: "",
      completed: false,
      exerciseCount: 0,
      totalVolumeKg: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Exercise subcollection
  const exRef = workoutRef.collection("exercises").doc("ex_1");
  await assertSucceeds(
    exRef.set({
      name: "Bench Press",
      sets: 4,
      reps: 8,
      weightKg: 80.0,
      restSeconds: 90,
      videoUrl: "https://example.com/bench",
      notes: "Pause on chest",
      completedSets: 2,
      sortOrder: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's workout or exercise
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").collection("exercises").get()
  );
});

test("Meals, Notes, and Alarms: owner create/update/list succeed, invalid enums & future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Meal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("m_1").set({
      name: "Salmon Bowl",
      description: "Wild salmon, avocado, brown rice",
      slot: "DINNER",
      dateEpochDay: 20436,
      calories: 640,
      proteinGrams: 44.5,
      carbsGrams: 52.0,
      fatGrams: 24.0,
      completed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("m_bad").set({
      name: "Invalid Slot",
      description: "",
      slot: "MIDNIGHT",
      dateEpochDay: 20436,
      calories: 200,
      proteinGrams: 10,
      carbsGrams: 20,
      fatGrams: 5,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Note
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_1").set({
      title: "Morning Hydration",
      content: "Drink 500ml water before training.",
      category: "DAILY",
      dateEpochDay: 20436,
      pinned: true,
      reminderCompleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_1").update({
      reminderCompleted: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_future").set({
      title: "Future",
      content: "",
      category: "DAILY",
      dateEpochDay: 20436,
      pinned: false,
      reminderCompleted: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Alarm
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("alarms").doc("a_1").set({
      label: "Morning Swim",
      hour: 6,
      minute: 30,
      enabled: true,
      vibrate: true,
      requestCode: 1001,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries succeed for owner, fail for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("alarms").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("Notebook Pro Sheets and Rows: owner CRUD & validation bounds succeed, cross-user & bad stars/ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const sheetRef = aliceDb.collection("users").doc(ALICE_UID).collection("proSheets").doc("sheet_1");
  await assertSucceeds(
    sheetRef.set({
      title: "Progress Grid",
      metricLabel: "Score",
      sortOrder: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    sheetRef.update({
      title: "Workout Matrix",
      metricLabel: "Weight (kg)",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const rowRef = sheetRef.collection("rows").doc("row_1");
  await assertSucceeds(
    rowRef.set({
      rowIndex: 0,
      rowLabel: "Week 1",
      noteText: "Strong form on incline press",
      photoData: "base64sample",
      stars: 4,
      numericValue: 82.5,
      valueNote: "kg",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    rowRef.update({
      stars: 5,
      numericValue: 85.0,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject out-of-range stars (> 5)
  await assertFails(
    rowRef.update({
      stars: 6,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject ghost field on row
  await assertFails(
    sheetRef.collection("rows").doc("row_bad").set({
      id: "row_bad",
      rowIndex: 1,
      rowLabel: "Bad",
      noteText: "",
      photoData: "",
      stars: 3,
      numericValue: 10,
      valueNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries succeed for owner, fail for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("proSheets").get());
  await assertSucceeds(sheetRef.collection("rows").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("proSheets").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("proSheets").doc("sheet_1").collection("rows").get());
});
