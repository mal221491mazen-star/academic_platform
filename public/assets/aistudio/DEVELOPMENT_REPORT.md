# تقرير تطوير منصة الخدمات الأكاديمية

## 1. التقنية والمعمارية الحالية (تم الحفاظ عليها بالكامل)
بعد فحص ملفات المشروع، اعتمد التطوير على البنية والتقنية القائمة دون استبدال أو إعادة بناء:
- **الواجهة وتطبيق الأندرويد**: Kotlin + Jetpack Compose + Material 3 (واجهة عربية كاملة RTL مع الحفاظ على لوحة الألوان المعتمدة) ضمن معمارية **MVVM / Clean Architecture** (`domain` / `data` / `presentation` / `di`).
- **قاعدة البيانات والمصادقة**: **Firebase Auth** (تسجيل الدخول بحساب Google عبر Credential Manager)، و**Cloud Firestore** (مع قاعدة البيانات المحددة بالمشروع)، و**Firebase Storage**، و**Cloud Functions (`functions/index.js`)**.
- **قواعد الأمان والتحقق**: `firestore.rules`، و`storage.rules`، ومجموعة اختبارات `firestore.test.js`، واختبارات الوحدة JVM عبر Gradle.

---

## 2. التعارضات المكتشفة وخطة الترحيل الآمنة

### التعارضات التي تم رصدها في البنية السابقة
1. **غياب كيان المجموعات الدراسية (`StudyGroup`)**: كانت الإعلانات والمهام والجداول تتوقف عند مستوى التخصص والسنة الدراسية دون `groupId`.
2. **غياب دور العميد (`DEAN`) متعدد الأقسام**: كان النموذج يقتصر على `STUDENT` و`DEPARTMENT_HEAD` و`SYSTEM_ADMIN` مع تداخل بين صلاحية المشاهدة والإدارة.
3. **إدخال الطالب لبياناته يدويًا دون كشف معتمد (Roster) أو عامل تحقق ثانٍ**: لم يكن هناك سجل مرجعي لرقم الطالب أو قفل للبيانات المعتمدة بعد الربط.
4. **غياب استيراد ملفات Excel (`XLSX` / `CSV`)**: لم توجد طبقة تحليل ومعاينة وكشف تعارضات لقوائم الطلاب والجداول.

### خطة الترحيل الآمنة (Non-Destructive Migration)
- **توافق عكسي كامل للمستندات القديمة**:
  - جميع الحقول الجديدة اختيارية بقيم افتراضية آمنة: `groupId = ""`، `rosterBound = false`، `canManageDepartmentHeads = false`، `academicTerm = ""`.
  - الإعلانات والمهام والإشعارات القديمة ذات `audienceKey` (مثل `dept:dept_cs|year:YEAR_2`) تبقى مقروءة تلقائيًا لأن حساب `studentAudienceKeys()` يولّد المفاتيح الثمانية المتدرجة (من مستوى القسم العام حتى القسم+التخصص+المجموعة+السنة).
- **ترحيل البيانات المرجعية والأدوار**:
  1. إنشاء المجموعات الدراسية (`A`، `B`، ...) في `study_groups` مع ربطها بـ `collegeId` و`departmentId` و`majorId` الثابتة.
  2. استيراد كشوف الطلاب عبر شاشة الاستيراد (تطابق تلقائي غير هدام بالرقم الجامعي `studentNumber`) مع إمكانية إعادة التشغيل (Idempotent).
  3. نشر `firestore.rules` و`storage.rules` و`functions/index.js` أولًا، ثم تنفيذ Cloud Function (`assignAcademicRole`) لتحديث Custom Claims للعمداء ورؤساء الأقسام دون كسر الحسابات الحالية.

---

## 3. الهيكل الأكاديمي المبني على معرفات ثابتة
تم فصل المعرفات الثابتة عن الأسماء القابلة للتعديل:
- **السلسلة المرجعية**: `University -> College (collegeId) -> Department (departmentId) -> Major (majorId) -> StudyGroup (groupId)`.
- **استقرار العلاقات**: ترتبط سجلات الطلاب، الجداول، الإعلانات، اللوائح، المهام، والإشعارات بالمعرفات (`departmentId`, `majorId`, `groupId`) وليس بالنصوص العربية/الإنجليزية؛ مما يسمح بتغيير اسم القسم أو المجموعة دون فقدان أي بيانات تاريخية.

---

## 4. مصفوفة الصلاحيات الموثوقة (UI + Rules + Cloud Functions)

