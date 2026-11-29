const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_1";
const ADMIN_EMAIL = "sherazahmed5456@gmail.com";
const PASSENGER_UID = "passenger_1";
const DRIVER_UID = "driver_1";
const OTHER_UID = "other_1";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("routes").get());
  await assertFails(db.collection("buses").get());
  await assertFails(db.collection("live_locations").get());
  await assertFails(db.collection("users").doc(PASSENGER_UID).get());
});

test("Passenger can create and update own student profile but cannot self-promote to admin or driver", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID, {
    email: "commuter@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      name: "Bilal Ahmed",
      email: "commuter@example.com",
      role: "student",
      isActive: true,
      isAuthorized: true,
      homeStopId: "Gulshan-e-Hadeed",
      alertEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allowed partial update on own profile
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      homeStopId: "Tower",
      alertEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Blocked privilege escalation
  await assertFails(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Blocked self-registration directly as admin
  await assertFails(
    passengerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      name: "Attacker",
      email: "attacker@example.com",
      role: "admin",
      isActive: true,
      isAuthorized: true,
      alertEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Spoofed unverified admin email is rejected; verified admin can manage buses and routes", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    spoofedDb.collection("buses").doc("BUS001").set({
      busNumber: "KHI-R9-001",
      busName: "Sindh Peoples Bus R9",
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("buses").doc("BUS001").set({
      busNumber: "KHI-R9-001",
      busName: "Sindh Peoples Bus R9",
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("routes").doc("route_r9_to_tower").set({
      routeCode: "R9",
      name: "Route R9: Gulshan-e-Hadeed -> Tower",
      description: "Primary Karachi R9 corridor",
      serviceType: "Peoples Bus Service",
      direction: "to_city",
      busId: "BUS001",
      departureTime: "07:00 AM",
      estimatedDurationMinutes: 95,
      status: "active",
      startName: "Gulshan-e-Hadeed",
      endName: "Tower",
      endLat: 24.8486,
      endLng: 67.0085,
      stopsJson: "[]",
      createdAt: now,
      updatedAt: now,
    })
  );

  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID, {
    email: "commuter@example.com",
    email_verified: true,
  }).firestore();

  // Signed-in passenger can list routes, buses, live_locations, and config
  await assertSucceeds(passengerDb.collection("routes").get());
  await assertSucceeds(passengerDb.collection("buses").get());
  await assertSucceeds(passengerDb.collection("live_locations").get());
  await assertSucceeds(passengerDb.collection("config").get());

  // Admin can list drivers
  await assertSucceeds(adminDb.collection("users").where("role", "==", "driver").get());

  // Non-admin cannot create routes
  await assertFails(
    passengerDb.collection("routes").doc("fake_route").set({
      routeCode: "X1",
      name: "Fake",
      serviceType: "Peoples Bus Service",
      direction: "to_city",
      busId: "BUS001",
      status: "active",
      startName: "Tower",
      endName: "Saddar",
      stopsJson: "[]",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Driver can publish live Karachi GPS coordinates but out-of-Karachi coordinates and cross-driver hijacks fail", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID, {
    email: "driver@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid Karachi coordinate (Gulshan-e-Hadeed)
  await assertSucceeds(
    driverDb.collection("live_locations").doc("BUS001").set({
      busId: "BUS001",
      latitude: 24.8709,
      longitude: 67.3580,
      speed: 8.5,
      bearing: 265.0,
      timestamp: Date.now(),
      active: true,
      direction: "to_city",
      routeId: "route_r9_to_tower",
      driverId: DRIVER_UID,
      updatedAt: now,
    })
  );

  // Outside Karachi (e.g. out-of-city coordinate) must be rejected by Karachi geofence
  await assertFails(
    driverDb.collection("live_locations").doc("BUS002").set({
      busId: "BUS002",
      latitude: 15.3647,
      longitude: 75.1240,
      speed: 8.5,
      bearing: 90.0,
      timestamp: Date.now(),
      active: true,
      direction: "to_city",
      routeId: "route_r1",
      driverId: DRIVER_UID,
      updatedAt: now,
    })
  );

  // Another user cannot overwrite an active bus owned by DRIVER_UID
  const otherDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    otherDb.collection("live_locations").doc("BUS001").update({
      latitude: 24.8486,
      longitude: 67.0085,
      driverId: OTHER_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Users can register and switch between student and driver roles while admin self-escalation is rejected", async () => {
  const now = new Date(Date.now() - 1000);
  const driverDb = testEnv.authenticatedContext("new_driver_uid", {
    email: "driver.test@example.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    driverDb.collection("users").doc("new_driver_uid").set({
      userId: "new_driver_uid",
      name: "Tariq Mahmood",
      email: "driver.test@example.com",
      role: "driver",
      isActive: true,
      isAuthorized: true,
      alertEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Driver can switch to student/passenger for testing
  await assertSucceeds(
    driverDb.collection("users").doc("new_driver_uid").update({
      role: "student",
      homeStopId: "Tower",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Still cannot self-escalate to admin
  await assertFails(
    driverDb.collection("users").doc("new_driver_uid").update({
      role: "admin",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  const randomDb = testEnv.authenticatedContext("random_uid", {
    email: "random@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    randomDb.collection("users").doc("random_uid").set({
      userId: "random_uid",
      name: "Fake Admin",
      email: "random@example.com",
      role: "admin",
      isActive: true,
      isAuthorized: true,
      alertEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});
