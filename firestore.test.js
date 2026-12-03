const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_customer_2";
const ADMIN_UID = "platform_admin_3";
const ADMIN_EMAIL = "quershisarkar804@gmail.com";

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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function validRestaurantPayload(ownerId, overrides = {}) {
  const now = pastDate(5000);
  return {
    ownerId,
    name: "Saffron & Slate Bistro",
    cuisine: "Modern Pakistani & Grill",
    description: "Wood-fired signatures and artisan platters.",
    phone: "+92-300-5550192",
    address: "MM Alam Road, Gulberg III, Lahore",
    openingHours: "11:00 AM - 11:30 PM",
    deliveryFee: 150.0,
    taxRatePercent: 16.0,
    serviceChargePercent: 5.0,
    openNow: true,
    status: "ACTIVE",
    subscriptionPlan: "PROFESSIONAL",
    billingCycle: "MONTHLY",
    rating: 4.8,
    reviewCount: 42,
    coverKey: "hero_dining",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMenuItemPayload(restaurantId, ownerId, overrides = {}) {
  const now = pastDate(5000);
  return {
    restaurantId,
    ownerId,
    category: "Signature Mains",
    name: "Royal Saffron Biryani",
    description: "Slow-cooked basmati rice with saffron chicken.",
    price: 1450.0,
    available: true,
    featured: true,
    imageKey: "biryani_royal",
    sizes: ["Regular", "Family Handi"],
    toppings: ["Extra Raita", "Smoked Seekh"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOrderPayload(restaurantId, ownerId, customerId, overrides = {}) {
  const now = pastDate(3000);
  return {
    orderNumber: "RF-1001",
    restaurantId,
    restaurantName: "Saffron & Slate Bistro",
    restaurantOwnerId: ownerId,
    customerId,
    customerName: "Bob Diner",
    orderType: "DELIVERY",
    itemsSummary: ["1x Royal Saffron Biryani (Regular)"],
    subtotal: 1450.0,
    taxAmount: 232.0,
    serviceCharge: 72.5,
    deliveryFee: 150.0,
    discountAmount: 0.0,
    totalAmount: 1904.5,
    paymentMethod: "COD",
    paymentStatus: "PENDING",
    status: "PENDING",
    deliveryAddress: "House 14, DHA Phase 5, Lahore",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("restaurants").where("status", "==", "ACTIVE").get());
  await assertFails(unauth.collection("orders").where("customerId", "==", BOB_UID).get());
  await assertFails(unauth.collection("users").doc(BOB_UID).get());
  await assertFails(
    unauth.collection("restaurants").doc("rest_1").set(validRestaurantPayload(ALICE_UID))
  );
});

test("User profile, delivery addresses, and AI support chats enforce owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Owner",
      email: "alice@example.com",
      preferredLanguage: "en",
      darkTheme: false,
      activeWorkspace: "OWNER",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "ur",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Delivery address & support chats
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("addresses").doc("addr_1").set({
      userId: BOB_UID,
      label: "Home",
      street: "Street 9, F-7/2",
      city: "Islamabad",
      defaultAddress: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("addresses").get()
  );

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("supportChats").doc("msg_1").set({
      userId: BOB_UID,
      sender: "USER",
      text: "Where is my order RF-1001?",
      category: "ORDER_HELP",
      sentiment: "NEUTRAL",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("supportChats").get()
  );
});

test("Restaurants and menu items enforce owner writes, query filters, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").set(validRestaurantPayload(ALICE_UID))
  );

  // Shadow/Ghost field rejected
  await assertFails(
    aliceDb.collection("restaurants").doc("rest_ghost").set(
      validRestaurantPayload(ALICE_UID, { isVerified: true })
    )
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("restaurants").doc("rest_future").set(
      validRestaurantPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Owner cannot self-suspend or change status after creation; admin can
  await assertFails(
    aliceDb.collection("restaurants").doc("rest_1").update({
      status: "SUSPENDED",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot mutate Alice's restaurant
  await assertFails(
    bobDb.collection("restaurants").doc("rest_1").update({
      name: "Stolen Bistro",
      updatedAt: pastDate(500),
    })
  );

  // Menu item creation & queries
  await assertSucceeds(
    aliceDb
      .collection("restaurants")
      .doc("rest_1")
      .collection("menuItems")
      .doc("item_1")
      .set(validMenuItemPayload("rest_1", ALICE_UID))
  );
  await assertFails(
    bobDb
      .collection("restaurants")
      .doc("rest_1")
      .collection("menuItems")
      .doc("item_bob")
      .set(validMenuItemPayload("rest_1", BOB_UID))
  );

  // Aligned customer queries succeed
  await assertSucceeds(
    bobDb.collection("restaurants").where("status", "==", "ACTIVE").get()
  );
  await assertSucceeds(
    bobDb
      .collection("restaurants")
      .doc("rest_1")
      .collection("menuItems")
      .where("available", "==", true)
      .get()
  );

  // Unfiltered list on restaurants fails for non-admin
  await assertFails(bobDb.collection("restaurants").get());
});

test("Orders enforce tenant verification, status lifecycle, terminal locks, and refunds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").set(validRestaurantPayload(ALICE_UID))
  );

  // Spoofed restaurantOwnerId rejected
  await assertFails(
    bobDb
      .collection("orders")
      .doc("ord_spoof")
      .set(validOrderPayload("rest_1", BOB_UID, BOB_UID))
  );

  // Valid customer order placement
  await assertSucceeds(
    bobDb
      .collection("orders")
      .doc("ord_1")
      .set(validOrderPayload("rest_1", ALICE_UID, BOB_UID))
  );

  // Customer query & owner query aligned
  await assertSucceeds(
    bobDb.collection("orders").where("customerId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("orders").where("restaurantOwnerId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("orders").get());

  // Owner updates status to PREPARING -> COMPLETED
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "PREPARING",
      updatedAt: pastDate(500),
    })
  );

  // Customer cannot cancel once PREPARING
  await assertFails(
    bobDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(300),
    })
  );

  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "COMPLETED",
      paymentStatus: "PAID",
      updatedAt: pastDate(200),
    })
  );

  // Terminal state lock: cannot move COMPLETED back to PENDING
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "PENDING",
      updatedAt: pastDate(100),
    })
  );

  // Refund on COMPLETED order is allowed for owner
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").update({
      paymentStatus: "REFUNDED",
      updatedAt: pastDate(50),
    })
  );
});

