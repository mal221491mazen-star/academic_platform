# منصة الخدمات الأكاديمية للقسم والكلية (Academic Department Platform)

منصة أندرويد متكاملة لإدارة الشؤون الأكاديمية على مستوى الجامعة والكلية والقسم والتخصص والمجموعة الدراسية، مبنية بلغة **Kotlin** وواجهة **Jetpack Compose (Material 3)** مع دعم كامل للغة العربية (**RTL**) ومعمارية **MVC + Feature-Driven Architecture** متصلة بـ **Firebase (Auth, Cloud Firestore, Cloud Storage, App Check, Cloud Functions)**.

---

## 1. هيكلية المشروع الحالية

```text
.
├── app/
│   ├── build.gradle.kts                     # إعدادات بناء التطبيق وتبعيات Compose / Firebase / Credential Manager / Tests
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml          # الصلاحيات وإعداد التطبيق والأيقونة التكيفية
│       │   ├── res/                         # النصوص العربية، الثيمات، الأيقونة التكيفية، والرسوميات
│       │   └── java/com/example/
│       │       ├── MainActivity.kt          # نقطة الدخول وتهيئة App Check والتحقق من الجلسة وتوجيه بوابة الطالب/الطاقم
│       │       ├── AppContainer.kt          # حاوية الاعتماديات وربط FirebaseFirestore بقاعدة البيانات المسماة ونماذج الميزات
│       │       ├── core/                    # نواة مشتركة معزولة (صفر استيرادات من features/):
│       │       │   ├── mvc/                 # MvcController وrememberMvcController وUiState
│       │       │   ├── model/               # الكيانات المشتركة: AcademicEnums, AcademicPost, UserProfile, Catalog, Roster
│       │       │   ├── config/              # AppCheckConfig, FirestoreErrorHandler, BootstrapConstants
│       │       │   ├── storage/             # CloudStorageModel وStoragePathResolver (رفع اللوائح والمرفقات)
│       │       │   ├── notifications/       # AcademicNotificationHelper, TaskReminderReceiver, NotificationDispatcher
│       │       │   ├── spreadsheet/         # SpreadsheetParser, SpreadsheetUriReader, ImportSecurityHasher, AcademicLookupHelper
│       │       │   ├── catalog/             # CatalogModel وDefaultAcademicCatalog
│       │       │   ├── identity/            # UserProfileModel
│       │       │   ├── roster/              # RosterModel
│       │       │   ├── audit/               # AuditModel
│       │       │   └── ui/                  # PortalTab, DesignComponents, AcademicPostCard, AcademicDropdownField, theme/
│       │       └── features/                # 10 ميزات مستقلة بنمط model / controller / view:
│       │           ├── auth/                # تسجيل الدخول عبر Google (Credential Manager)
│       │           ├── onboarding/          # تقديم الانتساب والتفعيل الثنائي وشاشة انتظار الاعتماد
│       │           ├── portal/              # MainPortalScaffold, PortalController, GovernanceReportExporter
│       │           ├── announcements/       # الإعلانات والأخبار وتفاصيل المنشور والمحرر والمرفقات السحابية
│       │           ├── schedule/            # الجدول الأسبوعي، استيراد Excel، والمحاضرات التعويضية (schedule_exceptions)
│       │           ├── tasks/               # المهام والواجبات والتذكير المحلي قبل 24 ساعة
│       │           ├── regulations/         # اللوائح الأكاديمية وعارض/رافع PDF السحابي
│       │           ├── notifications/       # التنبيهات الموجهة وسجل الإرسال
│       │           ├── governance/          # لوحة الإدارة والعميد واستيراد الطلاب وسياسات GovernancePolicy
│       │           └── profile/             # الملف الأكاديمي وطلبات تعديل الانتساب وتصدير CSV
│       └── test/java/com/example/
│           ├── AcademicImportAndRbacTest.kt # اختبارات الوحدة لتحليل XLSX/CSV وكشف التعارضات وصلاحيات العميد والجمهور
│           ├── ExampleRobolectricTest.kt    # اختبار موارد أندرويد بـ Robolectric
│           └── ExampleUnitTest.kt
├── functions/
│   └── index.js                             # Cloud Functions: bootstrapSystemAdmin, assignAcademicRole, claimStudentRosterEnrollment
├── firestore.rules                          # قواعد أمان Firestore بنموذج Zero Trust وRBAC متعدد المستويات
├── storage.rules                            # قواعد أمان Firebase Storage للوائح ومرفقات المنشورات والمهام
├── firestore.test.js                        # اختبارات قواعد الأمان عبر @firebase/rules-unit-testing
├── firebase.json                            # إعدادات قاعدة البيانات والمحاكي المحلي (Port 8085)
├── firebase-blueprint.json                  # مخطط الكيانات المرجعي للقاعدة
├── APP_WORKFLOW.md                          # توثيق تدفق عمل التطبيق
└── DEVELOPMENT_REPORT.md                  # تقرير التطوير وخطة الترحيل ونتائج الفحص
```

