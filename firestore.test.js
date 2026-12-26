const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";
const CHARLIE_UID = "charlie_user_789";
const TRIP_ID = "trip_paris_2027";
const INVITE_CODE = "PR72K9";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

async function seedAliceTrip(withInvite = false) {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const tripData = {
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      title: "パリ 5泊7日",
      destination: "フランス・パリ",
      startDate: "2027-05-10",
      endDate: "2027-05-16",
      themeColor: "TEAL",
      timeZoneId: "Europe/Paris",
      currencyCode: "EUR",
      exchangeRateToJpy: 165.0,
      budgetJpy: 250000,
      notes: "JAL便で移動",
      createdAt: created,
      updatedAt: created,
    };
    if (withInvite) {
      tripData.inviteCode = INVITE_CODE;
    }
    await ctx.firestore().collection("trips").doc(TRIP_ID).set(tripData);
    if (withInvite) {
      await ctx.firestore().collection("tripInvites").doc(INVITE_CODE).set({
        tripId: TRIP_ID,
        ownerUid: ALICE_UID,
        tripTitle: "パリ 5泊7日",
        destination: "フランス・パリ",
        createdAt: created,
      });
    }
  });
  return created;
}

test("Unauthenticated user: denied all reads and writes", async () => {
  await seedAliceTrip(true);
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("trips").doc(TRIP_ID).get());
  await assertFails(unauthDb.collection("tripInvites").doc(INVITE_CODE).get());
  await assertFails(
    unauthDb.collection("trips").doc(TRIP_ID).collection("expenses").get()
  );
});

test("Cross-user isolation: non-member cannot read, list, edit, or delete Alice's trip or subcollections", async () => {
  await seedAliceTrip(false);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(1000);

  // Unscoped list denied
  await assertFails(bobDb.collection("trips").get());
  // Scoped list for Bob succeeds (returns empty)
  await assertSucceeds(
    bobDb.collection("trips").where("memberUids", "array-contains", BOB_UID).get()
  );
  // Direct get denied
  await assertFails(bobDb.collection("trips").doc(TRIP_ID).get());
  // Unauthorized join without inviteCode denied
  await assertFails(
    bobDb.collection("trips").doc(TRIP_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: now,
    })
  );
  // Subcollection write denied
  await assertFails(
    bobDb
      .collection("trips")
      .doc(TRIP_ID)
      .collection("expenses")
      .doc("exp_1")
      .set({
        tripId: TRIP_ID,
        title: "Unauthorized",
        category: "FOOD",
        amount: 20,
        currencyCode: "EUR",
        amountJpy: 3300,
        date: "2027-05-11",
        createdAt: now,
        updatedAt: now,
      })
  );
  // Invite list enumeration denied
  await assertFails(bobDb.collection("tripInvites").get());
});

