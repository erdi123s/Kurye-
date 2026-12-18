const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "courier_alice_01";
const BOB_UID = "courier_bob_02";
const ADMIN_UID = "owner_admin_01";
const ADMIN_EMAIL = "erdi123s@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validIncomePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "INCOME",
    category: "PACKAGE_FEE",
    amount: 1450.5,
    entryDateEpochMs: Date.now() - 3600000,
    platform: "Trendyol Go",
    packageCount: 32,
    odometerKm: 0,
    fuelLiters: 0,
    maintenancePart: "",
    nextServiceKm: 0,
    note: "Akşam vardiyası paket kazancı",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validFuelPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "EXPENSE",
    category: "FUEL",
    amount: 420.0,
    entryDateEpochMs: Date.now() - 1800000,
    platform: "Opet",
    packageCount: 0,
    odometerKm: 24350,
    fuelLiters: 9.5,
    maintenancePart: "",
    nextServiceKm: 0,
    note: "Tam depo benzin",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLeaderboardPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Ali K.",
    totalIncome: 12450.5,
    weeklyIncome: 3200.0,
    monthlyIncome: 8900.0,
    totalExpense: 2150.0,
    netProfit: 10300.5,
    totalPackages: 248,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDailyStatPayload(uid, dayKey = "2026-12-17", overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    dayKey,
    dayEpochMs: 1797465600000,
    income: 1650.0,
    packageCount: 34,
    entryCount: 2,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDirectoryPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Ali K.",
    email: "alice@example.com",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBanPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Ali K.",
    reason: "Sahte kazanç girişi",
    bannedByEmail: ADMIN_EMAIL,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write ledger entries", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ledger_entries").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledger_entries")
      .doc("entry_1")
      .set(validIncomePayload(ALICE_UID))
  );
});

