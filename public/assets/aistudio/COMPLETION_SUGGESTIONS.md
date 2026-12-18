# مقترحات استكمال التطبيق وجاهزيته للإطلاق (App Completion Suggestions)

تستعرض هذه الوثيقة ما تم إنجازه مؤخرًا والمقترحات العملية المتبقية لاستكمال **تطبيق منصة الخدمات الأكاديمية للقسم** وتحويله من نسخة مكتملة المعمارية والحوكمة إلى تطبيق إنتاجي متكامل وموثوق على أجهزة المستخدمين.

---

## 0. ما تم إنجازه وتفعيله بالفعل ✅

- **الهيكلة المعمارية MVC + Feature-Driven**: تم ترحيل كامل التطبيق من `Clean Architecture / MVVM` إلى معمارية **MVC القائمة على الميزات** (`core/` + `features/<feature>/{model, controller, view}/`) مع 10 ميزات مستقلة (`auth`, `onboarding`, `notifications`, `announcements`, `tasks`, `regulations`, `profile`, `schedule`, `governance`, `portal`)، واعتماد `MvcController` مع `rememberMvcController` في Compose دون أي `ViewModel` أو `*UseCase` أو `*Repository` داخل الميزات.
- **الرفع والتحميل الفعلي عبر Firebase Cloud Storage**: تمت إضافة `implementation(libs.firebase.storage)` وبناء `FirebaseCloudStorageModel` و`StoragePathResolver` لرفع اللوائح ومرفقات المنشورات إلى المسارات المطابقة تمامًا لقواعد `storage.rules` مع شريط تقدم الرفع وتطهير أسماء الملفات العربية وحفظ رابط التنزيل السحابي (`https://`) في Firestore.
- **تفعيل Firebase App Check**: تمت إضافة `firebase-appcheck-recaptcha` و`firebase-appcheck-debug` وتفعيل `configureAppCheck` عبر `core/config/AppCheckConfig.kt` لحماية موارد Firebase في التطوير والإنتاج.
- **إدارة المحاضرات التعويضية والتغييرات المؤقتة (`schedule_exceptions`)**: تم بناء نموذج الإدارة والعرض والتقويم وقواعد الأمان (`ScheduleExceptionPolicy`, `ScheduleExceptionComponents`, `firestore.rules`) مع دعم الشعبة/المجموعة، الحضور أو رابط عن بُعد، العلاقة بمحاضرة ملغاة أو إضافة، سياسة إلزامية السبب على مستوى القسم، الحالات (`مسودة`، `منشورة`، `ملغاة`، `منتهية`)، وقسم مستقل للطلاب بعنوان «محاضرات تعويضية وتغييرات مؤقتة» دون تعديل الجدول الأسبوعي الدائم.

---

## 1. استكمال التكامل السحابي (Cloud Backend)

### أ. الإشعارات الفورية في الخلفية عبر Firebase Cloud Messaging (FCM)
- **الوضع الحالي**: تصل التنبيهات الآن عبر مستمعي Firestore اللحظيين أثناء فتح التطبيق (`NotificationsController`)، بالإضافة إلى التذكيرات المحلية قبل 24 ساعة عبر `AlarmManager`، لكن لا تصل إشعارات الدفع إذا كان التطبيق مغلقًا.
- **المقترح**:
  1. إضافة `firebase-messaging` وتنفيذ `FirebaseMessagingService` في التطبيق لالتقاط رسائل الدفع وفتح الإعلان أو المهمة أو المحاضرة التعويضية عند النقر.
  2. حفظ رمز الجهاز (FCM Token) في مسار محمي خاص بالمستخدم مثل `/users/{uid}/private/fcm_tokens` مع ربطه بإعداد `notificationsEnabled`.
  3. إضافة دالة خلفية (Firestore Trigger `onDocumentCreated`) في `functions/index.js` على مجموعة `/notifications/{notificationId}` لإرسال إشعارات FCM فورية للجمهور المطابق لـ `audienceKey`.

