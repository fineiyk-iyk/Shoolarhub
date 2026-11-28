const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const LECTURER_UID = "lecturer_001";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";
const INST_ID = "inst_tech_01";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across private and catalog collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("courses").where("institutionId", "==", INST_ID).get());
  await assertFails(unauth.collection("payments").where("studentId", "==", ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Hacker",
      email: "hacker@example.com",
      role: "SUPER_ADMIN",
      accountStatus: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("First-admin bootstrap works once and blocks subsequent role escalation", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "firstadmin@uni.edu", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "firstadmin@uni.edu",
      role: "SUPER_ADMIN",
      createdAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("system_config").doc("bootstrap").set({
      claimedByUid: ADMIN_UID,
      claimedByEmail: "firstadmin@uni.edu",
      createdAt: now,
    })
  );

  // Another student cannot claim bootstrap or create an admin doc once bootstrap exists
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@uni.edu", email_verified: true }).firestore();
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@uni.edu",
      role: "SUPER_ADMIN",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@uni.edu",
      role: "SUPER_ADMIN",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Student profile registration, PII isolation, and role-tamper denial", async () => {
  const now = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@uni.edu", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@uni.edu", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Johnson",
      email: "alice@uni.edu",
      matricNumber: "CSC/2024/001",
      institutionId: INST_ID,
      role: "STUDENT",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's PII or list all users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Alice can update her own non-privilege profile fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: "300 Level",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot escalate her own role or accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "INSTITUTION_ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Assessment answer keys are hidden until student submits and answersReleased is true", async () => {
  const now = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("lecturer_roles").doc(LECTURER_UID).set({
      uid: LECTURER_UID,
      email: "prof@uni.edu",
      institutionId: INST_ID,
      createdAt: now,
    });
    await db.collection("assessments").doc("quiz_1").set({
      courseId: "csc101",
      courseCode: "CSC 101",
      institutionId: INST_ID,
      lecturerId: LECTURER_UID,
      assessmentTitle: "Week 1 Quiz",
      assessmentType: "QUIZ",
      questions: [{ id: "q1", prompt: "2+2?", type: "MCQ", options: ["3", "4"], marks: 5 }],
      durationMinutes: 15,
      totalMarks: 5,
      passMarks: 3,
      deadline: "2026-12-30",
      published: true,
      answersReleased: true,
      createdAt: now,
    });
    await db.collection("assessments").doc("quiz_1").collection("answer_keys").doc("main").set({
      assessmentId: "quiz_1",
      correctAnswers: { q1: "1" },
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Before submitting, Alice CANNOT read answer key
  await assertFails(
    aliceDb.collection("assessments").doc("quiz_1").collection("answer_keys").doc("main").get()
  );

  // Alice submits assessment with deterministic doc ID quiz_1_alice_student_1
  await assertSucceeds(
    aliceDb.collection("assessment_submissions").doc(`quiz_1_${ALICE_UID}`).set({
      assessmentId: "quiz_1",
      studentId: ALICE_UID,
      studentName: "Alice",
      courseId: "csc101",
      institutionId: INST_ID,
      lecturerId: LECTURER_UID,
      assessmentTitle: "Week 1 Quiz",
      assessmentType: "QUIZ",
      answers: { q1: "1" },
      totalMarks: 5,
      obtainedMarks: 0,
      status: "SUBMITTED",
      submittedAt: new Date(Date.now() - 1000),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // After terminal SUBMITTED, Alice CANNOT tamper with her answers
  await assertFails(
    aliceDb.collection("assessment_submissions").doc(`quiz_1_${ALICE_UID}`).update({
      answers: { q1: "0" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Alice CAN read answer key because she submitted and answersReleased == true
  await assertSucceeds(
    aliceDb.collection("assessments").doc("quiz_1").collection("answer_keys").doc("main").get()
  );
});

test("Payments cannot be self-verified by students; only admins can mark VERIFIED", async () => {
  const now = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "admin@uni.edu",
      role: "INSTITUTION_ADMIN",
      institutionId: INST_ID,
      createdAt: now,
    });
    await db.collection("payments").doc("pay_1").set({
      studentId: ALICE_UID,
      studentName: "Alice",
      institutionId: INST_ID,
      paymentType: "TUITION",
      paymentDescription: "First Semester Tuition Fee",
      amount: 150000,
      currency: "NGN",
      academicSession: "2026/2027",
      semester: "First Semester",
      paymentStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Student CANNOT self-mark VERIFIED
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").update({
      paymentStatus: "VERIFIED",
      paymentReference: "FAKE-REF-123",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student CAN submit reference -> AWAITING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_1").update({
      paymentReference: "PAYSTACK-REF-987654",
      paymentStatus: "AWAITING_VERIFICATION",
      paymentDate: "2026-11-27",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin CAN verify payment
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").update({
      paymentStatus: "VERIFIED",
      receiptUrl: "receipt://pay_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Results distinguish OFFICIAL vs PERSONAL_ESTIMATE and enforce ownership", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice can create PERSONAL_ESTIMATE in DRAFT
  await assertSucceeds(
    aliceDb.collection("results").doc("res_est_1").set({
      studentId: ALICE_UID,
      institutionId: INST_ID,
      courseId: "csc101",
      courseCode: "CSC 101",
      courseTitle: "Intro to CS",
      continuousAssessmentScore: 25,
      examinationScore: 55,
      totalScore: 80,
      grade: "A",
      gradePoint: 5.0,
      creditUnit: 3,
      academicSession: "2026/2027",
      semester: "First Semester",
      recordSource: "PERSONAL_ESTIMATE",
      publicationStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT create an OFFICIAL published result
  await assertFails(
    aliceDb.collection("results").doc("res_fake_official").set({
      studentId: ALICE_UID,
      institutionId: INST_ID,
      courseId: "csc101",
      courseCode: "CSC 101",
      courseTitle: "Intro to CS",
      continuousAssessmentScore: 30,
      examinationScore: 70,
      totalScore: 100,
      grade: "A",
      gradePoint: 5.0,
      creditUnit: 3,
      academicSession: "2026/2027",
      semester: "First Semester",
      recordSource: "OFFICIAL",
      publicationStatus: "PUBLISHED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query works, unfiltered fails, cross-user fails
  await assertSucceeds(aliceDb.collection("results").where("studentId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("results").get());
  await assertFails(bobDb.collection("results").where("studentId", "==", ALICE_UID).get());
});

test("User subcollections (reading_trackers, personal_notes, calendar_events) isolate per-user", async () => {
  const now = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reading_trackers").doc("rt_1").set({
      studentId: ALICE_UID,
      courseId: "csc101",
      courseCode: "CSC 101",
      readingTitle: "Chapter 1 Algorithms",
      goalType: "DAILY",
      targetPages: 30,
      completedPages: 15,
      completedChapters: 1,
      minutesSpent: 45,
      targetDate: "2026-11-30",
      progressPercentage: 50,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reading_trackers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reading_trackers").get());
});
