const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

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

/**
 * Trusted server-side role assignment:
 * Allows a verified SYSTEM_ADMIN to assign STUDENT, DEPARTMENT_HEAD, DEAN, or SYSTEM_ADMIN.
 * Also allows an authorized DEAN (canManageDepartmentHeads === true) to assign/approve
 * DEPARTMENT_HEAD strictly inside their own assignedDepartmentIds.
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
    callerStaff.canManageDepartmentHeads === true;

  if (!callerIsAdmin && !callerIsAuthorizedDean) {
    throw new HttpsError(
      "permission-denied",
      "Only verified system administrators or authorized deans may assign roles."
    );
  }

  const {
    targetUid,
    role,
    assignedDepartmentIds = [],
    verificationStatus = "APPROVED",
    canManageDepartmentHeads = false,
  } = request.data || {};

  if (typeof targetUid !== "string" || !VALID_ID_RE.test(targetUid)) {
    throw new HttpsError("invalid-argument", "Invalid targetUid.");
  }
  if (!["STUDENT", "DEPARTMENT_HEAD", "DEAN", "SYSTEM_ADMIN"].includes(role)) {
    throw new HttpsError("invalid-argument", "Unsupported role.");
  }
  if (!["PENDING", "APPROVED", "REJECTED", "SUSPENDED"].includes(verificationStatus)) {
    throw new HttpsError("invalid-argument", "Invalid verificationStatus.");
  }

  const cleanDepts = Array.isArray(assignedDepartmentIds)
    ? [...new Set(assignedDepartmentIds.filter((d) => typeof d === "string" && VALID_ID_RE.test(d)))]
    : [];
  if ((role === "DEPARTMENT_HEAD" || role === "DEAN") && cleanDepts.length === 0) {
    throw new HttpsError("invalid-argument", `${role} requires at least one valid departmentId.`);
  }

  if (callerIsAuthorizedDean) {
    if (targetUid === callerUid) {
      throw new HttpsError("permission-denied", "Deans cannot modify their own role.");
    }
    if (role !== "DEPARTMENT_HEAD") {
      throw new HttpsError("permission-denied", "Deans may only assign DEPARTMENT_HEAD roles.");
    }
    const allowedSet = new Set(callerStaff.assignedDepartmentIds || []);
    if (!cleanDepts.every((d) => allowedSet.has(d))) {
      throw new HttpsError(
        "permission-denied",
        "Dean cannot assign departments outside their authorized scope."
      );
    }
  }

  const targetUser = await auth.getUser(targetUid);
  const nextClaims = { ...(targetUser.customClaims || {}) };
  const allowDeanManageHeads = role === "DEAN" && canManageDepartmentHeads === true;

  if (role === "SYSTEM_ADMIN") {
    nextClaims.admin = true;
    nextClaims.role = "SYSTEM_ADMIN";
    delete nextClaims.assignedDepartmentIds;
    delete nextClaims.canManageDepartmentHeads;
  } else if (role === "DEPARTMENT_HEAD" || role === "DEAN") {
    nextClaims.admin = false;
    nextClaims.role = role;
    nextClaims.assignedDepartmentIds = cleanDepts;
    nextClaims.canManageDepartmentHeads = allowDeanManageHeads;
  } else {
    delete nextClaims.admin;
    nextClaims.role = "STUDENT";
    delete nextClaims.assignedDepartmentIds;
    delete nextClaims.canManageDepartmentHeads;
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
  } else if (role === "DEPARTMENT_HEAD" || role === "DEAN") {
    batch.delete(adminRef);
    batch.set(staffRef, {
      uid: targetUid,
      role,
      assignedDepartmentIds: cleanDepts,
      canManageDepartmentHeads: allowDeanManageHeads,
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
      canManageDepartmentHeads: allowDeanManageHeads,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  batch.set(db.collection("audit_logs").doc(), {
    action: `ROLE_ASSIGNED_${role}`,
    actorUid: callerUid,
    actorName: request.auth.token.name || request.auth.token.email || callerUid,
    departmentId: cleanDepts[0] || "SYSTEM",
    targetType: "USER",
    targetId: targetUid,
    summary: `Server role assignment of ${role} for ${targetUid}`,
    outcome: "SUCCESS",
    scope: cleanDepts.join(","),
    createdAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();
  return {
    targetUid,
    role,
    assignedDepartmentIds: cleanDepts,
    canManageDepartmentHeads: allowDeanManageHeads,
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
