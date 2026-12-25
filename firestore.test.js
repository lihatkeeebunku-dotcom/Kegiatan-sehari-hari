const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    ownerId: uid,
    loc: { lat: -6.2088, lng: 106.8456, tz: "WIB", label: "Jakarta Pusat" },
    shiftHours: {
      P: { start: "07:00", end: "14:00", nextDay: false },
      S: { start: "14:00", end: "21:00", nextDay: false },
      M: { start: "21:00", end: "07:00", nextDay: true },
    },
    prayerAlerts: {
      enabled: true,
      minutesBefore: 10,
      subuh: true,
      dzuhur: true,
      ashar: true,
      maghrib: true,
      isya: true,
    },
    shifts: { "2026-12-24": "P" },
    shiftPartners: { "2026-12-24": ["Budi", "Rina"] },
    workoutDoneMap: { "2026-12-24": true },
    widgets: ["shift", "ai_reminder", "prayer", "tasks", "workout"],
    compactWidgets: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTask(uid, ts) {
  return {
    ownerId: uid,
    title: "Beli vitamin setelah shift pagi",
    notes: "Cek apotek dekat rumah",
    dueDate: "2026-12-24",
    dueTime: "16:00",
    priority: 2,
    project: "Kesehatan",
    completed: false,
    reminderTime: "15:30",
    reminderReason: "Setelah shift pagi dan sebelum Ashar",
    reminderNotifiedDate: "",
    repeat: "none",
    subTasks: [{ id: "st1", title: "Vitamin D3", completed: false }],
    clientCreatedAt: Date.now(),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write user profile, tasks, or photos", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("progressPhotos").get());
});

test("Owner can create, read, and partially update own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    profileRef.update({
      compactWidgets: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      compactWidgets: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable ownerId change
  await assertFails(
    profileRef.update({
      ownerId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage own tasks and list empty subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const tasksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Empty list must succeed
  await assertSucceeds(tasksCol.get());

  // Valid create (no id field)
  await assertSucceeds(tasksCol.doc("task_01").set(validTask(ALICE_UID, ts)));

  // Valid partial update
  await assertSucceeds(
    tasksCol.doc("task_01").update({
      completed: true,
      completedAt: "2026-12-24",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field
  const bad = validTask(ALICE_UID, ts);
  bad.id = "task_02";
  await assertFails(tasksCol.doc("task_02").set(bad));

  // Reject invalid priority
  await assertFails(
    tasksCol.doc("task_01").update({
      priority: 9,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete succeeds
  await assertSucceeds(tasksCol.doc("task_01").delete());
});

test("Cross-user access is strictly denied across all collections", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("tasks").doc("bob_t1").set(validTask(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("progressPhotos").doc("bob_p1").set({
      ownerId: BOB_UID,
      date: "2026-12-24",
      note: "Progres",
      imageBase64: "data",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_t1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("progressPhotos").get());
});

test("Owner can manage own progress photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const photoRef = aliceDb.collection("users").doc(ALICE_UID).collection("progressPhotos").doc("photo_1");

  await assertSucceeds(
    photoRef.set({
      ownerId: ALICE_UID,
      date: "2026-12-24",
      note: "Minggu ke-1",
      imageBase64: "aGVsbG8=",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("progressPhotos").get());
  await assertSucceeds(photoRef.update({ note: "Catatan diperbarui", updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(photoRef.delete());
});
