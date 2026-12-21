const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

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

function normalizeDigits(raw) {
  return String(raw || "")
    .replace(/[٠-٩]/g, (ch) => String(ch.charCodeAt(0) - 0x0660))
    .replace(/[۰-۹]/g, (ch) => String(ch.charCodeAt(0) - 0x06f0));
}

function buildActivationTicketKey(studentNumber, activationCode) {
  const cleanNum = normalizeDigits(studentNumber).trim().toUpperCase();
  const cleanCode = String(activationCode || "").trim();
  if (!cleanNum || !cleanCode) return "";
  return crypto.createHash("sha256").update(`${cleanNum}:${cleanCode}`).digest("hex");
}

/**
 * Trusted server-side 2FA Student Roster Binding:
 * Matches studentNumber against /student_roster/{studentNumber} and verifies either:
 *   1. Verified Google Auth email === roster.universityEmail, OR
 *   2. SHA-256("${studentNumber}:${activationCode}") matches /student_activation_index/{ticketHash}
 *      (unused) or roster.activationCodeSha256 (matching Android ImportSecurityHasher & firestore.rules).
 * Atomically marks the activation ticket as used and prevents replay/hijacking.
 */
exports.claimStudentRosterEnrollment = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const { uid, token } = request.auth;
  const { studentNumber = "", activationCode = "", displayName = "" } = request.data || {};
  const cleanNum = normalizeDigits(studentNumber).trim().toUpperCase();
  const cleanCode = String(activationCode || "").trim();
  if (!VALID_ID_RE.test(cleanNum)) {
    throw new HttpsError("invalid-argument", "Invalid studentNumber.");
  }

  const rosterRef = db.collection("student_roster").doc(cleanNum);
  const ticketHash = buildActivationTicketKey(cleanNum, cleanCode);
  const ticketRef = ticketHash ? db.collection("student_activation_index").doc(ticketHash) : null;

  return db.runTransaction(async (tx) => {
    const snap = await tx.get(rosterRef);
    const ticketSnap = ticketRef ? await tx.get(ticketRef) : null;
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

    let ticketMatches = false;
    if (ticketSnap && ticketSnap.exists) {
      const ticket = ticketSnap.data() || {};
      if (ticket.used === true || (ticket.boundUid && ticket.boundUid !== uid)) {
        throw new HttpsError("already-exists", "Activation code has already been used.");
      }
      const ticketStudentNo = normalizeDigits(ticket.studentNumber).trim().toUpperCase();
      ticketMatches = ticketStudentNo === cleanNum;
    }

    const codeMatches =
      ticketMatches || (Boolean(ticketHash) && ticketHash === roster.activationCodeSha256);

    if (!emailMatches && !codeMatches) {
      throw new HttpsError(
        "permission-denied",
        "Second-factor verification (university email or activation code) did not match."
      );
    }

    const method = emailMatches ? "EMAIL_MATCH" : "ACTIVATION_CODE";
    const rosterUpdate = {
      boundUid: uid,
      verificationMethod: method,
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (method === "ACTIVATION_CODE" && ticketHash) {
      rosterUpdate.lastClaimTicketHash = ticketHash;
    }
    tx.update(rosterRef, rosterUpdate);

    if (ticketRef && ticketSnap && ticketSnap.exists && method === "ACTIVATION_CODE") {
      tx.update(ticketRef, {
        used: true,
        boundUid: uid,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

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
        assignedCourseCodes: [],
        canManageDepartmentHeads: false,
        canApproveStudents: false,
        canManageContentAndSchedules: false,
        rosterBound: true,
        notificationsEnabled: true,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return {
      bound: true,
      verificationMethod: method,
      collegeId: roster.collegeId,
      departmentId: roster.departmentId,
      majorId: roster.majorId,
      groupId: roster.groupId,
      academicYear: roster.academicYear,
    };
  });
});

const STAFF_ROLES = new Set(["SYSTEM_ADMIN", "DEAN", "DEPARTMENT_HEAD", "FACULTY_MEMBER"]);
const STALE_FCM_ERROR_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

function buildStudentAudienceKeys(user) {
  const dept = typeof user.departmentId === "string" ? user.departmentId.trim() : "";
  if (!dept) return [];
  const major = typeof user.majorId === "string" ? user.majorId.trim() : "";
  const grp = typeof user.groupId === "string" ? user.groupId.trim() : "";
  const yr = typeof user.academicYear === "string" && user.academicYear.trim()
    ? user.academicYear.trim()
    : "ALL";
  const keys = new Set([
    "UNIVERSITY",
    `dept:${dept}`,
    `dept:${dept}|year:${yr}`,
  ]);
  if (major) {
    keys.add(`dept:${dept}|major:${major}`);
    keys.add(`dept:${dept}|major:${major}|year:${yr}`);
  }
  if (grp) {
    keys.add(`dept:${dept}|group:${grp}`);
    keys.add(`dept:${dept}|group:${grp}|year:${yr}`);
    if (major) {
      keys.add(`dept:${dept}|major:${major}|group:${grp}`);
      keys.add(`dept:${dept}|major:${major}|group:${grp}|year:${yr}`);
    }
  }
  return Array.from(keys);
}

function buildOpenTabForCategory(category) {
  switch (category) {
    case "TASK":
      return "TASKS";
    case "SCHEDULE":
      return "SCHEDULE";
    case "REGULATION":
      return "REGULATIONS";
    default:
      return "";
  }
}

async function resolvePushRecipientUids(notification) {
  const audienceKey = typeof notification.audienceKey === "string"
    ? notification.audienceKey.trim()
    : "";
  const departmentId = typeof notification.departmentId === "string"
    ? notification.departmentId.trim()
    : "";
  const createdByUid = typeof notification.createdByUid === "string"
    ? notification.createdByUid.trim()
    : "";

  const usersByUid = new Map();
  if (audienceKey === "UNIVERSITY") {
    const snap = await db.collection("users")
      .where("verificationStatus", "==", "APPROVED")
      .get();
    snap.forEach((doc) => usersByUid.set(doc.id, doc.data()));
  } else if (departmentId) {
    const [deptUsersSnap, assignedStaffSnap] = await Promise.all([
      db.collection("users")
        .where("departmentId", "==", departmentId)
        .where("verificationStatus", "==", "APPROVED")
        .get(),
      db.collection("users")
        .where("assignedDepartmentIds", "array-contains", departmentId)
        .where("verificationStatus", "==", "APPROVED")
        .get(),
    ]);
    deptUsersSnap.forEach((doc) => usersByUid.set(doc.id, doc.data()));
    assignedStaffSnap.forEach((doc) => usersByUid.set(doc.id, doc.data()));
  }

  const recipientUids = [];
  usersByUid.forEach((user, uid) => {
    if (!uid || uid === createdByUid) return;
    if (user.notificationsEnabled === false) return;
    const isStaffOrFaculty = STAFF_ROLES.has(user.role);
    if (audienceKey === "UNIVERSITY") {
      recipientUids.push(uid);
      return;
    }
    if (isStaffOrFaculty) {
      const assigned = Array.isArray(user.assignedDepartmentIds)
        ? user.assignedDepartmentIds
        : [];
      if (assigned.includes(departmentId)) {
        recipientUids.push(uid);
      }
      return;
    }
    const keys = buildStudentAudienceKeys(user);
    if (keys.includes(audienceKey)) {
      recipientUids.push(uid);
    }
  });
  return recipientUids;
}

/**
 * Background FCM push fan-out triggered whenever an authorized announcement, task,
 * or schedule exception notification document is created in the named Firestore database.
 */
exports.sendTargetedPushNotification = onDocumentCreated(
  {
    document: "notifications/{notificationId}",
    database: DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const notification = snap.data() || {};
    const notificationId = event.params.notificationId;

    const title = String(notification.title || "").trim() || "تنبيه أكاديمي جديد";
    const body = String(notification.body || "").trim() || title;
    const category = String(notification.category || "ANNOUNCEMENT").trim();
    const postId = String(notification.postId || "").trim();
    const departmentId = String(notification.departmentId || "").trim();
    const audienceKey = String(notification.audienceKey || "").trim();

    const recipientUids = await resolvePushRecipientUids(notification);
    if (recipientUids.length === 0) return;

    const tokenEntries = [];
    const seenTokens = new Set();
    for (let i = 0; i < recipientUids.length; i += 25) {
      const uidSlice = recipientUids.slice(i, i + 25);
      const tokenSnaps = await Promise.all(
        uidSlice.map((uid) =>
          db.collection("users").doc(uid).collection("fcm_tokens").get()
        )
      );
      tokenSnaps.forEach((colSnap) => {
        colSnap.forEach((doc) => {
          const token = String(doc.get("token") || "").trim();
          if (token.length >= 20 && token.length <= 512 && !seenTokens.has(token)) {
            seenTokens.add(token);
            tokenEntries.push({ token, ref: doc.ref });
          }
        });
      });
    }

    if (tokenEntries.length === 0) return;

    const dataPayload = {
      extra_notification_id: String(notificationId),
      extra_post_id: postId,
      category,
      departmentId,
      audienceKey,
      title,
      body,
    };
    if (category === "TASK" && postId) {
      dataPayload.extra_task_id = postId;
    }
    const openTab = buildOpenTabForCategory(category);
    if (openTab) {
      dataPayload.extra_open_tab = openTab;
    }

    const messaging = getMessaging(app);
    const staleRefs = [];
    let successCount = 0;
    let failureCount = 0;

    for (let i = 0; i < tokenEntries.length; i += 500) {
      const batchEntries = tokenEntries.slice(i, i + 500);
      const response = await messaging.sendEachForMulticast({
        tokens: batchEntries.map((item) => item.token),
        notification: { title, body },
        data: dataPayload,
        android: {
          priority: "high",
          notification: {
            channelId: "academic_department_alerts",
            icon: "ic_notification_academic",
          },
        },
      });
      successCount += response.successCount;
      failureCount += response.failureCount;
      response.responses.forEach((res, idx) => {
        if (!res.success && res.error && STALE_FCM_ERROR_CODES.has(res.error.code)) {
          staleRefs.push(batchEntries[idx].ref);
        }
      });
    }

    if (staleRefs.length > 0) {
      await Promise.allSettled(staleRefs.map((ref) => ref.delete()));
    }

    console.log(
      `sendTargetedPushNotification(${notificationId}): recipients=${recipientUids.length}, tokens=${tokenEntries.length}, sent=${successCount}, failed=${failureCount}, pruned=${staleRefs.length}`
    );
  }
);