| الدور | النطاق | الصلاحيات المسموحة | القيود الصارمة |
| :--- | :--- | :--- | :--- |
| **مسؤول النظام (`SYSTEM_ADMIN`)** | الجامعة كاملة (`SYSTEM`) | إدارة الكليات والأقسام والتخصصات والمجموعات، تعيين العمداء ورؤساء الأقسام، تفعيل تفويض العميد `canManageDepartmentHeads`، مراجعة كافة السجلات والتدقيق والبت في طلبات النقل بين الأقسام. | الترقية لـ `SYSTEM_ADMIN` محصورة بـ `/admins` أو Custom Claims الموثقة فقط. |
| **العميد (`DEAN`)** | `assignedDepartmentIds` فقط | الاطلاع على الطلاب وكشوف التسجيل والجداول والمنشورات والمهام والتقارير ودفعات الاستيراد وسجل التدقيق في أقسامه. وإذا مُنح `canManageDepartmentHeads = true` يمكنه تعيين/اعتماد `DEPARTMENT_HEAD` داخل أقسامه المسندة فقط. | لا يقرأ أو يدير أي قسم خارج `assignedDepartmentIds`؛ لا يغير دوره أو يمنح نفسه تفويضًا أعلى؛ العميد غير المفوض لا يعدل أي بيانات تشغيلية. |
| **رئيس القسم (`DEPARTMENT_HEAD`)** | قسمه المسند فقط | إدارة تخصصات ومجموعات القسم، استيراد الطلاب والجداول من Excel، نشر الإعلانات واللوائح والمهام والإشعارات الموجهة، تفعيل الطلاب يدويًا، اعتماد/رفض طلبات تعديل الانتساب داخل القسم. | ممنوع من الوصول لأي قسم آخر، ممنوع من إنشاء لوائح `UNIVERSITY`، وممنوع من فك ربط رقم جامعي موثق أو تغيير دوره. |
| **الطالب (`STUDENT`)** | صفحته + الجمهور المطابق له | عرض بياناته المعتمدة والمحتوى الموجه لقسمه وتخصصه ومجموعته وسنته، إكمال المهام، ورفع `affiliation_change_requests` عند الحاجة لتعديل المجموعة/الانتساب. | لا يرى كشف الطلاب ولا بيانات الآخرين، لا يقرأ منشورات/جداول/ملفات PDF خارج مجموعته أو قسمه، ولا يستطيع تعديل `studentNumber` أو الانتساب أو `role` بعد التوثيق. |

---

## 5. استيراد Excel (XLSX / CSV) والتحقق الثنائي للطالب

### استيراد قائمة الطلاب (`StudentImportScreen`)
- **التحقق الأمني والشكلي (`SpreadsheetUriReader` + `SpreadsheetParser`)**: فحص الصيغة (`.xlsx` / `.csv` فقط، مع رفض `.xls` الثنائية أو الملفات المعدلة بامتداد مزيف)، سقف الحجم **5 ميجابايت**، حماية XML من XXE وZip Bombs، وقراءة الملف في الذاكرة المؤقتة فقط دون حفظ نسخة دائمة في التخزين.
- **التحليل والمعاينة (`StudentRosterImportAnalyzer`)**:
  - التحقق من الأعمدة المطلوبة (`الرقم الجامعي`، `اسم الطالب`، `القسم`، `التخصص`، `المجموعة`، `السنة الدراسية` + `البريد الجامعي` و`رمز التفعيل` اختياريين).
  - منع استيراد طلاب لقسم غير مخوّل، التحقق من تبعية التخصص والمجموعة للقسم، واكتشاف التكرار داخل الملف.
  - عرض معاينة تفصيلية بالحالة (`جديد`، `تحديث مقترح`، `مطابق`، `تعارض مع حساب مرتبط`، `خطأ في الصف`) قبل زر الاعتماد أو الإلغاء.
  - معالجة آمنة للأخطاء الجزئية مع ملخص يوضح عدد المحفوظ والمتخطى والمرفوض، وتسجيل دفعة الاستيراد في `import_batches` وعملية التدقيق في `audit_logs`.
  - إصدار رموز تفعيل مشفرة بـ `SHA-256` في `student_activation_index` للاستخدام لمرة واحدة.

### التعرف على الطالب والتحقق الثنائي (`ClaimStudentRosterUseCase` + `EnrollmentOnboardingScreen`)
1. يُدخل الطالب رقمه الجامعي، ويمكنه المطابقة عبر عامل ثانٍ:
   - **البريد الجامعي الموثق (`EMAIL_MATCH`)**: تطابق البريد الموثق في Google Sign-In مع البريد في الكشف المستورد.
   - **رمز التفعيل لمرة واحدة (`ACTIVATION_CODE`)**: التحقق الذري من تذكرة `SHA-256(studentNumber:code)` واستهلاكها فور الربط (`used = true`) لمنع إعادة الاستخدام أو الاستحواذ على رقم مرتبط.
2. في حال عدم التطابق أو وجود تعارض/ربط مسبق، يتوقف الربط التلقائي وتُعرض حالة مراجعة واضحة أو رفض للتعارض لحماية الحسابات.
3. بعد التوثيق (`rosterBound == true` أو `APPROVED`)، تُقفل حقول الانتساب والرقم الجامعي للعرض فقط، وأي تعديل يمر عبر طلب رسمي في `affiliation_change_requests`.

