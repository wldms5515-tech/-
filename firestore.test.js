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
const ALICE_CODE = "SP1A2B3C";
const BOB_CODE = "SP9Z8Y7X";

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

function validUserPayload(uid, code, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "민수 투자자",
    shareCode: code,
    portfolioPublic: true,
    watchlist: ["NVDA", "AAPL", "TSLA"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSharedPayload(ownerId, code, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    shareCode: code,
    displayName: "민수 투자자",
    portfolioPublic: true,
    holdingSymbols: ["NVDA", "AAPL"],
    holdingNames: ["NVIDIA Corp.", "Apple Inc."],
    holdingShares: [10, 5.5],
    holdingAvgCosts: [118.5, 210.0],
    lastTotalValue: 2500.0,
    lastTotalCost: 2340.0,
    lastReturnPercent: 6.84,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, ALICE_CODE))
  );
  await assertFails(unauthDb.collection("sharedPortfolios").doc(ALICE_CODE).get());
  await assertFails(unauthDb.collection("sharedPortfolios").get());
  await assertFails(unauthDb.collection("announcements").where("published", "==", true).get());
  await assertFails(unauthDb.collection("admins").doc(ALICE_UID).get());
});

test("User profile: owner create/read/update succeed; shadow/cross-user/future-timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, ALICE_CODE))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      watchlist: ["NVDA", "AAPL", "TSLA", "MSFT"],
      portfolioPublic: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable shareCode or createdAt update denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      shareCode: "SPAAAAAA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & listing denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Holdings subcollection: owner CRUD succeeds, cross-user & invalid numbers fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Empty subcollection list succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("holdings").get());

  // Create valid holding (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("NVDA").set({
      symbol: "NVDA",
      companyName: "NVIDIA Corp.",
      shares: 12.5,
      avgCost: 115.2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("NVDA").update({
      shares: 15,
      avgCost: 118.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid negative shares fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("AAPL").set({
      symbol: "AAPL",
      companyName: "Apple Inc.",
      shares: -5,
      avgCost: 200,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Extra 'id' field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("TSLA").set({
      id: "TSLA",
      symbol: "TSLA",
      companyName: "Tesla Inc.",
      shares: 2,
      avgCost: 240,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("holdings").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("holdings").doc("NVDA").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("holdings").doc("NVDA").delete()
  );

  // Create valid Korean stock holding with high KRW avgCost (e.g., 삼성바이오로직스 1,150,000원)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("207940_KS").set({
      symbol: "207940.KS",
      companyName: "삼성바이오로직스",
      shares: 3,
      avgCost: 1150000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("NVDA").delete()
  );
});

test("SharedPortfolio & FriendLinks: invite-code get allowed when public, private blocked, list blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice publishes her shared portfolio
  await assertSucceeds(
    aliceDb.collection("sharedPortfolios").doc(ALICE_CODE).set(validSharedPayload(ALICE_UID, ALICE_CODE))
  );

  // Bob can get Alice's public portfolio by shareCode, but CANNOT list all sharedPortfolios
  await assertSucceeds(bobDb.collection("sharedPortfolios").doc(ALICE_CODE).get());
  await assertFails(bobDb.collection("sharedPortfolios").get());

  // Bob cannot modify Alice's shared portfolio
  await assertFails(
    bobDb.collection("sharedPortfolios").doc(ALICE_CODE).update({
      displayName: "Hacked",
      updatedAt: now,
    })
  );

  // Bob creates a friendLink referencing existing Alice shareCode
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("friendLinks").doc(ALICE_CODE).set({
      shareCode: ALICE_CODE,
      friendOwnerId: ALICE_UID,
      nickname: "민수 투자자",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot create an orphaned friendLink to a non-existent shareCode
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("friendLinks").doc("NOPE99").set({
      shareCode: "NOPE99",
      friendOwnerId: ALICE_UID,
      nickname: "Ghost",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice switches her portfolio to private -> Bob can no longer read it, but Alice still can
  await assertSucceeds(
    aliceDb.collection("sharedPortfolios").doc(ALICE_CODE).update({
      portfolioPublic: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("sharedPortfolios").doc(ALICE_CODE).get());
  await assertSucceeds(aliceDb.collection("sharedPortfolios").doc(ALICE_CODE).get());
});

test("Announcements & Admin RBAC: verified admin writes, email spoofing & non-admin writes denied, published query enforced", async () => {
  const adminUid = "admin_uid_001";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "wldms5515@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid_003", {
    email: "wldms5515@gmail.com",
    email_verified: false,
  }).firestore();
  const regularUserDb = testEnv.authenticatedContext(BOB_UID, {
    email: "friend@example.com",
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);
  const validNotice = {
    title: "국내·미국 실시간 시세 통합 안내",
    content: "이제 코스피·코스닥 종목과 미국 프리·정규·애프터마켓을 함께 보실 수 있습니다.",
    category: "NOTICE",
    pinned: true,
    published: true,
    authorId: adminUid,
    authorName: "운영자",
    createdAt: now,
    updatedAt: now,
  };

  // Self-promotion into /admins is strictly denied
  await assertFails(regularUserDb.collection("admins").doc(BOB_UID).set({ role: "admin" }));

  // Unverified admin email spoof attack MUST fail
  await assertFails(
    spoofedAdminDb.collection("announcements").doc("notice_spoof").set({
      ...validNotice,
      authorId: "spoof_uid_003",
    })
  );

  // Regular user cannot create announcements
  await assertFails(
    regularUserDb.collection("announcements").doc("notice_user").set({
      ...validNotice,
      authorId: BOB_UID,
    })
  );

  // Verified admin creates a published announcement
  await assertSucceeds(
    adminDb.collection("announcements").doc("notice_001").set(validNotice)
  );

  // Invalid category or shadow field rejected even for admin
  await assertFails(
    adminDb.collection("announcements").doc("notice_bad_cat").set({
      ...validNotice,
      category: "INVALID_CAT",
    })
  );
  await assertFails(
    adminDb.collection("announcements").doc("notice_ghost").set({
      ...validNotice,
      isSuperAdmin: true,
    })
  );

  // Regular signed-in user CAN list published announcements, CANNOT do unfiltered list
  await assertSucceeds(
    regularUserDb.collection("announcements").where("published", "==", true).get()
  );
  await assertFails(regularUserDb.collection("announcements").get());

  // Regular user CANNOT update or delete announcements
  await assertFails(
    regularUserDb.collection("announcements").doc("notice_001").update({
      title: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    regularUserDb.collection("announcements").doc("notice_001").delete()
  );

  // Verified admin CAN update allowed fields (e.g., pin/edit) and delete
  await assertSucceeds(
    adminDb.collection("announcements").doc("notice_001").update({
      title: "국내·미국 실시간 시세 통합 업데이트",
      pinned: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("announcements").doc("notice_001").delete()
  );
});