test("Owner can create, list, partially update, and delete valid income & fuel entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries");

  await assertSucceeds(col.doc("inc_1").set(validIncomePayload(ALICE_UID)));
  await assertSucceeds(col.doc("fuel_1").set(validFuelPayload(ALICE_UID)));

  // Matches Kotlin Repository query: collection("users").document(uid).collection("ledger_entries").orderBy("entryDateEpochMs", DESC)
  await assertSucceeds(col.orderBy("entryDateEpochMs", "desc").get());

  // Partial update mirroring Kotlin updateEntry()
  await assertSucceeds(
    col.doc("fuel_1").update({
      amount: 450.0,
      odometerKm: 24360,
      fuelLiters: 10.2,
      note: "Güncellenen yakıt fişi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(col.doc("inc_1").delete());
});

test("Cross-user read, write, update, and delete are strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("ledger_entries")
      .doc("bob_entry_1")
      .set(validFuelPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("ledger_entries");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_entry_1").get());
  await assertFails(
    bobCol.doc("bob_entry_2").set(validIncomePayload(BOB_UID))
  );
  await assertFails(
    bobCol.doc("bob_entry_1").update({ amount: 999, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(bobCol.doc("bob_entry_1").delete());
});

test("Rejects invalid payloads, mismatched type/category, ghost fields, future timestamps, and immutable createdAt edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries");

  // @DocumentId `id` field must be rejected
  await assertFails(
    col.doc("bad_id_field").set(validIncomePayload(ALICE_UID, { id: "bad_id_field" }))
  );

  // Ghost field must be rejected
  await assertFails(
    col.doc("bad_ghost").set(validIncomePayload(ALICE_UID, { isVerified: true }))
  );

  // Mismatched type & category (INCOME + FUEL)
  await assertFails(
    col.doc("bad_cat").set(validIncomePayload(ALICE_UID, { type: "INCOME", category: "FUEL" }))
  );

  // Non-positive amount
  await assertFails(
    col.doc("bad_amount").set(validIncomePayload(ALICE_UID, { amount: 0 }))
  );

  // Future timestamp
  await assertFails(
    col.doc("bad_time").set(
      validIncomePayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Immutable createdAt mutation on update must be rejected
  await assertSucceeds(col.doc("valid_1").set(validFuelPayload(ALICE_UID)));
  await assertFails(
    col.doc("valid_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- LEADERBOARD TESTS ---

test("Unauthenticated user cannot read or write leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("leaderboard")
      .where("totalIncome", ">=", 0)
      .orderBy("totalIncome", "desc")
      .limit(100)
      .get()
  );
  await assertFails(
    unauthDb.collection("leaderboard").doc(ALICE_UID).get()
  );
  await assertFails(
    unauthDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID))
  );
});

test("Signed-in users can read ranked leaderboard with aligned query and manage only their own entry", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("leaderboard")
      .doc(BOB_UID)
      .set(validLeaderboardPayload(BOB_UID, { displayName: "Mehmet Y.", totalIncome: 18500 }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const lbCol = aliceDb.collection("leaderboard");

  // Owner create (no @DocumentId `id` field)
  await assertSucceeds(lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID)));

  // Matches Kotlin LeaderboardRepository query: whereGreaterThanOrEqualTo("totalIncome", 0.0).orderBy("totalIncome", DESC).limit(100)
  await assertSucceeds(
    lbCol.where("totalIncome", ">=", 0).orderBy("totalIncome", "desc").limit(100).get()
  );

  // Unfiltered list query without totalIncome constraint must be rejected
  await assertFails(lbCol.get());

  // Owner get & partial update
  await assertSucceeds(lbCol.doc(BOB_UID).get());
  await assertSucceeds(
    lbCol.doc(ALICE_UID).update({
      displayName: "Ali Kaptan",
      totalIncome: 15200.0,
      weeklyIncome: 4100.0,
      monthlyIncome: 11200.0,
      totalExpense: 2300.0,
      netProfit: 12900.0,
      totalPackages: 295,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user write/update/delete denied
  await assertFails(
    lbCol.doc(BOB_UID).set(validLeaderboardPayload(BOB_UID))
  );
  await assertFails(
    lbCol.doc(BOB_UID).update({
      totalIncome: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(lbCol.doc(BOB_UID).delete());

  // Owner delete succeeds
  await assertSucceeds(lbCol.doc(ALICE_UID).delete());
});

test("Leaderboard rejects invalid payloads, ghost fields, PII, spoofing, and immutable createdAt edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const lbCol = aliceDb.collection("leaderboard");

  // Spoofed userId inside own doc
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(BOB_UID))
  );

  // @DocumentId `id` or ghost PII `email` field rejected
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, { id: ALICE_UID }))
  );
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, { email: "alice@example.com" }))
  );

  // Empty or oversized displayName rejected
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, { displayName: "" }))
  );
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, { displayName: "A".repeat(41) }))
  );

  // Negative totalIncome rejected
  await assertFails(
    lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID, { totalIncome: -50 }))
  );

  // Future timestamp rejected
  await assertFails(
    lbCol.doc(ALICE_UID).set(
      validLeaderboardPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Immutable createdAt mutation on update rejected
  await assertSucceeds(lbCol.doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID)));
  await assertFails(
    lbCol.doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- COURIER PROFILE DAILY STATS TESTS ---

test("Unauthenticated user cannot read or write leaderboard daily_stats", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDaily = unauthDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats");
  await assertFails(
    aliceDaily.where("dayEpochMs", ">", 0).orderBy("dayEpochMs", "desc").limit(120).get()
  );
  await assertFails(aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID)));
});

