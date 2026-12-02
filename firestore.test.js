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

test("Unauthenticated user cannot read or write profiles or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Hack",
      editorType: "BANNER",
      canvasWidth: 1080,
      canvasHeight: 1080,
      accentHex: "#2563EB",
      layerCount: 2,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete own cloud projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Studio",
      email: "alice@example.com",
      preferredFormat: "PNG",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Empty list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create project without @DocumentId id field
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_banner_1").set({
      userId: ALICE_UID,
      title: "IG Promo Banner",
      editorType: "BANNER",
      canvasWidth: 1080,
      canvasHeight: 1080,
      accentHex: "#2563EB",
      layerCount: 3,
      summaryText: "1080x1080 • 3 layers",
      config: { bgColor: "#0B0F17", showGrid: true },
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_banner_1").update({
      title: "IG Promo Banner v2",
      layerCount: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_banner_1").delete()
  );
});

test("Cross-user access and invalid payloads are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").set({
      userId: BOB_UID,
      title: "Bob Poster",
      editorType: "TEXT",
      canvasWidth: 1080,
      canvasHeight: 1920,
      accentHex: "#FFFFFF",
      layerCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice cannot read, list, update, or delete Bob's projects
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad_id").set({
      id: "proj_bad_id",
      userId: ALICE_UID,
      title: "Invalid",
      editorType: "PHOTO",
      canvasWidth: 800,
      canvasHeight: 600,
      accentHex: "#2563EB",
      layerCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid editorType enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad_enum").set({
      userId: ALICE_UID,
      title: "Invalid Enum",
      editorType: "VIDEO",
      canvasWidth: 800,
      canvasHeight: 600,
      accentHex: "#2563EB",
      layerCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_future_ts").set({
      userId: ALICE_UID,
      title: "Future TS",
      editorType: "COLOR",
      canvasWidth: 800,
      canvasHeight: 600,
      accentHex: "#2563EB",
      layerCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
