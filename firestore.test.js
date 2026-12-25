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

test("Unauthenticated users cannot read or write reminders or appointments", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("appointments").get());
});

test("Owner can create, update, and list reminders with Kotlin-aligned payload", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const nowMs = Date.now();
  const ref = alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem-1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      title: "مصرف دارو",
      scheduleType: "DAILY",
      triggerAt: nowMs + 3600000,
      soundId: "default_chime",
      soundEnabled: true,
      vibrationEnabled: true,
      enabled: true,
      revision: 1,
      createdAtMs: nowMs,
      updatedAtMs: nowMs,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("reminders").get());

  await assertSucceeds(
    ref.update({
      title: "مصرف دارو صبح",
      revision: 2,
      updatedAtMs: nowMs + 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt must reject mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unexpected @DocumentId field must be rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem-2").set({
      id: "rem-2",
      userId: ALICE_UID,
      title: "Bad ID",
      scheduleType: "ONE_TIME",
      triggerAt: nowMs,
      soundId: "default_chime",
      soundEnabled: true,
      vibrationEnabled: true,
      enabled: true,
      revision: 1,
      createdAtMs: nowMs,
      updatedAtMs: nowMs,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user access to reminders and appointments is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 5000);
    await ctx.firestore().collection("users").doc(BOB_UID).collection("appointments").doc("appt-1").set({
      userId: BOB_UID,
      title: "Bob Meeting",
      startAt: Date.now(),
      timezoneId: "Asia/Tehran",
      status: "SCHEDULED",
      revision: 1,
      createdAtMs: Date.now(),
      updatedAtMs: Date.now(),
      createdAt: past,
      updatedAt: past,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).collection("appointments").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("appointments").doc("appt-1").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("appointments").doc("appt-1").update({ title: "Hijack" }));
});
