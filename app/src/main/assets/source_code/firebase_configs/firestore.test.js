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

function buildProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Saver",
    email: "alice@example.com",
    lockCycleNumber: 1,
    calAbleLockCycleNumber: 1,
    lockStartMillis: 1700000000000,
    lockEndMillis: 1707862400000,
    calAbleLockStartMillis: 1700000000000,
    calAbleLockEndMillis: 1707862400000,
    autoRelockThreeMonths: true,
    autoRelockCalAbleThreeMonths: true,
    protectionActive: true,
    tamperGuardEnabled: true,
    onlineBankingWebBlockerEnabled: true,
    aiStudioWebBlockerEnabled: true,
    calAbleGovSavingsBlockerEnabled: true,
    preferredBrowserPackage: "org.mozilla.fenix",
    totalBlockedAttempts: 4,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied across all VaultLock collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const pastTs = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, pastTs)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bankingHabits").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("blockedApps").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("securityEvents").get());
});

test("UserVaultProfile: owner create, get, partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update matching VaultCloudRepository.syncUserVaultProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lockCycleNumber: 2,
      totalBlockedAttempts: 9,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field / @DocumentId 'id' rejected
  await assertFails(
    aliceDb.collection("users").doc("alice_ghost").set({
      ...buildProfilePayload("alice_ghost", created),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      protectionActive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SavingsDeposit: Kotlin create/update/list/delete and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const depId = "dep_1234567890abcdef12345678";

  // Valid Kotlin create payload
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc(depId).set({
      userId: ALICE_UID,
      amountCents: 25000,
      note: "Month 1 discipline deposit",
      monthNumber: 1,
      clientCreatedMillis: 1700000001000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List matches VaultCloudRepository.observeSavingsDeposits()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").get()
  );

  // Partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc(depId).update({
      amountCents: 30000,
      note: "Month 1 updated deposit",
      monthNumber: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid month (>3), non-positive amount, future timestamp, and extra 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc("dep_bad_month").set({
      userId: ALICE_UID,
      amountCents: 1000,
      note: "Invalid month 4",
      monthNumber: 4,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc("dep_zero").set({
      userId: ALICE_UID,
      amountCents: 0,
      note: "Zero cents",
      monthNumber: 1,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc("dep_future").set({
      userId: ALICE_UID,
      amountCents: 1000,
      note: "Future ts",
      monthNumber: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc("dep_with_id").set({
      id: "dep_with_id",
      userId: ALICE_UID,
      amountCents: 1000,
      note: "Extra id key",
      monthNumber: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc(depId).delete());

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savingsDeposits").doc(depId).delete()
  );
});

test("BankingHabits, BlockedApps & SecurityEvents: Kotlin payloads, ID guards & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const habitId = "habit_abcdef0123456789abcdef01";
  const appId = "app_abcdef0123456789abcdef01";
  const evtId = "evt_abcdef0123456789abcdef01";

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bankingHabits").doc(habitId).set({
      userId: ALICE_UID,
      portalUrl: "app.chime.com/login",
      habitName: "Chime",
      category: "PREPAID_LOGIN",
      blocked: true,
      hitCount: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blockedApps").doc(appId).set({
      userId: ALICE_UID,
      packageName: "com.onedebit.chime",
      displayName: "Chime",
      category: "PREPAID",
      blocked: true,
      customEntry: false,
      blockAttemptsCount: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject raw packageName with dots as document ID (violates isValidId)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blockedApps").doc("com.onedebit.chime").set({
      userId: ALICE_UID,
      packageName: "com.onedebit.chime",
      displayName: "Chime",
      category: "PREPAID",
      blocked: true,
      customEntry: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // SecurityEvent without optional packageName (omitted via filterValues { it != null })
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("securityEvents").doc(evtId).set({
      userId: ALICE_UID,
      eventType: "LOCK_STARTED",
      title: "3-Month Lock Armed",
      detail: "Dual separate PINs armed for 3-month banking commitment.",
      clientCreatedMillis: 1700000002000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Collection queries match Kotlin observers (unfiltered subcollection list allowed only for owner)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bankingHabits").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("blockedApps").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("securityEvents").get());

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bankingHabits").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blockedApps").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("securityEvents").get());
});
