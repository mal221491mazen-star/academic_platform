# Academic Department Platform (`منصة القسم`) — App Workflow

## 1. Overview & Architecture

- **Platform & Stack:** Native Android (Kotlin, Jetpack Compose, Material Design 3 in Light Mode with Flutter-inspired styling, RTL Arabic UI using the **Cairo** font).
- **Architecture:** Clean Architecture / MVVM (`domain` models & use cases, `data` Firebase repositories, `presentation` Compose screens & `ViewModel`s with `StateFlow`, manual dependency container in `AppContainer`).
- **Backend:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager) and Cloud Firestore (`firestore_database_id` with strict role- and audience-based `firestore.rules`).

---

## 2. Startup, Authentication & Access Gate Workflow

```text
[App Launch: MainActivity]
        │
        ▼
[Check Firebase Auth Session]
   ├── No Session ──► [AuthScreen] (Google Sign-In via CredentialManager)
   │                        │
   │                        ▼
   └── Signed In ──► [AuthenticatedPortalGate / OnboardingViewModel]
                            │
        ┌───────────────────┼───────────────────┐
        ▼                   ▼                   ▼
[No Profile OR        [Verification Status   [APPROVED]
 Editing Affiliation]  PENDING / REJECTED     │
        │              / SUSPENDED]           ▼
        ▼                   │          [MainPortalHost]
[EnrollmentOnboardingScreen]│          (Full Department Portal)
        │                   ▼
        └──────────► [VerificationPendingScreen]
                     (Restricted until Dept Head / Admin approves)
```

### Step-by-Step Entry Flow
1. **Launch & Intent Handling (`MainActivity`):**
   - Enables light edge-to-edge system bars and initializes notification channels (`academic_department_alerts` and `academic_task_deadlines`).
   - Checks incoming notification `Intent` extras:
     - `extra_post_id` → opens the specific announcement/post detail screen after authentication.
     - `extra_open_tab = "TASKS"` → jumps directly to the **المهام (Tasks)** tab from a 24-hour deadline notification.
2. **Authentication (`AuthScreen` & `AuthViewModel`):**
   - Attempts seamless credential sign-in on startup or lets the user tap **تسجيل الدخول بحساب Google** via Credential Manager.
3. **Bootstrap & Profile Gate (`OnboardingViewModel`):**
   - Runs `BootstrapAcademicDataUseCase` (seeds academic catalog/admin bootstrap if applicable).
   - Observes `/users/{uid}` and active colleges/departments/majors from Firestore.
   - **New user / editing affiliation:** Opens `EnrollmentOnboardingScreen` where the student enters their name, student number, college, department, major, and academic year (`YEAR_1`..`YEAR_5`). Submitting creates/updates `/users/{uid}` with `verificationStatus = PENDING` (unless bootstrapped `SYSTEM_ADMIN`).
   - **Pending / Rejected / Suspended:** Shows `VerificationPendingScreen` explaining the current status and blocking department data until approved. Users can edit their affiliation or sign out.
   - **Approved:** Enters `MainPortalHost`.

---

## 3. Roles & Audience Targeting

| Role | Capabilities |
| :--- | :--- |
| **`STUDENT`** (Approved) | Reads published announcements, schedules, regulations, and active tasks targeted to their department/major/academic year; toggles per-user task completion and notification preferences; reads/downloads regulation PDFs. |
| **`DEPARTMENT_HEAD`** (Approved) | All student views for assigned departments (`assignedDepartmentIds`) plus: approves/rejects/suspends pending students in their department, creates/publishes posts, manages course schedules, department regulations, and tasks, and views department audit logs. |
| **`SYSTEM_ADMIN`** (Approved) | Full management across all colleges/departments, assigns `DEPARTMENT_HEAD` / `SYSTEM_ADMIN` roles, creates colleges/departments/majors, manages university-wide and department-wide regulations, and manages all posts/schedules/tasks. |

**Audience Keys (`audienceKey`):**
Posts, notifications, and tasks target students using structured keys:
- `dept:{departmentId}`
- `dept:{departmentId}|major:{majorId}`
- `dept:{departmentId}|year:{academicYear}`
- `dept:{departmentId}|major:{majorId}|year:{academicYear}`

---

## 4. Main Portal Navigation (`MainPortalHost`)

- **Compact Screens (Phones):** Bottom `NavigationBar`
  - **Students:** `الإعلانات` (Feed) · `الجدول` (Schedule) · `المهام` (Tasks) · `اللوائح` (Regulations) · `حسابي` (Profile) + Top bar notification bell overlay.
  - **Staff (`DEPARTMENT_HEAD` / `SYSTEM_ADMIN`):** `الإعلانات` · `الجدول` · `المهام` · `اللوائح` · `الإدارة` (Admin) + Top bar notification bell and profile overlays + Floating Action Button (`+`) on Feed/Admin tabs to create posts.
- **Expanded Screens (Tablets / Foldables ≥ 600dp):** Side `NavigationRail` including `التنبيهات` and `حسابي` directly.

---

## 5. Feature Workflows by Screen

### A. Announcements Feed (`AnnouncementFeedScreen`)
1. **Header & Quick Portal Strip:** Displays department greeting, weekly announcement count, student targeting toggle (`كل إعلانات القسم` vs `المخصصة لسنتي وتخصصي`), and quick stat pills jumping to Today's Classes, Active Tasks, Regulations PDFs, and Notifications/Pending Approvals.
2. **Search & Topic Filtering:**
   - **Keyword Search Bar (`FlutterPillSearchBar`):** Filters in real time across title, content, author name, attachment file names, academic year, department name/code, and major name.
   - **Department Topic Chips (`مواضيع القسم`):** One-tap topic filters (e.g., `الاختبارات`, `الجداول والمحاضرات`, `مشاريع التخرج`, `التدريب الميداني`, `الإرشاد والتسجيل`, plus department majors).
   - **Advanced Filters:** Scope (`الكل`, `آخر 7 أيام`, `عام للقسم`, `بمرفقات`) and Academic Year (`YEAR_1`..`YEAR_5` / `ALL`).
