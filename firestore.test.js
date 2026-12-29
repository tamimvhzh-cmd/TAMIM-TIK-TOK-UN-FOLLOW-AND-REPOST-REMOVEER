const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "tamimvhzh@gmail.com";
const ADMIN_UID = "admin_001";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validConfig(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    normalDailyLimit: 50,
    ramadanDailyLimit: 20,
    ramadanModeEnabled: false,
    repostDailyLimit: 30,
    maxPerHour: 12,
    actionDelaySeconds: 10,
    queueEnabled: true,
    announcementBn: "নিরাপদ লিমিট মেনে আনফলো করুন",
    announcementEn: "Stay within safe daily unfollow limits",
    updatedBy: ADMIN_EMAIL,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validUser(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Creator Name",
    email: `${uid}@example.com`,
    role: "USER",
    tiktokHandle: "@creator",
    tiktokTotalFollowing: 120,
    todayDateKey: "2026-12-29",
    todayUnfollowedCount: 0,
    hourWindowKey: "2026-12-29-09",
    hourWindowCount: 0,
    bonusQuota: 0,
    suspended: false,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("appConfig").doc("global").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("adminAuditLogs").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("following").get());
});

test("Admin with verified email can manage appConfig/global and audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("appConfig").doc("global").set(validConfig()));
  await assertSucceeds(
    adminDb.collection("appConfig").doc("global").update({
      ramadanModeEnabled: true,
      ramadanDailyLimit: 25,
      updatedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    adminDb.collection("appConfig").doc("global").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    adminDb.collection("appConfig").doc("global").update({
      ramadanDailyLimit: 30,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid audit log create succeeds, update/delete fail
  await assertSucceeds(
    adminDb.collection("adminAuditLogs").doc("audit_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      changeSummary: "Enabled Ramadan Mode (25/day)",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("adminAuditLogs").doc("audit_1").update({
      changeSummary: "Tampered",
    })
  );
  await assertFails(adminDb.collection("adminAuditLogs").doc("audit_1").delete());
});

test("Unverified admin email spoof is strictly rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_999", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofDb.collection("appConfig").doc("global").set(validConfig()));
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("adminAuditLogs").get());
});

test("Regular user can read appConfig/global but cannot edit or list it", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("appConfig").doc("global").set(validConfig());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(aliceDb.collection("appConfig").doc("global").get());
  await assertFails(aliceDb.collection("appConfig").get());
  await assertFails(
    aliceDb.collection("appConfig").doc("global").update({
      normalDailyLimit: 500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile enforces PII isolation and blocks self-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  // Cannot self-assign ADMIN role on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, { role: "ADMIN" }))
  );

  // Cannot inject extra @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, { id: ALICE_UID }))
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID))
  );

  // Allowed partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tiktokHandle: "@alice_tok",
      tiktokTotalFollowing: 240,
      todayUnfollowedCount: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Blocked from modifying bonusQuota / suspended / role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bonusQuota: 50,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or list Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Admin can update Alice's bonusQuota and suspended flag
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      bonusQuota: 15,
      suspended: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(adminDb.collection("users").get());
});

test("Following subcollection and immutable logs enforce ownership isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Owner can list empty subcollection without existing() crash
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("following").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("logs").get());

  // Create following item
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc("item_1").set({
      userId: ALICE_UID,
      username: "@creator_one",
      displayName: "Creator One",
      category: "NON_MUTUAL",
      whitelisted: false,
      status: "QUEUED",
      source: "WEBVIEW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner partial update (whitelist toggle)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc("item_1").update({
      whitelisted: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("following").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("following").doc("item_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("following").doc("item_1").update({
      status: "UNFOLLOWED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Logs create succeeds; update/delete blocked
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      actionType: "UNFOLLOW",
      targetUsername: "@creator_one",
      resultStatus: "SUCCESS",
      modeUsed: "NORMAL",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("logs").get()
  );
});

test("Reposts subcollection and admin repostDailyLimit enforce security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin can create and update repostDailyLimit
  await assertSucceeds(adminDb.collection("appConfig").doc("global").set(validConfig({ repostDailyLimit: 40 })));
  await assertSucceeds(
    adminDb.collection("appConfig").doc("global").update({
      repostDailyLimit: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Out-of-bounds repostDailyLimit rejected
  await assertFails(
    adminDb.collection("appConfig").doc("global").update({
      repostDailyLimit: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can list empty reposts & create/update own repost item
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reposts").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reposts").doc("vid_777").set({
      userId: ALICE_UID,
      videoKey: "vid_777",
      videoUrl: "https://www.tiktok.com/@creator/video/777",
      creatorHandle: "@creator",
      caption: "Fun clip",
      whitelisted: false,
      status: "QUEUED",
      source: "WEBVIEW",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reposts").doc("vid_777").update({
      whitelisted: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_rep_1").set({
      userId: ALICE_UID,
      actionType: "REPOST_REMOVE",
      targetUsername: "@creator #777",
      resultStatus: "SUCCESS",
      modeUsed: "NORMAL",
      createdAt: now,
    })
  );

  // Bob cannot read or mutate Alice's reposts
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reposts").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reposts").doc("vid_777").update({
      status: "REMOVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