test("Tables, Inventory, Staff, Reviews, SubscriptionPlans, and AuditLogs enforce RBAC & email verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const realAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").set(validRestaurantPayload(ALICE_UID))
  );

  // Table, Inventory, Staff isolated to owner
  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").collection("tables").doc("tbl_1").set({
      restaurantId: "rest_1",
      ownerId: ALICE_UID,
      tableNumber: "T-01",
      capacity: 4,
      status: "AVAILABLE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("restaurants").doc("rest_1").collection("tables").where("ownerId", "==", ALICE_UID).get()
  );

  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").collection("inventory").doc("inv_1").set({
      restaurantId: "rest_1",
      ownerId: ALICE_UID,
      name: "Basmati Rice",
      unit: "kg",
      quantity: 25.0,
      lowStockThreshold: 10.0,
      supplierName: "Punjab Grains",
      costPerUnit: 380.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").collection("staff").doc("stf_1").set({
      restaurantId: "rest_1",
      ownerId: ALICE_UID,
      name: "Chef Bilal",
      role: "CHEF",
      shift: "Evening 4PM - 12AM",
      onDuty: true,
      phone: "+92-301-1234567",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer Review
  await assertSucceeds(
    bobDb.collection("restaurants").doc("rest_1").collection("reviews").doc("rev_1").set({
      restaurantId: "rest_1",
      userId: BOB_UID,
      authorName: "Bob Diner",
      rating: 5,
      comment: "Best saffron biryani in Lahore!",
      aiSentimentTag: "POSITIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("restaurants").doc("rest_1").collection("reviews").where("restaurantId", "==", "rest_1").get()
  );

  // Spoofed unverified admin rejected for subscriptionPlans & restaurant status override
  await assertFails(
    spoofedAdminDb.collection("subscriptionPlans").doc("PRO").set({
      code: "PROFESSIONAL",
      name: "Professional",
      monthlyPricePkr: 1999,
      annualPricePkr: 19990,
      maxProducts: 200,
      features: ["Advanced POS", "Inventory", "Staff", "Customer Ordering"],
      updatedAt: now,
    })
  );
  await assertFails(
    spoofedAdminDb.collection("restaurants").doc("rest_1").update({
      status: "SUSPENDED",
      updatedAt: pastDate(100),
    })
  );

  // Verified Platform Admin succeeds
  await assertSucceeds(
    realAdminDb.collection("subscriptionPlans").doc("PRO").set({
      code: "PROFESSIONAL",
      name: "Professional",
      monthlyPricePkr: 1999,
      annualPricePkr: 19990,
      maxProducts: 200,
      features: ["Advanced POS", "Inventory", "Staff", "Customer Ordering"],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("restaurants").doc("rest_1").update({
      status: "SUSPENDED",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(realAdminDb.collection("restaurants").get());

  // Audit logs immutable
  await assertSucceeds(
    realAdminDb.collection("auditLogs").doc("log_1").set({
      actorId: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "SUSPEND_RESTAURANT",
      targetType: "RESTAURANT",
      targetId: "rest_1",
      details: "Suspended for review",
      createdAt: now,
    })
  );
  await assertFails(
    realAdminDb.collection("auditLogs").doc("log_1").delete()
  );
});
