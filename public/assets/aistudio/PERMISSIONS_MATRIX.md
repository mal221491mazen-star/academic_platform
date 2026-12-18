# مصفوفة الصلاحيات لأصحاب المصلحة (Stakeholders Permissions Matrix)

توثّق هذه المصفوفة جميع الصلاحيات والأدوار لأصحاب المصلحة في **منصة الخدمات الأكاديمية للقسم والكلية** كما هي مطبّقة فعليًا على مستوى **قواعد أمان Firestore (`firestore.rules`)**، و**قواعد التخزين السحابي (`storage.rules`)**، و**نماذج وسياسات ميزات MVC (`GovernancePolicy`, `ScheduleExceptionPolicy`, Feature Models)**، و**واجهات التطبيق (`Compose Views`)**.

---

## 1. تعريف أصحاب المصلحة ومصادر الثقة (Stakeholders & Trust Sources)

تعمل المنصة وفق نموذج **انعدام الثقة (Zero Trust)**؛ حيث لا يُعتد بحقل `role` داخل مستند `/users/{uid}` لمنح الصلاحيات الإدارية، وإنما تُستمد السلطة الفعلية من مصادر موثوقة فقط:

| المعرف | صاحب المصلحة (Stakeholder) | مصدر التحقق الموثوق (Authoritative Source) | النطاق (Scope) |
| :--- | :--- | :--- | :--- |
| **G** | **مستخدم غير مسجل (Unauthenticated)** | لا يوجد (`request.auth == null`) | شاشة تسجيل الدخول فقط |
| **S-P** | **طالب قيد المراجعة / مرفوض / موقوف** | `/users/{uid}` بحالة `PENDING` أو `REJECTED` أو `SUSPENDED` | شاشة انتظار الاعتماد وإعادة تقديم الانتساب + عرض `statusReason` |
| **S-A** | **طالب معتمد (Approved Student)** | `/users/{uid}` بحالة `APPROVED` + `departmentId` صالح | تعاميم الجامعة (`UNIVERSITY`) + قسمه وتخصصه ومجموعته وسنته عبر 9 مفاتيح جمهور (`studentAudienceKeys`) |
| **FM** | **عضو هيئة تدريس (Faculty Member)** | `/staff_roles/{uid}` (`active == true`, `role == 'FACULTY_MEMBER'`, `assignedDepartmentIds`, `assignedCourseCodes`) أو Custom Claims | عرض أقسامه وجداولها ولوائحها، وإدارة المنشورات/المهام/التنبيهات **للمقررات المسندة إليه فقط (`courseCode`)** بدون أي وصول لبيانات الطلاب الخاصة (PII) |
| **DH** | **رئيس القسم (Department Head)** | `/staff_roles/{uid}` (`active == true`, `role == 'DEPARTMENT_HEAD'`) أو Custom Claims | الأقسام المسندة إليه فقط (`assignedDepartmentIds`) + تكليف وإلغاء تكليف أعضاء هيئة التدريس بقسمه |
| **D-RO** | **عميد للمتابعة والإشراف (Read-Only Dean)** | `/staff_roles/{uid}` (`role == 'DEAN'`, وجميع أعلام التفويض = `false`) أو Custom Claims | قراءة متعددة الأقسام ضمن `assignedDepartmentIds` + تصدير CSV مجمّع بدون PII |
| **D-DEL** | **عميد بتفويض انتقائي مؤقت (Delegated Dean)** | `/staff_roles/{uid}` (`role == 'DEAN'`) مع أي من: `canManageDepartmentHeads` / `canApproveStudents` / `canManageContentAndSchedules` + `delegationExpiresAt` | كل تفويض يعمل باستقلالية تامة ويسقط تلقائيًا فور انتهاء `delegationExpiresAt` ضمن `assignedDepartmentIds` |
| **SA** | **مشرف النظام (System Admin)** | `/admins/{uid}` (محجوب عن العملاء) أو Custom Claims (`admin`/`SYSTEM_ADMIN`) أو البريد المؤسس الموثق | كامل الجامعة وجميع الكليات والأقسام والعمليات + الإعلانات واللوائح على مستوى الجامعة |