test("Real-time companion sharing: invite lookup, join, collaborative edit, and leave", async () => {
  await seedAliceTrip(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(1000);

  // Bob looks up invite code by point-get
  await assertSucceeds(
    bobDb.collection("tripInvites").doc(INVITE_CODE).get()
  );

  // Bob joins trip using active invite code
  await assertSucceeds(
    bobDb.collection("trips").doc(TRIP_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      updatedAt: now,
    })
  );

  // Now Bob can read trip and add packing item with assignee
  await assertSucceeds(bobDb.collection("trips").doc(TRIP_ID).get());
  await assertSucceeds(
    bobDb
      .collection("trips")
      .doc(TRIP_ID)
      .collection("packingItems")
      .doc("item_adapter")
      .set({
        tripId: TRIP_ID,
        name: "変換プラグ Cタイプ",
        category: "GADGETS",
        quantity: 2,
        packed: false,
        essential: true,
        assigneeName: "Bob",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob cannot delete Alice's trip (owner only)
  await assertFails(bobDb.collection("trips").doc(TRIP_ID).delete());

  // Charlie still cannot read the trip
  await assertFails(charlieDb.collection("trips").doc(TRIP_ID).get());

  // Bob can leave the trip cleanly
  await assertSucceeds(
    bobDb.collection("trips").doc(TRIP_ID).update({
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Alice" },
      updatedAt: pastDate(500),
    })
  );

  // Alice (owner) can delete trip
  await assertSucceeds(aliceDb.collection("trips").doc(TRIP_ID).delete());
});

test("Budget & Currency Expenses CRUD and validation bounds", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expCol = aliceDb
    .collection("trips")
    .doc(TRIP_ID)
    .collection("expenses");
  const now = pastDate(2000);

  // Valid expense
  await assertSucceeds(
    expCol.doc("exp_dinner").set({
      tripId: TRIP_ID,
      title: "ビストロ夕食",
      category: "FOOD",
      amount: 85.5,
      currencyCode: "EUR",
      amountJpy: 14108,
      paidBy: "Alice",
      splitCount: 2,
      date: "2027-05-11",
      memo: "チップ込み",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid list & update
  await assertSucceeds(expCol.get());
  await assertSucceeds(
    expCol.doc("exp_dinner").update({
      amount: 90.0,
      amountJpy: 14850,
      updatedAt: pastDate(500),
    })
  );

  // Reject negative/zero amount
  await assertFails(
    expCol.doc("exp_bad").set({
      tripId: TRIP_ID,
      title: "Zero",
      category: "FOOD",
      amount: 0,
      currencyCode: "EUR",
      amountJpy: 0,
      date: "2027-05-11",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid currency code
  await assertFails(
    expCol.doc("exp_bad_cur").set({
      tripId: TRIP_ID,
      title: "Bad Currency",
      category: "FOOD",
      amount: 10,
      currencyCode: "euro",
      amountJpy: 1650,
      date: "2027-05-11",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Bookings & Tickets CRUD and validation", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("trips").doc(TRIP_ID).collection("bookings");
  const now = pastDate(2000);

  await assertSucceeds(
    col.doc("bk_flight").set({
      tripId: TRIP_ID,
      type: "FLIGHT",
      title: "JL045 羽田 → パリCDG",
      provider: "JAL",
      confirmationCode: "AB12CD",
      date: "2027-05-10",
      time: "10:40",
      location: "羽田空港 第3ターミナル",
      seatOrRoom: "24A 窓側",
      memo: "2時間前に到着",
      localImagePath: "booking_bk_flight.jpg",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.get());
  await assertSucceeds(
    col.doc("bk_flight").update({
      seatOrRoom: "22A",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid booking type
  await assertFails(
    col.doc("bk_bad").set({
      tripId: TRIP_ID,
      type: "SPACESHIP",
      title: "Invalid",
      date: "2027-05-10",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Local Guide Items CRUD and validation", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("trips").doc(TRIP_ID).collection("guideItems");
  const now = pastDate(2000);

  await assertSucceeds(
    col.doc("guide_emergency").set({
      tripId: TRIP_ID,
      kind: "EMERGENCY",
      title: "フランス 緊急通報（警察・救急）",
      content: "EU共通緊急番号 112（英語対応あり）、警察 17、救急 15",
      phoneNumber: "112",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    col.doc("guide_phrase").set({
      tripId: TRIP_ID,
      kind: "PHRASE",
      title: "お会計をお願いします",
      content: "L'addition, s'il vous plaît.",
      pronunciation: "ラディシオン、シル ヴ プレ",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("guide_phrase").delete());

  // Reject invalid guide kind
  await assertFails(
    col.doc("guide_bad").set({
      tripId: TRIP_ID,
      kind: "UNKNOWN",
      title: "Bad",
      content: "Bad",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("California 3-Park Plans CRUD, validation, and cross-user isolation", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const col = aliceDb.collection("trips").doc(TRIP_ID).collection("parkPlans");
  const now = pastDate(2000);

  await assertSucceeds(
    col.doc("dlr_rise").set({
      tripId: TRIP_ID,
      parkId: "DLR",
      spotId: "dlr_rise",
      status: "MUST",
      memo: "朝イチに並ぶ",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.get());
  await assertSucceeds(
    col.doc("dlr_rise").update({
      status: "DONE",
      updatedAt: pastDate(500),
    })
  );

  // Non-member denied read/write
  await assertFails(
    bobDb.collection("trips").doc(TRIP_ID).collection("parkPlans").get()
  );

  // Invalid parkId rejected
  await assertFails(
    col.doc("bad_spot").set({
      tripId: TRIP_ID,
      parkId: "TOKYO",
      spotId: "bad_spot",
      status: "WANT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.doc("dlr_rise").delete());
});

test("Travel Journal Entries CRUD, validation bounds, and cross-user isolation", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const col = aliceDb.collection("trips").doc(TRIP_ID).collection("journalEntries");
  const now = pastDate(2000);

  await assertSucceeds(
    col.doc("log_1").set({
      tripId: TRIP_ID,
      date: "2027-05-11",
      title: "ライズ・オブ・ザ・レジスタンス最高！",
      location: "カリフォルニア・ディズニーランド",
      rating: 5,
      mood: "AMAZING",
      content: "朝イチに並んだら35分で乗れた。演出が圧巻！",
      localImagePath: "bk_sample123.jpg",
      authorName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.get());
  await assertSucceeds(
    col.doc("log_1").update({
      rating: 4,
      mood: "FUN",
      content: "夜のライトアップも最高だった",
      updatedAt: pastDate(500),
    })
  );

  // Non-member denied read/write
  await assertFails(
    bobDb.collection("trips").doc(TRIP_ID).collection("journalEntries").get()
  );

  // Rating out of bounds (6) rejected
  await assertFails(
    col.doc("log_bad_rating").set({
      tripId: TRIP_ID,
      date: "2027-05-11",
      title: "Bad rating",
      rating: 6,
      mood: "AMAZING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid mood rejected
  await assertFails(
    col.doc("log_bad_mood").set({
      tripId: TRIP_ID,
      date: "2027-05-11",
      title: "Bad mood",
      rating: 5,
      mood: "SLEEPY",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(col.doc("log_1").delete());
});

test("PackingItem dual checkboxes (prepared + packed) validation and updates", async () => {
  await seedAliceTrip(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("trips").doc(TRIP_ID).collection("packingItems");
  const now = pastDate(2000);

  await assertSucceeds(
    col.doc("item_passport").set({
      tripId: TRIP_ID,
      name: "パスポート",
      category: "ESSENTIALS",
      quantity: 1,
      prepared: true,
      packed: false,
      essential: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Toggle prepared and packed independently
  await assertSucceeds(
    col.doc("item_passport").update({
      prepared: true,
      packed: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject non-boolean prepared value
  await assertFails(
    col.doc("item_passport").update({
      prepared: "yes",
      updatedAt: pastDate(300),
    })
  );
});

test("Member Presence: self-write only, member read, non-member denied", async () => {
  await seedAliceTrip(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(2000);

  // Bob joins Alice's trip
  await assertSucceeds(
    bobDb.collection("trips").doc(TRIP_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      updatedAt: now,
    })
  );

  const alicePresenceRef = aliceDb.collection("trips").doc(TRIP_ID).collection("memberPresence").doc(ALICE_UID);
  const bobPresenceRef = bobDb.collection("trips").doc(TRIP_ID).collection("memberPresence").doc(BOB_UID);

  // Alice writes her own Android presence
  await assertSucceeds(
    alicePresenceRef.set({
      tripId: TRIP_ID,
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      platform: "ANDROID",
      online: true,
      lastSeenAt: now,
    })
  );

  // Bob writes his own iPhone Web presence
  await assertSucceeds(
    bobPresenceRef.set({
      tripId: TRIP_ID,
      uid: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      platform: "WEB_IOS",
      online: true,
      lastSeenAt: now,
    })
  );

  // Members can list all presence documents
  await assertSucceeds(
    aliceDb.collection("trips").doc(TRIP_ID).collection("memberPresence").get()
  );

  // Bob cannot overwrite Alice's presence
  await assertFails(
    bobDb.collection("trips").doc(TRIP_ID).collection("memberPresence").doc(ALICE_UID).set({
      tripId: TRIP_ID,
      uid: ALICE_UID,
      displayName: "Hacked",
      platform: "WEB",
      online: false,
      lastSeenAt: pastDate(500),
    })
  );

  // Non-member Charlie cannot read or write presence
  await assertFails(
    charlieDb.collection("trips").doc(TRIP_ID).collection("memberPresence").get()
  );
  await assertFails(
    charlieDb.collection("trips").doc(TRIP_ID).collection("memberPresence").doc(CHARLIE_UID).set({
      tripId: TRIP_ID,
      uid: CHARLIE_UID,
      displayName: "Charlie",
      platform: "ANDROID",
      online: true,
      lastSeenAt: pastDate(500),
    })
  );

  // Alice can update her own heartbeat
  await assertSucceeds(
    alicePresenceRef.set({
      tripId: TRIP_ID,
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      platform: "ANDROID",
      online: false,
      lastSeenAt: pastDate(300),
    })
  );
});



