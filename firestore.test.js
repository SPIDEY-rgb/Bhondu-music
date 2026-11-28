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

function validRoomPayload(uid, name, ts) {
  return {
    roomCode: "BHN42X",
    name: "Late Night Lo-Fi",
    vibe: "Chill Beats",
    hostUid: uid,
    hostName: name,
    memberUids: [uid],
    memberNames: { [uid]: name },
    currentTrackId: "track_1",
    currentTrackTitle: "Midnight Rain",
    currentTrackArtist: "Lofi Collective",
    currentTrackArtworkUrl: "https://example.com/art.jpg",
    currentTrackStreamUrl: "https://example.com/audio.mp3",
    currentTrackDurationMs: 185000,
    playbackStatus: "playing",
    positionAtAnchorMs: 0,
    playbackAnchorServerTime: ts,
    playbackRevision: 1,
    updatedByUid: uid,
    updatedByName: name,
    queue: [],
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc("BHN42X").get());
  await assertFails(
    unauthDb.collection("rooms").doc("BHN42X").set(validRoomPayload(ALICE_UID, "Alice", ts))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("rooms").doc("BHN42X").collection("messages").get()
  );
});

test("User profiles: owner isolated, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice DJ",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Music rooms: create, query alignment, join, collaborative playback, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Alice creates room BHN42X
  await assertSucceeds(
    aliceDb.collection("rooms").doc("BHN42X").set(validRoomPayload(ALICE_UID, "Alice", created))
  );

  // Reject extra @DocumentId 'id' key or tampered future timestamp
  await assertFails(
    aliceDb.collection("rooms").doc("BHN99Z").set({
      ...validRoomPayload(ALICE_UID, "Alice", created),
      roomCode: "BHN99Z",
      id: "BHN99Z",
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("BHN88Y").set({
      ...validRoomPayload(ALICE_UID, "Alice", new Date(Date.now() + 60000)),
      roomCode: "BHN88Y",
    })
  );

  // Filtered query succeeds for member Alice; unfiltered query fails; Bob cannot list before joining
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("rooms").get());
  await assertFails(
    bobDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Non-member Charlie cannot control playback
  await assertFails(
    charlieDb.collection("rooms").doc("BHN42X").update({
      playbackStatus: "paused",
      positionAtAnchorMs: 12000,
      playbackAnchorServerTime: new Date(Date.now() - 1000),
      playbackRevision: 2,
      updatedByUid: CHARLIE_UID,
      updatedByName: "Charlie",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob looks up room by exact code and joins
  await assertSucceeds(bobDb.collection("rooms").doc("BHN42X").get());
  await assertSucceeds(
    bobDb.collection("rooms").doc("BHN42X").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Now Bob IS a member and can pause, play, change song, and update queue!
  await assertSucceeds(
    bobDb.collection("rooms").doc("BHN42X").update({
      currentTrackId: "track_2",
      currentTrackTitle: "Neon Horizon",
      currentTrackArtist: "Synth Wave",
      currentTrackArtworkUrl: "https://example.com/art2.jpg",
      currentTrackStreamUrl: "https://example.com/audio2.mp3",
      currentTrackDurationMs: 210000,
      playbackStatus: "playing",
      positionAtAnchorMs: 0,
      playbackAnchorServerTime: new Date(Date.now() - 1000),
      playbackRevision: 2,
      updatedByUid: BOB_UID,
      updatedByName: "Bob",
      queue: [
        {
          id: "track_3",
          title: "Sunset Boulevard",
          artist: "Chillhop",
          artworkUrl: "https://example.com/art3.jpg",
          streamUrl: "https://example.com/audio3.mp3",
          durationMs: 195000,
          addedByName: "Bob",
        },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot spoof updatedByUid or mutate hostUid / createdAt
  await assertFails(
    bobDb.collection("rooms").doc("BHN42X").update({
      playbackStatus: "paused",
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("BHN42X").update({
      hostUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("rooms").doc("BHN42X").delete());
});

test("Room chat messages: members can send and observe; non-members denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("BHN42X").set({
      ...validRoomPayload(ALICE_UID, "Alice", ts),
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("BHN42X").collection("messages").doc("msg_1").set({
      roomId: "BHN42X",
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "This beat is fire!",
      messageType: "chat",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Member query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc("BHN42X")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("rooms").doc("BHN42X").collection("messages").get()
  );

  // Non-member Charlie cannot send or list messages
  await assertFails(
    charlieDb.collection("rooms").doc("BHN42X").collection("messages").doc("msg_2").set({
      roomId: "BHN42X",
      senderUid: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intruder!",
      messageType: "chat",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 1000),
    })
  );
  // Non-member Charlie cannot read msg_1, run unfiltered query, or query Alice's messages
  await assertFails(
    charlieDb.collection("rooms").doc("BHN42X").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("BHN42X").collection("messages").get()
  );
  await assertFails(
    charlieDb
      .collection("rooms")
      .doc("BHN42X")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});