### الرموز المستخدمة في الجداول
- ✅ **مسموح بالكامل**
- 🟡 **مسموح بنطاق مقيّد** (يُذكر القيد في العمود أو الملاحظات)
- 👁️ **قراءة / عرض فقط**
- ❌ **ممنوع (مرفوض من الواجهة وقواعد الأمان)**

---

## 2. المصفوفة الشاملة للعمليات الوظيفية (Functional Permissions Matrix)

### أ. المصادقة والملف الشخصي والانتساب الأكاديمي

| العملية / الصلاحية | غير مسجل (G) | طالب غير معتمد (S-P) | طالب معتمد (S-A) | عضو تدريس (FM) | رئيس قسم (DH) | عميد مراقب (D-RO) | عميد مفوّض (D-DEL) | مشرف نظام (SA) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| تسجيل الدخول بحساب Google | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| إنشاء ملفه الأولي (`/users/{uid}`) كطالب | ❌ | ✅ (`PENDING` أو ربط ذري بالكشف) | ❌ (مُنشأ مسبقًا) | ❌ | ❌ | ❌ | ❌ | ❌ |
| الربط التلقائي الثنائي بالكشف (`EMAIL_MATCH` / `ACTIVATION_CODE`) | ❌ | ✅ | ❌ (إن كان غير مربوط بعد) | ❌ | ❌ | ❌ | ❌ | ❌ |
| تعديل الاسم المعروض وتفضيل الإشعارات (`displayName`, `notificationsEnabled`) | ❌ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| تعديل الانتساب الأكاديمي مباشرة (`studentNumber`, `departmentId`, إلخ) | ❌ | 🟡 (إذا `PENDING`/`REJECTED` وغير مربوط) | ❌ (مقفول بعد الاعتماد أو الربط) | ❌ | ❌ (يُدار إداريًا) | ❌ | ❌ | ✅ |
| الاطلاع على سبب الرفض أو التعليق (`statusReason`) في شاشة الانتظار | ❌ | ✅ | — | — | 👁️ (يكتبه عند المراجعة) | 👁️ | 🟡 (عند مراجعة الطلاب) | ✅ |
| رفع طلب تعديل انتساب / مجموعة (`affiliation_change_requests`) | ❌ | ✅ | ✅ | ❌ (حساب غير طلابي) | 👁️ (مراجعة فقط) | 👁️ (مراجعة فقط) | 👁️ / 🟡 | ✅ |
| اعتماد / رفض طلب نقل تخصص أو مجموعة **داخل نفس القسم** | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canApproveStudents` ساري) | ✅ |
| اعتماد طلب نقل الطالب **إلى قسم آخر** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| اعتماد / رفض / تعليق حسابات الطلاب (`reviewStudent`) مع سبب إلزامي (5–400 حرف عند الرفض/التعليق) | ❌ | ❌ | ❌ | ❌ | ✅ (طلاب قسمه فقط) | ❌ | 🟡 (بشرط `canApproveStudents` ساري) | ✅ |

---

### ب. إدارة الأدوار والحوكمة والهيكل الأكاديمي

| العملية / الصلاحية | غير مسجل (G) | طالب غير معتمد (S-P) | طالب معتمد (S-A) | عضو تدريس (FM) | رئيس قسم (DH) | عميد مراقب (D-RO) | عميد مفوّض (D-DEL) | مشرف نظام (SA) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| قراءة الكليات والأقسام والتخصصات والمجموعات النشطة (`active == true`) | ❌ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| قراءة العناصر غير النشطة (`active == false`) في الهيكل | ❌ | ❌ | ❌ | 🟡 (تخصصات/مجموعات قسمه) | 🟡 (تخصصات/مجموعات) | 🟡 (أقسام/تخصصات/مجموعات) | 🟡 | ✅ |
| إنشاء / تعديل / حذف **الكليات (`colleges`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| إنشاء / تعديل / حذف **الأقسام (`departments`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| إنشاء / تعديل **التخصصات (`majors`)** | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| حذف التخصصات (`majors`) | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| إنشاء / تعديل / حذف **المجموعات الدراسية (`study_groups`)** | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| تعيين / تحديث / إلغاء تكليف **عضو هيئة تدريس (`FACULTY_MEMBER` ↔ `STUDENT`)** | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه مع تحديد المقررات) | ❌ | 🟡 (بشرط `canManageDepartmentHeads` ساري) | ✅ |
| تعيين / تحديث / إلغاء تكليف **رئيس قسم (`DEPARTMENT_HEAD` ↔ `STUDENT`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 (بشرط `canManageDepartmentHeads` ساري وضمن أقسامه ولغير نفسه) | ✅ |
| تعيين / تعديل **عميد (`DEAN`)** أو منحه التفويضات الثلاثة وتاريخ انتهائها (`delegationExpiresAt`) | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| منح صلاحية **مشرف نظام (`SYSTEM_ADMIN`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ (حصري لـ Admin SDK / الخادم) |

---

### ج. المحتوى الأكاديمي (الإعلانات، الجداول، المهام، اللوائح، التنبيهات)

| العملية / الصلاحية | غير مسجل (G) | طالب غير معتمد (S-P) | طالب معتمد (S-A) | عضو تدريس (FM) | رئيس قسم (DH) | عميد مراقب (D-RO) | عميد مفوّض (D-DEL) | مشرف نظام (SA) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| قراءة الإعلانات والمنشورات المنشورة (`UNIVERSITY` أو المطابقة لجمهور الطالب) | ❌ | ❌ | ✅ (`PUBLISHED` + 9 مفاتيح) | 👁️ (الجامعة + منشور قسمه أو مسودات مقرراته) | 👁️ (جميع حالات قسمه + `UNIVERSITY`) | 👁️ (جميع حالات أقسامه + `UNIVERSITY`) | 👁️ | ✅ |
| إنشاء / تعديل / تغيير حالة / تثبيت إعلانات **على مستوى الجامعة (`scope == UNIVERSITY`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| إنشاء / تعديل / تغيير حالة / تثبيت إعلانات ومستندات ومهام **القسم (`scope == DEPARTMENT`)** | ❌ | ❌ | ❌ | 🟡 (فئات `ANNOUNCEMENT`/`DOCUMENT`/`TASK` لمقرراته المسندة `courseCode` فقط) | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| معاينة نوع الجمهور وعدد المستلمين التقديري قبل الإرسال | — | — | — | ✅ | ✅ | — | 🟡 | ✅ |
| حذف المنشورات من قاعدة البيانات (`delete`) | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| قراءة جدول المحاضرات (`course_schedules`) | ❌ | ❌ | 🟡 (النشطة في قسمه ومجموعته/العام) | 👁️ (جداول أقسامه المسندة) | 👁️ (كل جداول قسمه) | 👁️ (كل جداول أقسامه) | 👁️ | ✅ |
| إضافة / تعديل / أرشفة (`active=false`) الحصص أو استيراد الجدول من Excel | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| قراءة المحاضرات التعويضية والتغييرات المؤقتة (`schedule_exceptions`) | ❌ | ❌ | 🟡 (`PUBLISHED` + `studentAudienceKeys()`) | 👁️ (مقررات وأقسامه) | 👁️ (كل حالات قسمه) | 👁️ (كل حالات أقسامه) | 👁️ | ✅ |
| إنشاء / تعديل / تغيير حالة المحاضرات التعويضية (`DRAFT`/`PUBLISHED`/`CANCELLED`/`COMPLETED`) | ❌ | ❌ | ❌ | 🟡 (لمقرراته المسندة `courseCode` فقط) | ✅ (أقسامه + ضبط سياسة إلزام السبب) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| الحذف الفيزيائي (`delete`) من `course_schedules` أو `schedule_exceptions` أو `regulations` أو `tasks` | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ (الأرشفة/الإلغاء فقط) |
| قراءة اللوائح الجامعية (`scope == UNIVERSITY`) | ❌ | ❌ | 👁️ (`active == true`) | 👁️ (`active == true`) | 👁️ | 👁️ | 👁️ | ✅ |
| إنشاء / تعديل / أرشفة اللوائح الجامعية (`UNIVERSITY`) | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| قراءة لوائح القسم (`scope == DEPARTMENT`) | ❌ | ❌ | 👁️ (`active == true` لقسمه) | 👁️ (`active == true` لأقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ | ✅ |
| إنشاء / تعديل / أرشفة لوائح القسم (`DEPARTMENT`) | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| تسجيل حدث التدقيق عند فتح أو تحميل لائحة PDF (`REGULATION_OPENED`) | ❌ | ❌ | ✅ (للمعتمدين) | ✅ | ✅ | ✅ | ✅ | ✅ |
| قراءة المهام والواجبات (`tasks`) | ❌ | ❌ | 👁️ (`active == true` + `audienceKey`) | 👁️ (النشطة بأقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ | ✅ |
| تعليم المهمة كمكتملة (`completed_tasks`) وتفعيل تذكير 24 ساعة | ❌ | ❌ | ✅ (لحسابه فقط) | ✅ (لحسابه فقط) | ✅ (لحسابه فقط) | ✅ (لحسابه فقط) | ✅ (لحسابه فقط) | ✅ (لحسابه فقط) |
| إنشاء / تعديل / أرشفة (`active=false`) المهام الأكاديمية (`tasks`) | ❌ | ❌ | ❌ | 🟡 (فقط للمقررات المسندة `courseCode` بأقسامه) | ✅ (أقسامه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| قراءة التنبيهات الموجهة (`notifications`) وتحديدها كمقروءة (`read_notifications`) | ❌ | ❌ | 🟡 (`UNIVERSITY` أو `audienceKey` + قراءة لحسابه) | 👁️ (`UNIVERSITY` وتنبيهات قسمه) | 👁️ (تنبيهات قسمه و`UNIVERSITY`) | 👁️ | 👁️ | ✅ |
| إرسال تنبيه موجّه عند نشر إعلان/جدول/مهمة (`notifications`) | ❌ | ❌ | ❌ | 🟡 (لبوست منشور أو مهمة نشطة لمقرره المسند) | ✅ (بشرط وجود هدف مطابق بقسمه) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| حذف تنبيهات من قاعدة البيانات (`notifications`) | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |

---

### د. الاستيراد من Excel وكشوف الطلاب والتقارير والتدقيق

| العملية / الصلاحية | غير مسجل (G) | طالب غير معتمد (S-P) | طالب معتمد (S-A) | عضو تدريس (FM) | رئيس قسم (DH) | عميد مراقب (D-RO) | عميد مفوّض (D-DEL) | مشرف نظام (SA) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| استعراض قائمة كشف الطلاب (`student_roster` - `list`) أو بيانات الطلاب (`users` لغيره) | ❌ | ❌ | ❌ (ممنوع منعًا باتًا) | ❌ (ممنوع؛ صفر PII) | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | ✅ |
| قراءة سجل طالب واحد (`student_roster` - `get`) | ❌ | 🟡 (إذا مربوط به أو تطابق البريد الجامعي الموثق) | 🟡 (سجله المربوط أو بريده الموثق) | ❌ | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | ✅ |
| استيراد / إنشاء / تحديث كشف الطلاب (`student_roster`) وإصدار رموز التفعيل | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه؛ دون فك ربط طالب مربوط) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ (بما فيها حذف السجل أو فك الربط) |
| قراءة دفعات الاستيراد (`import_batches`) وتقارير إرسال الإشعارات (`notification_dispatches`) | ❌ | ❌ | ❌ | ❌ | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | ✅ |
| إنشاء سجل دفعة استيراد أو تقرير إشعار | ❌ | ❌ | ❌ | ❌ | ✅ (أقسامه؛ غير قابل للتعديل/الحذف) | ❌ | 🟡 (بشرط `canManageContentAndSchedules` ساري) | ✅ |
| تصدير تقارير CSV متوافقة مع الخصوصية (`UTF-8 BOM`، تحييد الصيغ، صفر PII) | ❌ | 🟡 (انتسابه وجدوله ومهامه فقط) | 🟡 (انتسابه وجدوله ومهامه فقط) | 🟡 (مهام مقرراته المسندة فقط) | ✅ (إحصائيات أقسامه المجمعة + المهام) | ✅ (إحصائيات أقسامه المجمعة + المهام) | ✅ | ✅ (شامل الكل بدون PII) |
| قراءة سجل التدقيق الأمني (`audit_logs`) | ❌ | ❌ | ❌ | ❌ | 👁️ (أقسامه) | 👁️ (أقسامه) | 👁️ (أقسامه) | ✅ |
| إنشاء إدخال تدقيق (`audit_logs` - Append-Only) | ❌ | ❌ | 🟡 (`REGULATION_OPENED` فقط) | 🟡 (`POST`/`TASK`/`NOTIFICATION`/`REGULATION`) | ✅ (أقسامه وللأهداف المصرحة) | 🟡 (`REGULATION_OPENED` فقط) | 🟡 (حسب أعلام التفويض السارية) | ✅ |
| تعديل أو حذف سجلات التدقيق أو دفعات الاستيراد أو تقارير الإشعارات | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ (محظور دائمًا) |

---

## 3. مصفوفة قواعد الأمان حسب مجموعات Firestore (`firestore.rules`)

| المجموعة / المسار (`Collection Path`) | قراءة (`get` / `list`) | إنشاء (`create`) | تعديل (`update`) | حذف (`delete`) |
| :--- | :--- | :--- | :--- | :--- |
| `/admins/{adminId}` | ❌ ممنوع للجميع | ❌ ممنوع للجميع | ❌ ممنوع للجميع | ❌ ممنوع للجميع |
| `/staff_roles/{userId}` | المالك (`get` فقط)، `SA`، `D-DEL` (`canManageDepartmentHeads` لـ `DH`/`FM`)، أو `DH` (لـ `FM` بقسمه) | `SA`، `D-DEL` (`canManageDepartmentHeads` لـ `DH`/`FM` ضمن أقسامه)، أو `DH` (لـ `FM` بقسمه مع `assignedCourseCodes`) | `SA`، `D-DEL` (نفس الشروط)، أو `DH` (لـ `FM` بقسمه) | `SA`، `D-DEL` (لـ `DH`/`FM` بأقسامه)، أو `DH` (لـ `FM` بقسمه) |
| `/colleges/{id}` | أي مسجل دخول (`active == true`) أو `SA` | `SA` | `SA` | `SA` |
| `/departments/{id}` | أي مسجل دخول (`active == true`) أو طاقم/عميد القسم أو `SA` | `SA` | `SA` | `SA` |
| `/majors/{id}` | أي مسجل دخول (`active == true`) أو طاقم/عميد/عضو تدريس القسم أو `SA` | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA` |
| `/study_groups/{id}` | أي مسجل دخول (`active == true`) أو طاقم/عميد/عضو تدريس القسم أو `SA` | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) |
| `/users/{userId}` | المالك، `SA`، أو `DH`/`DEAN` لقسم المستخدم (ممنوع على `FM` لغيره) | المالك فقط (`STUDENT` + `PENDING` أو `atomicRosterClaimValid`) | المالك، `SA`، `DH`/`D-DEL` (`canApproveStudents` بمراجعة الطلاب مع `statusReason` إجباري 5–400 للرفض/التعليق)، أو إسناد/إلغاء الأدوار عبر `canAssignUserRoleByStaff` | `SA` |
| `/users/{uid}/private/{docId}` | المالك أو `SA` | المالك | المالك | المالك |
| `/users/{uid}/read_notifications/{id}` | المالك فقط | المالك فقط | المالك فقط | المالك فقط |
| `/users/{uid}/completed_tasks/{id}` | المالك فقط | المالك فقط | المالك فقط | المالك فقط |
| `/student_roster/{studentNo}` | `list`: `SA`/`DH`/`DEAN`؛ `get`: المذكورون أو المربوط أو تطابق البريد الموثق (ممنوع على `FM`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`/`D-DEL` (دون خطف `boundUid`)، أو الطالب عبر ربط ثنائي ذري | `SA` |
| `/student_activation_index/{hash}` | `get`: أي مسجل (للبحث بالتذكرة المشفرة فقط)؛ `list`: `SA`/`DH`/`DEAN` | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`/`D-DEL`، أو الطالب (تحديث `used=true` لمرة واحدة) | `SA` |
| `/affiliation_change_requests/{id}` | مقدم الطلب، `SA`، أو `DH`/`DEAN` للقسم الحالي أو المطلوب | صاحب الطلب (`status == PENDING`) | `SA`، `DH`، أو `D-DEL` (`canApproveStudents`) للقسم الحالي/المطلوب | `SA` |
| `/import_batches/{id}` | `SA` أو `DH`/`DEAN` للقسم (ممنوع على `FM`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | ❌ ممنوع للجميع | ❌ ممنوع للجميع |
| `/notification_dispatches/{id}` | `SA` أو `DH`/`DEAN` للقسم (ممنوع على `FM`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | ❌ ممنوع للجميع | ❌ ممنوع للجميع |
| `/posts/{postId}` | `SA`/`DH`/`DEAN` للقسم، `FM` (المنشور أو لمقرره)، أو `S-A` (`PUBLISHED` + `studentAudienceKeys()` شامل `UNIVERSITY`) | `UNIVERSITY`: `SA`؛ القسم: `SA`/`DH`/`D-DEL` (محتوى) أو `FM` (`ANNOUNCEMENT`/`DOCUMENT`/`TASK` لمقرره `courseCode`) | نفس صلاحيات الإنشاء حسب النطاق والمقرر | `SA` |
| `/notifications/{id}` | `SA`/`DH`/`DEAN`/`FM` للقسم، `UNIVERSITY` للمعتمدين والطاقم، أو `S-A` ضمن `studentAudienceKeys()` | `UNIVERSITY`: `SA`؛ القسم: `SA`/`DH`/`D-DEL` أو `FM` (مرتبط بـ `/posts` منشور أو `/tasks` نشط بنفس القسم والجمهور والمقرر) | ❌ ممنوع للجميع | `SA` |
| `/audit_logs/{id}` | `SA` أو `DH`/`DEAN` للقسم | `SA`، `DH`، `D-DEL` (حسب التفويض)، `FM` (`POST`/`TASK`/`NOTIFICATION`/`REGULATION`)، وأي `S-A` لحدث `REGULATION_OPENED` فقط | ❌ ممنوع للجميع | ❌ ممنوع للجميع |
| `/course_schedules/{id}` | `SA`/`DH`/`DEAN`/`FM` للقسم، أو `S-A` (النشطة لقسمه ومجموعته/العام) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`) | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules`؛ يشمل الأرشفة `active=false`) | ❌ ممنوع للجميع (أرشفة فقط) |
| `/schedule_exceptions/{id}` | `SA`/`DH`/`DEAN`/`FM` للقسم، أو `S-A` (`PUBLISHED` + `studentAudienceKeys()`) | `SA`/`DH`/`D-DEL` (محتوى) أو `FM` (لمقرره `courseCode`؛ `DRAFT`/`PUBLISHED` فقط) | نفس شروط الإنشاء مع ثبات `collegeId`/`departmentId`/`createdByUid`/`createdAt` | ❌ ممنوع للجميع (تغيير حالة فقط) |
| `/regulations/{id}` | `SA`/`DH`/`DEAN`؛ `FM`/`S-A` للنشطة بالجامعة أو القسم | `UNIVERSITY`: `SA`؛ `DEPARTMENT`: `SA`/`DH`/`D-DEL` (`canManageContentAndSchedules`) | حسب النطاق (يشمل الأرشفة `active=false`) | ❌ ممنوع للجميع (أرشفة فقط) |
| `/tasks/{taskId}` | `SA`/`DH`/`DEAN` للقسم؛ `FM` للنشطة بقسمه؛ `S-A` للنشطة ضمن `studentAudienceKeys()` | `SA`/`DH`/`D-DEL` (محتوى) أو `FM` (لمقرره `courseCode` بقسمه) | نفس شروط الإنشاء (يشمل الأرشفة `active=false`) | ❌ ممنوع للجميع (أرشفة فقط) |

---

## 4. مصفوفة قواعد التخزين السحابي (`storage.rules`)

| مسار الملف في Firebase Storage | القراءة (`get` / `list`) | الرفع والتحديث (`create` / `update`) | الحذف (`delete`) | قيود الملف |
| :--- | :--- | :--- | :--- | :--- |
| `/regulations/university/{regId}/{file}` | `SA`، الطاقم/التدريس المعتمد، أو `S-A` إذا اللائحة `UNIVERSITY` ونشطة | `SA` فقط | `SA` فقط | PDF فقط ≤ 20 MB |
| `/regulations/departments/{deptId}/{regId}/{file}` | `SA`/`DH`/`DEAN`/`FM` للقسم، أو `S-A` بنفس القسم واللائحة نشطة | `SA`، `DH`، أو `D-DEL` (`canManageContentAndSchedules` ساري) | `SA`، `DH`، أو `D-DEL` | PDF فقط ≤ 20 MB |
| `/posts/{deptId}/{postId}/{file}` | `SA`/`DH`/`DEAN` للقسم، `FM` (المنشور أو لمقرره)، أو `S-A` إذا `PUBLISHED` ومطابق لجمهور الطالب | `SA`/`DH`/`D-DEL` للقسم، أو `FM` (عند تطابق `courseCode` بالمنشور) | `SA`/`DH`/`D-DEL` | PDF / صور / Word / Excel / TXT ≤ 10 MB |
| `/tasks/{deptId}/{taskId}/{file}` | `SA`/`DH`/`DEAN` للقسم، `FM` (المهمة نشطة)، أو `S-A` إذا `active == true` ومطابقة للجمهور | `SA`/`DH`/`D-DEL` للقسم، أو `FM` (عند تطابق `courseCode` بالمهمة) | `SA`/`DH`/`D-DEL` | PDF / صور / Word / Excel / TXT ≤ 10 MB |
| أي مسار آخر | ❌ مرفوض | ❌ مرفوض | ❌ مرفوض | — |

---

## 5. مصفوفة الوصول إلى الشاشات والأزرار في التطبيق (`Compose UI`)

| الشاشة / الميزة في الواجهة | غير مسجل (G) | طالب غير معتمد (S-P) | طالب معتمد (S-A) | عضو تدريس (FM) | رئيس قسم (DH) | عميد (D-RO / D-DEL) | مشرف نظام (SA) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `AuthScreen` (تسجيل الدخول عبر Google) | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| `EnrollmentOnboardingScreen` (تقديم/إعادة تقديم الانتساب أو تفعيل الكشف) | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ |
| `VerificationPendingScreen` (بانتظار الاعتماد + إبراز `statusReason` + تعديل الانتساب) | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ |
| تبويب **الإعلانات (`AnnouncementFeedScreen`)** | ❌ | ❌ | 👁️ (شامل `UNIVERSITY` + عاجل/مثبّت) | ✅ (إنشاء/تعديل/تثبيت لمقرراته + معاينة العدد) | ✅ (+ معاينة الجمهور والعدد) | 👁️ / 🟡 (تحرير إذا `canManageContentAndSchedules`) | ✅ (+ إعلانات الجامعة + تهيئة بيانات) |
| تبويب **الجدول (`ScheduleScreen`)** | ❌ | ❌ | 👁️ (جدول مجموعته/قسمه + قسم «محاضرات تعويضية وتغييرات مؤقتة») | 🟡 (عرض الجدول + إدارة المحاضرات التعويضية لمقرراته) | ✅ (+ إضافة/تعديل/أرشفة + استيراد Excel + المحاضرات التعويضية وسياسة السبب) | 👁️ / 🟡 (`canManageContentAndSchedules`) | ✅ |
| تبويب **المهام (`TasksScreen`)** | ❌ | ❌ | ✅ (عرض + إنجاز + تذكير 24 ساعة) | ✅ (إضافة/تعديل/أرشفة لمقرراته + معاينة العدد) | ✅ (+ إضافة/تعديل/أرشفة وإرسال تنبيه) | 👁️ / 🟡 (`canManageContentAndSchedules`) | ✅ |
| تبويب **اللوائح (`RegulationsScreen`)** | ❌ | ❌ | 👁️ (عرض/تحميل + تسجيل `REGULATION_OPENED`) | 👁️ (عرض/تحميل + تسجيل `REGULATION_OPENED`) | ✅ (لوائح القسم + أرشفة + تسجيل الفتح) | 👁️ / 🟡 (`canManageContentAndSchedules`) | ✅ (لوائح الجامعة والأقسام + أرشفة) |
| شاشة/تبويب **التنبيهات (`NotificationsScreen`)** | ❌ | ❌ | ✅ (عرض المستهدف و`UNIVERSITY` + قراءة الكل) | ✅ (عرض تنبيهات القسم و`UNIVERSITY`) | ✅ (عرض تنبيهات القسم و`UNIVERSITY`) | ✅ | ✅ |
| تبويب **الإدارة (`AdminManagementScreen`)** | ❌ | ❌ | ❌ (مخفي كليًا) | ❌ (مخفي كليًا؛ صفر PII) | ✅ (طلاب، انتساب، كشف، جدول، تخصصات، مجموعات، تكليف تدريس، تدقيق) | 🟡 (تُفتح `DeanDashboardScreen`؛ الأزرار مفعلة فقط حسب التفويضات السارية) | ✅ (إدارة شاملة + كليات وأقسام + أدوار + تفويضات العميد) |
| **لوحة العميد (`DeanDashboardScreen`)** | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ (إحصائيات، كشوف، دفعات، تصدير CSV بدون PII، وترقية/سحب حسب التفويض) | ✅ (+ تصدير CSV) |
| تبويب **حسابي (`ProfileScreen`)** | ❌ | ❌ | ✅ (+ طلب تعديل الانتساب + تصدير CSV الشخصي) | ✅ (+ تصدير CSV مقرراته) | ✅ (+ تصدير CSV أقسامه) | ✅ | ✅ |

---

## 6. قيود الأمان ومنع تصعيد الصلاحيات (Anti-Escalation Guardrails)

1. **عدم إمكانية التصعيد الذاتي أو التفويض غير المحدود**: لا يملك أي مستخدم (بمن فيهم العميد أو رئيس القسم أو عضو هيئة التدريس) صلاحية تعديل دوره الشخصي أو منح نفسه أقسامًا أو مقررات إضافية أو أي تفويض قيادي؛ وتسقط تفويضات العميد تلقائيًا عند تجاوز `delegationExpiresAt`.
2. **عزل بيانات الطلاب عن أعضاء هيئة التدريس**: لا يملك `FACULTY_MEMBER` صلاحية استعراض مستندات `/users` لغيره أو `/student_roster` أو `/import_batches` أو تقارير CSV الجماعية، وتنحصر كتابته في `ANNOUNCEMENT`/`DOCUMENT`/`TASK` والمهام لمقرراته المسندة فقط.
3. **منع التزوير في الإشعارات**: لا يُقبل إنشاء أي وثيقة في `/notifications` إلا إذا كان `postId` يشير فعليًا إلى منشور `PUBLISHED` في `/posts` (بقسم وتخصص ومقرر متطابق) أو مهمة `active == true` في `/tasks`.
4. **حماية بيانات الطلاب (Zero PII Probing) وخصوصية التصدير**: لا يمكن لأي طالب أو عضو تدريس استعلام `list` على `student_roster`؛ وتُصدّر ملفات CSV بترميز `UTF-8 BOM` مع تحييد صيغ الجداول (`=`, `+`, `-`, `@`, `Tab`) وبدون أي رقم جامعي أو بريد أو معرف UID.
5. **ثبات السجلات والأرشفة اللينة**: تُمنع عمليات `delete` الفيزيائية كليًا على `tasks` و`course_schedules` و`regulations` وتُستبدل بالأرشفة اللينة (`active = false`)، بينما تظل `audit_logs` (شاملة `REGULATION_OPENED`) و`import_batches` و`notification_dispatches` للإضافة فقط (`Append-Only`).
