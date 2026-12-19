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
const ADMIN_EMAIL = "einatskitchen21@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, email = "alice@example.com") {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    email,
    displayName: "Alice Creator",
    plan: "FREE",
    credits: 500,
    totalCreditsUsed: 0,
    preferredUiLang: "EN",
    preferredAudioLang: "BILINGUAL",
    createdAt: past,
    updatedAt: past,
  };
}

function validProject(uid) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Dhaka Dusk Podcast",
    mode: "PODCAST",
    language: "BILINGUAL",
    productionMode: "CINEMATIC",
    sourceType: "TEXT",
    sourceText: "Host 1: স্বাগতম! Host 2: Thanks for joining.",
    status: "DRAFT",
    voiceVolume: 1.0,
    musicVolume: 0.28,
    duckingEnabled: true,
    masterSampleRate: 48000,
    exportFormat: "WAV",
    sceneCount: 0,
    characterCount: 0,
    segmentCount: 0,
    totalDurationMs: 0,
    createdAt: past,
    updatedAt: past,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles or projects", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("Owner can create FREE profile; cannot self-escalate to ADMIN or PREMIUM", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));

  // Reject plan escalation on create
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({ ...validProfile(BOB_UID), plan: "ADMIN" })
  );

  // Reject plan escalation on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ plan: "PREMIUM", updatedAt: new Date(Date.now() - 1000) })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isVerified: true, updatedAt: new Date(Date.now() - 1000) })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ displayName: "Future", updatedAt: new Date(Date.now() + 60000) })
  );

  // Allow owner credit accounting update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({ credits: 490, totalCreditsUsed: 10, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("PII isolation & cross-user project isolation enforced", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, "bob@private.com"));
    await db.collection("users").doc(BOB_UID).collection("projects").doc("proj_bob").set(validProject(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("proj_bob").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("proj_bob").delete());
});