### ب. نشر الدوال السحابية وتوحيد استدعائها ومواءمة التذاكر
- **الوضع الحالي**: يحتوي `functions/index.js` على دوال `bootstrapSystemAdmin` و`assignAcademicRole` و`claimStudentRosterEnrollment`، لكن العميل لا يستدعيها حاليًا عبر `FirebaseFunctions`، كما أن دالة `claimStudentRosterEnrollment` تحسب `SHA-256(activationCode)` بدلًا من الصيغة المعتمدة في التطبيق وقواعد الأمان (`SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)`).
- **المقترح**:
  1. نشر القواعد والدوال في بيئة الإنتاج:
     `firebase deploy --only firestore:rules,storage,functions`
     مع ضبط المتغير البيئي `ADMIN_BOOTSTRAP_EMAIL`.
  2. تحديث `claimStudentRosterEnrollment` في `functions/index.js` لاستخدام بصمة `SHA-256("${studentNumber}:${activationCode}")` واستهلاك مستند `student_activation_index`.
  3. إضافة `firebase-functions` في التطبيق لاستدعاء `assignAcademicRole` عند تعيين الأدوار حتى تتحدث **Auth Custom Claims** فورًا دون انتظار تحديث يدوي.

### ج. تعريف الفهارس المركبة لقاعدة البيانات (`firestore.indexes.json`)
- **الوضع الحالي**: ملف `firebase.json` يشير إلى `firestore.rules` فقط بدون ملف فهارس مركبة، بينما تنفذ نماذج الميزات استعلامات مركبة (`whereEqualTo` + `whereIn` على `posts` و`notifications` و`tasks` و`regulations` و`course_schedules` و`schedule_exceptions`).
- **المقترح**: إنشاء ملف `firestore.indexes.json` وتوثيقه داخل `firebase.json` ونشره عبر `firebase deploy --only firestore:indexes` لتجنب أخطاء `FAILED_PRECONDITION` في الإنتاج.

### د. توسيع رفع المرفقات السحابية للمهام (`tasks`)
- **الوضع الحالي**: تم تفعيل الرفع السحابي الفعلي لمرفقات المنشورات (`posts`) واللوائح (`regulations`) عبر `FirebaseCloudStorageModel`، بينما قواعد `storage.rules` جاهزة أيضًا لمسار `/tasks/{departmentId}/{taskId}/{fileName}`.
- **المقترح**: إضافة واجهة إرفاق ملفات داخل `TaskDialogs` وربطها بدالة الرفع المخصّصة للمهام في `CloudStorageModel` و`TasksModel`.

---

## 2. الموثوقية وتحصين الإصدار النهائي (Reliability & Release Hardening)

### أ. استمرارية تذكيرات المهام بعد إعادة تشغيل الهاتف
- **الوضع الحالي**: تستخدم `AcademicNotificationHelper` جدولة `AlarmManager.setAndAllowWhileIdle`، والتي تُمسح تلقائيًا عند إعادة تشغيل الجهاز، كما لا يوجد `BOOT_COMPLETED` Receiver.
- **المقترح**: إضافة إذن `RECEIVE_BOOT_COMPLETED` ومستقبل `BootCompletedReceiver` (أو استخدام `WorkManager`) لإعادة مزامنة تذكيرات الـ 24 ساعة للمهام النشطة غير المكتملة بعد إعادة التشغيل.

### ب. تهيئة مفتاح App Check الإنتاجي (reCAPTCHA) والنسخ الاحتياطي وR8
- **الوضع الحالي**: `AppCheckConfig` مفعّل في الكود (`firebase-appcheck-recaptcha` للإصدار النهائي و`firebase-appcheck-debug` للتطوير)، لكن ملفا `app/src/main/res/xml/backup_rules.xml` و`data_extraction_rules.xml` لا يزالان بقوالب فارغة، وخيار `isMinifyEnabled` مضبوط على `false` في `release`.
- **المقترح**:
  1. التأكد من ضبط `recaptcha_site_key` للإصدار الإنتاجي وتسجيل رمز التصحيح (Debug Token) في لوحة Firebase لمحاكي التطوير.
  2. تحديد قواعد الاستثناء في `backup_rules.xml` و`data_extraction_rules.xml` لاستبعاد تفضيلات الجلسة والتخزين المؤقت المحلي من النسخ السحابي التلقائي.
  3. تفعيل `isMinifyEnabled = true` و`isShrinkResources = true` مع قواعد `proguard-rules.pro` مناسبة لـ Firebase وCompose لتقليل حجم APK وحماية الكود المصدري.
  4. تسجيل بصمات `SHA-1` و`SHA-256` الخاصة بمفتاح التوقيع النهائي (Play App Signing / Upload Key) في لوحة Firebase حتى لا يفشل تسجيل الدخول عبر Google في متجر Google Play.

---

