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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated user cannot read or write any user ledger collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_1")
      .set({
        userId: ALICE_UID,
        name: "Wallet",
        kind: "cash",
        opening: 500,
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
});

test("Owner can create, list, update, and delete accounts; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Empty list query matches Kotlin repository observeAccounts()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );

  // Valid create payload (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .set({
        userId: ALICE_UID,
        name: "Wallet",
        kind: "cash",
        opening: 1200.5,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Shadow field / @DocumentId `id` rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_bad_id")
      .set({
        id: "acc_bad_id",
        userId: ALICE_UID,
        name: "Extra ID",
        kind: "cash",
        opening: 0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Partial update preserving immutable createdAt & userId
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .update({
        name: "Daily Wallet",
        opening: 1500,
        updatedAt: pastDate(1000),
      })
  );

  // Mutating createdAt rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .update({
        createdAt: pastDate(500),
        updatedAt: pastDate(500),
      })
  );

  // Cross-user read/list/write/delete rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .delete()
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_future")
      .set({
        userId: ALICE_UID,
        name: "Future",
        kind: "bank",
        opening: 0,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_cash")
      .delete()
  );
});

test("Entries enforce relational account existence, types, and user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Seed two accounts for Alice
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_wallet")
      .set({
        userId: ALICE_UID,
        name: "Wallet",
        kind: "cash",
        opening: 500,
        createdAt: ts,
        updatedAt: ts,
      });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_bank")
      .set({
        userId: ALICE_UID,
        name: "HBL",
        kind: "bank",
        opening: 5000,
        createdAt: ts,
        updatedAt: ts,
      });
  });

  // Valid expense entry (omits null optional keys)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_exp")
      .set({
        userId: ALICE_UID,
        type: "expense",
        amount: 45.25,
        accountId: "acc_wallet",
        category: "Food",
        date: "2026-12-21",
        note: "Groceries",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid transfer entry
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_trf")
      .set({
        userId: ALICE_UID,
        type: "transfer",
        amount: 200,
        accountId: "acc_bank",
        toAccountId: "acc_wallet",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Transfer to same account fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_bad_trf")
      .set({
        userId: ALICE_UID,
        type: "transfer",
        amount: 100,
        accountId: "acc_wallet",
        toAccountId: "acc_wallet",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid udhaar entry
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_lent")
      .set({
        userId: ALICE_UID,
        type: "lent",
        amount: 300,
        accountId: "acc_wallet",
        person: "Ahmed",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Udhaar without person fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_lent_no_person")
      .set({
        userId: ALICE_UID,
        type: "lent",
        amount: 300,
        accountId: "acc_wallet",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Non-existent account reference fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_orphan")
      .set({
        userId: ALICE_UID,
        type: "expense",
        amount: 20,
        accountId: "missing_acc",
        category: "Food",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user access fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );

  // Zero or negative amount fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_zero")
      .set({
        userId: ALICE_UID,
        type: "expense",
        amount: 0,
        accountId: "acc_wallet",
        category: "Food",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Owner list and delete succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_exp")
      .delete()
  );
});

test("User settings enforce currency allowlist and single preferences doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .set({
        userId: ALICE_UID,
        currency: "INR",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .update({
        currency: "SAR",
        primaryAccountId: "default_cash",
        updatedAt: pastDate(1000),
      })
  );

  // Invalid primaryAccountId rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .update({
        primaryAccountId: "bad id with spaces!",
        updatedAt: pastDate(500),
      })
  );

  // Invalid currency rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .update({
        currency: "BTC",
        updatedAt: pastDate(500),
      })
  );

  // Cross-user read rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );

  // List query on settings rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").get()
  );
});

test("Udhaar contacts enforce ownership, phone bounds, and support personPhone on entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_wallet")
      .set({
        userId: ALICE_UID,
        name: "Wallet",
        kind: "cash",
        opening: 1000,
        createdAt: ts,
        updatedAt: ts,
      });
  });

  // Valid contact create with phone, address, and role
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_1")
      .set({
        userId: ALICE_UID,
        name: "Rahul Sharma",
        nameKey: "rahul sharma",
        phone: "+91 9876543210",
        address: "Main Market Road",
        role: "supplier",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid contact update preserving createdAt
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_1")
      .update({
        phone: "+91 9999988888",
        address: "Station Road",
        role: "customer",
        updatedAt: pastDate(1000),
      })
  );

  // Invalid role rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_bad_role")
      .set({
        userId: ALICE_UID,
        name: "Invalid Role",
        nameKey: "invalid role",
        role: "manager",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Phone exceeding max length fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_bad")
      .set({
        userId: ALICE_UID,
        name: "Too Long",
        nameKey: "too long",
        phone: "123456789012345678901234567890",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user access fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );

  // Valid udhaar entry with personPhone
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("entries")
      .doc("ent_udhaar_phone")
      .set({
        userId: ALICE_UID,
        type: "lent",
        amount: 500,
        accountId: "acc_wallet",
        person: "Rahul Sharma",
        personPhone: "+91 9999988888",
        date: "2026-12-21",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Owner list & delete succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_1")
      .delete()
  );
});

test("Bank accounts support optional UPI and payment details with bounds checking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_upi_bank")
      .set({
        userId: ALICE_UID,
        name: "HDFC Bank",
        kind: "bank",
        opening: 25000,
        upiId: "rahul.sharma@okhdfcbank",
        accountHolder: "Rahul Sharma",
        accountNumber: "50100123456789",
        ifscCode: "HDFC0001234",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_upi_bank")
      .update({
        upiId: "rahul@ybl",
        ifscCode: "HDFC0009999",
        updatedAt: pastDate(1000),
      })
  );

  // Overlong IFSC rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_bad_ifsc")
      .set({
        userId: ALICE_UID,
        name: "Bad Bank",
        kind: "bank",
        opening: 0,
        ifscCode: "1234567890123456789012345",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user read of bank payment details rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("acc_upi_bank")
      .get()
  );
});

test("Udhaar contacts support optional payment collection reminders with format validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_rem")
      .set({
        userId: ALICE_UID,
        name: "Imran Khan",
        nameKey: "imran khan",
        phone: "+966 501234567",
        reminderDate: "2026-12-28",
        reminderTime: "10:30",
        reminderNote: "Collect shop balance",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_rem")
      .update({
        reminderDate: "2026-12-30",
        reminderTime: "18:00",
        updatedAt: pastDate(1000),
      })
  );

  // Invalid date format rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_bad_date")
      .set({
        userId: ALICE_UID,
        name: "Bad Date",
        nameKey: "bad date",
        reminderDate: "28-12-2026",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Invalid time format rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_bad_time")
      .set({
        userId: ALICE_UID,
        name: "Bad Time",
        nameKey: "bad time",
        reminderDate: "2026-12-28",
        reminderTime: "9:30",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user read rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("cnt_rem")
      .get()
  );
});

test("Rough notes enforce owner isolation, required body, and length bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .set({
        userId: ALICE_UID,
        title: "Shop Tally",
        body: "250 + 180 + 90 = 520",
        pinned: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .update({
        body: "250 + 180 + 90 + 80 = 600",
        pinned: false,
        updatedAt: pastDate(1000),
      })
  );

  // Empty body rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_empty")
      .set({
        userId: ALICE_UID,
        body: "",
        pinned: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Oversized body rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_big")
      .set({
        userId: ALICE_UID,
        body: "x".repeat(2005),
        pinned: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user read & delete rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").delete()
  );

  // Owner list & delete succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").delete()
  );
});