### استيراد جدول المحاضرات (`ScheduleImportScreen` + `ScheduleImportAnalyzer`)
- التحقق من الأعمدة المطلوبة، تبعية التخصص والمجموعة للقسم (مع دعم `مشترك`)، اختيارية `اسم المدرس` و`الفصل الدراسي`، وأن `وقت النهاية > وقت البداية`.
- كشف تعارضات **القاعة**، **المدرس**، و**المجموعة+السنة** سواء داخل الملف أو مع الحصص المنشورة مسبقًا.
- **ضمان التسلسل الآمن للنشر**: يتم حفظ وتحديث الحصص في `course_schedules` ودفعة الاستيراد وسجل التدقيق **أولًا**؛ وإذا طلب رئيس القسم إرسال إشعار، يتم إنشاء منشور الجدول وإشعار المجموعة المستهدفة وتوثيق الملخص التجميعي في `notification_dispatches` (وفشل الإشعار لا يُلغي حفظ الجدول).

---

## 6. أبرز الملفات المضافة والمحدثة
- **النطاق والنماذج والاستيراد**: `AcademicEnums.kt`, `AcademicCatalogModels.kt`, `UserProfile.kt`, `AcademicPost.kt`, `AcademicTask.kt`, `CourseScheduleEntry.kt`, `NotificationAndAuditModels.kt`, `RosterAndImportModels.kt`, `ImportSecurityHasher.kt`, `SpreadsheetParser.kt`, `StudentRosterImportAnalyzer.kt`, `ScheduleImportAnalyzer.kt`, `ImportAndBindingUseCases.kt`, `UseCases.kt`.
- **البيانات والمستودعات**: `RosterAndImportDtos.kt`, `FirestoreRosterAndImportRepository.kt`, `FirestoreRepositories.kt`, `AcademicDtos.kt`, `AppContainer.kt`.
- **العرض والواجهات**: `SpreadsheetUriReader.kt`, `OnboardingViewModel.kt`, `EnrollmentOnboardingScreen.kt`, `MainPortalViewModel.kt`, `MainPortalScaffold.kt`, `DeanDashboardScreen.kt`, `StudentImportScreen.kt`, `ScheduleImportScreen.kt`, `AdminManagementScreen.kt`, `AdminGovernanceDialogs.kt`, `NotificationsAndProfileScreens.kt`, `AnnouncementFeedScreen.kt`, `RegulationsScreen.kt`, `TasksScreen.kt`, `ScheduleScreen.kt`, `MainActivity.kt`.
- **القواعد والوظائف والاختبارات**: `firestore.rules`, `storage.rules`, `functions/index.js`, `firebase-blueprint.json`, `firestore.test.js`, `AcademicImportAndRbacTest.kt`, `ExampleRobolectricTest.kt`.

---

## 7. حالة التحقق والاختبارات (نتائج فعلية)
- **البناء (`compile_applet`)**: **ناجح** بالكامل بعد آخر تعديل دون أي أخطاء ترجمة.
- **اختبارات الوحدة JVM (`gradle :app:testDebugUnitTest --tests "com.example.AcademicImportAndRbacTest"`)**: **نجحت 6 من أصل 6 اختبارات** (تحليل CSV بترميز UTF-8 BOM، تحليل ملف XLSX فعلي عبر Zip/XML، رفض ملفات `.xls` والملفات الضخمة، تحليل كشف الطلاب وكشف الأخطاء والتعارضات، كشف تعارضات القاعات والمجموعات في الجدول، والتحقق من صلاحيات العميد ومفاتيح الجمهور الـ 8).
- **اختبار `ExampleRobolectricTest`**: تعذّر تشغيله داخل بيئة الحاوية المعزولة عن الإنترنت لأن Robolectric يحاول تنزيل حزمة SDK 36 من Maven (`HttpURLConnection IOException`)؛ تم تصحيح نص التوقع فيه ليطابق اسم التطبيق الفعلي (`منصة القسم`).
- **فحص الصياغة لـ JavaScript (`node --check firestore.test.js && node --check functions/index.js`)**: **ناجح (`SYNTAX_OK`)**.
- **اختبارات قواعد أمان Firestore (`firestore.test.js`)**: تم توسيعها لتغطي العميد متعدد الأقسام، العميد المفوّض، عزل المجموعات الدراسية، ربط الطالب الثنائي ومنع الاستحواذ على الرقم الجامعي، قفل الانتساب وطلبات التعديل، وعدم قابلية تعديل `import_batches` و`notification_dispatches`. *(لم يتوفر ملف JAR لمحاكي Firestore محليًا في بيئة الحاوية غير المتصلة لتنفيذها فعليًا).*

### خطوات التشغيل والنشر الموصى بها في بيئة المشروع المتصلة
1. تشغيل اختبارات قواعد الأمان محليًا أمام المحاكي:
   ```bash
   firebase emulators:exec --only firestore "node --test firestore.test.js"
   ```
2. نشر القواعد والـ Cloud Functions إلى مشروع Firebase:
   ```bash
   firebase deploy --only firestore:rules,storage,functions
   ```
3. التأكد من ضبط متغير البيئة `ADMIN_BOOTSTRAP_EMAIL` لوظائف السحابة قبل استخدام `bootstrapSystemAdmin` للحساب الأساسي.
