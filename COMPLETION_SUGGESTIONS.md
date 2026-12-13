# مقترحات استكمال التطبيق وجاهزيته للإطلاق (App Completion Suggestions)

تستعرض هذه الوثيقة المقترحات العملية المتبقية لاستكمال **تطبيق منصة الخدمات الأكاديمية للقسم** وتحويله من نسخة مكتملة المعمارية والحوكمة إلى تطبيق إنتاجي متكامل وموثوق على أجهزة المستخدمين.

---

## 1. استكمال التكامل السحابي (Cloud Backend & Storage)

### أ. تفعيل الرفع والتحميل الفعلي عبر Firebase Cloud Storage
- **الوضع الحالي**: ملف قواعد التخزين `storage.rules` مكتوب ومؤمّن بالفعل، لكن مكتبة `firebase-storage` غير مضافة في `app/build.gradle.kts`، كما أن إرفاق الملفات في `PostDetailAndEditorScreens.kt` و`RegulationsScreen.kt` يخزّن مسارًا محليًا (`content://`) أو رابط `https://` يدويًا، مما يمنع الطلبة على أجهزة أخرى من فتح الملفات المرفقة محليًا.
- **المقترح**:
  1. إضافة `implementation(libs.firebase.storage)` في `app/build.gradle.kts`.
  2. بناء خدمة رفع ملفات ترفع المرفقات واللوائح إلى المسارات المطابقة تمامًا لقواعد `storage.rules`:
     - `/regulations/university/{regulationId}/{fileName}`
     - `/regulations/departments/{departmentId}/{regulationId}/{fileName}`
     - `/posts/{departmentId}/{postId}/{fileName}`
     - `/tasks/{departmentId}/{taskId}/{fileName}`
  3. عرض شريط تقدم الرفع وحفظ رابط التنزيل السحابي (`https://`) الناتج داخل مستند Firestore تلقائيًا.

### ب. الإشعارات الفورية في الخلفية عبر Firebase Cloud Messaging (FCM)
- **الوضع الحالي**: تصل التنبيهات الآن عبر مستمعي Firestore اللحظيين أثناء فتح التطبيق (`MainPortalViewModel`)، بالإضافة إلى التذكيرات المحلية قبل 24 ساعة عبر `AlarmManager`، لكن لا تصل إشعارات الدفع إذا كان التطبيق مغلقًا.
- **المقترح**:
  1. إضافة `firebase-messaging` وتنفيذ `FirebaseMessagingService` في التطبيق لالتقاط رسائل الدفع وفتح الإعلان أو المهمة عند النقر.
  2. حفظ رمز الجهاز (FCM Token) في مسار محمي خاص بالمستخدم مثل `/users/{uid}/private/fcm_tokens` مع ربطه بإعداد `notificationsEnabled`.
  3. إضافة دالة خلفية (Firestore Trigger `onDocumentCreated`) في `functions/index.js` على مجموعة `/notifications/{notificationId}` لإرسال إشعارات FCM فورية للجمهور المطابق لـ `audienceKey`.

### ج. نشر الدوال السحابية وتوحيد استدعائها ومواءمة التذاكر
- **الوضع الحالي**: يحتوي `functions/index.js` على دوال `bootstrapSystemAdmin` و`assignAcademicRole` و`claimStudentRosterEnrollment`، لكن العميل لا يستدعيها حاليًا عبر `FirebaseFunctions`، كما أن دالة `claimStudentRosterEnrollment` تحسب `SHA-256(activationCode)` بدلًا من الصيغة المعتمدة في التطبيق وقواعد الأمان (`SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)`).
- **المقترح**:
  1. نشر القواعد والدوال في بيئة الإنتاج:
     `firebase deploy --only firestore:rules,storage,functions`
     مع ضبط المتغير البيئي `ADMIN_BOOTSTRAP_EMAIL`.
  2. تحديث `claimStudentRosterEnrollment` في `functions/index.js` لاستخدام بصمة `SHA-256("${studentNumber}:${activationCode}")` واستهلاك مستند `student_activation_index`.
  3. إضافة `firebase-functions` في التطبيق لاستدعاء `assignAcademicRole` عند تعيين الأدوار حتى تتحدث **Auth Custom Claims** فورًا دون انتظار تحديث يدوي.

### د. تعريف الفهارس المركبة لقاعدة البيانات (`firestore.indexes.json`)
- **الوضع الحالي**: ملف `firebase.json` يشير إلى `firestore.rules` فقط بدون ملف فهارس مركبة، بينما تنفذ المستودعات استعلامات مركبة (`whereEqualTo` + `whereIn` على `posts` و`notifications` و`tasks` و`regulations` و`course_schedules`).
- **المقترح**: إنشاء ملف `firestore.indexes.json` وتوثيقه داخل `firebase.json` ونشره عبر `firebase deploy --only firestore:indexes` لتجنب أخطاء `FAILED_PRECONDITION` في الإنتاج.

---

## 2. الموثوقية وتحصين الإصدار النهائي (Reliability & Release Hardening)

### أ. استمرارية تذكيرات المهام بعد إعادة تشغيل الهاتف
- **الوضع الحالي**: تستخدم `AcademicNotificationHelper` جدولة `AlarmManager.setAndAllowWhileIdle`، والتي تُمسح تلقائيًا عند إعادة تشغيل الجهاز، كما لا يوجد `BOOT_COMPLETED` Receiver.
- **المقترح**: إضافة إذن `RECEIVE_BOOT_COMPLETED` ومستقبل `BootCompletedReceiver` (أو استخدام `WorkManager`) لإعادة مزامنة تذكيرات الـ 24 ساعة للمهام النشطة غير المكتملة بعد إعادة التشغيل.

