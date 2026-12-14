const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "adityagrow94@gmail.com";
const ADMIN_UID = "admin_uid_2";
const ALICE_UID = "alice_uid_3";
const BOB_UID = "bob_uid_4";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerCtx() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  });
}

function spoofedOwnerCtx() {
  return testEnv.authenticatedContext("attacker_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  });
}

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("tournaments").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("private_match_details").doc("m1").get());
  await assertFails(unauth.collection("admins").doc(ADMIN_UID).get());
});

test("Email spoofing with email_verified=false cannot impersonate Owner Admin", async () => {
  const spoofDb = spoofedOwnerCtx().firestore();
  const ts = nowMinus();
  await assertFails(
    spoofDb.collection("tournaments").doc("t1").set({
      name: "Spoof Cup",
      description: "Attempt",
      bannerKey: "hero",
      mode: "SOLO",
      map: "BERMUDA",
      matchDate: "2026-12-20",
      matchTime: "20:00",
      registrationStart: "2026-12-14",
      registrationEnd: "2026-12-19",
      totalSlots: 48,
      registeredSlots: 0,
      rules: "Fair play",
      status: "REGISTRATION_OPEN",
      featured: true,
      prizePool: "$500",
      visibility: "PUBLIC",
      createdBy: "attacker_uid",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(spoofDb.collection("audit_logs").get());
});

test("User profile PII isolation and non-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = nowMinus();

  // Self-assigned points > 0 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      freeFireUid: "123456",
      nickname: "AliceFF",
      accountStatus: "ACTIVE",
      totalParticipations: 0,
      totalPoints: 999,
      wins: 0,
      badges: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid user creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      freeFireUid: "123456",
      nickname: "AliceFF",
      accountStatus: "ACTIVE",
      totalParticipations: 0,
      totalPoints: 0,
      wins: 0,
      badges: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Permitted profile edit succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      nickname: "AlicePro",
      updatedAt: nowMinus(200),
    })
  );

  // Cannot escalate own totalPoints or accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalPoints: 500,
      updatedAt: nowMinus(100),
    })
  );

  // Cross-user read & unfiltered list fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Owner can manage additional admins; additional admin cannot escalate or manage admins", async () => {
  const ownerDb = ownerCtx().firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "mod@example.com", email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowMinus();

  // Normal player cannot create admin doc
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      role: "ADMIN",
      status: "ACTIVE",
      permissions: ["CREATE_TOURNAMENTS"],
      addedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner adds additional admin
  await assertSucceeds(
    ownerDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "mod@example.com",
      displayName: "Mod One",
      role: "ADMIN",
      status: "ACTIVE",
      permissions: ["CREATE_TOURNAMENTS", "EDIT_TOURNAMENTS"],
      addedBy: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Additional admin can read own admin doc, cannot update own permissions, cannot create another admin
  await assertSucceeds(adminDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(
    adminDb.collection("admins").doc(ADMIN_UID).update({
      role: "OWNER",
      updatedAt: nowMinus(100),
    })
  );
  await assertFails(
    adminDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      role: "ADMIN",
      status: "ACTIVE",
      permissions: ["CREATE_TOURNAMENTS"],
      addedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Atomic tournament registration and slot management", async () => {
  const ownerDb = ownerCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tour1").set({
      name: "FF Neon Cup",
      description: "Solo showdown",
      bannerKey: "hero",
      mode: "SOLO",
      map: "BERMUDA",
      matchDate: "2026-12-22",
      matchTime: "21:00",
      registrationStart: "2026-12-14",
      registrationEnd: "2026-12-21",
      totalSlots: 48,
      registeredSlots: 0,
      rules: "No emulators",
      status: "REGISTRATION_OPEN",
      featured: true,
      prizePool: "$1000",
      visibility: "PUBLIC",
      createdBy: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Direct tamper of registeredSlots without registration fails
  await assertFails(
    aliceDb.collection("tournaments").doc("tour1").update({
      registeredSlots: 10,
      updatedAt: nowMinus(500),
    })
  );

  // Atomic batch: create registration + increment tournament slot by 1 succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("registrations").doc(`tour1_${ALICE_UID}`), {
    tournamentId: "tour1",
    tournamentName: "FF Neon Cup",
    mode: "SOLO",
    userId: ALICE_UID,
    playerName: "AliceFF",
    memberUids: [ALICE_UID],
    status: "CONFIRMED",
    createdAt: nowMinus(500),
    updatedAt: nowMinus(500),
  });
  batch.update(aliceDb.collection("tournaments").doc("tour1"), {
    registeredSlots: 1,
    updatedAt: nowMinus(500),
  });
  await assertSucceeds(batch.commit());

  // Atomic cancel: update registration to CANCELLED + decrement slot by 1 succeeds
  const cancelBatch = aliceDb.batch();
  cancelBatch.update(aliceDb.collection("registrations").doc(`tour1_${ALICE_UID}`), {
    status: "CANCELLED",
    updatedAt: nowMinus(100),
  });
  cancelBatch.update(aliceDb.collection("tournaments").doc("tour1"), {
    registeredSlots: 0,
    updatedAt: nowMinus(100),
  });
  await assertSucceeds(cancelBatch.commit());
});

