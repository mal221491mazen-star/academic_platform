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

  // Approved student CANNOT silently change affiliation directly on /users/{uid}; must remain locked
  const approvedStuDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  await assertFails(
    approvedStuDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      departmentId: "dept_is",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    approvedStuDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      departmentId: "dept_is",
      verificationStatus: "PENDING",
      updatedAt: pastDate(1000),
    })
  );
  // Approved student CAN update displayName / notification preferences on /users/{uid}
  await assertSucceeds(
    approvedStuDb.collection("users").doc(STUDENT_CS_Y2_UID).update({
      notificationsEnabled: false,
      updatedAt: pastDate(1000),
    })
  );
  // Unapproved (PENDING) student CAN update pending affiliation before approval
  await assertSucceeds(
    newStudentDb.collection("users").doc("new_stu_1").update({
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

  // Department head CAN notify students about an active task; forged category/audience fails
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_task_bad_cat").set({
      postId: "task_cs201_hw1",
      title: "تصنيف مزيف لمهمة",
      body: "يجب أن يكون TASK",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  await assertFails(
    csHeadDb.collection("notifications").doc("notif_task_bad_aud").set({
      postId: "task_cs201_hw1",
      title: "جمهور مزيف لمهمة",
      body: "تزوير الجمهور",
      category: "TASK",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    csHeadDb.collection("notifications").doc("notif_task_cs201").set({
      postId: "task_cs201_hw1",
      title: "مهمة جديدة: تسليم التكليف الأول",
      body: "هياكل البيانات • موعد التسليم قريب",
      category: "TASK",
      departmentId: "dept_cs",
      audienceKey: "dept:dept_cs|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(csY2Db.collection("notifications").doc("notif_task_cs201").get());
  await assertSucceeds(
    csY2Db.collection("users").doc(STUDENT_CS_Y2_UID).collection("read_notifications").doc("notif_task_cs201").set({
      readAt: now,
    })
  );
  await assertFails(csY1PendingDb.collection("notifications").doc("notif_task_cs201").get());
  await assertFails(isY2Db.collection("notifications").doc("notif_task_cs201").get());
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

test("End-to-end workflow: System Admin approves Dept Head who creates schedules, announcements, regulations, tasks & approves same-dept students", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const dueSoon = Date.now() + 86_400_000;
  const PROMOTED_HEAD_UID = "promoted_is_head_001";
  const PENDING_IS_STU_UID = "pending_is_y2_001";

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const promotedHeadDb = testEnv.authenticatedContext(PROMOTED_HEAD_UID).firestore();
  const pendingIsStuDb = testEnv.authenticatedContext(PENDING_IS_STU_UID).firestore();
  const approvedIsStuDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();
  const approvedCsStuDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();

  // 1. Both users register as STUDENT + PENDING in dept_is
  await assertSucceeds(
    promotedHeadDb.collection("users").doc(PROMOTED_HEAD_UID).set({
      uid: PROMOTED_HEAD_UID,
      displayName: "د. طارق مرشح لرئاسة القسم",
      studentNumber: "",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "ALL",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    pendingIsStuDb.collection("users").doc(PENDING_IS_STU_UID).set({
      uid: PENDING_IS_STU_UID,
      displayName: "ليلى طالبة نظم معلومات",
      studentNumber: "20260777",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      academicYear: "YEAR_2",
      assignedDepartmentIds: [],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Before System Admin approval, candidate has zero staff permissions
  await assertFails(
    promotedHeadDb.collection("course_schedules").doc("sched_is_pre").set({
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      dayOfWeek: "SUNDAY",
      startTime: "08:30",
      endTime: "10:00",
      courseCode: "IS202",
      courseName: "نظم إدارة قواعد البيانات",
      instructorName: "د. طارق مرشح لرئاسة القسم",
      room: "قاعة 205",
      sessionType: "LECTURE",
      notes: "",
      active: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. System Admin approves & designates PROMOTED_HEAD_UID as DEPARTMENT_HEAD for dept_is (atomic batch matching app repository)
  const assignBatch = adminDb.batch();
  assignBatch.set(adminDb.collection("staff_roles").doc(PROMOTED_HEAD_UID), {
    uid: PROMOTED_HEAD_UID,
    role: "DEPARTMENT_HEAD",
    assignedDepartmentIds: ["dept_is"],
    active: true,
    assignedByUid: ADMIN_UID,
    updatedAt: pastDate(2000),
  });
  assignBatch.update(adminDb.collection("users").doc(PROMOTED_HEAD_UID), {
    role: "DEPARTMENT_HEAD",
    verificationStatus: "APPROVED",
    assignedDepartmentIds: ["dept_is"],
    updatedAt: pastDate(2000),
  });
  await assertSucceeds(assignBatch.commit());

  // 3. Promoted Dept Head approves same-department student (denied for dept_cs)
  await assertSucceeds(
    promotedHeadDb.collection("users").doc(PENDING_IS_STU_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    promotedHeadDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // 4. Promoted Dept Head creates schedule, announcement + notification, department regulation PDF, and task for dept_is
  await assertSucceeds(
    promotedHeadDb.collection("course_schedules").doc("sched_is_official").set({
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      dayOfWeek: "SUNDAY",
      startTime: "08:30",
      endTime: "10:00",
      courseCode: "IS202",
      courseName: "نظم إدارة قواعد البيانات",
      instructorName: "د. طارق",
      room: "قاعة 205",
      sessionType: "LECTURE",
      notes: "محاضرة أسبوعية إلزامية",
      active: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    promotedHeadDb.collection("posts").doc("post_is_official").set({
      title: "إعلان بدء التدريب العملي لقسم نظم المعلومات",
      content: "على طلبة السنة الثانية التسجيل في المعمل قبل نهاية الأسبوع.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_is|year:YEAR_2",
      attachments: [],
      notifyAudience: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdByName: "د. طارق مرشح لرئاسة القسم",
      updatedByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    promotedHeadDb.collection("notifications").doc("notif_is_official").set({
      postId: "post_is_official",
      title: "إعلان بدء التدريب العملي لقسم نظم المعلومات",
      body: "على طلبة السنة الثانية التسجيل في المعمل قبل نهاية الأسبوع.",
      category: "ANNOUNCEMENT",
      departmentId: "dept_is",
      audienceKey: "dept:dept_is|year:YEAR_2",
      createdByUid: PROMOTED_HEAD_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    promotedHeadDb.collection("regulations").doc("reg_is_official").set({
      title: "لائحة مشاريع التخرج لقسم نظم المعلومات",
      description: "ضوابط إعداد ومناقشة مشاريع التخرج في القسم.",
      documentCode: "REG-IS-2026",
      scope: "DEPARTMENT",
      collegeId: "col_eng",
      departmentId: "dept_is",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "is_graduation_bylaws.pdf",
      fileSizeBytes: 210000,
      pdfUrl: "https://univ.example.edu/is_graduation_bylaws.pdf",
      articleHighlights: "المادة 1: الالتزام بالخطة البحثية المعتمدة.",
      active: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    promotedHeadDb.collection("tasks").doc("task_is_official").set({
      title: "تصميم مخطط ER لنظام المكتبة",
      description: "إعداد مخطط الكيانات والعلاقات وتسليمه بصيغة PDF.",
      courseCode: "IS202",
      courseName: "نظم إدارة قواعد البيانات",
      taskType: "ASSIGNMENT",
      priority: "HIGH",
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_is|year:YEAR_2",
      dueAtMillis: dueSoon,
      points: 15,
      instructorName: "د. طارق",
      submissionMethod: "رفع PDF عبر البوابة",
      active: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdByName: "د. طارق مرشح لرئاسة القسم",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Promoted Dept Head STILL cannot create UNIVERSITY regulations or dept_cs records
  await assertFails(
    promotedHeadDb.collection("regulations").doc("reg_uni_denied").set({
      title: "لائحة جامعة مرفوضة",
      description: "غير مصرح لرئيس القسم إنشاء لائحة جامعة.",
      documentCode: "REG-UNI-NO",
      scope: "UNIVERSITY",
      collegeId: "col_eng",
      departmentId: "",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "uni_no.pdf",
      fileSizeBytes: 120000,
      pdfUrl: "",
      articleHighlights: "غير مصرح.",
      active: true,
      createdByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    promotedHeadDb.collection("posts").doc("post_cs_denied").set({
      title: "منشور لقسم آخر مرفوض",
      content: "لا يحق لرئيس قسم نظم المعلومات النشر لعلوم الحاسوب.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: false,
      createdByUid: PROMOTED_HEAD_UID,
      createdByName: "د. طارق مرشح لرئاسة القسم",
      updatedByUid: PROMOTED_HEAD_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // 5. Same-department students (both previously approved and newly approved) can read all created dept_is content
  for (const stuDb of [approvedIsStuDb, pendingIsStuDb]) {
    await assertSucceeds(stuDb.collection("course_schedules").doc("sched_is_official").get());
    await assertSucceeds(stuDb.collection("posts").doc("post_is_official").get());
    await assertSucceeds(stuDb.collection("notifications").doc("notif_is_official").get());
    await assertSucceeds(stuDb.collection("regulations").doc("reg_is_official").get());
    await assertSucceeds(stuDb.collection("tasks").doc("task_is_official").get());
  }

  // 6. Approved student from another department (dept_cs) is strictly denied reading all dept_is content
  await assertFails(approvedCsStuDb.collection("course_schedules").doc("sched_is_official").get());
  await assertFails(approvedCsStuDb.collection("posts").doc("post_is_official").get());
  await assertFails(approvedCsStuDb.collection("notifications").doc("notif_is_official").get());
  await assertFails(approvedCsStuDb.collection("regulations").doc("reg_is_official").get());
  await assertFails(approvedCsStuDb.collection("tasks").doc("task_is_official").get());
});

const crypto = require("crypto");

function ticketHash(studentNumber, code) {
  return crypto
    .createHash("sha256")
    .update(`${studentNumber.trim().toUpperCase()}:${code.trim()}`)
    .digest("hex");
}

test("Dean multi-department RBAC & delegated department head approval", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(10000);
  const DEAN_CS_RO_UID = "dean_cs_readonly";
  const DEAN_DELEGATED_UID = "dean_delegated_001";
  const CANDIDATE_UID = "head_candidate_cs";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("departments").doc("dept_arch").set({
      collegeId: "col_eng",
      nameAr: "قسم العمارة",
      nameEn: "Architecture",
      code: "ARCH",
      active: true,
      sortOrder: 3,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_roles").doc(DEAN_CS_RO_UID).set({
      uid: DEAN_CS_RO_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      canManageDepartmentHeads: false,
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("users").doc(DEAN_CS_RO_UID).set({
      uid: DEAN_CS_RO_UID,
      displayName: "عميد للمتابعة فقط",
      studentNumber: "",
      role: "DEAN",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      canManageDepartmentHeads: false,
      rosterBound: false,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("staff_roles").doc(DEAN_DELEGATED_UID).set({
      uid: DEAN_DELEGATED_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      canManageDepartmentHeads: true,
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("users").doc(DEAN_DELEGATED_UID).set({
      uid: DEAN_DELEGATED_UID,
      displayName: "عميد الكلية المخول",
      studentNumber: "",
      role: "DEAN",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs", "dept_is"],
      canManageDepartmentHeads: true,
      rosterBound: false,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("users").doc(CANDIDATE_UID).set({
      uid: CANDIDATE_UID,
      displayName: "د. مرشح لعلوم الحاسوب",
      studentNumber: "",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "",
      academicYear: "ALL",
      assignedDepartmentIds: [],
      canManageDepartmentHeads: false,
      rosterBound: false,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("posts").doc("post_cs_1").set({
      title: "إعلان لعلوم الحاسوب",
      content: "تفاصيل إعلان قسم علوم الحاسوب المعتمدة.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: false,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    });
    await db.collection("posts").doc("post_arch_1").set({
      title: "إعلان لقسم العمارة",
      content: "محتوى خاص بقسم العمارة غير مسند للعميد.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_arch",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_arch",
      attachments: [],
      notifyAudience: false,
      createdByUid: ADMIN_UID,
      createdByName: "مشرف النظام",
      updatedByUid: ADMIN_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    });
  });

  const roDeanDb = testEnv.authenticatedContext(DEAN_CS_RO_UID).firestore();
  const delegatedDeanDb = testEnv.authenticatedContext(DEAN_DELEGATED_UID).firestore();

  // Read-only Dean CAN read assigned department posts & users, DENIED unassigned dept_arch
  await assertSucceeds(roDeanDb.collection("posts").doc("post_cs_1").get());
  await assertSucceeds(roDeanDb.collection("users").doc(STUDENT_CS_Y2_UID).get());
  await assertFails(roDeanDb.collection("posts").doc("post_arch_1").get());

  // Read-only Dean CANNOT create posts or appoint department heads
  await assertFails(
    roDeanDb.collection("posts").doc("dean_post_denied").set({
      title: "منشور غير مصرح للعميد",
      content: "العميد للمتابعة والإشراف فقط.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: false,
      createdByUid: DEAN_CS_RO_UID,
      createdByName: "عميد للمتابعة فقط",
      updatedByUid: DEAN_CS_RO_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    roDeanDb.collection("staff_roles").doc(CANDIDATE_UID).set({
      uid: CANDIDATE_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: DEAN_CS_RO_UID,
      updatedAt: now,
    })
  );

  // Delegated Dean CAN appoint DEPARTMENT_HEAD inside assignedDepartmentIds via atomic batch
  const okBatch = delegatedDeanDb.batch();
  okBatch.set(delegatedDeanDb.collection("staff_roles").doc(CANDIDATE_UID), {
    uid: CANDIDATE_UID,
    role: "DEPARTMENT_HEAD",
    assignedDepartmentIds: ["dept_cs"],
    canManageDepartmentHeads: false,
    active: true,
    assignedByUid: DEAN_DELEGATED_UID,
    updatedAt: now,
  });
  okBatch.update(delegatedDeanDb.collection("users").doc(CANDIDATE_UID), {
    role: "DEPARTMENT_HEAD",
    verificationStatus: "APPROVED",
    assignedDepartmentIds: ["dept_cs"],
    updatedAt: now,
  });
  await assertSucceeds(okBatch.commit());

  // Delegated Dean CANNOT appoint inside unassigned dept_arch, CANNOT appoint DEAN, and CANNOT modify self
  await assertFails(
    delegatedDeanDb.collection("staff_roles").doc(CANDIDATE_UID).set({
      uid: CANDIDATE_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_arch"],
      active: true,
      assignedByUid: DEAN_DELEGATED_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    delegatedDeanDb.collection("staff_roles").doc(CANDIDATE_UID).set({
      uid: CANDIDATE_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: DEAN_DELEGATED_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    delegatedDeanDb.collection("staff_roles").doc(DEAN_DELEGATED_UID).set({
      uid: DEAN_DELEGATED_UID,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: ["dept_cs"],
      active: true,
      assignedByUid: DEAN_DELEGATED_UID,
      updatedAt: now,
    })
  );
});

test("StudyGroups RBAC and group-scoped student audience isolation", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(10000);
  const STU_A_UID = "stu_cs_group_a";
  const STU_B_UID = "stu_cs_group_b";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STU_A_UID).set({
      uid: STU_A_UID,
      displayName: "طالب مجموعة أ",
      studentNumber: "20241001",
      role: "STUDENT",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      assignedDepartmentIds: [],
      rosterBound: true,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STU_B_UID).set({
      uid: STU_B_UID,
      displayName: "طالب مجموعة ب",
      studentNumber: "20241002",
      role: "STUDENT",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_b",
      academicYear: "YEAR_2",
      assignedDepartmentIds: [],
      rosterBound: true,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("posts").doc("post_grp_a").set({
      title: "تنبيه لمجموعة A فقط",
      content: "موعد المختبر الإضافي لمجموعة A غدًا صباحًا.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|major:major_ai|group:grp_a|year:YEAR_2",
      attachments: [],
      notifyAudience: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    });
    await db.collection("course_schedules").doc("sched_grp_a").set({
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      dayOfWeek: "MONDAY",
      startTime: "10:00",
      endTime: "12:00",
      courseCode: "CS210",
      courseName: "هياكل البيانات",
      instructorName: "م. سلمى",
      room: "معمل 3",
      sessionType: "LAB",
      academicTerm: "2026-1",
      notes: "",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const headCsDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const stuADb = testEnv.authenticatedContext(STU_A_UID).firestore();
  const stuBDb = testEnv.authenticatedContext(STU_B_UID).firestore();

  // Dept Head can create study_group in own dept, denied in dept_is
  await assertSucceeds(
    headCsDb.collection("study_groups").doc("grp_cs_a").set({
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      nameAr: "مجموعة A",
      code: "A",
      active: true,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    headCsDb.collection("study_groups").doc("grp_is_a").set({
      collegeId: "col_eng",
      departmentId: "dept_is",
      majorId: "major_bis",
      nameAr: "مجموعة A",
      code: "A",
      active: true,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Group A student can read Group A post & schedule; Group B student is strictly denied
  await assertSucceeds(stuADb.collection("posts").doc("post_grp_a").get());
  await assertSucceeds(stuADb.collection("course_schedules").doc("sched_grp_a").get());
  await assertFails(stuBDb.collection("posts").doc("post_grp_a").get());
  await assertFails(stuBDb.collection("course_schedules").doc("sched_grp_a").get());
});

test("Student Roster 2FA claiming, hijack prevention, locked affiliation & change requests", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(10000);
  const NEW_STU_1_UID = "new_stu_claim_1";
  const NEW_STU_2_UID = "new_stu_attacker_2";
  const STU_EMAIL_UID = "new_stu_email_3";
  const ACT_CODE = "K9P4Q2";
  const TICKET_ID = ticketHash("20260001", ACT_CODE);

  const headCsDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();

  // 1. Dept Head imports roster entry + activation ticket for dept_cs (denied for dept_is)
  const importBatch = headCsDb.batch();
  importBatch.set(headCsDb.collection("student_roster").doc("20260001"), {
    studentNumber: "20260001",
    fullName: "عمر طالب مستجد",
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "grp_a",
    academicYear: "YEAR_1",
    universityEmail: "",
    activationCodeSha256: TICKET_ID,
    boundUid: "",
    verificationMethod: "NONE",
    importBatchId: "batch_cs_1",
    active: true,
    updatedAt: now,
  });
  importBatch.set(headCsDb.collection("student_activation_index").doc(TICKET_ID), {
    studentNumber: "20260001",
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "grp_a",
    academicYear: "YEAR_1",
    used: false,
    boundUid: "",
    updatedAt: now,
  });
  importBatch.set(headCsDb.collection("import_batches").doc("batch_cs_1"), {
    importType: "STUDENT_ROSTER",
    departmentId: "dept_cs",
    fileName: "cs_students.xlsx",
    totalRows: 1,
    createdCount: 1,
    updatedCount: 0,
    skippedCount: 0,
    failedCount: 0,
    partialFailureSummary: "",
    uploadedByUid: HEAD_CS_UID,
    uploadedByName: "د. خالد رئيس القسم",
    createdAt: now,
  });
  await assertSucceeds(importBatch.commit());

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("student_roster").doc("20260002").set({
      studentNumber: "20260002",
      fullName: "لينا بريد جامعي",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_b",
      academicYear: "YEAR_1",
      universityEmail: "lena@univ.edu",
      activationCodeSha256: "",
      boundUid: "",
      verificationMethod: "NONE",
      importBatchId: "batch_cs_1",
      active: true,
      updatedAt: now,
    });
  });

  // 2. Unbound student cannot list roster PII or read unrelated student entry
  const stu1Db = testEnv.authenticatedContext(NEW_STU_1_UID, { email: "omar@gmail.com", email_verified: true }).firestore();
  const stu2Db = testEnv.authenticatedContext(NEW_STU_2_UID, { email: "attacker@gmail.com", email_verified: true }).firestore();
  await assertFails(stu1Db.collection("student_roster").get());
  await assertFails(stu1Db.collection("student_roster").doc("20260002").get());

  // 3. Atomic 2FA claim via single-use activation ticket succeeds for Student 1
  const claimBatch = stu1Db.batch();
  claimBatch.update(stu1Db.collection("student_activation_index").doc(TICKET_ID), {
    used: true,
    boundUid: NEW_STU_1_UID,
    updatedAt: now,
  });
  claimBatch.update(stu1Db.collection("student_roster").doc("20260001"), {
    boundUid: NEW_STU_1_UID,
    verificationMethod: "ACTIVATION_CODE",
    lastClaimTicketHash: TICKET_ID,
    updatedAt: now,
  });
  claimBatch.set(stu1Db.collection("users").doc(NEW_STU_1_UID), {
    uid: NEW_STU_1_UID,
    displayName: "عمر طالب مستجد",
    studentNumber: "20260001",
    role: "STUDENT",
    verificationStatus: "APPROVED",
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "grp_a",
    academicYear: "YEAR_1",
    assignedDepartmentIds: [],
    canManageDepartmentHeads: false,
    rosterBound: true,
    notificationsEnabled: true,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(claimBatch.commit());

  // 4. Second user CANNOT reuse the spent activation ticket or hijack bound studentNumber 20260001
  const hijackBatch = stu2Db.batch();
  hijackBatch.update(stu2Db.collection("student_activation_index").doc(TICKET_ID), {
    used: true,
    boundUid: NEW_STU_2_UID,
    updatedAt: now,
  });
  hijackBatch.update(stu2Db.collection("student_roster").doc("20260001"), {
    boundUid: NEW_STU_2_UID,
    verificationMethod: "ACTIVATION_CODE",
    lastClaimTicketHash: TICKET_ID,
    updatedAt: now,
  });
  await assertFails(hijackBatch.commit());

  // 5. Verified Google Email match succeeds for STU_EMAIL_UID claiming 20260002
  const emailStuDb = testEnv.authenticatedContext(STU_EMAIL_UID, { email: "lena@univ.edu", email_verified: true }).firestore();
  await assertSucceeds(emailStuDb.collection("student_roster").doc("20260002").get());
  const emailClaimBatch = emailStuDb.batch();
  emailClaimBatch.update(emailStuDb.collection("student_roster").doc("20260002"), {
    boundUid: STU_EMAIL_UID,
    verificationMethod: "EMAIL_MATCH",
    updatedAt: now,
  });
  emailClaimBatch.set(emailStuDb.collection("users").doc(STU_EMAIL_UID), {
    uid: STU_EMAIL_UID,
    displayName: "لينا بريد جامعي",
    studentNumber: "20260002",
    role: "STUDENT",
    verificationStatus: "APPROVED",
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "grp_b",
    academicYear: "YEAR_1",
    assignedDepartmentIds: [],
    canManageDepartmentHeads: false,
    rosterBound: true,
    notificationsEnabled: true,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(emailClaimBatch.commit());

  // 5b. Existing PENDING unbound user claiming a roster entry via update() (Tier 3c) succeeds
  const PENDING_CLAIM_UID = "pending_stu_claim_4";
  const ACT_CODE_4 = "M3N8R5";
  const TICKET_ID_4 = ticketHash("20260004", ACT_CODE_4);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("student_roster").doc("20260004").set({
      studentNumber: "20260004",
      fullName: "ياسر قيد الانتظار",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      universityEmail: "",
      activationCodeSha256: TICKET_ID_4,
      boundUid: "",
      verificationMethod: "NONE",
      importBatchId: "batch_cs_1",
      active: true,
      updatedAt: now,
    });
    await db.collection("student_activation_index").doc(TICKET_ID_4).set({
      studentNumber: "20260004",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      used: false,
      boundUid: "",
      updatedAt: now,
    });
    await db.collection("users").doc(PENDING_CLAIM_UID).set({
      uid: PENDING_CLAIM_UID,
      displayName: "ياسر",
      studentNumber: "",
      role: "STUDENT",
      verificationStatus: "PENDING",
      collegeId: "",
      departmentId: "",
      majorId: "",
      groupId: "",
      academicYear: "YEAR_1",
      assignedDepartmentIds: [],
      canManageDepartmentHeads: false,
      rosterBound: false,
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
  });
  const pendingClaimDb = testEnv.authenticatedContext(PENDING_CLAIM_UID, { email: "yasser@gmail.com", email_verified: true }).firestore();
  const updateClaimBatch = pendingClaimDb.batch();
  updateClaimBatch.update(pendingClaimDb.collection("student_activation_index").doc(TICKET_ID_4), {
    used: true,
    boundUid: PENDING_CLAIM_UID,
    updatedAt: now,
  });
  updateClaimBatch.update(pendingClaimDb.collection("student_roster").doc("20260004"), {
    boundUid: PENDING_CLAIM_UID,
    verificationMethod: "ACTIVATION_CODE",
    lastClaimTicketHash: TICKET_ID_4,
    updatedAt: now,
  });
  updateClaimBatch.update(pendingClaimDb.collection("users").doc(PENDING_CLAIM_UID), {
    displayName: "ياسر قيد الانتظار",
    studentNumber: "20260004",
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "grp_a",
    academicYear: "YEAR_2",
    verificationStatus: "APPROVED",
    rosterBound: true,
    updatedAt: now,
  });
  await assertSucceeds(updateClaimBatch.commit());

  // 6. Bound/approved student CANNOT self-edit studentNumber or groupId directly on /users/{uid}
  await assertFails(
    stu1Db.collection("users").doc(NEW_STU_1_UID).update({
      groupId: "grp_b",
      updatedAt: now,
    })
  );
  await assertFails(
    stu1Db.collection("users").doc(NEW_STU_1_UID).update({
      studentNumber: "20269999",
      updatedAt: now,
    })
  );

  // 7. Student CAN submit affiliation change request, and Dept Head can approve it
  await assertSucceeds(
    stu1Db.collection("affiliation_change_requests").doc("req_grp_1").set({
      uid: NEW_STU_1_UID,
      studentName: "عمر طالب مستجد",
      currentStudentNumber: "20260001",
      currentDepartmentId: "dept_cs",
      requestedStudentNumber: "20260001",
      requestedCollegeId: "col_eng",
      requestedDepartmentId: "dept_cs",
      requestedMajorId: "major_ai",
      requestedGroupId: "grp_b",
      requestedAcademicYear: "YEAR_1",
      reason: "الانتقال لمجموعة ب لتعارض المواعيد",
      status: "PENDING",
      reviewedByUid: "",
      reviewNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    headCsDb.collection("affiliation_change_requests").doc("req_grp_1").update({
      status: "APPROVED",
      reviewedByUid: HEAD_CS_UID,
      reviewNote: "تمت الموافقة على النقل",
      updatedAt: now,
    })
  );

  // 8. Import batches & notification dispatches are immutable once written
  await assertFails(
    headCsDb.collection("import_batches").doc("batch_cs_1").update({ createdCount: 99 })
  );
  await assertFails(
    headCsDb.collection("import_batches").doc("batch_cs_1").delete()
  );
});

test("Announcements board: department heads can post/pin typed news & updates; students only read matching published notices", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const isHeadDb = testEnv.authenticatedContext(HEAD_IS_UID).firestore();
  const csStudentDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const isStudentDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // 1. CS Head CAN create a pinned URGENT announcement for CS department
  await assertSucceeds(
    csHeadDb.collection("posts").doc("board_cs_urgent").set({
      title: "تنبيه عاجل بخصوص مواعيد المناقشات",
      content: "تُعقد مناقشات المشاريع يوم الثلاثاء القادم في القاعة الرئيسية.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: true,
      pinned: true,
      announcementType: "URGENT",
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // 2. CS Head CAN toggle pinned state & update announcementType AND add a valid attachment
  await assertSucceeds(
    csHeadDb.collection("posts").doc("board_cs_urgent").update({
      pinned: false,
      announcementType: "ACADEMIC_UPDATE",
      attachments: [
        {
          fileName: "schedule_note.pdf",
          mimeType: "application/pdf",
          sizeBytes: 2048,
          urlOrReference: "https://univ.example.edu/schedule_note.pdf",
        },
      ],
      updatedByUid: HEAD_CS_UID,
      updatedAt: now,
    })
  );

  // 2b. Updating a post with a malicious attachment URL MUST be rejected
  await assertFails(
    csHeadDb.collection("posts").doc("board_cs_urgent").update({
      attachments: [
        {
          fileName: "bad.pdf",
          mimeType: "application/pdf",
          sizeBytes: 512,
          urlOrReference: "javascript:alert(1)",
        },
      ],
      updatedByUid: HEAD_CS_UID,
      updatedAt: now,
    })
  );

  // 3. Invalid announcementType or non-bool pinned MUST be rejected
  await assertFails(
    csHeadDb.collection("posts").doc("board_invalid_type").set({
      title: "إعلان بنوع غير صالح",
      content: "محتوى تجريبي لاختبار القيود.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      attachments: [],
      notifyAudience: true,
      pinned: true,
      announcementType: "INVALID_TYPE",
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // 4. IS Head CANNOT modify or pin CS announcements
  await assertFails(
    isHeadDb.collection("posts").doc("board_cs_urgent").update({
      pinned: true,
      updatedByUid: HEAD_IS_UID,
      updatedAt: now,
    })
  );

  // 5. CS Student CAN read published CS board announcement, CANNOT pin/edit/post, and IS student CANNOT read CS notice
  await assertSucceeds(csStudentDb.collection("posts").doc("board_cs_urgent").get());
  await assertFails(
    csStudentDb.collection("posts").doc("board_cs_urgent").update({
      pinned: true,
      updatedByUid: STUDENT_CS_Y2_UID,
      updatedAt: now,
    })
  );
  await assertFails(isStudentDb.collection("posts").doc("board_cs_urgent").get());
});

test("FACULTY_MEMBER RBAC: course-scoped content creation/updates allowed; PII, schedules, regulations, and unassigned courses denied", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const FACULTY_CS_UID = "faculty_cs_001";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staff_roles").doc(FACULTY_CS_UID).set({
      uid: FACULTY_CS_UID,
      role: "FACULTY_MEMBER",
      assignedDepartmentIds: ["dept_cs"],
      assignedCourseCodes: ["CS201"],
      canManageDepartmentHeads: false,
      canApproveStudents: false,
      canManageContentAndSchedules: false,
      delegationExpiresAt: null,
      active: true,
      assignedByUid: HEAD_CS_UID,
      updatedAt: now,
    });
    await db.collection("users").doc(FACULTY_CS_UID).set({
      uid: FACULTY_CS_UID,
      displayName: "أ. سالم عضو التدريس",
      studentNumber: "",
      role: "FACULTY_MEMBER",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs"],
      assignedCourseCodes: ["CS201"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("course_schedules").doc("sched_cs_view").set({
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "grp_a",
      academicYear: "YEAR_2",
      dayOfWeek: "SUNDAY",
      startTime: "08:30",
      endTime: "10:00",
      courseCode: "CS201",
      courseName: "هياكل البيانات",
      instructorName: "أ. سالم",
      room: "قاعة 101",
      sessionType: "LECTURE",
      notes: "",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const facultyDb = testEnv.authenticatedContext(FACULTY_CS_UID).firestore();
  const csHeadDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();

  // 1. Faculty CAN read dept schedule & create ANNOUNCEMENT post + task + notification for assigned (dept_cs, CS201)
  await assertSucceeds(facultyDb.collection("course_schedules").doc("sched_cs_view").get());
  await assertSucceeds(
    facultyDb.collection("posts").doc("fac_post_cs201").set({
      title: "محاضرة تعويضية لمقرر CS201",
      content: "موعد المحاضرة التعويضية غدًا الساعة 10 صباحًا.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      scope: "DEPARTMENT",
      courseCode: "CS201",
      sharedCourse: true,
      attachments: [],
      notifyAudience: true,
      pinned: false,
      announcementType: "ACADEMIC_UPDATE",
      createdByUid: FACULTY_CS_UID,
      createdByName: "أ. سالم عضو التدريس",
      updatedByUid: FACULTY_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    facultyDb.collection("tasks").doc("fac_task_cs201").set({
      title: "واجب الأشجار الثنائية",
      description: "تسليم الحل البرمجي عبر المنصة.",
      courseCode: "CS201",
      courseName: "هياكل البيانات",
      taskType: "ASSIGNMENT",
      priority: "HIGH",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|major:major_ai|year:YEAR_2",
      dueAtMillis: Date.now() + 86400000,
      points: 10,
      instructorName: "أ. سالم",
      submissionMethod: "المنصة",
      active: true,
      createdByUid: FACULTY_CS_UID,
      createdByName: "أ. سالم عضو التدريس",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    facultyDb.collection("notifications").doc("fac_notif_cs201").set({
      postId: "fac_post_cs201",
      title: "محاضرة تعويضية لمقرر CS201",
      body: "موعد المحاضرة التعويضية غدًا.",
      category: "ANNOUNCEMENT",
      departmentId: "dept_cs",
      groupId: "",
      audienceKey: "dept:dept_cs",
      createdByUid: FACULTY_CS_UID,
      createdAt: now,
    })
  );

  // 2. Faculty CANNOT post for unassigned course CS999, unassigned dept_is, or SCHEDULE category
  await assertFails(
    facultyDb.collection("posts").doc("fac_post_cs999").set({
      title: "مقرر غير مسند",
      content: "يجب رفض هذا المنشور.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      scope: "DEPARTMENT",
      courseCode: "CS999",
      sharedCourse: false,
      attachments: [],
      notifyAudience: false,
      pinned: false,
      announcementType: "GENERAL_NEWS",
      createdByUid: FACULTY_CS_UID,
      createdByName: "أ. سالم عضو التدريس",
      updatedByUid: FACULTY_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    facultyDb.collection("posts").doc("fac_post_sched").set({
      title: "منشور جدول غير مصرح",
      content: "عضو التدريس لا ينشئ منشور جدول.",
      category: "SCHEDULE",
      status: "PUBLISHED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "dept:dept_cs",
      scope: "DEPARTMENT",
      courseCode: "CS201",
      sharedCourse: false,
      attachments: [],
      notifyAudience: false,
      pinned: false,
      announcementType: "GENERAL_NEWS",
      createdByUid: FACULTY_CS_UID,
      createdByName: "أ. سالم عضو التدريس",
      updatedByUid: FACULTY_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );

  // 3. Faculty CANNOT read student PII (/users list, other user get, /student_roster, /import_batches) or approve students or edit schedules/regulations
  await assertFails(facultyDb.collection("users").doc(STUDENT_CS_Y2_UID).get());
  await assertFails(facultyDb.collection("users").get());
  await assertFails(facultyDb.collection("student_roster").get());
  await assertFails(facultyDb.collection("import_batches").get());
  await assertFails(
    facultyDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: now,
    })
  );
  await assertFails(
    facultyDb.collection("course_schedules").doc("sched_cs_view").update({
      room: "قاعة 999",
      updatedAt: now,
    })
  );

  // 4. CS Dept Head CAN revoke FACULTY_CS_UID back to STUDENT via WriteBatch
  const revokeFacultyBatch = csHeadDb.batch();
  revokeFacultyBatch.delete(csHeadDb.collection("staff_roles").doc(FACULTY_CS_UID));
  revokeFacultyBatch.update(csHeadDb.collection("users").doc(FACULTY_CS_UID), {
    role: "STUDENT",
    verificationStatus: "APPROVED",
    assignedDepartmentIds: [],
    assignedCourseCodes: [],
    canManageDepartmentHeads: false,
    canApproveStudents: false,
    canManageContentAndSchedules: false,
    delegationExpiresAt: null,
    updatedAt: now,
  });
  await assertSucceeds(revokeFacultyBatch.commit());
});

test("Granular time-bounded Dean delegations, mandatory statusReason, UNIVERSITY scope, soft archiving, and REGULATION_OPENED logging", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const futureExpiry = new Date(Date.now() + 86400000);
  const pastExpiry = new Date(Date.now() - 60000);

  const DEAN_ACTIVE_APPROVER_UID = "dean_active_approver";
  const DEAN_EXPIRED_APPROVER_UID = "dean_expired_approver";
  const DEAN_HEAD_REVOKER_UID = "dean_head_revoker";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staff_roles").doc(DEAN_ACTIVE_APPROVER_UID).set({
      uid: DEAN_ACTIVE_APPROVER_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs"],
      canManageDepartmentHeads: false,
      canApproveStudents: true,
      canManageContentAndSchedules: true,
      delegationExpiresAt: futureExpiry,
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("staff_roles").doc(DEAN_EXPIRED_APPROVER_UID).set({
      uid: DEAN_EXPIRED_APPROVER_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs"],
      canManageDepartmentHeads: false,
      canApproveStudents: true,
      canManageContentAndSchedules: true,
      delegationExpiresAt: pastExpiry,
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("staff_roles").doc(DEAN_HEAD_REVOKER_UID).set({
      uid: DEAN_HEAD_REVOKER_UID,
      role: "DEAN",
      assignedDepartmentIds: ["dept_cs"],
      canManageDepartmentHeads: true,
      canApproveStudents: false,
      canManageContentAndSchedules: false,
      delegationExpiresAt: futureExpiry,
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("tasks").doc("task_soft_1").set({
      title: "مهمة للأرشفة",
      description: "اختبار منع الحذف الفيزيائي والسماح بالأرشفة.",
      courseCode: "CS101",
      courseName: "مقدمة برمجة",
      taskType: "ASSIGNMENT",
      priority: "MEDIUM",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      groupId: "",
      academicYear: "YEAR_2",
      audienceKey: "dept:dept_cs|major:major_ai|year:YEAR_2",
      dueAtMillis: Date.now() + 86400000,
      points: 10,
      instructorName: "د. خالد",
      submissionMethod: "المنصة",
      active: true,
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("regulations").doc("reg_univ_1").set({
      title: "اللائحة الموحدة للدراسة والامتحانات",
      description: "لائحة جامعية عامة سارية المفعول.",
      documentCode: "REG-UNIV-01",
      scope: "UNIVERSITY",
      collegeId: "col_eng",
      departmentId: "",
      academicLevel: "ALL",
      versionLabel: "2026",
      fileName: "reg_univ_01.pdf",
      fileSizeBytes: 102400,
      pdfUrl: "https://univ.example.edu/reg_univ_01.pdf",
      articleHighlights: "المادة الأولى: أحكام الانتظام والامتحانات.",
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const activeDeanDb = testEnv.authenticatedContext(DEAN_ACTIVE_APPROVER_UID).firestore();
  const expiredDeanDb = testEnv.authenticatedContext(DEAN_EXPIRED_APPROVER_UID).firestore();
  const revokerDeanDb = testEnv.authenticatedContext(DEAN_HEAD_REVOKER_UID).firestore();
  const headCsDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const csStudentDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const isStudentDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();

  // 1. Expired Dean delegation CANNOT approve/reject student or edit student's status
  await assertFails(
    expiredDeanDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "APPROVED",
      statusReason: "",
      updatedAt: now,
    })
  );

  // 2. Rejecting student WITHOUT >=5-char statusReason MUST fail even for active delegated Dean
  await assertFails(
    activeDeanDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "REJECTED",
      statusReason: "رفض",
      updatedAt: now,
    })
  );

  // 3. Rejecting student WITH valid statusReason (>= 5 chars) by active delegated Dean succeeds
  await assertSucceeds(
    activeDeanDb.collection("users").doc(STUDENT_CS_Y1_PENDING_UID).update({
      verificationStatus: "REJECTED",
      statusReason: "الرقم الجامعي غير مطابق لكشف القسم المسجل.",
      updatedAt: now,
    })
  );

  // 4. Delegated Dean with canManageDepartmentHeads CAN revoke HEAD_CS_UID back to STUDENT
  const revokeHeadBatch = revokerDeanDb.batch();
  revokeHeadBatch.delete(revokerDeanDb.collection("staff_roles").doc(HEAD_CS_UID));
  revokeHeadBatch.update(revokerDeanDb.collection("users").doc(HEAD_CS_UID), {
    role: "STUDENT",
    verificationStatus: "APPROVED",
    assignedDepartmentIds: [],
    assignedCourseCodes: [],
    canManageDepartmentHeads: false,
    canApproveStudents: false,
    canManageContentAndSchedules: false,
    delegationExpiresAt: null,
    updatedAt: now,
  });
  await assertSucceeds(revokeHeadBatch.commit());

  // 5. UNIVERSITY announcements: Admin can create/notify; DeptHead cannot; approved students across departments can read
  await assertFails(
    headCsDb.collection("posts").doc("univ_denied").set({
      title: "محاولة تعميم جامعي غير مصرح",
      content: "رئيس القسم لا يملك صلاحية نشر تعميم جامعي.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "",
      departmentId: "",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "UNIVERSITY",
      scope: "UNIVERSITY",
      courseCode: "",
      sharedCourse: false,
      attachments: [],
      notifyAudience: false,
      pinned: true,
      announcementType: "GENERAL_NEWS",
      createdByUid: HEAD_CS_UID,
      createdByName: "د. خالد رئيس القسم",
      updatedByUid: HEAD_CS_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("posts").doc("univ_post_1").set({
      title: "تعميم التقويم الجامعي الموحد",
      content: "يبدأ التسجيل للفصل الدراسي الجديد لجميع الكليات مطلع الأسبوع القادم.",
      category: "ANNOUNCEMENT",
      status: "PUBLISHED",
      collegeId: "",
      departmentId: "",
      majorId: "",
      groupId: "",
      academicYear: "ALL",
      audienceKey: "UNIVERSITY",
      scope: "UNIVERSITY",
      courseCode: "",
      sharedCourse: false,
      attachments: [],
      notifyAudience: true,
      pinned: true,
      announcementType: "URGENT",
      createdByUid: ADMIN_UID,
      createdByName: "مشرف النظام",
      updatedByUid: ADMIN_UID,
      createdAt: now,
      publishedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("notifications").doc("univ_notif_1").set({
      postId: "univ_post_1",
      title: "تعميم التقويم الجامعي الموحد",
      body: "يبدأ التسجيل للفصل الدراسي الجديد لجميع الكليات.",
      category: "ANNOUNCEMENT",
      departmentId: "",
      groupId: "",
      audienceKey: "UNIVERSITY",
      createdByUid: ADMIN_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(csStudentDb.collection("posts").doc("univ_post_1").get());
  await assertSucceeds(isStudentDb.collection("posts").doc("univ_post_1").get());
  await assertSucceeds(isStudentDb.collection("notifications").doc("univ_notif_1").get());

  // 6. Hard delete is strictly DENIED on tasks & regulations even for ADMIN_UID; soft archiving via active=false succeeds
  await assertFails(adminDb.collection("tasks").doc("task_soft_1").delete());
  await assertFails(adminDb.collection("regulations").doc("reg_univ_1").delete());
  await assertSucceeds(
    activeDeanDb.collection("tasks").doc("task_soft_1").update({
      active: false,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("regulations").doc("reg_univ_1").update({
      active: false,
      updatedAt: now,
    })
  );

  // 7. Approved student CAN record REGULATION_OPENED audit log, CANNOT record arbitrary audit logs
  await assertSucceeds(
    csStudentDb.collection("audit_logs").doc("log_reg_open_1").set({
      action: "REGULATION_OPENED",
      actorUid: STUDENT_CS_Y2_UID,
      actorName: "أحمد طالب معتمد",
      departmentId: "SYSTEM",
      targetType: "REGULATION",
      targetId: "reg_univ_1",
      summary: "عرض اللائحة التنظيمية [VIEW_PDF]",
      scope: "UNIVERSITY",
      createdAt: now,
    })
  );
  await assertFails(
    csStudentDb.collection("audit_logs").doc("log_fake_admin").set({
      action: "POST_PINNED",
      actorUid: STUDENT_CS_Y2_UID,
      actorName: "أحمد طالب معتمد",
      departmentId: "dept_cs",
      targetType: "POST",
      targetId: "univ_post_1",
      summary: "محاولة تسجيل تدقيق غير مصرحة",
      scope: "UNIVERSITY",
      createdAt: now,
    })
  );
});

test("storage.rules covers university posts, department paths, and preserves zero-trust role invariants", () => {
  const storageRules = fs.readFileSync("./storage.rules", "utf8");
  assert.ok(storageRules.includes("match /regulations/university/{regulationId}/{fileName}"));
  assert.ok(storageRules.includes("match /regulations/departments/{departmentId}/{regulationId}/{fileName}"));
  assert.ok(storageRules.includes("match /posts/university/{postId}/{fileName}"));
  assert.ok(storageRules.includes("match /posts/{departmentId}/{postId}/{fileName}"));
  assert.ok(storageRules.includes("match /tasks/{departmentId}/{taskId}/{fileName}"));
  assert.ok(storageRules.includes("audienceKey == 'UNIVERSITY'"));
  // Zero-trust invariant: privilege checks must never trust client-writable currentUserData().role
  assert.equal(storageRules.includes("currentUserData().role"), false);
});

test("Schedule exceptions (makeup lectures & temporary changes) enforce zero-trust RBAC, course-scoped faculty access, and student audienceKey isolation", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const FACULTY_CS_UID = "faculty_cs_makeup";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staff_roles").doc(FACULTY_CS_UID).set({
      uid: FACULTY_CS_UID,
      role: "FACULTY_MEMBER",
      assignedDepartmentIds: ["dept_cs"],
      assignedCourseCodes: ["CS201"],
      active: true,
      assignedByUid: ADMIN_UID,
      updatedAt: now,
    });
    await db.collection("users").doc(FACULTY_CS_UID).set({
      uid: FACULTY_CS_UID,
      displayName: "د. طارق عضو هيئة التدريس",
      studentNumber: "",
      role: "FACULTY_MEMBER",
      verificationStatus: "APPROVED",
      collegeId: "col_eng",
      departmentId: "dept_cs",
      majorId: "major_ai",
      academicYear: "ALL",
      assignedDepartmentIds: ["dept_cs"],
      assignedCourseCodes: ["CS201"],
      notificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const headCsDb = testEnv.authenticatedContext(HEAD_CS_UID).firestore();
  const facultyCsDb = testEnv.authenticatedContext(FACULTY_CS_UID).firestore();
  const csStudentDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID).firestore();
  const isStudentDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID).firestore();
  const tamperedHeadDb = testEnv.authenticatedContext(TAMPERED_HEAD_UID).firestore();

  const makeupPayload = {
    collegeId: "col_eng",
    departmentId: "dept_cs",
    majorId: "major_ai",
    groupId: "",
    academicYear: "YEAR_2",
    audienceKey: "dept:dept_cs|major:major_ai|year:YEAR_2",
    linkedScheduleId: "",
    courseCode: "CS201",
    courseName: "هياكل البيانات والخوارزميات",
    instructorName: "د. طارق",
    changeType: "MAKEUP_LECTURE",
    status: "PUBLISHED",
    deliveryMode: "IN_PERSON",
    onlineMeetingUrl: "",
    makeupRelation: "REPLACEMENT",
    eventDateMillis: Date.now() + 86400000,
    eventDateLabel: "2026-12-20",
    dayOfWeek: "SUNDAY",
    originalTimeRange: "08:30 - 10:00",
    originalRoom: "قاعة 204",
    newStartTime: "12:00",
    newEndTime: "13:30",
    newRoom: "مدرج الخوارزمي",
    sessionType: "LECTURE",
    reason: "تعويض محاضرة الأسبوع السابق بسبب الإجازة الرسمية.",
    notifyAudience: true,
    createdByUid: HEAD_CS_UID,
    createdByName: "د. خالد رئيس القسم",
    updatedByUid: HEAD_CS_UID,
    createdAt: now,
    updatedAt: now,
  };

  // 1. Department head can create published makeup lecture, emit targeted SCHEDULE notification, record audit log, and toggle dept policy
  await assertSucceeds(headCsDb.collection("schedule_exceptions").doc("exc_cs_1").set(makeupPayload));
  await assertSucceeds(
    headCsDb.collection("departments").doc("dept_cs").update({
      requireScheduleChangeReason: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    headCsDb.collection("notifications").doc("notif_exc_1").set({
      postId: "exc_cs_1",
      title: "محاضرة تعويضية: هياكل البيانات والخوارزميات",
      body: "CS201 • الأحد (2026-12-20) • الوقت: 12:00 - 13:30",
      category: "SCHEDULE",
      departmentId: "dept_cs",
      groupId: "",
      audienceKey: "dept:dept_cs|major:major_ai|year:YEAR_2",
      createdByUid: HEAD_CS_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    headCsDb.collection("audit_logs").doc("log_exc_1").set({
      action: "SCHEDULE_EXCEPTION_CREATED",
      actorUid: HEAD_CS_UID,
      actorName: "د. خالد رئيس القسم",
      departmentId: "dept_cs",
      targetType: "SCHEDULE_EXCEPTION",
      targetId: "exc_cs_1",
      summary: "تسجيل محاضرة تعويضية لمقرر CS201",
      scope: "dept:dept_cs|major:major_ai|year:YEAR_2",
      createdAt: now,
    })
  );

  // 1b. Draft makeup lecture is readable by staff/faculty, hidden from students
  await assertSucceeds(
    headCsDb.collection("schedule_exceptions").doc("exc_cs_draft").set({
      ...makeupPayload,
      status: "DRAFT",
      deliveryMode: "ONLINE",
      onlineMeetingUrl: "https://meet.univ.edu/cs201-makeup",
      newRoom: "عن بُعد",
      reason: "",
      notifyAudience: false,
    })
  );
  await assertFails(csStudentDb.collection("schedule_exceptions").doc("exc_cs_draft").get());

  // 2. Department head CANNOT create in another department; tampered user role CANNOT create
  await assertFails(
    headCsDb.collection("schedule_exceptions").doc("exc_is_denied").set({
      ...makeupPayload,
      departmentId: "dept_is",
      audienceKey: "dept:dept_is|major:major_ai|year:YEAR_2",
    })
  );
  await assertFails(
    tamperedHeadDb.collection("schedule_exceptions").doc("exc_tampered").set({
      ...makeupPayload,
      createdByUid: TAMPERED_HEAD_UID,
      updatedByUid: TAMPERED_HEAD_UID,
    })
  );

  // 3. Faculty member CAN create/update temporary room change for assigned course CS201, DENIED for unassigned CS999
  await assertSucceeds(
    facultyCsDb.collection("schedule_exceptions").doc("exc_fac_cs201").set({
      ...makeupPayload,
      changeType: "ROOM_CHANGE",
      newStartTime: "",
      newEndTime: "",
      newRoom: "قاعة 301",
      reason: "صيانة طارئة في القاعة الأساسية.",
      createdByUid: FACULTY_CS_UID,
      createdByName: "د. طارق عضو هيئة التدريس",
      updatedByUid: FACULTY_CS_UID,
    })
  );
  await assertSucceeds(
    facultyCsDb.collection("schedule_exceptions").doc("exc_fac_cs201").update({
      newRoom: "قاعة 305",
      updatedByUid: FACULTY_CS_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    facultyCsDb.collection("schedule_exceptions").doc("exc_fac_cs999").set({
      ...makeupPayload,
      courseCode: "CS999",
      createdByUid: FACULTY_CS_UID,
      createdByName: "د. طارق عضو هيئة التدريس",
      updatedByUid: FACULTY_CS_UID,
    })
  );

  // 4. Approved CS Y2 student CAN read matching PUBLISHED exception, CANNOT read IS dept or create/delete
  await assertSucceeds(csStudentDb.collection("schedule_exceptions").doc("exc_cs_1").get());
  await assertFails(isStudentDb.collection("schedule_exceptions").doc("exc_cs_1").get());
  await assertFails(
    csStudentDb.collection("schedule_exceptions").doc("exc_stu_denied").set({
      ...makeupPayload,
      createdByUid: STUDENT_CS_Y2_UID,
      updatedByUid: STUDENT_CS_Y2_UID,
    })
  );
  await assertFails(headCsDb.collection("schedule_exceptions").doc("exc_cs_1").delete());

  // 5. After head marks exception CANCELLED or COMPLETED, approved student can no longer read it as active
  await assertSucceeds(
    headCsDb.collection("schedule_exceptions").doc("exc_cs_1").update({
      status: "CANCELLED",
      updatedByUid: HEAD_CS_UID,
      updatedAt: now,
    })
  );
  await assertFails(csStudentDb.collection("schedule_exceptions").doc("exc_cs_1").get());
});

test("FCM tokens enforce strict owner-only access and schema validation", async () => {
  await seedActorsAndCatalog();
  const now = pastDate(5000);
  const tokenHash = "a".repeat(64);
  const validToken = "fcm_valid_device_token_1234567890_abcdefghijklmnopqrstuvwxyz";

  const ownerDb = testEnv.authenticatedContext(STUDENT_CS_Y2_UID, { email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(STUDENT_IS_Y2_UID, { email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email_verified: true, admin: true, role: "SYSTEM_ADMIN" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const tokenRef = (db) => db.collection("users").doc(STUDENT_CS_Y2_UID).collection("fcm_tokens").doc(tokenHash);

  // Owner can create, read, update, and delete a valid token document
  await assertSucceeds(
    tokenRef(ownerDb).set({
      token: validToken,
      platform: "ANDROID",
      updatedAt: now,
    })
  );
  await assertSucceeds(tokenRef(ownerDb).get());
  await assertSucceeds(ownerDb.collection("users").doc(STUDENT_CS_Y2_UID).collection("fcm_tokens").get());
  await assertSucceeds(
    tokenRef(ownerDb).update({
      token: validToken + "_refreshed",
      platform: "ANDROID",
      updatedAt: now,
    })
  );

  // Unauthenticated users, other students, and even admins cannot read or mutate another user's FCM token
  await assertFails(tokenRef(unauthDb).get());
  await assertFails(tokenRef(otherDb).get());
  await assertFails(otherDb.collection("users").doc(STUDENT_CS_Y2_UID).collection("fcm_tokens").get());
  await assertFails(tokenRef(otherDb).delete());
  await assertFails(tokenRef(adminDb).get());

  // Schema enforcement: short token, invalid platform, or extra fields are denied
  await assertFails(
    tokenRef(ownerDb).set({
      token: "too_short",
      platform: "ANDROID",
      updatedAt: now,
    })
  );
  await assertFails(
    tokenRef(ownerDb).set({
      token: validToken,
      platform: "WEB",
      updatedAt: now,
    })
  );
  await assertFails(
    tokenRef(ownerDb).set({
      token: validToken,
      platform: "ANDROID",
      updatedAt: now,
      extraField: "disallowed",
    })
  );

  // Owner can unregister token on sign-out
  await assertSucceeds(tokenRef(ownerDb).delete());
});





