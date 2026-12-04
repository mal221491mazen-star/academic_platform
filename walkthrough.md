# Security Summary

This security review and hardening pass protects the Academic Department Portal across **Firestore Security Rules** (`firestore.rules`), **Cloud Storage Security Rules** (`storage.rules`), **trusted server-side provisioning** (`functions/index.js`, `scripts/bootstrap-admin.mjs`), and **Android client repositories** (`FirestoreUserProfileRepository.kt`, `UseCases.kt`, `AdminManagementScreen.kt`).

### 1. Trusted Administrator Bootstrap & Role Separation
- **No client-profile privilege trust:** Firestore and Storage rules **never** read `role` or `assignedDepartmentIds` from client-writable `/users/{uid}` documents to authorize admin or staff actions.
- **Server-only `/admins/{uid}` registry & Custom Claims:** `isSystemAdmin()` resolves exclusively from:
  1. Server-managed `/admins/{uid}` documents (`allow read, write: if false;` for all clients),
  2. Server-minted Firebase Auth Custom Claims (`admin == true` or `role == 'SYSTEM_ADMIN'`), or
  3. Verified Firebase Auth ID token email matching the owner identity (`email_verified == true`).
- **Separated `/staff_roles/{uid}` registry:** Department head assignments live in `/staff_roles/{userId}`. Clients can only create/update `DEPARTMENT_HEAD` assignments when already verified as `isSystemAdmin()`, and client SDK writes can **never** grant `SYSTEM_ADMIN` via `/staff_roles` or `/users`.
- **Trusted server processes:** `functions/index.js` (`bootstrapSystemAdmin`, `assignAcademicRole`) and `scripts/bootstrap-admin.mjs` use the Firebase Admin SDK against the named Firestore database (`ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd`) to verify an `ADMIN_BOOTSTRAP_EMAIL` allowlist or operator credentials, mint Auth Custom Claims, update `/admins` and `/staff_roles`, sync `/users` display metadata, and emit immutable `/audit_logs` records.
- **Hardened client registration & role resolution:** All new `/users/{uid}` client creates are strictly locked to `role == 'STUDENT'`, `verificationStatus == 'PENDING'`, and `assignedDepartmentIds == []`. `FirestoreUserProfileRepository.observeUserProfile` ignores client-tampered role fields on `/users/{uid}` and resolves authority solely from Auth Custom Claims, verified token identity, and `/staff_roles/{uid}`.

### 2. Strict Audience & Cross-Department Isolation
- **Audience enforcement on reads and writes:** `isValidPost` and `isValidAcademicTask` verify `audienceKey == expectedAudienceKey(departmentId, majorId, academicYear)` on every write so staff cannot mismatch audience tags. Students can read only `PUBLISHED` posts, `active == true` tasks, `active == true` schedules, and `active == true` regulations matching their `APPROVED` affiliation (`departmentId`, `majorId`, `academicYear`). Unapproved (`PENDING`, `REJECTED`, `SUSPENDED`) accounts are blocked from all academic collections.
- **Department head boundaries:** Department heads can list/approve `STUDENT` accounts, schedules, posts, tasks, and `DEPARTMENT`-scope regulations strictly within their assigned `departmentId`s in `/staff_roles` or Custom Claims. They cannot view or modify other departments, `UNIVERSITY`-scope regulations, or any `/admins` or `/staff_roles` accounts.

### 3. Anti-Forgery for Audit Logs, Notifications, and Attachments
- **Notifications parent-post verification:** Creating `/notifications/{id}` requires an existing `/posts/{postId}` with `status == 'PUBLISHED'` and identical `departmentId`, `audienceKey`, and `category`. Notification documents are immutable (`allow update: if false;`).
- **Audit log integrity:** `/audit_logs/{id}` denies all updates and deletes, requires `actorUid == request.auth.uid` and `actorName == currentUserData().displayName`, restricts `departmentId == 'SYSTEM'` and `SYSTEM`/`DEPARTMENT`/`MAJOR` targets to `SYSTEM_ADMIN`, and verifies `USER`-targeted department-head logs belong to the same department.
- **Attachment & PDF URL hardening:** All up to 5 attachment items in `posts` and `pdfUrl`/`fileName` fields in `regulations` validate size limits, allowed MIME types / `.pdf` extensions, and safe URL schemes (`https://`, `gs://`, `content://`, or empty).

