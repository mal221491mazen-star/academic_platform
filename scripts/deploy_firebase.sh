#!/usr/bin/env bash
set -euo pipefail

PROJECT_ID="${FIREBASE_PROJECT_ID:-gen-lang-client-0723638232}"

echo "==> Checking Cloud Functions syntax..."
node --check functions/index.js

echo "==> Installing Cloud Functions dependencies..."
npm --prefix functions install --no-audit --no-fund

echo "==> Deploying Firestore rules, composite indexes, Storage rules, and Cloud Functions to project: ${PROJECT_ID}"
firebase deploy \
  --project "${PROJECT_ID}" \
  --only firestore:rules,firestore:indexes,storage,functions

echo "==> Deployment complete."
echo "Reminder: Ensure ADMIN_BOOTSTRAP_EMAIL is configured in Cloud Functions environment variables if using bootstrapSystemAdmin."