test("Owner project CRUD, script hierarchy, and @DocumentId exclusion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProject(ALICE_UID))
  );
  // Reject @DocumentId 'id' inside written payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad").set({
      ...validProject(ALICE_UID),
      id: "proj_bad",
    })
  );

  // List subcollection succeeds cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create scene, character, and dialogue segment
  const pRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");
  await assertSucceeds(
    pRef.collection("scenes").doc("scene_0").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      orderIndex: 0,
      title: "Opening",
      summary: "Studio intro",
      emotion: "Warm",
      intensity: 4,
      setting: "Studio",
      directions: "Rain ambience and distant thunder SFX",
      recommendedMusicMood: "Warm Ambient",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    pRef.collection("characters").doc("char_0").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      name: "বৃদ্ধ স্টেশনমাস্টার",
      role: "Stationmaster",
      isNarrator: false,
      genderHint: "MALE",
      ageCategory: "ELDERLY",
      personality: "Grave, watchful, mysterious",
      speakingStyle: "Deep slow theatrical Bangla",
      description: "Night watchman at Kamalapur platform",
      language: "BN",
      emotionProfile: "Warning",
      voiceId: "Sadaltager",
      voiceName: "Sadaltager",
      voiceStyle: "Knowledgeable & Deep",
      speechRate: 0.92,
      pitchShift: -1.0,
      presetCategory: "Elderly",
      createdAt: past,
      updatedAt: past,
    })
  );
  // Editable character profile update succeeds
  await assertSucceeds(
    pRef.collection("characters").doc("char_0").update({
      personality: "Experienced and cautious",
      speakingStyle: "Measured Dhaka Bangla baritone",
      ageCategory: "MATURE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid ageCategory enum
  await assertFails(
    pRef.collection("characters").doc("char_0").update({
      ageCategory: "ANCIENT_WIZARD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    pRef.collection("segments").doc("seg_0").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      sceneId: "scene_0",
      sceneOrder: 0,
      orderIndex: 0,
      segmentType: "DIALOGUE",
      characterId: "char_0",
      characterName: "বৃদ্ধ স্টেশনমাস্টার",
      text: "সাবধান! বারোটার পর কোনো ট্রেন এখানে থামে না!",
      emotion: "Dramatic",
      direction: "Deep warning voice",
      pauseTag: "[dramatic]",
      language: "BN",
      voiceId: "Sadaltager",
      audioCacheKey: "",
      durationMs: 0,
      sampleRate: 24000,
      status: "PENDING",
      costCredits: 4,
      createdAt: past,
      updatedAt: past,
    })
  );
  // Reject invalid segmentType enum
  await assertFails(
    pRef.collection("segments").doc("seg_0").update({
      segmentType: "VIDEO_CLIP",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sound Design Studio fields succeed on project and scene
  await assertSucceeds(
    pRef.update({
      sfxVolume: 0.55,
      duckingDepth: 0.78,
      fadeInMs: 1800,
      fadeOutMs: 2800,
      crossfadeMs: 1500,
      sceneTransitionStyle: "WHOOSH",
      autoMusicByScene: true,
      lastVoiceStemPath: "/data/voice.wav",
      lastMusicStemPath: "/data/music.wav",
      lastSfxStemPath: "/data/sfx.wav",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    pRef.collection("scenes").doc("scene_0").update({
      musicTrackId: "track_mystery_drone",
      sfxCueId: "sfx_thunder_distant",
      sfxVolumeOverride: 0.8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid sceneTransitionStyle enum and out-of-range crossfadeMs
  await assertFails(
    pRef.update({
      sceneTransitionStyle: "EXPLOSION_LASER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    pRef.update({
      crossfadeMs: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Multitrack Mastering Rack & non-destructive segment edit fields succeed
  await assertSucceeds(
    pRef.update({
      eqPreset: "BROADCAST_VOICE",
      eqLowGainDb: -1.5,
      eqMidGainDb: 3.0,
      eqHighGainDb: 2.0,
      compressorEnabled: true,
      compressorThresholdDb: -18.0,
      compressorRatio: 4.0,
      compressorMakeupDb: 3.5,
      loudnessNormEnabled: true,
      targetLufs: -16.0,
      segmentCrossfadeMs: 32,
      lastMasterLufs: -16.1,
      lastMasterPeakDb: -1.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    pRef.collection("segments").doc("seg_0").update({
      trimStartMs: 120,
      trimEndMs: 80,
      clipGainDb: 2.5,
      fadeInMs: 24,
      fadeOutMs: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid eqPreset and out-of-range clipGainDb
  await assertFails(
    pRef.update({
      eqPreset: "ALIEN_MEGA_BASS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    pRef.collection("segments").doc("seg_0").update({
      clipGainDb: 40.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Job terminal state lock blocks mutation after COMPLETED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 4000);
  const jobRef = aliceDb.collection("users").doc(ALICE_UID).collection("jobs").doc("job_1");

  await assertSucceeds(
    jobRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      jobType: "FULL_PRODUCTION",
      status: "QUEUED",
      progressPercent: 0,
      completedSegments: 0,
      totalSegments: 4,
      estimatedCredits: 16,
      actualCredits: 0,
      refundedCredits: 0,
      idempotencyKey: "idem_1",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(jobRef.update({ status: "COMPLETED", progressPercent: 100, updatedAt: new Date(Date.now() - 1000) }));
  // Cannot mutate completed job
  await assertFails(jobRef.update({ status: "FAILED", refundedCredits: 16, updatedAt: new Date(Date.now() - 500) }));
});

test("Admin config rejects spoofed unverified email; allows verified owner admin", async () => {
  const payload = {
    primaryAnalysisModel: "gemini-4-hydrogen",
    fallbackAnalysisModel: "gemini-3.5-flash-lite",
    primaryTtsModel: "gemini-3.1-flash-tts-preview",
    secondaryTtsModel: "gemini-3.8-flash-lite-tts",
    analysisCostCredits: 10,
    ttsCostPer100Chars: 4,
    freeStarterCredits: 500,
    premiumMonthlyCredits: 5000,
    defaultCloudRegion: "asia-south1",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Spoofed unverified admin email rejected
  const spoofDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("app_config").doc("default").set(payload));

  // Regular user rejected
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(aliceDb.collection("app_config").doc("default").set(payload));

  // Verified owner admin succeeds
  const adminDb = testEnv.authenticatedContext("owner_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("app_config").doc("default").set(payload));
});