### ب. تفعيل Firebase App Check
- **الوضع الحالي**: تبعيات `firebase-appcheck-playintegrity` و`firebase-appcheck-debug` معلّقة في `app/build.gradle.kts`.
- **المقترح**: تفعيل `App Check` بمزود `PlayIntegrityAppCheckProviderFactory` في إصدارات Release و`DebugAppCheckProviderFactory` في التطوير لحماية Firestore وStorage وCloud Functions من الاستعلامات غير المشروعة.

### ج. تهيئة النسخ الاحتياطي وتقليص الحجم (Backup Rules & R8)
- **الوضع الحالي**: ملفي `app/src/main/res/xml/backup_rules.xml` و`data_extraction_rules.xml` لا يزالان بقوالب فارغة، وخيار `isMinifyEnabled` مضبوط على `false` في `release`.
- **المقترح**:
  1. تحديد قواعد الاستثناء في `backup_rules.xml` و`data_extraction_rules.xml` لاستبعاد تفضيلات الجلسة والتخزين المؤقت المحلي من النسخ السحابي التلقائي.
  2. تفعيل `isMinifyEnabled = true` و`isShrinkResources = true` مع قواعد `proguard-rules.pro` مناسبة لـ Firebase وCompose لتقليل حجم APK وحماية الكود المصدري.
  3. تسجيل بصمات `SHA-1` و`SHA-256` الخاصة بمفتاح التوقيع النهائي (Play App Signing / Upload Key) في لوحة Firebase حتى لا يفشل تسجيل الدخول عبر Google في متجر Google Play.

---

## 3. استكمال الاختبارات وضمان الجودة (Testing & QA)

### أ. حل تشغيل اختبارات Robolectric وإضافة اختبارات واجهة Compose
- **الوضع الحالي**: يفشل `ExampleRobolectricTest` في البيئات غير المتصلة بالإنترنت لأنه يطلب تنزيل حزمة SDK 36 من Maven، كما أن اختبارات UI التفاعلية بالـ `ComposeTestRule` غير مضافة بعد.
- **المقترح**:
  1. تخزين حزمة Robolectric SDK محليًا أو تفعيل خط اختبار متصل في CI/CD ليتم تشغيل `ExampleRobolectricTest` ضمن `./gradlew :app:testDebugUnitTest`.
  2. إضافة اختبارات واجهة Compose بالاستفادة من وسوم `Modifier.testTag(...)` الموجودة بالفعل في الشاشات لاختبار: تسجيل الانتساب، ظهور `statusReason` عند الرفض، معاينة عدد الجمهور قبل الإرسال، وإخفاء شاشات الإدارة والبيانات الشخصية عن `FACULTY_MEMBER` والطالب.

### ب. اختبارات حية لقواعد Cloud Storage
- **الوضع الحالي**: `firestore.test.js` يتحقق من بنية `storage.rules` عبر مطابقة النصوص برمجيًا فقط.
- **المقترح**: إضافة تشغيل فعلي لمحاكي Storage (`firebase emulators:exec --only firestore,storage`) لاختبار رفع وتنزيل ملفات PDF ومرفقات المقررات لـ `FACULTY_MEMBER` والطالب ورئيس القسم.

---

## 4. تحسينات تجربة المستخدم والتوطين (UX & Feature Polish)

### أ. توحيد النصوص في `strings.xml` ودعم تعدد اللغات
- **الوضع الحالي**: يحتوي `app/src/main/res/values/strings.xml` على 8 نصوص فقط بينما بقية نصوص الواجهة ورسائل الخطأ مكتوبة مباشرة داخل ملفات Kotlin.
- **المقترح**: نقل جميع النصوص الظاهرة للمستخدم إلى `strings.xml` (مع خيار إضافة `values-en/strings.xml`) لتسهيل الصيانة وإتاحة التبديل بين العربية والإنجليزية.

### ب. تصدير الجدول الدراسي بصيغة PDF والتقويم (`.ics`)
- **الوضع الحالي**: يدعم التطبيق تصدير التقارير الدورية بصيغة CSV، وتصدير اللوائح بصيغة PDF، لكن الجدول الدراسي الأسبوعي يُعرض داخل الشاشة فقط.
- **المقترح**: إضافة زر لتصدير جدول الطالب أو القسم كملف **PDF منسق أسبوعيًا** أو ملف **تقويم `.ics`** لإضافة مواعيد المحاضرات مباشرة إلى تقويم الهاتف.

### ج. مؤشر حالة الاتصال والتخزين المؤقت (Offline UX)
- **المقترح**: إضافة شريط تنبيه هادئ عند انقطاع الإنترنت يوضح للمستخدم أن التطبيق يعرض آخر نسخة محفوظة محليًا، مع عرض شارة "متاح دون إنترنت" على اللوائح والمرفقات التي سبق تنزيلها في ذاكرة الجهاز.

### د. تحويل تهيئة البيانات التجريبية (`BootstrapAcademicDataUseCase`) إلى إجراء اختياري
- **الوضع الحالي**: يتحقق `BootstrapAcademicDataUseCase` من البريد المؤسس في كل تسجيل دخول لتهيئة بيانات أولية إذا كانت المجموعات فارغة.
- **المقترح**: ربط التهيئة التجريبية بمفتاح تشغيل إداري صريح (Admin Tool) أو متغير `BuildConfig.DEBUG` فقط حتى لا تُنشأ بيانات تجريبية تلقائيًا في بيئة الجامعة الإنتاجية.
