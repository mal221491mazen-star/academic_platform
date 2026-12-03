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
const HEAD_CS_UID = "head_cs_001";
const STUDENT_CS_Y2_UID = "student_cs_y2";
const STUDENT_CS_Y1_PENDING_UID = "student_cs_y1_pending";
const STUDENT_IS_Y2_UID = "student_is_y2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 10000) {
  return new Date(Date.now() - msOffset);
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

async function seedActorsAndCatalog() {
  const now = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("colleges").doc("col_eng").set({
      nameAr: "كلية الهندسة وتقنية المعلومات",
      nameEn: "College of Engineering & IT",
      active: true,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("departments").doc("dept_cs").set({
      collegeId: "col_eng",
      nameAr: "قسم علوم الحاسوب",
      nameEn: "Computer Science",
      code: "CS",
      active: true,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("departments").doc("dept_is").set({
      collegeId: "col_eng",
      nameAr: "قسم نظم المعلومات",
      nameEn: "Information Systems",
      code: "IS",
      active: true,
      sortOrder: 2,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "مشرف النظام",
      studentNumber: "",
      role: "SYSTEM_ADMIN",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(HEAD_CS_UID).set({
      uid: HEAD_CS_UID,
      displayName: "د. خالد رئيس القسم",
      studentNumber: "",
      role: "DEPARTMENT_HEAD",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_CS_Y2_UID).set({
      uid: STUDENT_CS_Y2_UID,
      displayName: "أحمد طالب معتمد",
      studentNumber: "20240101",
      role: "STUDENT",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "YEAR_2",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).set({
      uid: STUDENT_CS_Y1_PENDING_UID,
      displayName: "سارة طالبة قيد المراجعة",
      studentNumber: "20250202",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "YEAR_1",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_IS_Y2_UID).set({
      uid: STUDENT_IS_Y2_UID,
      displayName: "منى طالبة نظم معلومات",
      studentNumber: "20240999",
      role: "STUDENT",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "YEAR_2",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedActorsAndCatalog();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("colleges").where("active", "==", true).get());
  await assertFails(unauthDb.collection("posts").where("status", "==", "PUBLISHED").get());
  await assertFails(unauthDb.collection("users").doc("unauth").set({ uid: "unauth" }));
});

test("AC-001/AC-011: Student registration enforces STUDENT+PENDING and blocks privilege escalation", async () => {
  const now = pastDate(5000);
  const newStudentDb = testEnv.authenticatedContext("new_stu_1", { email: "stu@univ.edu", email_verified: true }).firestore();

  // Attempting to self-assign DEPARTMENT_HEAD or APPROVED fails
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").set({
      uid: "new_stu_1",
      displayName: "طالب جديد",
      studentNumber: "20260001",
      role: "DEPARTMENT_HEAD",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "YEAR_1",
      assignedDepartmentIds: ["dept_cs"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid student registration succeeds with PENDING + STUDENT
  await assertSucceeds(
    newStudentDb.collection("users").doc("new_stu_1").set({
      uid: "new_stu_1",
      displayName: "طالب جديد",
      studentNumber: "20260001",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "YEAR_1",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot self-approve or add ghost field
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").update({
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("FR-003/FR-022/AC-003: Dept head can approve students in assigned dept only, not other depts or roles", async () => {
  await seedActorsAndCatalog();
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();

  // CS Head can list and approve student in dept_cs
  await assertSucceeds(csHeadDb.collection("users").where("departmentId", "==", "dept_cs").get());
  await assertSucceeds(
    csHeadDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // CS Head CANNOT approve or list students in dept_is
  await assertFails(csHeadDb.collection("users").where("departmentId", "==", "dept_is").get());
  await assertFails(
    csHeadDb.collection("users").doc(STUDENT_IS_Y2_UID).update({
      verificationStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );

  // CS Head CANNOT escalate own role or change student role
  await assertFails(
    csHeadDb.collection("users").doc(HEAD_CS_UID).update({
      role: "SYSTEM_ADMIN",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    csHeadDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      role: "DEPARTMENT_HEAD",
      updatedAt: pastDate(1000),
    })
  );
});

test("AC-004/AC-005/AC-006: Audience routing, draft hiding, and pending student blocking", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // CS Head publishes post for dept_cs YEAR_2
  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_cs_y2").set({
      title: "جدول اختبارات السنة الثانية",
      content: "تفاصيل جدول اختبارات منتصف الفصل لقسم علوم الحاسوب.",
      category: "SCHEDULE",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      attachments: [],
      notifyAudience: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // CS Head saves a DRAFT post
  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_cs_draft").set({
      title: "مسودة لائحة جديدة",
      content: "نص مسودة لائحة المشاريع الطلابية.",
      category: "REGULATION",
      status: "DRAFT",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: false,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head CANNOT publish into dept_is
  await assertFails(
    csHeadDb.collection("posts").doc("post_is_hack").set({
      title: "منشور غير مصرح",
      content: "محاولة نشر في قسم آخر",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_is",
      attachments: [],
      notifyAudience: false,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Approved CS Year 2 student queries matching audienceKeys -> SUCCEEDS
  const csY2Keys = [
    "dept:dept_cs",
    "dept:dept_cs|major:major_ai",
    "dept:dept_cs|year:YEAR_2",
    "dept:dept_cs|major:major_ai|year:YEAR_2",
  ];
  await assertSucceeds(
    csY2Db.collection("posts").where("status", "==", "PUBLISHED").where("audienceKey", "in", csY2Keys).get()
  );

  // Approved CS Year 2 student CANNOT get DRAFT post directly
  await assertFails(csY2Db.collection("posts").doc("post_cs_draft").get());

  // Approved CS Year 2 student CANNOT query unfiltered posts
  await assertFails(csY2Db.collection("posts").get());

  // Pending student CANNOT read published CS posts (even with valid keys)
  const csY1Keys = [
    "dept:dept_cs",
    "dept:dept_cs|major:major_ai",
    "dept:dept_cs|year:YEAR_1",
    "dept:dept_cs|major:major_ai|year:YEAR_1",
  ];
  await assertFails(
    csY1PendingDb.collection("posts").where("status", "==", "PUBLISHED").where("audienceKey", "in", csY1Keys).get()
  );
  await assertFails(csY1PendingDb.collection("posts").doc("post_cs_y2").get());

  // Approved IS student CANNOT read CS post directly or via query
  await assertFails(isY2Db.collection("posts").doc("post_cs_y2").get());
  await assertFails(
    isY2Db.collection("posts").where("status", "==", "PUBLISHED").where("audienceKey", "in", csY2Keys).get()
  );
});

test("PII Isolation & Email Spoofing Protection", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const stuDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const otherStuDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // Owner writes private contact email
  await assertSucceeds(
    stuDb.collection("users").doc(STUDENT_CS_Y2_UID).collection("private").doc("contact").set({
      email: "ahmed@univ.edu",
      updatedAt: now,
    })
  );

  // Other student or Dept Head cannot read private PII
  await assertFails(
    otherStuDb.collection("users").doc(STUDENT_CS_Y2_UID).collection("private").doc("contact").get()
  );
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  await assertFails(
    csHeadDb.collection("users").doc(STUDENT_CS_Y2_UID).collection("private").doc("contact").get()
  );

  // Email spoofing with email_verified: false cannot gain admin privileges
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: "maz719alhajouri@gmail.com", email_verified: false })
    .firestore();
  await assertFails(
    spoofedAdminDb.collection("colleges").doc("col_hack").set({
      nameAr: "كلية مزيفة",
      active: true,
      sortOrder: 9,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Weekly course schedules allow dept filtering for approved students and block cross-dept or pending access", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  await assertSucceeds(
    csHeadDb.collection("course_schedules").doc("sched_cs201").set({
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "YEAR_2",
      dayOfWeek: "SUNDAY",
      startTime: "08:30",
      endTime: "10:00",
      courseCode: "CS201",
      courseName: "هياكل البيانات",
      instructorName: "د. أحمد المنصور",
      room: "قاعة 204",
      sessionType: "LECTURE",
      notes: "",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Approved CS student can query active CS schedule entries (to filter by year or program)
  await assertSucceeds(
    csY2Db.collection("course_schedules")
      .where("departmentId", "==", "dept_cs")
      .where("active", "==", true)
      .get()
  );

  // Pending student CANNOT read department schedule entries
  await assertFails(
    csY1PendingDb.collection("course_schedules")
      .where("departmentId", "==", "dept_cs")
      .where("active", "==", true)
      .get()
  );

  // Cross-department student CANNOT read CS schedule entries
  await assertFails(
    isY2Db.collection("course_schedules")
      .where("departmentId", "==", "dept_cs")
      .where("active", "==", true)
      .get()
  );

  // Student CANNOT create or delete schedule entries
  await assertFails(
    csY2Db.collection("course_schedules").doc("sched_cs201").delete()
  );
});

test("University & department regulations allow scoped reads and enforce academic staff write boundaries", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "maz719alhajouri@gmail.com", email_verified: true }).firestore();
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // Admin creates a UNIVERSITY regulation
  await assertSucceeds(
    adminDb.collection("regulations").doc("reg_uni_1").set({
      title: "اللائحة الأكاديمية العامة",
      description: "ضوابط الدراسة والاختبارات على مستوى الجامعة.",
      documentCode: "REG-UNI-01",
      scope: "UNIVERSITY",
      collegeId: "col_eng",
      departmentId: "",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "uni_bylaws.pdf",
      fileSizeBytes: 240000,
      pdfUrl: "",
      articleHighlights: "المادة 1: نسبة الحضور 75%.",
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head creates a DEPARTMENT regulation for dept_cs YEAR_2
  await assertSucceeds(
    csHeadDb.collection("regulations").doc("reg_cs_y2").set({
      title: "لائحة السنة الثانية بقسم علوم الحاسوب",
      description: "المتطلبات السابقة والمشاريع العملية للسنة الثانية.",
      documentCode: "REG-CS-Y2",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      academicLevel: "YEAR_2",
      versionLabel: "2026",
      fileName: "cs_y2.pdf",
      fileSizeBytes: 180000,
      pdfUrl: "",
      articleHighlights: "يشترط اجتياز البرمجة المهيكلة.",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head CANNOT create a UNIVERSITY regulation
  await assertFails(
    csHeadDb.collection("regulations").doc("reg_uni_hack").set({
      title: "لائحة جامعة غير مصرحة",
      description: "محاولة إنشاء لائحة جامعة من رئيس قسم.",
      documentCode: "REG-HACK",
      scope: "UNIVERSITY",
      collegeId: "col_eng",
      departmentId: "",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "hack.pdf",
      fileSizeBytes: 100000,
      pdfUrl: "",
      articleHighlights: "غير مصرح.",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Approved CS student can list university + CS regulations
  const csSnap = await assertSucceeds(
    csY2Db.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_cs"])
      .get()
  );
  if (csSnap.size !== 2) {
    throw new Error(`Expected 2 regulations for CS student, got ${csSnap.size}`);
  }

  // Approved IS student can read university + IS regulations, but NOT CS regulation
  const isSnap = await assertSucceeds(
    isY2Db.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_is"])
      .get()
  );
  if (isSnap.size !== 1) {
    throw new Error(`Expected 1 regulation for IS student, got ${isSnap.size}`);
  }
  await assertFails(isY2Db.collection("regulations").doc("reg_cs_y2").get());

  // Pending student CANNOT read any regulations
  await assertFails(
    csY1PendingDb.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_cs"])
      .get()
  );

  // Student CANNOT delete regulations
  await assertFails(csY2Db.collection("regulations").doc("reg_cs_y2").delete());
});

test("Academic tasks allow audience-scoped reads and per-user completion markers only", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const dueSoon = Date.now() + 86_400_000;
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // CS Head creates a task assignment for dept_cs YEAR_2
  await assertSucceeds(
    csHeadDb.collection("tasks").doc("task_cs201_hw1").set({
      title: "تسليم التكليف الأول: هياكل البيانات",
      description: "تطبيق القوائم المترابطة والمكدسات مع الاختبارات الوحدوية.",
      courseCode: "CS201",
      courseName: "هياكل البيانات",
      taskType: "ASSIGNMENT",
      priority: "HIGH",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      dueAtMillis: dueSoon,
      points: 15,
      instructorName: "د. أحمد المنصور",
      submissionMethod: "رفع PDF عبر البوابة",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Approved CS Year 2 student can list matching tasks
  const csY2Keys = [
    "dept:dept_cs",
    "dept:dept_cs|major:major_ai",
    "dept:dept_cs|year:YEAR_2",
    "dept:dept_cs|major:major_ai|year:YEAR_2",
  ];
  const csSnap = await assertSucceeds(
    csY2Db.collection("tasks")
      .where("active", "==", true)
      .where("audienceKey", "in", csY2Keys)
      .get()
  );
  if (csSnap.size !== 1) {
    throw new Error(`Expected 1 task for CS Y2 student, got ${csSnap.size}`);
  }

  // Approved CS Year 2 student CANNOT mutate the shared task document directly
  await assertFails(
    csY2Db.collection("tasks").doc("task_cs201_hw1").update({
      active: false,
      updatedAt: pastDate(500),
    })
  );

  // Approved CS Year 2 student CAN mark & unmark completion in their own completed_tasks subcollection
  await assertSucceeds(
    csY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").set({
      taskId: "task_cs201_hw1",
      completedAt: now,
    })
  );
  await assertSucceeds(
    csY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").delete()
  );

  // Cross-user student CANNOT mark or read another student's completed_tasks
  await assertFails(
    isY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").set({
      taskId: "task_cs201_hw1",
      completedAt: now,
    })
  );
  await assertFails(
    isY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").get()
  );

  // Pending student and cross-department student CANNOT read dept_cs tasks
  await assertFails(
    csY1PendingDb.collection("tasks").doc("task_cs201_hw1").get()
  );
  await assertFails(
    isY2Db.collection("tasks").doc("task_cs201_hw1").get()
  );
});

