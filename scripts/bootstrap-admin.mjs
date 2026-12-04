#!/usr/bin/env node
/**
 * Trusted operator CLI to provision the initial SYSTEM_ADMIN without client profile trust.
 * Usage:
 *   GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json \
 *   ADMIN_EMAIL=admin@university.edu \
 *   node scripts/bootstrap-admin.mjs
 */
import { initializeApp, applicationDefault } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, FieldValue } from "firebase-admin/firestore";

const DATABASE_ID = "ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd";
const PROJECT_ID = process.env.GCP_PROJECT || "gen-lang-client-0723638232";
const targetEmail = (process.env.ADMIN_EMAIL || "").trim();
const targetUidArg = (process.env.ADMIN_UID || "").trim();

if (!targetEmail && !targetUidArg) {
  console.error("Error: Set ADMIN_EMAIL or ADMIN_UID in environment before running.");
  process.exit(1);
}

const app = initializeApp({
  credential: applicationDefault(),
  projectId: PROJECT_ID,
});

const auth = getAuth(app);
const db = getFirestore(app, DATABASE_ID);

async function main() {
  const userRecord = targetUidArg
    ? await auth.getUser(targetUidArg)
    : await auth.getUserByEmail(targetEmail);

  if (!userRecord.emailVerified) {
    throw new Error(`Refusing admin bootstrap for unverified email (${userRecord.email || userRecord.uid}).`);
  }

  await auth.setCustomUserClaims(userRecord.uid, {
    ...(userRecord.customClaims || {}),
    admin: true,
    role: "SYSTEM_ADMIN",
  });

  const batch = db.batch();
  batch.set(db.collection("admins").doc(userRecord.uid), {
    uid: userRecord.uid,
    email: userRecord.email || "",
    grantedBy: "OPERATOR_CLI_ADC",
    grantedAt: FieldValue.serverTimestamp(),
  });
  batch.set(
    db.collection("users").doc(userRecord.uid),
    {
      role: "SYSTEM_ADMIN",
      verificationStatus: "APPROVED",
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );
  batch.set(db.collection("audit_logs").doc(), {
    action: "ADMIN_BOOTSTRAPPED",
    actorUid: userRecord.uid,
    actorName: userRecord.displayName || userRecord.email || userRecord.uid,
    departmentId: "SYSTEM",
    targetType: "SYSTEM",
    targetId: userRecord.uid,
    summary: `Operator CLI provisioned SYSTEM_ADMIN for ${userRecord.uid}`,
    createdAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();

  console.log(`Successfully provisioned trusted SYSTEM_ADMIN for uid=${userRecord.uid}`);
}

main().catch((err) => {
  console.error("Bootstrap failed:", err.message || err);
  process.exit(1);
});