test("Signed-in couriers can view each other's daily_stats via aligned query while writes remain owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceDaily = aliceDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats");
  await assertSucceeds(aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID)));

  // Matches Kotlin LeaderboardRepository.observeCourierDailyStats()
  const bobViewingAlice = bobDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats");
  await assertSucceeds(
    bobViewingAlice.where("dayEpochMs", ">", 0).orderBy("dayEpochMs", "desc").limit(120).get()
  );
  await assertSucceeds(bobViewingAlice.doc("2026-12-17").get());

  // Unfiltered list query without dayEpochMs constraint must be rejected
  await assertFails(bobViewingAlice.get());

  // Bob cannot create, update, or delete Alice's daily_stats
  await assertFails(
    bobViewingAlice.doc("2026-12-18").set(validDailyStatPayload(ALICE_UID, "2026-12-18"))
  );
  await assertFails(
    bobViewingAlice.doc("2026-12-17").update({
      income: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobViewingAlice.doc("2026-12-17").delete());

  // Owner partial update and delete succeed
  await assertSucceeds(
    aliceDaily.doc("2026-12-17").update({
      dayEpochMs: 1797465600000,
      income: 1850.5,
      packageCount: 38,
      entryCount: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDaily.doc("2026-12-17").delete());
});

test("daily_stats rejects mismatched dayKey, ghost fields, negative income, and immutable createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceDaily = aliceDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats");

  await assertFails(
    aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID, "2026-12-18"))
  );
  await assertFails(
    aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID, "2026-12-17", { id: "2026-12-17" }))
  );
  await assertFails(
    aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID, "2026-12-17", { income: -10 }))
  );

  await assertSucceeds(
    aliceDaily.doc("2026-12-17").set(validDailyStatPayload(ALICE_UID, "2026-12-17"))
  );
  await assertFails(
    aliceDaily.doc("2026-12-17").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- ADMIN MODERATION, USER DIRECTORY & BAN ENFORCEMENT TESTS ---

test("Only verified admin email can manage banned_users and list user_directory (email spoofing rejected)", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Alice registers her own directory entry
  await assertSucceeds(
    aliceDb.collection("user_directory").doc(ALICE_UID).set(validDirectoryPayload(ALICE_UID))
  );

  // Regular user & spoofed unverified admin CANNOT list directory or read Alice's PII
  await assertFails(aliceDb.collection("user_directory").get());
  await assertFails(spoofedAdminDb.collection("user_directory").get());
  await assertFails(spoofedAdminDb.collection("user_directory").doc(ALICE_UID).get());

  // Regular user & spoofed unverified admin CANNOT create/update/delete banned_users
  await assertFails(
    aliceDb.collection("banned_users").doc(BOB_UID).set(validBanPayload(BOB_UID))
  );
  await assertFails(
    spoofedAdminDb.collection("banned_users").doc(ALICE_UID).set(validBanPayload(ALICE_UID))
  );

  // Verified admin CAN list user_directory, ban Alice, list banned_users, and delete her records
  await assertSucceeds(adminDb.collection("user_directory").get());
  await assertSucceeds(
    adminDb.collection("banned_users").doc(ALICE_UID).set(validBanPayload(ALICE_UID))
  );
  await assertSucceeds(adminDb.collection("banned_users").get());

  // Alice can read her OWN ban status (to show banned screen), but CANNOT unban herself or list all bans
  await assertSucceeds(aliceDb.collection("banned_users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("banned_users").get());
  await assertFails(aliceDb.collection("banned_users").doc(ALICE_UID).delete());

  // Bob cannot read Alice's ban status
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("banned_users").doc(ALICE_UID).get());

  // Verified admin can unban Alice
  await assertSucceeds(adminDb.collection("banned_users").doc(ALICE_UID).delete());
});

test("Banned user is blocked from writing ledger entries, leaderboard, and daily_stats; admin can delete their data", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Seed Alice's active records before ban
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries").doc("inc_1").set(validIncomePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats").doc("2026-12-17").set(validDailyStatPayload(ALICE_UID))
  );

  // Admin bans Alice
  await assertSucceeds(
    adminDb.collection("banned_users").doc(ALICE_UID).set(validBanPayload(ALICE_UID))
  );

  // Banned Alice cannot create or update any ledger, leaderboard, daily_stats, or directory docs
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries").doc("inc_2").set(validIncomePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries").doc("inc_1").update({
      amount: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      totalIncome: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats").doc("2026-12-17").update({
      income: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can delete Alice's leaderboard, daily_stats, and ledger entries
  await assertSucceeds(
    adminDb.collection("leaderboard").doc(ALICE_UID).collection("daily_stats").doc("2026-12-17").delete()
  );
  await assertSucceeds(adminDb.collection("leaderboard").doc(ALICE_UID).delete());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("ledger_entries").doc("inc_1").delete()
  );

  // Once unbanned by admin, Alice can write again
  await assertSucceeds(adminDb.collection("banned_users").doc(ALICE_UID).delete());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger_entries").doc("inc_3").set(validIncomePayload(ALICE_UID))
  );
});