---

## 2. المهام المنفذة

1. **الهيكل الأكاديمي ذو المعرفات الثابتة**:
   - بناء التسلسل الكامل: `University -> College (collegeId) -> Department (departmentId) -> Major (majorId) -> StudyGroup (groupId)`.
   - ربط السجلات والجداول والإعلانات والمهام بالمعرفات الثابتة لضمان بقاء العلاقات التاريخية سليمة عند تغيير مسميات الأقسام أو المجموعات.

2. **منظومة الصلاحيات (RBAC) عبر الواجهة وقواعد الأمان**:
   - **مسؤول النظام (`SYSTEM_ADMIN`)**: إدارة الكليات والأقسام والتخصصات والمجموعات، تعيين العمداء ورؤساء الأقسام، تفويض العميد (`canManageDepartmentHeads`)، مراجعة التدقيق وطلبات النقل بين الأقسام.
   - **العميد (`DEAN`)**: لوحة متابعة متعددة الأقسام (`DeanDashboardScreen`) تقتصر على `assignedDepartmentIds`؛ قراءة بيانات الطلاب والجداول والمنشورات والتقارير ودفعات الاستيراد وسجلات التدقيق، مع صلاحية تعيين/اعتماد رؤساء الأقسام داخل أقسامه **فقط** عند منحه تفويض `canManageDepartmentHeads = true`.
   - **رئيس القسم (`DEPARTMENT_HEAD`)**: إدارة تخصصات ومجموعات قسمه، استيراد الطلاب والجداول من Excel، نشر الإعلانات واللوائح والمهام والإشعارات الموجهة، تفعيل الطلاب، والبت في طلبات تعديل الانتساب داخل القسم.
   - **الطالب (`STUDENT`)**: عرض بياناته المعتمدة والمحتوى الموجه لقسمه وتخصصه ومجموعته وسنته، إكمال المهام مع التذكير المحلي قبل 24 ساعة، البحث في الإعلانات، وتقديم طلب تعديل انتساب عند الحاجة.

3. **استيراد قوائم الطلاب من Excel (`StudentImportScreen`)**:
   - محلل مدمج دون مكتبات خارجية (`SpreadsheetParser`) يدعم `.xlsx` و`.csv` (مع رفض `.xls` الثنائية والملفات التالفة أو الأكبر من 5 ميجابايت، وحماية XML من XXE وZip Bombs، ودون تخزين دائم للملف الخام).
   - تحليل مسبق (`StudentRosterImportAnalyzer`) يعرض المعاينة والفروقات (`جديد`، `تحديث مقترح`، `مطابق`، `تعارض مع حساب مرتبط`، `مكرر داخل الملف`، `خطأ في الصف`)، ويمنع الاستيراد لقسم غير مخول، ويدعم إعادة التشغيل دون تكرار اعتمادًا على `studentNumber`.
   - إصدار رموز تفعيل مشفرة بـ `SHA-256` في `student_activation_index` وتسجيل الدفعة في `import_batches` وعملية التدقيق في `audit_logs`.