### 4. Storage Rules Parity (`storage.rules`)
- Default-denies all paths (`/{allPaths=**}`).
- Uses cross-service `firestore.get`/`firestore.exists` against `/databases/ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd/documents/...` and trusted roles/claims (never `/users/{uid}.role`) to protect:
  - `/regulations/university/{regulationId}/{fileName}` (PDF <= 20 MB; System Admin write; approved members read active docs)
  - `/regulations/departments/{departmentId}/{regulationId}/{fileName}` (PDF <= 20 MB; assigned dept head/admin write; department-matched approved student read)
  - `/posts/{departmentId}/{postId}/{fileName}` (<= 10 MB allowed MIME types; mirrors `PUBLISHED` status & `audienceKey`)
  - `/tasks/{departmentId}/{taskId}/{fileName}` (<= 10 MB allowed MIME types; mirrors `active` status & `audienceKey`)

## PoC Verification

All 9 automated security rule test suites in `firestore.test.js` were executed live against the local **Firebase Firestore Emulator** (`127.0.0.1:8085`) and passed (`9 passed, 0 failed`):

1. **Unauthenticated lockdown:** Verified unauthenticated reads/writes fail across `colleges`, `posts`, `tasks`, `regulations`, `admins`, `staff_roles`, and `users`.
2. **Trusted bootstrap & profile-tampering resistance:**
   - Verified even the bootstrap owner email cannot self-create `/users/{uid}` with `role: "SYSTEM_ADMIN"` or `verificationStatus: "APPROVED"`.
   - Seeded `/users/tampered_admin` (`role: "SYSTEM_ADMIN"`) and `/users/tampered_head` (`role: "DEPARTMENT_HEAD"`) without `/admins` or `/staff_roles` backing and proved both fail every admin and department-head operation.
   - Verified `/admins/{uid}` rejects all client reads and writes even for a verified `SYSTEM_ADMIN`, and verified `SYSTEM_ADMIN` cannot write `role: "SYSTEM_ADMIN"` into `/staff_roles` or `/users` from a client SDK.
   - Verified `email_verified: false` spoofing is rejected, while verified `/admins/{uid}` and server custom claims (`admin: true`) are accepted.
3. **Self-promotion & affiliation reset:** Verified students cannot self-approve, self-promote, inject ghost fields, write `/staff_roles`, or change departments without resetting `verificationStatus` to `PENDING`.
4. **Cross-department isolation:** Verified CS Head cannot list/approve/suspend IS students, modify schedules/regulations/tasks in `dept_is`, or suspend/modify admin accounts.
5. **Audience isolation (Posts, Tasks, Regulations PDFs):** Verified approved CS Year 2 (`major_ai`) students cannot read Year 1, `major_se`, `DRAFT`, inactive, or IS-department content; pending students cannot read any department content; and cross-user `completed_tasks` access fails.
6. **Anti-forgery checks:** Verified forged `audienceKey` values on posts/tasks, malicious multi-element `attachments[1]` URLs (`javascript:alert(1)`), non-PDF filenames (`malware.apk`), forged `notifications` (missing/`DRAFT` parent post or mismatched `audienceKey`/`category`), notification updates, and forged or mutated `audit_logs` (`actorUid`/`actorName` spoofing, `SYSTEM` target/department spoofing, cross-department `USER` target) are all rejected.
7. **Storage rules validation & Android build:** Verified `storage.rules` structural/policy invariants via automated Node assertions in `firestore.test.js` (note: live Firebase Storage Emulator execution could not run in this container because Cloud Storage is not provisioned/installed in `/opt/firebase-emulators/`), and verified the Android project compiles cleanly with `compile_applet`.