## 3. استكمال الاختبارات وضمان الجودة (Testing & QA)

### أ. حل تشغيل اختبارات Robolectric وإضافة اختبارات واجهة Compose
- **الوضع الحالي**: تنجح اختبارات الوحدة المنطقية في `AcademicImportAndRbacTest` و`ExampleUnitTest` (محدّثة لبنية MVC الجديدة)، بينما يفشل `ExampleRobolectricTest` في البيئات غير المتصلة بالإنترنت لأنه يطلب تنزيل حزمة SDK 36 من Maven، كما أن اختبارات UI التفاعلية بـ `ComposeTestRule` غير مضافة بعد.
- **المقترح**:
  1. تخزين حزمة Robolectric SDK محليًا أو تفعيل خط اختبار متصل في CI/CD ليتم تشغيل `ExampleRobolectricTest` ضمن `./gradlew :app:testDebugUnitTest`.
  2. إضافة اختبارات واجهة Compose بالاستفادة من وسوم `Modifier.testTag(...)` الموجودة بالفعل في الشاشات لاختبار: تسجيل الانتساب، ظهور `statusReason` عند الرفض، إنشاء المحاضرات التعويضية وسياسة السبب الإلزامي، معاينة عدد الجمهور قبل الإرسال، وإخفاء شاشات الإدارة والبيانات الشخصية عن `FACULTY_MEMBER` والطالب.

### ب. اختبارات حية لقواعد Cloud Storage و`schedule_exceptions`
- **الوضع الحالي**: `firestore.test.js` يتحقق من بنية `storage.rules` عبر مطابقة النصوص برمجيًا فقط.
- **المقترح**: إضافة تشغيل فعلي لمحاكي Storage (`firebase emulators:exec --only firestore,storage`) لاختبار رفع وتنزيل ملفات PDF ومرفقات المقررات، والتحقق من حالات `schedule_exceptions` لـ `FACULTY_MEMBER` والطالب ورئيس القسم.

---

## 4. تحسينات تجربة المستخدم والتوطين (UX & Feature Polish)

### أ. توحيد النصوص في `strings.xml` ودعم تعدد اللغات
- **الوضع الحالي**: يحتوي `app/src/main/res/values/strings.xml` على عدد محدود من النصوص الأساسية بينما بقية نصوص الواجهة ورسائل الخطأ مكتوبة مباشرة داخل ملفات Kotlin.
- **المقترح**: نقل جميع النصوص الظاهرة للمستخدم إلى `strings.xml` (مع خيار إضافة `values-en/strings.xml`) لتسهيل الصيانة وإتاحة التبديل بين العربية والإنجليزية.

### ب. تصدير الجدول الدراسي بصيغة PDF والتقويم (`.ics`)
- **الوضع الحالي**: يدعم التطبيق تصدير التقارير الدورية بصيغة CSV، وتصدير اللوائح بصيغة PDF، لكن الجدول الدراسي الأسبوعي والمحاضرات التعويضية تُعرض داخل الشاشة فقط.
- **المقترح**: إضافة زر لتصدير جدول الطالب أو القسم كملف **PDF منسق أسبوعيًا** أو ملف **تقويم `.ics`** لإضافة مواعيد المحاضرات (بما فيها التعويضية) مباشرة إلى تقويم الهاتف.

### ج. مؤشر حالة الاتصال والتخزين المؤقت (Offline UX)
- **المقترح**: إضافة شريط تنبيه هادئ عند انقطاع الإنترنت يوضح للمستخدم أن التطبيق يعرض آخر نسخة محفوظة محليًا، مع عرض شارة "متاح دون إنترنت" على اللوائح والمرفقات التي سبق تنزيلها في ذاكرة الجهاز.

### د. تحويل تهيئة البيانات التجريبية (`OnboardingModel.bootstrapAcademicDataIfEligible`) إلى إجراء اختياري
- **الوضع الحالي**: يتحقق `OnboardingModel` (عبر `onBootstrapAdminData` في `AppContainer.kt`) من البريد المؤسس في كل تسجيل دخول لتهيئة بيانات أولية إذا كانت المجموعات فارغة.
- **المقترح**: ربط التهيئة التجريبية بمفتاح تشغيل إداري صريح (Admin Tool) أو متغير `BuildConfig.DEBUG` فقط حتى لا تُنشأ بيانات تجريبية تلقائيًا في بيئة الجامعة الإنتاجية.
