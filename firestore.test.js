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

test("Unauthenticated users cannot read or write watchlist, alerts, or holdings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/watchlist`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/alerts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/holdings`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/holdings/RELIANCE_NS`).set({
      userId: ALICE_UID,
      symbol: "RELIANCE.NS",
      displayName: "Reliance Industries",
      sector: "Energy",
      quantity: 10,
      avgBuyPrice: 2900,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update, list, and delete holdings; rejects invalid quantity or cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/holdings/TCS_NS`).set({
      userId: ALICE_UID,
      symbol: "TCS.NS",
      displayName: "Tata Consultancy Services",
      sector: "IT",
      quantity: 12,
      avgBuyPrice: 3850.5,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/holdings`).get());

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/holdings/TCS_NS`).update({
      displayName: "Tata Consultancy Services",
      sector: "IT",
      quantity: 15,
      avgBuyPrice: 3900.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/holdings/INFY_NS`).set({
      userId: ALICE_UID,
      symbol: "INFY.NS",
      displayName: "Infosys",
      sector: "IT",
      quantity: 0,
      avgBuyPrice: 1500,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/holdings`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/holdings/TCS_NS`).update({
      quantity: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/holdings/TCS_NS`).delete());
});

test("Owner watchlist & alerts CRUD + trigger transition work and reject tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/INFY_NS`).set({
      userId: ALICE_UID,
      symbol: "INFY.NS",
      displayName: "Infosys",
      sector: "IT",
      notes: "Core IT pick",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/watchlist/INFY_NS`).update({
      notes: "Updated thesis",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_1`).set({
      userId: ALICE_UID,
      symbol: "INFY.NS",
      displayName: "Infosys",
      conditionType: "PRICE_ABOVE",
      targetValue: 1850,
      status: "ACTIVE",
      note: "Breakout level",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_1`).update({
      status: "TRIGGERED",
      triggeredPrice: 1855.25,
      triggeredAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject Ghost Field / id injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/alerts/alert_2`).set({
      id: "alert_2",
      userId: ALICE_UID,
      symbol: "INFY.NS",
      displayName: "Infosys",
      conditionType: "PRICE_ABOVE",
      targetValue: 1900,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );
});