3. **Post Details & Publishing (`PostDetailScreen` / `PostEditorScreen`):**
   - Staff can create, edit, attach files, publish/archive/withdraw posts, and optionally emit a `TargetedNotification` to `/notifications`.
   - Students tap any card to read full details and open attachments.

### B. Weekly Course Schedule (`ScheduleScreen`)
1. **Filter & Grouping:** Students/staff filter by academic year and program/major (`كل البرامج`, `مقررات مشتركة`, or a specific major). Entries are grouped chronologically by Arabic weekday (`السبت` → `الخميس`).
2. **Cards & Details:** Each course card shows session type (`LECTURE`, `LAB`, `TUTORIAL`), time slot, course code/name, instructor, and classroom/lab.
3. **Staff Management:** Department Heads and System Admins can add, edit, delete schedule entries, or seed sample schedules for a department.

### C. Academic Tasks & 24-Hour Local Notifications (`TasksScreen`)
1. **Task List & Progress:**
   - Displays completion progress bar, urgent count (due within 48h), and status/type filters (`الكل`, `قيد التنفيذ`, `عاجلة`, `مكتملة`, `متأخرة`; `تكليف عملي`, `مشروع مقرر`, `اختبار قصير`, etc.).
   - Grouping sections: **Urgent/Overdue** → **Upcoming** → **Completed**.
2. **Per-User Completion Toggle:**
   - Checking off a task writes/deletes a marker in `/users/{uid}/completed_tasks/{taskId}` without mutating the shared `/tasks/{taskId}` document.
3. **24-Hour Local Deadline Notification Trigger:**
   - **Control Card:** Includes an enable/disable `Switch` (persisted in `SharedPreferences`), runtime `POST_NOTIFICATIONS` permission check/request on Android 13+, count of tasks due within 24h or scheduled, and a manual **فحص المواعيد القريبة / إرسال تنبيه الآن** trigger.
   - **Automatic Sync (`AcademicNotificationHelper.sync24HourTaskReminders`):**
     - Incomplete active tasks with `dueAtMillis - 24h > now` → schedules a local `AlarmManager.setAndAllowWhileIdle` alarm for `TaskReminderReceiver` (`android:exported="false"`).
     - Incomplete active tasks already inside the 24-hour window (`now < dueAtMillis <= now + 24h`) → fires a local high-priority notification immediately (deduplicated per task ID & due timestamp).
     - Completed, inactive, or overdue tasks, or disabling reminders → cancels scheduled alarms.
   - Tapping the notification opens `MainActivity` with `EXTRA_OPEN_TAB = "TASKS"` directly into `TasksScreen`.

### D. Academic Regulations & PDFs (`RegulationsScreen`)
1. **Categorization:** Separates **University Regulations** (`UNIVERSITY`) and **Department Regulations** (`DEPARTMENT`), grouped by academic level (`AcademicYear`), with keyword search by title or document code.
2. **PDF Viewing & Download (`RegulationPdfManager` & `RegulationPdfViewerDialog`):**
   - Users can preview regulations directly in-app or download/save PDFs locally for offline viewing.
3. **Staff Management:** System Admins manage university/department regulations; Department Heads manage regulations scoped to their assigned departments (including PDF upload metadata & article highlights).

### E. Notifications, Profile & Admin Management
- **Notifications (`NotificationsScreen`):** Lists `/notifications` matching the user's department/audience; tapping marks `/users/{uid}/read_notifications/{id}` and opens the linked post.
- **Profile (`ProfileScreen`):** Displays verified academic affiliation, notification toggle (`users/{uid}.notificationsEnabled`), and Google Sign-Out.
- **Admin (`AdminManagementScreen`):** Multi-tab dashboard for managing department posts, reviewing pending student enrollments, assigning staff roles (`SYSTEM_ADMIN` only), adding departments/majors, and inspecting `/audit_logs`.

---

## 6. Firestore Data Model Summary

| Collection Path | Purpose | Access Pattern |
| :--- | :--- | :--- |
| `/colleges/{collegeId}` | College catalog | Authenticated read (active); System Admin write |
| `/departments/{departmentId}` | Department catalog | Authenticated read (active); System Admin write |
| `/majors/{majorId}` | Major / specialization catalog | Authenticated read (active); System Admin write |
| `/users/{userId}` | User profile, role & verification status | Owner / Dept Head (own dept) / System Admin |
| `/users/{userId}/private/{docId}` | Private email contact | Owner / System Admin |
| `/users/{userId}/read_notifications/{id}` | Per-user read notification markers | Owner only |
| `/users/{userId}/completed_tasks/{taskId}` | Per-user task completion markers | Owner only |
| `/posts/{postId}` | Announcements & targeted posts | Published + matching `audienceKey` for approved students; Staff manage |
| `/notifications/{notificationId}` | Targeted post notification feed | Matching `audienceKey` for approved students; Staff create |
| `/course_schedules/{scheduleId}` | Weekly department course schedules | Approved members of department read; Staff manage |
| `/regulations/{regulationId}` | University & department regulation PDFs | Active university or user's department read; Staff manage |
| `/tasks/{taskId}` | Department academic tasks & deadlines | Active + matching `audienceKey` for approved students; Staff manage |
| `/audit_logs/{logId}` | Immutable staff action history | Dept Head (own dept) / System Admin create & read |