test("Private match room details gated by released flag and eligibleUids", async () => {
  const ownerDb = ownerCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    ownerDb.collection("private_match_details").doc("match1").set({
      matchId: "match1",
      tournamentId: "tour1",
      roomId: "998877",
      roomPassword: "ARENA",
      released: false,
      eligibleUids: [ALICE_UID],
      updatedBy: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unreleased: eligible player Alice still denied
  await assertFails(aliceDb.collection("private_match_details").doc("match1").get());

  // Admin releases room details
  await assertSucceeds(
    ownerDb.collection("private_match_details").doc("match1").update({
      released: true,
      updatedAt: nowMinus(500),
    })
  );

  // Released: Alice succeeds, ineligible Bob fails
  await assertSucceeds(aliceDb.collection("private_match_details").doc("match1").get());
  await assertFails(bobDb.collection("private_match_details").doc("match1").get());
  await assertFails(aliceDb.collection("private_match_details").doc("match1").update({ roomId: "hacked" }));
});

test("Team management: create, invite, atomic accept, and leave", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    aliceDb.collection("teams").doc("team1").set({
      name: "Phantom Duo",
      tag: "PHM",
      mode: "DUO",
      captainId: ALICE_UID,
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "AliceFF" },
      crestKey: "crest",
      wins: 0,
      totalPoints: 0,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot join without invitation
  await assertFails(
    bobDb.collection("teams").doc("team1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "AliceFF", [BOB_UID]: "BobFF" },
      updatedAt: nowMinus(500),
    })
  );

  // Alice invites Bob
  await assertSucceeds(
    aliceDb.collection("team_invitations").doc(`team1_${BOB_UID}`).set({
      teamId: "team1",
      teamName: "Phantom Duo",
      mode: "DUO",
      captainId: ALICE_UID,
      captainName: "AliceFF",
      invitedUserId: BOB_UID,
      invitedUserName: "BobFF",
      status: "PENDING",
      createdAt: nowMinus(400),
      updatedAt: nowMinus(400),
    })
  );

  // Bob accepts invitation atomically
  const acceptBatch = bobDb.batch();
  acceptBatch.update(bobDb.collection("team_invitations").doc(`team1_${BOB_UID}`), {
    status: "ACCEPTED",
    updatedAt: nowMinus(200),
  });
  acceptBatch.update(bobDb.collection("teams").doc("team1"), {
    memberUids: [ALICE_UID, BOB_UID],
    memberNames: { [ALICE_UID]: "AliceFF", [BOB_UID]: "BobFF" },
    updatedAt: nowMinus(200),
  });
  await assertSucceeds(acceptBatch.commit());

  // Bob leaves team
  await assertSucceeds(
    bobDb.collection("teams").doc("team1").update({
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "AliceFF" },
      updatedAt: nowMinus(100),
    })
  );
});

