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

test("Unauthenticated user cannot read or write any VaultLock collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("learnedPortals").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_chime")
      .set({
        userId: ALICE_UID,
        portalRule: "app.chime.com/login",
        habitTerm: "chime",
        habitCategory: "PREPAID_LOGIN",
        attemptCount: 1,
        peakHour: 12,
        autoBlocked: true,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Authenticated owner: valid UserVaultProfile create and partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Saver",
      lockCycleNumber: 1,
      savingsGoalCents: 250000,
      protectionActive: true,
      learnedPortalCount: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      learnedPortalCount: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: LearnedBankPortal create, habit update, and list succeed; @DocumentId `id` field rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_app_chime_com_login")
      .set({
        userId: ALICE_UID,
        portalRule: "app.chime.com/login",
        habitTerm: "chime",
        habitCategory: "PREPAID_LOGIN",
        attemptCount: 1,
        peakHour: 14,
        autoBlocked: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_app_chime_com_login")
      .update({
        attemptCount: 2,
        peakHour: 15,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Subcollection list scoped to userId succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("learnedPortals").get()
  );

  // Reject redundant `id` key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_extra")
      .set({
        id: "portal_extra",
        userId: ALICE_UID,
        portalRule: "chase.com/login",
        habitTerm: "chase",
        habitCategory: "WEB_PORTAL_LOGIN",
        attemptCount: 1,
        peakHour: 10,
        autoBlocked: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid habitCategory enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_bad_cat")
      .set({
        userId: ALICE_UID,
        portalRule: "chase.com/login",
        habitTerm: "chase",
        habitCategory: "UNKNOWN",
        attemptCount: 1,
        peakHour: 10,
        autoBlocked: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("learnedPortals")
      .doc("portal_future")
      .set({
        userId: ALICE_UID,
        portalRule: "chase.com/login",
        habitTerm: "chase",
        habitCategory: "WEB_PORTAL_LOGIN",
        attemptCount: 1,
        peakHour: 10,
        autoBlocked: true,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Authenticated owner: BankHabitEvent and CloudSavingsDeposit create and list succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("habitEvents")
      .doc("evt_1")
      .set({
        userId: ALICE_UID,
        eventType: "FORM_LOGIN_HABIT",
        title: "Blocked Banking Login Form",
        detail: "Detected password form and Chime banking keywords on portal.",
        targetPortal: "app.chime.com/login",
        habitPattern: "chime",
        hourOfDay: 11,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habitEvents").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("deposits")
      .doc("dep_1")
      .set({
        userId: ALICE_UID,
        amountCents: 15000,
        note: "Month 2 savings",
        monthNumber: 2,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deposits").get()
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's VaultLock data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      lockCycleNumber: 1,
      savingsGoalCents: 100000,
      protectionActive: true,
      learnedPortalCount: 1,
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("learnedPortals")
      .doc("portal_bob")
      .set({
        userId: BOB_UID,
        portalRule: "online.citi.com/login",
        habitTerm: "citi",
        habitCategory: "WEB_PORTAL_LOGIN",
        attemptCount: 2,
        peakHour: 9,
        autoBlocked: true,
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("learnedPortals").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("learnedPortals")
      .doc("portal_bob")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("learnedPortals")
      .doc("portal_bob")
      .update({ attemptCount: 99, updatedAt: new Date(Date.now() - 1000) })
  );
});
