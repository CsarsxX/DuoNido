const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const MALLORY_UID = "mallory_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function makeCouplePayload(uid, code = "DUO77K") {
  const now = pastDate(5000);
  return {
    creatorUid: uid,
    inviteCode: code,
    memberUids: [uid],
    memberNames: { [uid]: "Alice" },
    memberMoods: { [uid]: "FELIZ" },
    memberMoodNotes: { [uid]: "Lista para hoy" },
    memberPublicKeys: { [uid]: "PUBKEY_ALICE_BASE64" },
    lastHugFromUid: "",
    lastHugFromName: "",
    lastHugNonce: 0,
    petName: "Mochi",
    petType: "FOX",
    petHunger: 80,
    petHappiness: 85,
    petEnergy: 90,
    petXp: 0,
    petLevel: 1,
    lastPetActionBy: uid,
    lastPetActionText: "Creó el nido",
    widgetPhotoBase64: "",
    widgetCaption: "",
    widgetUpdatedByUid: "",
    widgetUpdatedByName: "",
    widgetUpdatedNonce: 0,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("couples").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("inviteCodes").doc("DUO77K").get());
});

test("User profile: owner can create/update/read; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      avatarEmoji: "🦊",
      coupleId: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coupleId: "couple_1",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable userId / createdAt blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));
});

test("Couple creation, invite code lookup, and 2-person join flow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();

  const coupleId = "couple_abc";
  const code = "DUO77K";
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("couples").doc(coupleId), makeCouplePayload(ALICE_UID, code));
  batch.set(aliceDb.collection("inviteCodes").doc(code), {
    coupleId,
    creatorUid: ALICE_UID,
    memberCount: 1,
    createdAt: pastDate(5000),
  });
  await assertSucceeds(batch.commit());

  // Listing inviteCodes is forbidden
  await assertFails(bobDb.collection("inviteCodes").get());
  // Exact get of inviteCode succeeds
  await assertSucceeds(bobDb.collection("inviteCodes").doc(code).get());

  // Bob joins couple + increments inviteCode memberCount atomically
  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("couples").doc(coupleId), {
    memberUids: [ALICE_UID, BOB_UID],
    "memberNames": { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    "memberMoods": { [ALICE_UID]: "FELIZ", [BOB_UID]: "ENAMORADO" },
    "memberMoodNotes": { [ALICE_UID]: "Lista para hoy", [BOB_UID]: "Pensando en ti" },
    "memberPublicKeys": { [ALICE_UID]: "PUBKEY_ALICE_BASE64", [BOB_UID]: "PUBKEY_BOB_BASE64" },
    updatedAt: pastDate(1000),
  });
  joinBatch.update(bobDb.collection("inviteCodes").doc(code), {
    memberCount: 2,
  });
  await assertSucceeds(joinBatch.commit());

  // Third person (Mallory) cannot join an already full couple
  await assertFails(
    malloryDb.collection("couples").doc(coupleId).update({
      memberUids: [ALICE_UID, BOB_UID, MALLORY_UID],
      updatedAt: pastDate(500),
    })
  );

  // Mallory cannot read couple
  await assertFails(malloryDb.collection("couples").doc(coupleId).get());
  await assertFails(malloryDb.collection("couples").where("memberUids", "array-contains", ALICE_UID).get());

  // Alice and Bob filtered queries succeed
  await assertSucceeds(aliceDb.collection("couples").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("couples").where("memberUids", "array-contains", BOB_UID).get());
});

test("Couple actions: mood sync, hug ping, pet care, widget photo, and cross-partner protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const coupleId = "couple_live";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const data = makeCouplePayload(ALICE_UID, "LIVE99");
    data.memberUids = [ALICE_UID, BOB_UID];
    data.memberNames = { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" };
    data.memberMoods = { [ALICE_UID]: "FELIZ", [BOB_UID]: "RELAJADO" };
    data.memberMoodNotes = { [ALICE_UID]: "", [BOB_UID]: "" };
    data.memberPublicKeys = { [ALICE_UID]: "PK_A", [BOB_UID]: "PK_B" };
    await ctx.firestore().collection("couples").doc(coupleId).set(data);
  });

  // Bob updates his own mood + sends hug ping
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).update({
      [`memberMoods.${BOB_UID}`]: "ENAMORADO",
      [`memberMoodNotes.${BOB_UID}`]: "¡Te quiero!",
      lastHugFromUid: BOB_UID,
      lastHugFromName: "Bob",
      lastHugNonce: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT overwrite Alice's mood
  await assertFails(
    bobDb.collection("couples").doc(coupleId).update({
      [`memberMoods.${ALICE_UID}`]: "TRISTE",
      updatedAt: pastDate(500),
    })
  );

  // Alice cares for shared pet
  await assertSucceeds(
    aliceDb.collection("couples").doc(coupleId).update({
      petHunger: 95,
      petHappiness: 95,
      petXp: 25,
      lastPetActionBy: ALICE_UID,
      lastPetActionText: "Alice alimentó a Mochi",
      updatedAt: pastDate(500),
    })
  );

  // Bob updates shared widget photo
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).update({
      widgetPhotoBase64: "BASE64_SAMPLE_PHOTO",
      widgetCaption: "Nuestro café de hoy",
      widgetUpdatedByUid: BOB_UID,
      widgetUpdatedByName: "Bob",
      widgetUpdatedNonce: 1,
      updatedAt: pastDate(500),
    })
  );
});

