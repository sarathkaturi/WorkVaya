const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-workvaya-a9a82945-c800-4eee-a377-7a7b68a8ddee";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function getDb(context) {
  return context.firestore(DATABASE_ID);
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

test("Unauthenticated users cannot read or write profiles or bookings", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "CUSTOMER",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookings").get());
});

test("Owner can create and update UserProfile; blocks PLATFORM_STAFF self-assignment, ghost fields, and future timestamps", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const created = new Date(Date.now() - 5000);

  // Reject PLATFORM_STAFF self-assignment
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "PLATFORM_STAFF",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId "id" field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      id: ALICE_UID,
      userId: ALICE_UID,
      displayName: "Alice",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "CUSTOMER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "CUSTOMER",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Valid Kotlin create payload succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@workvaya.in",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "CUSTOMER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Bengaluru",
      activeRole: "PARTNER",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user isolation: Bob cannot read, update, or delete Alice's profile or bookings", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = getDb(ctx);
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@workvaya.in",
      languageCode: "EN",
      city: "Hyderabad",
      activeRole: "CUSTOMER",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").set({
      userId: ALICE_UID,
      categoryId: "home-services",
      title: "AC Repair",
      status: "pending",
      amountInr: 799,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ city: "Mumbai", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").delete());
});

test("Bookings lifecycle: owner create/list/status update works and terminal state locks further updates", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list works safely
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookings").get());

  // Cannot create booking already marked completed
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_bad").set({
      userId: ALICE_UID,
      categoryId: "home-services",
      title: "Skip status",
      status: "completed",
      amountInr: 500,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Kotlin create payload
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").set({
      userId: ALICE_UID,
      categoryId: "home-services",
      title: "AC Deep Cleaning",
      status: "pending",
      amountInr: 1299.5,
      addressLabel: "Madhapur, Hyderabad",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner updates status to completed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot reopen or modify completed booking
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").update({
      status: "pending",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot mutate booking amount via update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_2").set({
      userId: ALICE_UID,
      categoryId: "transport-mobility",
      title: "Airport Cab",
      status: "pending",
      amountInr: 850,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_2").update({
      amountInr: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can list & delete owned booking
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookings").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_2").delete());
});