4. **التعرف على الطالب والتحقق الثنائي (`OnboardingModel.claimStudentRoster`)**:
   - مطابقة `studentNumber` مع كشف القسم عبر عامل ثانٍ إلزامي: **البريد الجامعي الموثق في Google (`EMAIL_MATCH`)** أو **رمز التفعيل لمرة واحدة (`ACTIVATION_CODE`)**، وإلا تتحول الحالة لمراجعة يدوية واضحة (`PendingManualReview`) أو حظر عند التضارب (`ConflictBlocked`).
   - قفل الانتساب والرقم الجامعي للعرض فقط بعد التوثيق (`rosterBound == true` أو `APPROVED`)، مع توفير نموذج رسمي في الملف الشخصي لرفع طلب تعديل (`affiliation_change_requests`).

5. **استيراد جدول المحاضرات من Excel (`ScheduleImportScreen`)**:
   - التحقق من الأعمدة الإلزامية، تبعية التخصص والمجموعة للقسم (مع دعم `مشترك`)، اختيارية `اسم المدرس` و`الفصل الدراسي`، والتحقق من أن `وقت النهاية > وقت البداية`.
   - كشف تعارضات **القاعة**، **المدرس**، و**المجموعة+السنة** داخل الملف ومع الحصص المنشورة مسبقًا.
   - حفظ وتحديث الحصص أولًا في `course_schedules` ثم إنشاء منشور الجدول وإرسال إشعار موجه للمجموعات المستهدفة وتوثيق الملخص في `notification_dispatches` (فشل الإشعار لا يلغي حفظ الجدول).

6. **الاختبارات والتحقق**:
   - نجاح بناء المشروع (`compile_applet`).
   - نجاح **6 من أصل 6** اختبارات وحدة JVM في `AcademicImportAndRbacTest`.
   - توسيع `firestore.test.js` لتغطية صلاحيات العميد والمجموعات الدراسية والربط الثنائي ومنع الاستحواذ وقفل الانتساب وثبات السجلات، والتحقق من سلامة الصياغة البرمجية (`node --check`).

---

## 3. تفصيل الافتراضات التي بُنيت عليها الصلاحيات في Firestore (`firestore.rules`)

صُممت قواعد الأمان وفق نموذج **Zero Trust** استنادًا إلى الافتراضات المعمارية والأمنية التالية:

### أ. افتراض عدم الوثوق بمستند `/users/{uid}` كمصدر للصلاحية
- حقل `role` و`assignedDepartmentIds` داخل `/users/{uid}` يُستخدم **للعرض في الواجهة فقط**؛ ولا تعتمد عليه القواعد مطلقًا لمنح صلاحيات إدارية (حتى لا يستطيع أي مستخدم ترقية نفسه).
- **مصدر صلاحية `SYSTEM_ADMIN`**: يعتمد حصرًا على إحدى ثلاث آليات موثوقة:
  1. وجود سجل للعميل في مجموعة الخادم المعزولة `/admins/{uid}` (ممنوعة تمامًا من القراءة والكتابة من تطبيقات العملاء).
  2. وجود **Firebase Auth Custom Claims** موقعة من الخادم (`admin == true` أو `role == 'SYSTEM_ADMIN'`).
  3. البريد المؤسس في دالة `isBootstrappedAdmin()` مع اشتراط `email_verified == true` في رمز المصادقة.
- **مصدر صلاحية `DEAN` و`DEPARTMENT_HEAD`**: يعتمد حصرًا على مستند موثوق في `/staff_roles/{uid}` (بشرط `active == true`) أو Custom Claims الموقعة (`role` و`assignedDepartmentIds`).

