const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_123";
const BOB_UID = "bob_customer_456";
const ADMIN_UID = "owner_admin_789";
const ADMIN_EMAIL = "jatindersingh86620@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function tsNowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function validBookingPayload(uid, bookingCode = "BAH-123456", slotKey = "2026-12-20_1000_AM") {
  const now = tsNowMinus(2000);
  return {
    bookingCode,
    userId: uid,
    userEmail: "alice@example.com",
    customerName: "Alice Customer",
    mobileNumber: "9876543210",
    serviceIds: ["svc_haircut"],
    serviceNames: ["Haircut"],
    totalPrice: 299,
    totalDurationMinutes: 30,
    appointmentDate: "2026-12-20",
    appointmentTime: "10:00 AM",
    slotKey,
    address: "42 Park Avenue, Sector 14",
    city: "Chandigarh",
    pincode: "160014",
    latitude: 30.7333,
    longitude: 76.7794,
    locationShared: true,
    mapsUrl: "https://maps.google.com/?q=30.7333,76.7794",
    distanceKm: 4.2,
    instructions: "Ring bell twice",
    status: "PENDING",
    adminNote: "",
    notificationSent: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validSlotPayload(uid, bookingId = "BAH-20261220-123456-ab12") {
  const now = tsNowMinus(2000);
  return {
    appointmentDate: "2026-12-20",
    appointmentTime: "10:00 AM",
    bookingId,
    userId: uid,
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("services").get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("booked_slots").get());
  await assertFails(unauthDb.collection("shop_config").doc("settings").get());
  await assertFails(
    unauthDb.collection("bookings").doc("BAH-test-1").set(validBookingPayload(ALICE_UID))
  );
});

test("Customer can atomically create PENDING booking + booked_slot and cannot auto-accept", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const bookingId = "BAH-20261220-123456-ab12";
  const slotKey = "2026-12-20_1000_AM";

  // Atomic batch write (mirrors Kotlin runTransaction / batch)
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("booked_slots").doc(slotKey), validSlotPayload(ALICE_UID, bookingId));
  batch.set(aliceDb.collection("bookings").doc(bookingId), validBookingPayload(ALICE_UID, "BAH-123456", slotKey));
  await assertSucceeds(batch.commit());

  // Customer cannot auto-accept on create
  const autoAcceptPayload = {
    ...validBookingPayload(ALICE_UID, "BAH-999999", "2026-12-20_1100_AM"),
    status: "ACCEPTED",
  };
  const badBatch = aliceDb.batch();
  badBatch.set(aliceDb.collection("booked_slots").doc("2026-12-20_1100_AM"), validSlotPayload(ALICE_UID, "BAH-bad-1"));
  badBatch.set(aliceDb.collection("bookings").doc("BAH-bad-1"), autoAcceptPayload);
  await assertFails(badBatch.commit());
});

test("Double booking the same slot fails for second customer", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const slotKey = "2026-12-20_1000_AM";

  const batchA = aliceDb.batch();
  batchA.set(aliceDb.collection("booked_slots").doc(slotKey), validSlotPayload(ALICE_UID, "BAH-A1"));
  batchA.set(aliceDb.collection("bookings").doc("BAH-A1"), validBookingPayload(ALICE_UID, "BAH-111111", slotKey));
  await assertSucceeds(batchA.commit());

  // Bob attempts to book the exact same slotKey
  const batchB = bobDb.batch();
  batchB.set(bobDb.collection("booked_slots").doc(slotKey), validSlotPayload(BOB_UID, "BAH-B1"));
  batchB.set(bobDb.collection("bookings").doc("BAH-B1"), validBookingPayload(BOB_UID, "BAH-222222", slotKey));
  await assertFails(batchB.commit());
});

test("PII isolation & query alignment: customer reads only own bookings; unfiltered list fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("BAH-bob-1").set(validBookingPayload(BOB_UID, "BAH-333333"));
    await ctx.firestore().collection("bookings").doc("BAH-alice-1").set(validBookingPayload(ALICE_UID, "BAH-444444", "2026-12-20_1100_AM"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("bookings").doc("BAH-bob-1").get());
  await assertFails(aliceDb.collection("bookings").get());
  await assertSucceeds(
    aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get()
  );

  // Customer cannot accept or delete their own booking
  await assertFails(
    aliceDb.collection("bookings").doc("BAH-alice-1").update({
      status: "ACCEPTED",
      updatedAt: tsNowMinus(500),
    })
  );
  await assertFails(aliceDb.collection("bookings").doc("BAH-alice-1").delete());

  // Customer CAN cancel their own PENDING booking
  await assertSucceeds(
    aliceDb.collection("bookings").doc("BAH-alice-1").update({
      status: "CANCELLED",
      updatedAt: tsNowMinus(500),
    })
  );
});

test("Email spoofing with unverified email is rejected for Admin access", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("BAH-alice-1").set(validBookingPayload(ALICE_UID));
  });

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedAdminDb.collection("bookings").get());
  await assertFails(
    spoofedAdminDb.collection("bookings").doc("BAH-alice-1").update({
      status: "ACCEPTED",
      adminNote: "Spoofed",
      notificationSent: true,
      updatedAt: tsNowMinus(500),
    })
  );
});

test("Verified Owner Admin can list all bookings, accept/reject, send notification, manage services & config, but cannot delete bookings", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("BAH-alice-1").set(validBookingPayload(ALICE_UID));
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin can list all bookings
  await assertSucceeds(adminDb.collection("bookings").get());

  // Admin can accept booking & create customer notification
  await assertSucceeds(
    adminDb.collection("bookings").doc("BAH-alice-1").update({
      status: "ACCEPTED",
      adminNote: "On my way at 10 AM",
      notificationSent: true,
      updatedAt: tsNowMinus(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      bookingId: "BAH-alice-1",
      bookingCode: "BAH-123456",
      title: "Booking Accepted!",
      message: "Confirmed for 10:00 AM",
      status: "ACCEPTED",
      read: false,
      createdAt: tsNowMinus(500),
    })
  );

  // Permanent records: even Admin cannot delete bookings
  await assertFails(adminDb.collection("bookings").doc("BAH-alice-1").delete());

  // Admin can manage services and shop_config
  await assertSucceeds(
    adminDb.collection("services").doc("svc_haircut").set({
      name: "Haircut",
      description: "Precision cut",
      price: 299,
      durationMinutes: 30,
      category: "Hair",
      active: true,
      sortOrder: 1,
      createdAt: tsNowMinus(1000),
      updatedAt: tsNowMinus(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("shop_config").doc("settings").set({
      barberName: "Barber At Home",
      barberPhone: "9876543210",
      workStartHour: 9,
      workEndHour: 21,
      slotDurationMinutes: 30,
      maxDistanceKm: 15.0,
      baseLatitude: 30.73,
      baseLongitude: 76.77,
      baseAddress: "Sector 17",
      holidays: ["2026-12-25"],
      blockedSlots: [],
      updatedAt: tsNowMinus(1000),
    })
  );
});
