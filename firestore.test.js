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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    knightName: "Ser Vaelen",
    originClass: "VANGUARD",
    weaponType: "GREATSWORD",
    armorColorHex: "#3A3644",
    level: 1,
    embers: 250,
    skillPoints: 2,
    weaponLevel: 0,
    armorLevel: 0,
    maxHealthBonus: 0,
    maxStaminaBonus: 0,
    unlockedSkills: [],
    defeatedBosses: [],
    bestCombo: 1,
    totalBossKills: 0,
    preferredWeather: "AUTO",
    createdAt: timestamp,
    updatedAt: timestamp,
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

test("Unauthenticated context: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("coop_beacons").where("status", "==", "OPEN").get());
});

test("UserProfile: owner can create, customize, upgrade, and record combat outcome; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Customize action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      knightName: "Ashen Valen",
      originClass: "SHADOWBLADE",
      weaponType: "TWIN_DAGGERS",
      armorColorHex: "#8C2D2D",
      preferredWeather: "THUNDERSTORM",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Forge/Skill upgrade action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: 2,
      embers: 100,
      skillPoints: 1,
      weaponLevel: 1,
      armorLevel: 1,
      maxHealthBonus: 40,
      maxStaminaBonus: 15,
      unlockedSkills: ["iron_vitality"],
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Combat outcome action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: 3,
      embers: 600,
      skillPoints: 2,
      defeatedBosses: ["vaelor_warden"],
      bestCombo: 4,
      totalBossKills: 1,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      embers: 9999,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      embers: 700,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({
    embers: 0,
    updatedAt: new Date(Date.now() - 300),
  }));
});

test("ProceduralQuest subcollection: owner CRUD, list query, terminal CLAIMED lock, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const questRef = aliceDb.collection("users").doc(ALICE_UID).collection("quests").doc("quest_1");
  await assertSucceeds(
    questRef.set({
      userId: ALICE_UID,
      title: "Hunt Vaelor under Ashfall",
      region: "Ashfall Keep",
      weather: "ASHFALL",
      targetBossId: "vaelor_warden",
      objectiveType: "SLAY_BOSS",
      requiredValue: 1,
      progressValue: 0,
      rewardEmbers: 350,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollection succeeds even when empty or populated
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("quests").get());

  // Progress & claim
  await assertSucceeds(
    questRef.update({
      progressValue: 1,
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    questRef.update({
      status: "CLAIMED",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Terminal state lock: cannot update after CLAIMED
  await assertFails(
    questRef.update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Fetch quest creation & progression
  const fetchQuestRef = aliceDb.collection("users").doc(ALICE_UID).collection("quests").doc("quest_fetch_1");
  await assertSucceeds(
    fetchQuestRef.set({
      userId: ALICE_UID,
      title: "Recover 2x Cinder Titanite Shard from Ashfall Keep",
      region: "Ashfall Keep",
      weather: "ASHFALL",
      targetBossId: "cinder_shard",
      objectiveType: "FETCH_ITEM",
      requiredValue: 2,
      progressValue: 0,
      rewardEmbers: 320,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user denial
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("quests").get());
});

test("Inventory subcollection: owner create/update and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const itemRef = aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("cinder_shard");
  await assertSucceeds(
    itemRef.set({
      userId: ALICE_UID,
      itemKey: "cinder_shard",
      itemName: "Cinder Titanite Shard",
      category: "SHARD",
      quantity: 3,
      avgPurchasePrice: 120,
      marketDemandIndex: 110,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    itemRef.update({
      quantity: 5,
      avgPurchasePrice: 125,
      marketDemandIndex: 118,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("inventory").doc("cinder_shard").delete());
  await assertSucceeds(itemRef.delete());
});

test("CoopBeacons: open query vs unfiltered rejection, ally join, and completion lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const beaconRef = aliceDb.collection("coop_beacons").doc("beacon_001");
  await assertSucceeds(
    beaconRef.set({
      hostId: ALICE_UID,
      hostName: "Ser Vaelen",
      originClass: "VANGUARD",
      weaponType: "GREATSWORD",
      level: 5,
      bossId: "vaelor_warden",
      weather: "THUNDERSTORM",
      status: "OPEN",
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered queries match rules
  await assertSucceeds(bobDb.collection("coop_beacons").where("status", "==", "OPEN").get());
  await assertSucceeds(aliceDb.collection("coop_beacons").where("memberUids", "array-contains", ALICE_UID).get());

  // Unfiltered query on top-level collection must fail
  await assertFails(charlieDb.collection("coop_beacons").get());

  // Bob joins Alice's OPEN beacon
  await assertSucceeds(
    bobDb.collection("coop_beacons").doc("beacon_001").update({
      status: "SUMMONED",
      allyId: BOB_UID,
      allyName: "Lady Nyx",
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Charlie cannot hijack a SUMMONED beacon
  await assertFails(
    charlieDb.collection("coop_beacons").doc("beacon_001").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Host completes the beacon
  await assertSucceeds(
    beaconRef.update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: cannot reopen COMPLETED beacon
  await assertFails(
    beaconRef.update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("CloudSync subcollection and batch profile sync: owner save/load succeeds; cross-user, ghost fields, and invalid bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create user profile first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Cloud progression sync update across skill points, unlocked skills, and combat stats
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: 4,
      embers: 420,
      skillPoints: 3,
      weaponLevel: 2,
      armorLevel: 1,
      maxHealthBonus: 50,
      maxStaminaBonus: 25,
      unlockedSkills: ["iron_vitality", "cinder_edge"],
      defeatedBosses: ["vaelor_warden"],
      bestCombo: 5,
      totalBossKills: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  const syncRef = aliceDb.collection("users").doc(ALICE_UID).collection("cloud_sync").doc("primary");
  await assertSucceeds(
    syncRef.set({
      userId: ALICE_UID,
      level: 4,
      embers: 420,
      skillPoints: 3,
      unlockedSkills: ["iron_vitality", "cinder_edge"],
      activeQuestCount: 1,
      activeQuestStates: [
        {
          questId: "q_1",
          title: "Hunt Vaelor under Ashfall",
          objectiveType: "SLAY_BOSS",
          status: "ACTIVE",
          progressValue: 0,
          requiredValue: 1,
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of checkpoint
  await assertSucceeds(
    syncRef.update({
      level: 5,
      embers: 600,
      skillPoints: 4,
      unlockedSkills: ["iron_vitality", "cinder_edge", "mist_lungs"],
      activeQuestCount: 1,
      activeQuestStates: [
        {
          questId: "q_1",
          title: "Hunt Vaelor under Ashfall",
          objectiveType: "SLAY_BOSS",
          status: "COMPLETED",
          progressValue: 1,
          requiredValue: 1,
        },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner read & list succeed
  await assertSucceeds(syncRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("cloud_sync").get());

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cloud_sync").doc("primary").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cloud_sync").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cloud_sync").doc("primary").update({
      skillPoints: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt tamper or ghost field
  await assertFails(
    syncRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    syncRef.update({
      skillPoints: 5,
      ghostAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid future timestamp and out-of-bounds skillPoints
  await assertFails(
    syncRef.update({
      skillPoints: 5,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    syncRef.update({
      skillPoints: 5000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
