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

/**
 * Trusted server-side role assignment:
 * Allows an existing verified SYSTEM_ADMIN (via Auth custom claims or /admins/{uid}) to assign
 * STUDENT, DEPARTMENT_HEAD, or SYSTEM_ADMIN roles atomically across Auth Custom Claims,
 * /admins/{uid}, /staff_roles/{uid}, /users/{uid} display projection, and /audit_logs.
 */
exports.assignAcademicRole = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const callerUid = request.auth.uid;
  const callerIsAdmin = await isTrustedSystemAdmin(callerUid, request.auth.token);
  if (!callerIsAdmin) {
    throw new HttpsError("permission-denied", "Only verified system administrators may assign roles.");
  }

  const { targetUid, role, assignedDepartmentIds = [], verificationStatus = "APPROVED" } = request.data || {};
  if (typeof targetUid !== "string" || !VALID_ID_RE.test(targetUid)) {
    throw new HttpsError("invalid-argument", "Invalid targetUid.");
  }
  if (!["STUDENT", "DEPARTMENT_HEAD", "SYSTEM_ADMIN"].includes(role)) {
    throw new HttpsError("invalid-argument", "Unsupported role.");
  }
  if (!["PENDING", "APPROVED", "REJECTED", "SUSPENDED"].includes(verificationStatus)) {
    throw new HttpsError("invalid-argument", "Invalid verificationStatus.");
  }

  const cleanDepts = Array.isArray(assignedDepartmentIds)
    ? [...new Set(assignedDepartmentIds.filter((d) => typeof d === "string" && VALID_ID_RE.test(d)))]
    : [];
  if (role === "DEPARTMENT_HEAD" && cleanDepts.length === 0) {
    throw new HttpsError("invalid-argument", "DEPARTMENT_HEAD requires at least one valid departmentId.");
  }

  const targetUser = await auth.getUser(targetUid);
  const nextClaims = { ...(targetUser.customClaims || {}) };
  if (role === "SYSTEM_ADMIN") {
    nextClaims.admin = true;
    nextClaims.role = "SYSTEM_ADMIN";
    delete nextClaims.assignedDepartmentIds;
  } else if (role === "DEPARTMENT_HEAD") {
    nextClaims.admin = false;
    nextClaims.role = "DEPARTMENT_HEAD";
    nextClaims.assignedDepartmentIds = cleanDepts;
  } else {
    delete nextClaims.admin;
    nextClaims.role = "STUDENT";
    delete nextClaims.assignedDepartmentIds;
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
  } else if (role === "DEPARTMENT_HEAD") {
    batch.delete(adminRef);
    batch.set(staffRef, {
      uid: targetUid,
      role: "DEPARTMENT_HEAD",
      assignedDepartmentIds: cleanDepts,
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
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  batch.set(db.collection("audit_logs").doc(), {
    action: `ROLE_ASSIGNED_${role}`,
    actorUid: callerUid,
    actorName: request.auth.token.name || request.auth.token.email || callerUid,
    departmentId: role === "DEPARTMENT_HEAD" ? cleanDepts[0] : "SYSTEM",
    targetType: "USER",
    targetId: targetUid,
    summary: `Server role assignment of ${role} for ${targetUid}`,
    createdAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();
  return { targetUid, role, assignedDepartmentIds: cleanDepts };
});