### ب. افتراضات نطاق العميد والتفويض (`DEAN` & `canManageDepartmentHeads`)
- يفترض النظام أن العميد قد يشرف على **أكثر من قسم** ضمن مصفوفة `assignedDepartmentIds` (من 1 إلى 20 قسمًا).
- **الصلاحية الافتراضية للعميد هي المشاهدة والمتابعة فقط (`canViewDept`)** عبر الأقسام المسندة إليه (الطلاب، الكشوف، الجداول، المنشورات، المهام، اللوائح، التقارير، دفعات الاستيراد، وسجلات التدقيق).
- **العميد المفوّض (`canManageDepartmentHeads == true`)**: يُفترض أن مسؤول النظام وحده يملك منح هذا التفويض؛ وعند تفعيله، يُسمح للعميد في `/staff_roles` و`/users` بتعيين أو اعتماد `DEPARTMENT_HEAD` **فقط** ضمن الشروط الصارمة التالية:
  - عدم تعديل حسابه الشخصي (`userId != request.auth.uid`).
  - عدم المساس بأي حساب موجود في `/admins` أو ترقية أي مستخدم إلى `DEAN` أو `SYSTEM_ADMIN`.
  - عدم منح التفويض `canManageDepartmentHeads = true` لأي مستخدم.
  - أن تكون جميع الأقسام الممنوحة للرئيس الجديد محتواة بالكامل ضمن أقسام العميد نفسه (`hasOnly(deanAssignedDepts())`).

### ج. افتراض العزل الصارم لبيانات الطلاب ومنع الاستطلاع (Zero PII Probing)
- **تقييد `student_roster` و`student_activation_index`**: لا يحق للطالب استعراض قائمة الطلاب (`list` مرفوض كليًا للطلاب). ولا يُسمح للطالب بقراءة (`get`) سجل في `student_roster` إلا إذا كان مرتبطًا به مسبقًا (`boundUid == auth.uid`) أو كان بريده الجامعي في Google موثقًا ومطابقًا تمامًا لبريد السجل (`email_verified == true && universityEmail == auth.token.email`).
- **تذاكر التفعيل بدون بيانات شخصية**: يُفترض أن المستند في `student_activation_index/{ticketHash}` معرّف بالبصمة `SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)` ولا يحتوي اسم الطالب أو بريده، ولا يقبل الاستهلاك إلا مرة واحدة.
- **الربط الذري عبر `getAfter(...)`**: تُلزم القاعدة أن يتم تحديث `student_activation_index` (`used = true`, `boundUid = auth.uid`) وتحديث `student_roster` وإنشاء/تحديث `/users/{uid}` (`atomicRosterClaimValid`) في عملية `WriteBatch` ذرية واحدة؛ وبذلك يستحيل إعادة استخدام الرمز أو ربط رقم جامعي مرتبط مسبقًا بـ `uid` آخر.

### د. افتراض قفل الانتساب وطلبات التعديل
- بمجرد اعتماد حساب الطالب (`verificationStatus == 'APPROVED'`) أو ربطه بالكشف (`rosterBound == true`)، تفترض القواعد أن هويته الأكاديمية غير قابلة للتعديل الذاتي، ولا تسمح له في `/users/{uid}` بتحديث سوى `['displayName', 'notificationsEnabled', 'updatedAt']`.
- أي تعديل لاحق يتطلب إنشاء سجل في `/affiliation_change_requests` بحالة ابتدائية إلزامية `PENDING` و`reviewedByUid == ''`، ويقتصر البت فيه (`APPROVED`/`REJECTED`) على رئيس القسم المعني أو مسؤول النظام (مع حصر نقل الطالب إلى قسم مختلف بمسؤول النظام في منطق الأعمال).

### هـ. افتراض استهداف الجمهور الثماني (`studentAudienceKeys`)
- نظرًا لأن استعلام `whereIn` في Firestore يقبل بحد أقصى **10 قيم**، تفترض القواعد والتطبيق (`UserProfile.studentAudienceKeys()`) توليد **8 مفاتيح موحدة** لكل طالب من القسم حتى القسم+التخصص+المجموعة+السنة:
  - `dept:{d}`
  - `dept:{d}|year:{y}`
  - `dept:{d}|major:{m}`
  - `dept:{d}|major:{m}|year:{y}`
  - `dept:{d}|group:{g}`
  - `dept:{d}|group:{g}|year:{y}`
  - `dept:{d}|major:{m}|group:{g}`
  - `dept:{d}|major:{m}|group:{g}|year:{y}`
