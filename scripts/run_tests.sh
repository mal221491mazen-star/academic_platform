#!/usr/bin/env bash
set -euo pipefail

MODE="${1:---unit}"

run_static_checks() {
  echo "==> Checking core/ architectural boundary..."
  if grep -rnIE 'com\.example\.features\.' app/src/main/java/com/example/core/; then
    echo "ERROR: core/ must not import from features/!"
    exit 1
  fi
  echo "CLEAN_CORE_BOUNDARY"

  echo "==> Checking Cloud Functions & Firestore rules test JS syntax..."
  node --check functions/index.js
  node --check firestore.test.js
  echo "JS_SYNTAX_OK"
}

run_unit_tests() {
  echo "==> Compiling debug unit & Compose UI tests + running pure-JVM unit tests..."
  ./gradlew :app:compileDebugUnitTestKotlin \
    :app:testDebugUnitTest \
    --tests "com.example.AcademicImportAndRbacTest" \
    --tests "com.example.ExampleUnitTest"
}

run_robolectric_ui_tests() {
  echo "==> Running full unit + Robolectric Compose UI test suite (requires SDK 36 cached or internet)..."
  ./gradlew :app:testDebugUnitTest
}

run_rules_tests() {
  echo "==> Running Firestore security rules tests against emulator..."
  if ! command -v firebase >/dev/null 2>&1; then
    echo "ERROR: firebase CLI is not installed. Run: npm install -g firebase-tools"
    exit 1
  fi
  firebase emulators:exec --only firestore "node --test firestore.test.js"
}

case "${MODE}" in
  --unit)
    run_static_checks
    run_unit_tests
    ;;
  --ui)
    run_static_checks
    run_robolectric_ui_tests
    ;;
  --rules)
    run_static_checks
    run_rules_tests
    ;;
  --all)
    run_static_checks
    run_robolectric_ui_tests
    run_rules_tests
    ;;
  *)
    echo "Usage: bash scripts/run_tests.sh [--unit|--ui|--rules|--all]"
    exit 1
    ;;
esac

echo "==> Tests finished successfully (mode=${MODE})."
