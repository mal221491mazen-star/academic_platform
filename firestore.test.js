const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const CLAIMS_ADMIN_UID = "claims_admin_002";
const HEAD_CS_UID = "head_cs_001";
const HEAD_IS_UID = "head_is_001";
const STUDENT_CS_Y2_UID = "student_cs_y2";
const STUDENT_CS_Y1_PENDING_UID = "student_cs_y1_pending";
const STUDENT_IS_Y2_UID = "student_is_y2";
const TAMPERED_ADMIN_UID = "tampered_admin_uid";
const TAMPERED_HEAD_UID = "tampered_head_uid";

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

    // Trusted server-only /admins registry (non-email admin identity)
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "server-admin@univ.edu",
      grantedBy: "OPERATOR_CLI_ADC",
      grantedAt: now,
    });

    // Authoritative /staff_roles registry (separated from client-writable /users)
    await db.collection("staff_roles").doc(HEAD_CS_UID).set({
      uid: HEAD_CS_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("staff_roles").doc(HEAD_IS_UID).set({
      uid: HEAD_IS_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_is"],
      active: true,
      assignedByUid: ADMIN_UID,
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
    await db.collection("users").doc(HEAD_IS_UID).set({
      uid: HEAD_IS_UID,
      displayName: "د. ريم رئيسة نظم المعلومات",
      studentNumber: "",
      role: "DEPARTMENT_HEAD",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_is"],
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

    // Tampered user profiles that claim SYSTEM_ADMIN or DEPARTMENT_HEAD inside /users
    // WITHOUT any corresponding /admins, /staff_roles, or Auth Custom Claims.
    await db.collection("users").doc(TAMPERED_ADMIN_UID).set({
      uid: TAMPERED_ADMIN_UID,
      displayName: "مستخدم متلاعب كمشرف",
      studentNumber: "20247777",
      role: "SYSTEM_ADMIN",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "YEAR_2",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(TAMPERED_HEAD_UID).set({
      uid: TAMPERED_HEAD_UID,
      displayName: "مستخدم متلاعب كرئيس قسم",
      studentNumber: "20248888",
      role: "DEPARTMENT_HEAD",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "YEAR_2",
      assignedDepartmentIds: ["dept_cs"],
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
  await assertFails(unauthDb.collection("tasks").where("active", "==", true).get());
  await assertFails(unauthDb.collection("regulations").where("active", "==", true).get());
  await assertFails(unauthDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("staff_roles").doc(HEAD_CS_UID).get());
  await assertFails(unauthDb.collection("users").doc("unauth").set({ uid: "unauth" }));
});

test("Trusted admin bootstrap & role separation: profile fields cannot grant admin/staff privileges", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);

  // 1. Even the bootstrapped owner email CANNOT self-create /users/{uid} with SYSTEM_ADMIN or APPROVED!
  const bootstrapOwnerDb = testEnv
    .authenticatedContext("boot_owner_uid", {
      email: "maz719alhajouri@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertFails(
    bootstrapOwnerDb.collection("users").doc("boot_owner_uid").set({
      uid: "boot_owner_uid",
      displayName: "المالك",
      studentNumber: "",
      role: "SYSTEM_ADMIN",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Baseline unprivileged profile creation succeeds
  await assertSucceeds(
    bootstrapOwnerDb.collection("users").doc("boot_owner_uid").set({
      uid: "boot_owner_uid",
      displayName: "المالك",
      studentNumber: "",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Tampered /users/{uid} with role: "SYSTEM_ADMIN" grants ZERO admin or dept-head authority
  const tamperedAdminDb = testEnv.authenticatedContext(TAMPERED_ADMIN_UID).firestore();
  await assertFails(tamperedAdminDb.collection("users").get());
  await assertFails(tamperedAdminDb.collection("staff_roles").get());
  await assertFails(
    tamperedAdminDb.collection("colleges").doc("col_hack").set({
      nameAr: "كلية مزيفة",
      active: true,
      sortOrder: 9,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    tamperedAdminDb.collection("staff_roles").doc(TAMPERED_ADMIN_UID).set({
      uid: TAMPERED_ADMIN_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: TAMPERED_ADMIN_UID,
      updatedAt: now,
    })
  );

  // 3. Tampered /users/{uid} with role: "DEPARTMENT_HEAD" and assignedDepartmentIds: ["dept_cs"]
  // WITHOUT /staff_roles or custom claims grants ZERO dept-head authority
  const tamperedHeadDb = testEnv.authenticatedContext(TAMPERED_HEAD_UID).firestore();
  await assertFails(
    tamperedHeadDb.collection("users").where("departmentId", "==", "dept_cs").get()
  );
  await assertFails(
    tamperedHeadDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // 4. Nobody (even SYSTEM_ADMIN) can read or write server-only /admins/{uid}
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertFails(adminDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(adminDb.collection("admins").get());
  await assertFails(
    adminDb.collection("admins").doc("new_admin").set({ uid: "new_admin" })
  );

  // 5. Verified /admins/{uid} OR custom claim { admin: true } acts as SYSTEM_ADMIN,
  // can assign DEPARTMENT_HEAD via /staff_roles, but CANNOT assign SYSTEM_ADMIN via client SDK.
  await assertSucceeds(
    adminDb.collection("staff_roles").doc(STUDENT_CS_Y2_UID).set({
      uid: STUDENT_CS_Y2_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminDb.collection("staff_roles").doc(STUDENT_CS_Y2_UID).set({
      uid: STUDENT_CS_Y2_UID,
      role: "SYSTEM_ADMIN",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      role: "SYSTEM_ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Custom-claim admin without /admins/{uid} doc works as SYSTEM_ADMIN
  const claimsAdminDb = testEnv
    .authenticatedContext(CLAIMS_ADMIN_UID, { admin: true, role: "SYSTEM_ADMIN" })
    .firestore();
  await assertSucceeds(
    claimsAdminDb.collection("colleges").doc("col_med").set({
      nameAr: "كلية الطب",
      active: true,
      sortOrder: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Students cannot self-promote, self-approve, change affiliation silently, or write /staff_roles", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const newStudentDb = testEnv
    .authenticatedContext("new_stu_1", { email: "stu@univ.edu", email_verified: true })
    .firestore();

  // Attempting to self-assign DEPARTMENT_HEAD, SYSTEM_ADMIN, or APPROVED on create fails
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

  // Student cannot self-approve, self-promote, or add ghost field
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").update({
      role: "DEPARTMENT_HEAD",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    newStudentDb.collection("users").doc("new_stu_1").update({
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    newStudentDb.collection("staff_roles").doc("new_stu_1").set({
      uid: "new_stu_1",
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: "new_stu_1",
      updatedAt: pastDate(1000),
    })
  );

  // Approved student changing affiliation MUST reset verificationStatus to PENDING
  const approvedStuDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  await assertFails(
    approvedStuDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      departmentId: "dept_is",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    approvedStuDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      departmentId: "dept_is",
      verificationStatus: "PENDING",
      updatedAt: pastDate(1000),
    })
  );
});

test("Department heads cannot manage another department or touch staff/admin accounts", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();

  // CS Head can list and approve student in dept_cs
  await assertSucceeds(csHeadDb.collection("users").where("departmentId", "==", "dept_cs").get());
  await assertSucceeds(
    csHeadDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // CS Head CANNOT list, approve, or suspend students in dept_is
  await assertFails(csHeadDb.collection("users").where("departmentId", "==", "dept_is").get());
  await assertFails(
    csHeadDb.collection("users").doc(STUDENT_IS_Y2_UID).update({
      verificationStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );

  // CS Head CANNOT manage posts, schedules, regulations, or tasks in dept_is
  await assertFails(
    csHeadDb.collection("course_schedules").doc("sched_is_hack").set({
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "YEAR_2",
      dayOfWeek: "MONDAY",
      startTime: "09:00",
      endTime: "10:30",
      courseCode: "IS201",
      courseName: "تحليل النظم",
      instructorName: "د. متطفل",
      room: "قاعة 101",
      sessionType: "LECTURE",
      notes: "",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("regulations").doc("reg_is_hack").set({
      title: "لائحة غير مصرحة لقسم آخر",
      description: "محاولة إنشاء لائحة في قسم نظم المعلومات.",
      documentCode: "REG-IS-HACK",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_is",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "is_hack.pdf",
      fileSizeBytes: 120000,
      pdfUrl: "",
      articleHighlights: "غير مصرح.",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("tasks").doc("task_is_hack").set({
      title: "مهمة غير مصرحة لقسم آخر",
      description: "محاولة إنشاء مهمة في قسم نظم المعلومات.",
      courseCode: "IS201",
      courseName: "تحليل النظم",
      taskType: "ASSIGNMENT",
      priority: "HIGH",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_is|year:YEAR_2",
      dueAtMillis: Date.now() + 86_400_000,
      points: 10,
      instructorName: "د. خالد",
      submissionMethod: "PDF",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head CANNOT suspend System Admin or escalate roles
  await assertFails(
    csHeadDb.collection("users").doc(ADMIN_UID).update({
      verificationStatus: "SUSPENDED",
      updatedAt: pastDate(1000),
    })
  );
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

test("Students cannot read posts outside their approved department, major, year, or status", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const isHeadDb = testEnv.authenticatedContext(HEAD_IS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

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

  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_cs_y1").set({
      title: "إعلان خاص بالسنة الأولى",
      content: "محتوى موجه لطلبة السنة الأولى فقط في علوم الحاسوب.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_1",
      audienceKey: "dept:dept_cs|year:YEAR_1",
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

  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_cs_se_y2").set({
      title: "إعلان خاص بتخصص هندسة البرمجيات",
      content: "محتوى موجه لتخصص هندسة البرمجيات وليس الذكاء الاصطناعي.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_se",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|major:major_se|year:YEAR_2",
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

  await assertSucceeds(
    isHeadDb.collection("posts").doc("post_is_y2").set({
      title: "إعلان قسم نظم المعلومات",
      content: "إعلان خاص بطلبة نظم المعلومات السنة الثانية.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_is|year:YEAR_2",
      attachments: [],
      notifyAudience: false,
      createdByUid: HEAD_IS_UID,
      createdByName: "د. ريم رئيسة نظم المعلومات",
      updatedByUid: HEAD_IS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Approved CS Y2 (major_ai) student can read post_cs_y2, NOT Y1, major_se, DRAFT, or IS posts
  const csY2Keys = [
    "dept:dept_cs",
    "dept:dept_cs|major:major_ai",
    "dept:dept_cs|year:YEAR_2",
    "dept:dept_cs|major:major_ai|year:YEAR_2",
  ];
  const csPostSnap = await assertSucceeds(
    csY2Db.collection("posts").where("status", "==", "PUBLISHED").where("audienceKey", "in", csY2Keys).get()
  );
  assert.equal(csPostSnap.size, 1);

  await assertFails(csY2Db.collection("posts").doc("post_cs_y1").get());
  await assertFails(csY2Db.collection("posts").doc("post_cs_se_y2").get());
  await assertFails(csY2Db.collection("posts").doc("post_cs_draft").get());
  await assertFails(csY2Db.collection("posts").doc("post_is_y2").get());
  await assertFails(csY2Db.collection("posts").get());

  // Pending student & IS student cannot read CS posts
  await assertFails(csY1PendingDb.collection("posts").doc("post_cs_y2").get());
  await assertFails(csY1PendingDb.collection("posts").doc("post_cs_y1").get());
  await assertFails(isY2Db.collection("posts").doc("post_cs_y2").get());
  await assertFails(
    isY2Db.collection("posts").where("status", "==", "PUBLISHED").where("audienceKey", "in", csY2Keys).get()
  );
});

test("Anti-forgery: audienceKey mismatches, forged notification targets, malicious attachments, and forged audit_logs fail", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(4000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();

  // Seed legitimate PUBLISHED post and DRAFT post in dept_cs
  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_pub_cs").set({
      title: "منشور رسمي معتمد",
      content: "تفاصيل الإعلان الرسمي لطلبة علوم الحاسوب.",
      category: "ANNOUNCEMENT",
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
  await assertSucceeds(
    csHeadDb.collection("posts").doc("post_draft_cs").set({
      title: "مسودة داخلية",
      content: "نص مسودة لم يُنشر بعد.",
      category: "ANNOUNCEMENT",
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

  // 1. Forged audienceKey on post or task fails
  await assertFails(
    csHeadDb.collection("posts").doc("post_bad_audience").set({
      title: "محاولة تزوير جمهور",
      content: "منشور برمز جمهور مزور.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_1",
      audienceKey: "dept:dept_is|year:YEAR_2",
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
  await assertFails(
    csHeadDb.collection("tasks").doc("task_bad_audience").set({
      title: "مهمة برمز جمهور مزور",
      description: "تزوير جمهور المهمة.",
      courseCode: "CS201",
      courseName: "هياكل البيانات",
      taskType: "ASSIGNMENT",
      priority: "HIGH",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_is",
      dueAtMillis: Date.now() + 86_400_000,
      points: 10,
      instructorName: "د. خالد",
      submissionMethod: "PDF",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Malicious second attachment element [1] fails
  await assertFails(
    csHeadDb.collection("posts").doc("post_bad_att").set({
      title: "مرفق ضار",
      content: "يحتوي مرفقًا ثانيًا غير صالح.",
      category: "DOCUMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [
        {
          fileName: "ok.pdf",
          mimeType: "application/pdf",
          sizeBytes: 1024,
          urlOrReference: "https://example.com/ok.pdf",
        },
        {
          fileName: "xss.pdf",
          mimeType: "application/pdf",
          sizeBytes: 1024,
          urlOrReference: "javascript:alert(1)",
        },
      ],
      notifyAudience: false,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // 3. Forged notification targets fail:
  // (a) Non-existent postId
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_ghost").set({
      postId: "non_existent_post",
      title: "إشعار مزيف",
      body: "هدف غير موجود",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  // (b) DRAFT postId
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_draft").set({
      postId: "post_draft_cs",
      title: "إشعار لمسودة",
      body: "مسودة لم تنشر",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  // (c) Mismatched audienceKey vs parent post
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_mismatch_audience").set({
      postId: "post_pub_cs",
      title: "إشعار بجمهور مختلف",
      body: "تزوير الجمهور المستهدف",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  // (d) Mismatched category vs parent post
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_mismatch_cat").set({
      postId: "post_pub_cs",
      title: "إشعار بتصنيف مختلف",
      body: "تزوير التصنيف",
      category: "TASK",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  // (e) Legitimate notification targeting PUBLISHED post succeeds, but update fails
  await assertSucceeds(
    csHeadDb.collection("notifications").doc("notif_valid").set({
      postId: "post_pub_cs",
      title: "إعلان رسمي",
      body: "تفاصيل الإعلان الرسمي",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_valid").update({ title: "تعديل" })
  );
  await assertFails(
    csY2Db.collection("notifications").doc("notif_stu").set({
      postId: "post_pub_cs",
      title: "طالب يحاول الإشعار",
      body: "غير مصرح",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: STUDENT_CS_Y2_UID,
      createdAt: now,
    })
  );

  // 4. Forged audit_logs fail:
  // (a) Student writing audit log
  await assertFails(
    csY2Db.collection("audit_logs").doc("log_stu").set({
      action: "POST_CREATED_PUBLISHED",
      actorUid: STUDENT_CS_Y2_UID,
      actorName: "أحمد طالب معتمد",
      departmentId: "dept_cs",
      targetType: "POST",
      targetId: "post_pub_cs",
      summary: "تزوير سجل",
      createdAt: now,
    })
  );
  // (b) Dept Head spoofing another actorUid or mismatched actorName
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_spoof_uid").set({
      action: "POST_CREATED_PUBLISHED",
      actorUid: ADMIN_UID,
      actorName: "مشرف النظام",
      departmentId: "dept_cs",
      targetType: "POST",
      targetId: "post_pub_cs",
      summary: "تزوير هوية المنفذ",
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_spoof_name").set({
      action: "POST_CREATED_PUBLISHED",
      actorUid: HEAD_CS_UID,
      actorName: "مشرف النظام المزيف",
      departmentId: "dept_cs",
      targetType: "POST",
      targetId: "post_pub_cs",
      summary: "تزوير اسم المنفذ",
      createdAt: now,
    })
  );
  // (c) Dept Head targeting SYSTEM or another department or USER in dept_is
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_sys").set({
      action: "ADMIN_BOOTSTRAPPED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "SYSTEM",
      targetType: "SYSTEM",
      targetId: HEAD_CS_UID,
      summary: "تزوير سجل نظام",
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_other_dept").set({
      action: "POST_CREATED_PUBLISHED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "dept_is",
      targetType: "POST",
      targetId: "post_is_y2",
      summary: "تزوير سجل قسم آخر",
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_cross_user").set({
      action: "STUDENT_SUSPENDED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "dept_cs",
      targetType: "USER",
      targetId: STUDENT_IS_Y2_UID,
      summary: "تزوير سجل لطالب في قسم آخر",
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("audit_logs").doc("log_bad_target_type").set({
      action: "DEPARTMENT_EDITED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "dept_cs",
      targetType: "SYSTEM",
      targetId: "col_eng",
      summary: "نوع هدف غير مصرح لرئيس القسم",
      createdAt: now,
    })
  );
  // (d) Valid audit log succeeds and is strictly immutable
  await assertSucceeds(
    csHeadDb.collection("audit_logs").doc("log_valid").set({
      action: "POST_CREATED_PUBLISHED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "dept_cs",
      targetType: "POST",
      targetId: "post_pub_cs",
      summary: "نشر منشور رسمي",
      createdAt: now,
    })
  );
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertFails(adminDb.collection("audit_logs").doc("log_valid").update({ summary: "تعديل" }));
  await assertFails(adminDb.collection("audit_logs").doc("log_valid").delete());
});

test("University & department regulations isolate PDFs by audience and validate file metadata", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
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
      pdfUrl: "https://univ.example.edu/regulations/uni_bylaws.pdf",
      articleHighlights: "المادة 1: نسبة الحضور 75%.",
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head creates an active DEPARTMENT regulation and an inactive draft regulation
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
  await assertSucceeds(
    csHeadDb.collection("regulations").doc("reg_cs_inactive").set({
      title: "لائحة غير مفعلة",
      description: "لائحة مؤرشفة لا يجب أن تظهر للطلاب.",
      documentCode: "REG-CS-OLD",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      academicLevel: "YEAR_2",
      versionLabel: "2024",
      fileName: "cs_old.pdf",
      fileSizeBytes: 150000,
      pdfUrl: "",
      articleHighlights: "ملغاة.",
      active: false,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject non-PDF filename or javascript: pdfUrl
  await assertFails(
    csHeadDb.collection("regulations").doc("reg_bad_ext").set({
      title: "ملف تنفيذي غير مسموح",
      description: "محاولة تمرير امتداد غير PDF.",
      documentCode: "REG-BAD-1",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "malware.apk",
      fileSizeBytes: 120000,
      pdfUrl: "",
      articleHighlights: "مرفوض.",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("regulations").doc("reg_bad_url").set({
      title: "رابط غير آمن",
      description: "محاولة تمرير رابط javascript.",
      documentCode: "REG-BAD-2",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "safe.pdf",
      fileSizeBytes: 120000,
      pdfUrl: "javascript:alert(1)",
      articleHighlights: "مرفوض.",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // CS Head CANNOT create or delete UNIVERSITY regulations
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
  await assertFails(csHeadDb.collection("regulations").doc("reg_uni_1").delete());

  // Approved CS student reads active university + active CS regulations ONLY
  const csSnap = await assertSucceeds(
    csY2Db.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_cs"])
      .get()
  );
  assert.equal(csSnap.size, 2);
  await assertFails(csY2Db.collection("regulations").doc("reg_cs_inactive").get());

  // Approved IS student CANNOT read CS regulation PDFs metadata
  const isSnap = await assertSucceeds(
    isY2Db.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_is"])
      .get()
  );
  assert.equal(isSnap.size, 1);
  await assertFails(isY2Db.collection("regulations").doc("reg_cs_y2").get());

  // Pending student CANNOT read any regulations
  await assertFails(
    csY1PendingDb.collection("regulations")
      .where("active", "==", true)
      .where("departmentId", "in", ["", "dept_cs"])
      .get()
  );
});

test("Academic tasks isolate by audienceKey and enforce per-user completion markers", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(3000);
  const dueSoon = Date.now() + 86_400_000;
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csY2Db = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const csY1PendingDb = testEnv.authenticatedContext(STUDENT_CS_Y1_PENDING_UID).firestore();
  const isY2Db = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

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
  await assertSucceeds(
    csHeadDb.collection("tasks").doc("task_cs101_hw1").set({
      title: "تكليف السنة الأولى",
      description: "مقدمة البرمجة لطلبة السنة الأولى فقط.",
      courseCode: "CS101",
      courseName: "مقدمة البرمجة",
      taskType: "ASSIGNMENT",
      priority: "MEDIUM",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "YEAR_1",
      audienceKey: "dept:dept_cs|year:YEAR_1",
      dueAtMillis: dueSoon,
      points: 10,
      instructorName: "د. خالد",
      submissionMethod: "رفع PDF",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      createdAt: now,
      updatedAt: now,
    })
  );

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
  assert.equal(csSnap.size, 1);

  // Student CANNOT read YEAR_1 task, pending student & IS student CANNOT read CS Y2 task
  await assertFails(csY2Db.collection("tasks").doc("task_cs101_hw1").get());
  await assertFails(csY1PendingDb.collection("tasks").doc("task_cs201_hw1").get());
  await assertFails(isY2Db.collection("tasks").doc("task_cs201_hw1").get());

  // Student CANNOT mutate shared task doc
  await assertFails(
    csY2Db.collection("tasks").doc("task_cs201_hw1").update({
      active: false,
      updatedAt: pastDate(500),
    })
  );

  // Student CAN toggle their own completion marker, NOT another student's
  await assertSucceeds(
    csY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").set({
      taskId: "task_cs201_hw1",
      completedAt: now,
    })
  );
  await assertSucceeds(
    csY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").delete()
  );
  await assertFails(
    isY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").doc("task_cs201_hw1").set({
      taskId: "task_cs201_hw1",
      completedAt: now,
    })
  );
  await assertFails(
    isY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("completed_tasks").get()
  );
});

test("Storage rules mirror Firestore audience, department, MIME, and trusted role invariants", () => {
  const storageRules = fs.readFileSync("./storage.rules", "utf8");
  assert.match(storageRules, /match \/\{allPaths=\*\*\}\s*\{\s*allow read, write: if false;/);
  assert.match(storageRules, /\/databases\/ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd\/documents\/\$\(path\)/);
  assert.match(storageRules, /match \/regulations\/university\/\{regulationId\}\/\{fileName\}/);
  assert.match(storageRules, /match \/regulations\/departments\/\{departmentId\}\/\{regulationId\}\/\{fileName\}/);
  assert.match(storageRules, /match \/posts\/\{departmentId\}\/\{postId\}\/\{fileName\}/);
  assert.match(storageRules, /match \/tasks\/\{departmentId\}\/\{taskId\}\/\{fileName\}/);
  assert.match(storageRules, /request\.resource\.contentType == 'application\/pdf'/);
  assert.match(storageRules, /20 \* 1024 \* 1024/);
  assert.match(storageRules, /10 \* 1024 \* 1024/);
  assert.doesNotMatch(storageRules, /currentUserData\(\)\.role/);
  assert.doesNotMatch(storageRules, /currentUserData\(\)\.assignedDepartmentIds/);
});
