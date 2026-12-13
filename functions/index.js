const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");

const app = initializeApp();
const auth = getAuth(app);
const DATABASE_ID = "ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd";
const db = getFirestore(app, DATABASE_ID);

const VALID_ID_RE = /^[a-zA-Z0-9_-]{1,128}$/;

function getAllowlistedBootstrapEmails() {
  const configured = process.env.ADMIN_BOOTSTRAP_EMAIL || "";
  return configured
    .split(",")
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);
}

async function isTrustedSystemAdmin(uid, token) {
  if (token && (token.admin === true || token.role === "SYSTEM_ADMIN")) {
    return true;
  }
  const adminSnap = await db.collection("admins").doc(uid).get();
  return adminSnap.exists;
}

/**
 * Trusted server-side bootstrap:
 * Verifies caller's Google ID token has email_verified === true and matches the server-configured
 * ADMIN_BOOTSTRAP_EMAIL environment allowlist, then mints Firebase Auth custom claims and writes
 * the server-only /admins/{uid} record. Never relies on client-controlled /users profile fields.
 */
exports.bootstrapSystemAdmin = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const { uid, token } = request.auth;
  const allowlist = getAllowlistedBootstrapEmails();
  const verifiedEmail = token.email_verified === true && typeof token.email === "string"
    ? token.email.trim().toLowerCase()
    : "";

  if (!verifiedEmail || !allowlist.includes(verifiedEmail)) {
    throw new HttpsError(
      "permission-denied",
      "Caller identity is not authorized for system administrator bootstrap."
    );
  }

  const existingClaims = (await auth.getUser(uid)).customClaims || {};
  await auth.setCustomUserClaims(uid, {
    ...existingClaims,
    admin: true,
    role: "SYSTEM_ADMIN",
  });

  const batch = db.batch();
  batch.set(db.collection("admins").doc(uid), {
    uid,
    email: verifiedEmail,
    grantedBy: "TRUSTED_BOOTSTRAP_ALLOWLIST",
    grantedAt: FieldValue.serverTimestamp(),
  });
  batch.set(
    db.collection("users").doc(uid),
    {
      role: "SYSTEM_ADMIN",
      verificationStatus: "APPROVED",
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );
  batch.set(db.collection("audit_logs").doc(), {
    action: "ADMIN_BOOTSTRAPPED",
    actorUid: uid,
    actorName: token.name || verifiedEmail,
    departmentId: "SYSTEM",
    targetType: "SYSTEM",
    targetId: uid,
    summary: `Server-verified bootstrap of SYSTEM_ADMIN for ${uid}`,
    createdAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();

  return { uid, role: "SYSTEM_ADMIN", status: "BOOTSTRAPPED" };
});

const crypto = require("crypto");

async function getStaffRecord(uid) {
  const snap = await db.collection("staff_roles").doc(uid).get();
  return snap.exists ? snap.data() : null;
}

function isDelegationUnexpired(staff) {
  if (!staff || !staff.delegationExpiresAt) return true;
  const millis = typeof staff.delegationExpiresAt.toMillis === "function"
    ? staff.delegationExpiresAt.toMillis()
    : Number(staff.delegationExpiresAt || 0);
  return millis === 0 || Date.now() < millis;
}

/**
 * Trusted server-side role assignment:
 * - SYSTEM_ADMIN may assign STUDENT, FACULTY_MEMBER, DEPARTMENT_HEAD, DEAN (with time-bounded delegations), or SYSTEM_ADMIN.
 * - Authorized DEAN (active canManageDepartmentHeads) may assign/revoke DEPARTMENT_HEAD or FACULTY_MEMBER inside own assignedDepartmentIds.
 * - DEPARTMENT_HEAD may assign/revoke FACULTY_MEMBER strictly inside own assignedDepartmentIds.
 */
exports.assignAcademicRole = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const callerUid = request.auth.uid;
  const callerIsAdmin = await isTrustedSystemAdmin(callerUid, request.auth.token);
  const callerStaff = callerIsAdmin ? null : await getStaffRecord(callerUid);
  const callerIsAuthorizedDean =
    !callerIsAdmin &&
    callerStaff &&
    callerStaff.active === true &&
    callerStaff.role === "DEAN" &&
    callerStaff.canManageDepartmentHeads === true &&
    isDelegationUnexpired(callerStaff);
  const callerIsDeptHead =
    !callerIsAdmin &&
    callerStaff &&
    callerStaff.active === true &&
    callerStaff.role === "DEPARTMENT_HEAD";

  if (!callerIsAdmin && !callerIsAuthorizedDean && !callerIsDeptHead) {
    throw new HttpsError(
      "permission-denied",
      "Only verified system administrators, authorized deans, or department heads (for faculty) may assign roles."
    );
  }

  const {
    targetUid,
    role,
    assignedDepartmentIds = [],
    assignedCourseCodes = [],
    verificationStatus = "APPROVED",
    canManageDepartmentHeads = false,
    canApproveStudents = false,
    canManageContentAndSchedules = false,
    delegationExpiresAtMillis = 0,
  } = request.data || {};

  if (typeof targetUid !== "string" || !VALID_ID_RE.test(targetUid)) {
    throw new HttpsError("invalid-argument", "Invalid targetUid.");
  }
  if (!["STUDENT", "FACULTY_MEMBER", "DEPARTMENT_HEAD", "DEAN", "SYSTEM_ADMIN"].includes(role)) {
    throw new HttpsError("invalid-argument", "Unsupported role.");
  }
  if (!["PENDING", "APPROVED", "REJECTED", "SUSPENDED"].includes(verificationStatus)) {
    throw new HttpsError("invalid-argument", "Invalid verificationStatus.");
  }

  const cleanDepts = Array.isArray(assignedDepartmentIds)
    ? [...new Set(assignedDepartmentIds.filter((d) => typeof d === "string" && VALID_ID_RE.test(d)))]
    : [];
  const cleanCourses = Array.isArray(assignedCourseCodes)
    ? [...new Set(assignedCourseCodes.map((c) => String(c || "").trim().toUpperCase()).filter(Boolean))]
    : [];

  if ((role === "DEPARTMENT_HEAD" || role === "DEAN" || role === "FACULTY_MEMBER") && cleanDepts.length === 0) {
    throw new HttpsError("invalid-argument", `${role} requires at least one valid departmentId.`);
  }
  if (role === "FACULTY_MEMBER" && cleanCourses.length === 0) {
    throw new HttpsError("invalid-argument", "FACULTY_MEMBER requires at least one courseCode.");
  }

  const expiryMs = Number(delegationExpiresAtMillis || 0);
  if (expiryMs > 0 && expiryMs <= Date.now()) {
    throw new HttpsError("invalid-argument", "delegationExpiresAtMillis must be in the future.");
  }

  if (callerIsAuthorizedDean || callerIsDeptHead) {
    if (targetUid === callerUid) {
      throw new HttpsError("permission-denied", "Staff members cannot modify their own role.");
    }
    const targetAdmin = await isTrustedSystemAdmin(targetUid, null);
    if (targetAdmin) {
      throw new HttpsError("permission-denied", "Cannot modify a system administrator.");
    }
    const targetStaff = await getStaffRecord(targetUid);
    if (callerIsDeptHead) {
      if (!["FACULTY_MEMBER", "STUDENT"].includes(role)) {
        throw new HttpsError("permission-denied", "Department heads may only assign or revoke FACULTY_MEMBER roles.");
      }
      if (targetStaff && targetStaff.role !== "FACULTY_MEMBER") {
        throw new HttpsError("permission-denied", "Department heads cannot modify other department heads or deans.");
      }
    } else if (callerIsAuthorizedDean) {
      if (!["DEPARTMENT_HEAD", "FACULTY_MEMBER", "STUDENT"].includes(role)) {
        throw new HttpsError("permission-denied", "Deans may only assign DEPARTMENT_HEAD, FACULTY_MEMBER, or revoke to STUDENT.");
      }
      if (targetStaff && targetStaff.role === "DEAN") {
        throw new HttpsError("permission-denied", "Deans cannot modify other deans.");
      }
    }
    const allowedSet = new Set(callerStaff.assignedDepartmentIds || []);
    const scopeCheck = role === "STUDENT"
      ? (targetStaff ? targetStaff.assignedDepartmentIds || [] : [])
      : cleanDepts;
    if (scopeCheck.length === 0 || !scopeCheck.every((d) => allowedSet.has(d))) {
      throw new HttpsError("permission-denied", "Cannot manage roles outside your authorized departments.");
    }
  }

  const targetUser = await auth.getUser(targetUid);
  const nextClaims = { ...(targetUser.customClaims || {}) };
  const allowDeanManageHeads = callerIsAdmin && role === "DEAN" && canManageDepartmentHeads === true;
  const allowDeanApproveStudents = callerIsAdmin && role === "DEAN" && canApproveStudents === true;
  const allowDeanManageContent = callerIsAdmin && role === "DEAN" && canManageContentAndSchedules === true;
  const hasAnyDeanFlag = allowDeanManageHeads || allowDeanApproveStudents || allowDeanManageContent;
  const effectiveExpiryMs = role === "DEAN" && hasAnyDeanFlag && expiryMs > 0 ? expiryMs : 0;
  const effectiveExpiryTs = effectiveExpiryMs > 0 ? Timestamp.fromMillis(effectiveExpiryMs) : null;

  if (role === "SYSTEM_ADMIN") {
    nextClaims.admin = true;
    nextClaims.role = "SYSTEM_ADMIN";
    delete nextClaims.assignedDepartmentIds;
    delete nextClaims.assignedCourseCodes;
    delete nextClaims.canManageDepartmentHeads;
    delete nextClaims.canApproveStudents;
    delete nextClaims.canManageContentAndSchedules;
    delete nextClaims.delegationExpiresAtMillis;
  } else if (role === "DEPARTMENT_HEAD" || role === "DEAN" || role === "FACULTY_MEMBER") {
    nextClaims.admin = false;
    nextClaims.role = role;
    nextClaims.assignedDepartmentIds = cleanDepts;
    nextClaims.assignedCourseCodes = role === "FACULTY_MEMBER" ? cleanCourses : [];
    nextClaims.canManageDepartmentHeads = allowDeanManageHeads;
    nextClaims.canApproveStudents = allowDeanApproveStudents;
    nextClaims.canManageContentAndSchedules = allowDeanManageContent;
    nextClaims.delegationExpiresAtMillis = effectiveExpiryMs;
  } else {
    delete nextClaims.admin;
    nextClaims.role = "STUDENT";
    delete nextClaims.assignedDepartmentIds;
    delete nextClaims.assignedCourseCodes;
    delete nextClaims.canManageDepartmentHeads;
    delete nextClaims.canApproveStudents;
    delete nextClaims.canManageContentAndSchedules;
    delete nextClaims.delegationExpiresAtMillis;
  }
  await auth.setCustomUserClaims(targetUid, nextClaims);

  const batch = db.batch();
  const adminRef = db.collection("admins").doc(targetUid);
  const staffRef = db.collection("staff_roles").doc(targetUid);

  if (role === "SYSTEM_ADMIN") {
    batch.set(adminRef, {
      uid: targetUid,
      email: targetUser.email || "",
      grantedBy: callerUid,
      grantedAt: FieldValue.serverTimestamp(),
    });
    batch.delete(staffRef);
  } else if (role === "DEPARTMENT_HEAD" || role === "DEAN" || role === "FACULTY_MEMBER") {
    batch.delete(adminRef);
    batch.set(staffRef, {
      uid: targetUid,
      role,
      assignedDepartmentIds: cleanDepts,
      assignedCourseCodes: role === "FACULTY_MEMBER" ? cleanCourses : [],
      canManageDepartmentHeads: allowDeanManageHeads,
      canApproveStudents: allowDeanApproveStudents,
      canManageContentAndSchedules: allowDeanManageContent,
      delegationExpiresAt: effectiveExpiryTs,
      active: true,
      assignedByUid: callerUid,
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else {
    batch.delete(adminRef);
    batch.delete(staffRef);
  }

  batch.set(
    db.collection("users").doc(targetUid),
    {
      role,
      verificationStatus,
      assignedDepartmentIds: role === "STUDENT" ? [] : cleanDepts,
      assignedCourseCodes: role === "FACULTY_MEMBER" ? cleanCourses : [],
      canManageDepartmentHeads: allowDeanManageHeads,
      canApproveStudents: allowDeanApproveStudents,
      canManageContentAndSchedules: allowDeanManageContent,
      delegationExpiresAt: effectiveExpiryTs,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  batch.set(db.collection("audit_logs").doc(), {
    action: role === "STUDENT" ? "ROLE_REVOKED_TO_STUDENT" : `ROLE_ASSIGNED_${role}`,
    actorUid: callerUid,
    actorName: request.auth.token.name || request.auth.token.email || callerUid,
    departmentId: cleanDepts[0] || "SYSTEM",
    targetType: "USER",
    targetId: targetUid,
    summary: role === "STUDENT"
      ? `Server role revocation to STUDENT for ${targetUid}`
      : `Server role assignment of ${role} for ${targetUid}`,
    outcome: "SUCCESS",
    scope: cleanDepts.join(","),
    createdAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();
  return {
    targetUid,
    role,
    assignedDepartmentIds: cleanDepts,
    assignedCourseCodes: role === "FACULTY_MEMBER" ? cleanCourses : [],
    canManageDepartmentHeads: allowDeanManageHeads,
    canApproveStudents: allowDeanApproveStudents,
    canManageContentAndSchedules: allowDeanManageContent,
    delegationExpiresAtMillis: effectiveExpiryMs,
  };
});

/**
 * Trusted server-side 2FA Student Roster Binding:
 * Matches studentNumber against /student_roster/{studentNumber} and verifies either:
 *   1. Verified Google Auth email === roster.universityEmail, OR
 *   2. SHA-256(activationCode) === roster.activationCodeSha256
 * Refuses auto-binding when already bound to a different UID or missing 2nd factor.
 */
exports.claimStudentRosterEnrollment = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const { uid, token } = request.auth;
  const { studentNumber = "", activationCode = "", displayName = "" } = request.data || {};
  const cleanNum = String(studentNumber).trim().toUpperCase();
  if (!VALID_ID_RE.test(cleanNum)) {
    throw new HttpsError("invalid-argument", "Invalid studentNumber.");
  }

  const rosterRef = db.collection("student_roster").doc(cleanNum);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(rosterRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Student number not found in approved roster.");
    }
    const roster = snap.data();
    if (!roster.active) {
      throw new HttpsError("failed-precondition", "Roster entry is inactive.");
    }
    if (roster.boundUid && roster.boundUid !== uid) {
      throw new HttpsError("already-exists", "Student number is already bound to another account.");
    }

    const verifiedEmail =
      token.email_verified === true && typeof token.email === "string"
        ? token.email.trim().toLowerCase()
        : "";
    const emailMatches =
      Boolean(roster.universityEmail) &&
      verifiedEmail === String(roster.universityEmail).trim().toLowerCase();

    const codeHash = String(activationCode).trim()
      ? crypto.createHash("sha256").update(String(activationCode).trim()).digest("hex")
      : "";
    const codeMatches = Boolean(codeHash) && codeHash === roster.activationCodeSha256;

    if (!emailMatches && !codeMatches) {
      throw new HttpsError(
        "permission-denied",
        "Second-factor verification (university email or activation code) did not match."
      );
    }

    const method = emailMatches ? "EMAIL_MATCH" : "ACTIVATION_CODE";
    tx.update(rosterRef, {
      boundUid: uid,
      verificationMethod: method,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(
      db.collection("users").doc(uid),
      {
        uid,
        displayName: String(displayName).trim() || roster.fullName,
        studentNumber: cleanNum,
        role: "STUDENT",
        verificationStatus: "APPROVED",
        collegeId: roster.collegeId,
        departmentId: roster.departmentId,
        majorId: roster.majorId,
        groupId: roster.groupId,
        academicYear: roster.academicYear,
        assignedDepartmentIds: [],
        canManageDepartmentHeads: false,
        rosterBound: true,
        notificationsEnabled: true,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return {
      bound: true,
      verificationMethod: method,
      departmentId: roster.departmentId,
      majorId: roster.majorId,
      groupId: roster.groupId,
      academicYear: roster.academicYear,
    };
  });
});