test("Subcollections: tasks, events, memories, and E2EE messages enforce membership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const malloryDb = testEnv.authenticatedContext(MALLORY_UID).firestore();
  const coupleId = "couple_sub";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const data = makeCouplePayload(ALICE_UID, "SUB123");
    data.memberUids = [ALICE_UID, BOB_UID];
    data.memberNames[BOB_UID] = "Bob";
    data.memberMoods[BOB_UID] = "FELIZ";
    data.memberMoodNotes[BOB_UID] = "";
    data.memberPublicKeys[BOB_UID] = "PK_B";
    await ctx.firestore().collection("couples").doc(coupleId).set(data);
  });

  const now = pastDate(5000);
  const members = [ALICE_UID, BOB_UID];

  // Task create + Bob completes it
  await assertSucceeds(
    aliceDb.collection("couples").doc(coupleId).collection("tasks").doc("task_1").set({
      memberUids: members,
      createdByUid: ALICE_UID,
      title: "Comprar flores",
      category: "AMOR",
      assignedToUid: "",
      dueDate: "2026-11-28",
      completed: false,
      completedByUid: "",
      points: 15,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).collection("tasks").doc("task_1").update({
      completed: true,
      completedByUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).collection("tasks").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    bobDb.collection("couples").doc(coupleId).collection("tasks").get()
  );
  await assertFails(
    malloryDb.collection("couples").doc(coupleId).collection("tasks").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    malloryDb.collection("couples").doc(coupleId).collection("tasks").doc("task_1").get()
  );
  await assertFails(
    malloryDb.collection("couples").doc(coupleId).collection("tasks").doc("task_mallory").set({
      memberUids: [MALLORY_UID],
      createdByUid: MALLORY_UID,
      title: "Intrusion",
      category: "AMOR",
      assignedToUid: "",
      dueDate: "2026-11-28",
      completed: false,
      completedByUid: "",
      points: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Event create
  await assertSucceeds(
    aliceDb.collection("couples").doc(coupleId).collection("events").doc("evt_1").set({
      memberUids: members,
      createdByUid: ALICE_UID,
      title: "Nuestro Aniversario",
      description: "Cena especial",
      eventDateMillis: Date.now() + 86400000,
      eventDateKey: "2026-11-28",
      category: "ANIVERSARIO",
      countdownEnabled: true,
      repeatYearly: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Memory create + Bob reacts
  await assertSucceeds(
    aliceDb.collection("couples").doc(coupleId).collection("memories").doc("mem_1").set({
      memberUids: members,
      createdByUid: ALICE_UID,
      authorName: "Alice",
      title: "Atardecer en la playa",
      caption: "Inolvidable",
      memoryDate: "2026-11-27",
      photoBase64: "CIPHER_OR_PHOTO_B64",
      encrypted: true,
      ivB64: "IV_B64_HERE",
      keyMode: "DUO",
      moodTag: "ENAMORADO",
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).collection("memories").doc("mem_1").update({
      [`reactions.${BOB_UID}`]: "❤️",
      updatedAt: pastDate(1000),
    })
  );

  // Encrypted chat message create
  await assertSucceeds(
    bobDb.collection("couples").doc(coupleId).collection("messages").doc("msg_1").set({
      memberUids: members,
      senderUid: BOB_UID,
      senderName: "Bob",
      messageType: "TEXT",
      ciphertextB64: "AES_GCM_CIPHERTEXT_B64",
      ivB64: "AES_GCM_IV_B64",
      keyMode: "DUO",
      createdAt: now,
    })
  );
  // Spoofing senderUid fails
  await assertFails(
    bobDb.collection("couples").doc(coupleId).collection("messages").doc("msg_2").set({
      memberUids: members,
      senderUid: ALICE_UID,
      senderName: "Alice",
      messageType: "TEXT",
      ciphertextB64: "SPOOF",
      ivB64: "IV",
      keyMode: "DUO",
      createdAt: now,
    })
  );
});