- أي عملية إنشاء أو تعديل في `posts` و`tasks` تُرفض إذا لم يطابق `audienceKey` القيمة المحسوبة عبر `expectedAudienceKey(...)`.
- في `course_schedules`، يُفترض أن `groupId == ''` يمثل مقررًا مشتركًا لكل مجموعات القسم، بينما المقررات ذات `groupId` محدد لا تُقرأ إلا لطلاب نفس المجموعة.
- في `storage.rules`، تُفرض قواعد مطابقة تمامًا على ملفات PDF والمرفقات بالرجوع إلى مستندات القاعدة المسماة `ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd`.

### و. افتراض عدم تزوير الإشعارات وسجلات الحوكمة
- **منع تزوير الإشعارات**: لا يُسمح بإنشاء إشعار في `/notifications` إلا إذا وُجد مستند `posts/{postId}` منشور (`PUBLISHED`) ومطابق تمامًا في `departmentId` و`audienceKey` و`category`؛ وكل سجل في `notification_dispatches` يشترط وجود `notifications/{notificationId}` الفعلي.
- **ثبات السجلات الرقابية**: مجموعات `audit_logs` و`import_batches` و`notification_dispatches` قابلة للإنشاء فقط وممنوعة من التعديل والحذف (`allow update, delete: if false`)، مع إلزام `actorUid == request.auth.uid` وطوابع زمنية لا تتجاوز `request.time`.

---

## 4. الخطوات المتبقية للتنفيذ والنشر

1. **تشغيل اختبارات قواعد الأمان أمام محاكي Firestore الفعلي**:
   - لم تتوفر حزمة المحاكي المحلية داخل حاوية البناء المعزولة عن الإنترنت؛ يلزم تشغيل الاختبارات في بيئة التطوير أو CI عبر:
     ```bash
     firebase emulators:exec --only firestore "node --test firestore.test.js"
     ```
2. **نشر القواعد والوظائف السحابية إلى Firebase**:
   - نشر قواعد Firestore وStorage وCloud Functions:
     ```bash
     firebase deploy --only firestore:rules,storage,functions
     ```
   - ضبط متغير البيئة `ADMIN_BOOTSTRAP_EMAIL` في بيئة Cloud Functions قبل استدعاء `bootstrapSystemAdmin`.
3. **تشغيل اختبار Robolectric على بيئة متصلة**:
   - تنفيذ `./gradlew :app:testDebugUnitTest` في بيئة متصلة بالإنترنت ليتمكن Robolectric من تنزيل حزمة Android SDK 36 وإتمام اختبار `ExampleRobolectricTest` إلى جانب اختبارات `AcademicImportAndRbacTest`.
4. **مواءمة الدالة السحابية للربط الثنائي (`functions/index.js`) — اختياري للتوحيد**:
   - التطبيق وقواعد `firestore.rules` و`StudentRosterImportAnalyzer` تعتمد بصمة `SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)` المرتبطة بـ `student_activation_index`، بينما الدالة الاختيارية `claimStudentRosterEnrollment` في `functions/index.js` تحسب `SHA-256(activationCode)` فقط. إذا تقرر مستقبلًا نقل الربط من العميل إلى استدعاء `claimStudentRosterEnrollment` مباشرة، يجب توحيد صيغة التجزئة واستهلاك التذكرة داخلها.
5. **إضافة الإشعارات الفورية السحابية (FCM Push) وتجهيز الاختبار الميداني**:
   - يعتمد التطبيق حاليًا على تنبيهات Firestore الحية داخل التطبيق والتذكيرات المحلية للمهام قبل 24 ساعة؛ يمكن إضافة دالة خلفية (Firestore Trigger) لإرسال إشعارات FCM عبر الخادم عند كتابة `notifications` أو `notification_dispatches`.
   - اختبار التدفق الكامل على جهاز أندرويد أو محاكي متصل (تسجيل الدخول، اختيار ملف `.xlsx` فعلي من مدير الملفات، معاينة الاستيراد واعتماده، ثم الربط الثنائي بحساب طالب وتجربة شاشة العميد).
