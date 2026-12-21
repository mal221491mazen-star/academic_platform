# مقترحات استكمال التطبيق وجاهزيته للإطلاق (App Completion Suggestions)

تستعرض هذه الوثيقة ما تم إنجازه بالفعل في **تطبيق منصة الخدمات الأكاديمية للقسم** وما يتبقى لتحويله إلى نسخة إنتاجية متكاملة وجاهزة للإطلاق على أجهزة المستخدمين.

---

## 0. ما تم إنجازه وتفعيله بالفعل ✅

- **الهيكلة المعمارية MVC + Feature-Driven**: تم ترحيل كامل التطبيق إلى معمارية **MVC القائمة على الميزات** (`core/` + `features/<feature>/{model, controller, view}/`) مع 10 ميزات مستقلة (`auth`, `onboarding`, `notifications`, `announcements`, `tasks`, `regulations`, `profile`, `schedule`, `governance`, `portal`)، واعتماد `MvcController` مع `rememberMvcController` في Compose دون استيراد أي ميزة داخل `core/`.
- **الرفع والتحميل الفعلي عبر Firebase Cloud Storage (بما في ذلك مرفقات المهام)**: تمت إضافة `firebase-storage` وبناء `FirebaseCloudStorageModel` و`StoragePathResolver` لرفع اللوائح ومرفقات المنشورات ومرفقات المهام (`tasks`) عبر `TaskAttachmentPolicy` و`FirestoreTasksModel` و`TaskDialogs` مع شريط تقدم الرفع، وتطهير أسماء الملفات العربية، وحفظ روابط التنزيل السحابية (`https://`) في Firestore.
- **الإشعارات الفورية في الخلفية عبر Firebase Cloud Messaging (FCM)**: تمت إضافة `firebase-messaging` وتنفيذ `AcademicFirebaseMessagingService` و`FcmTokenModel` و`FcmPayloadHelper` مع تخزين رموز الأجهزة محميًا في `/users/{uid}/fcm_tokens/{tokenHash}` (مالك الحساب فقط عبر قواعد الأمان)، ومزامنة الرمز عند الدخول أو تبديل `notificationsEnabled` وإزالته عند تسجيل الخروج، مع دالة خلفية `sendTargetedPushNotification` في `functions/index.js` لإرسال إشعارات الدفع وفق `audienceKey` وتنظيف الرموز غير الصالحة وفتح الشاشة المستهدفة عند النقر مع منع التكرار.
- **إدارة المحاضرات التعويضية والتغييرات المؤقتة (`schedule_exceptions`)**: تم بناء نموذج الإدارة والعرض والتقويم وقواعد الأمان (`ScheduleExceptionPolicy`, `ScheduleExceptionComponents`, `firestore.rules`) مع دعم الشعبة/المجموعة، الحضور أو رابط عن بُعد، سياسة إلزامية السبب على مستوى القسم، والحالات الأربع (`مسودة`، `منشورة`، `ملغاة`، `منتهية`).
- **موثوقية تذكيرات المهام بعد إعادة تشغيل الهاتف**: تمت إضافة إذن `RECEIVE_BOOT_COMPLETED` ومستقبل `BootCompletedReceiver` مع `TaskReminderSnapshotCodec` لإعادة جدولة تذكيرات الـ 24 ساعة للمهام النشطة غير المكتملة تلقائيًا بعد إعادة تشغيل الجهاز أو تحديث التطبيق.
- **مؤشر حالة الاتصال (Offline Banner)**: تمت إضافة إذن `ACCESS_NETWORK_STATE` ومراقب `NetworkConnectivityObserver` لعرض شريط تنبيه عربي هادئ داخل التطبيق عند انقطاع الإنترنت يوضح عرض آخر البيانات المخزنة محليًا.
- **تحويل تهيئة البيانات النموذجية إلى إجراء إداري صريح اختياري**: تمت إزالة التعبئة التلقائية للبيانات التجريبية عند دخول المشرف المؤسس، واستبدالها بزر إداري اختياري مؤكد في شاشة إدارة القسم عبر `seedOptionalSamplePortalData(...)`.
- **تجهيز قواعد النسخ الاحتياطي وفهارس Firestore**: تم تحديث `backup_rules.xml` و`data_extraction_rules.xml` لاستبعاد بيانات الجلسة والتفضيلات المؤقتة، وإنشاء `firestore.indexes.json` وربطه داخل `firebase.json`، وتوسيع `app/src/main/res/values/strings.xml` بالنصوص العربية للميزات المضافة.
- **تجهيز وربط الدوال السحابية والفهارس وقواعد التخزين**: تمت إضافة `firebase-functions` وبناء `AcademicFunctionsClient` و`FunctionsFallbackPolicy` لربط `assignAcademicRole` و`bootstrapSystemAdmin` و`claimStudentRosterEnrollment` مع تراجع آمن للكتابة المحمية بقواعد Firestore قبل النشر، ومواءمة `claimStudentRosterEnrollment` مع بصمة `SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)` واستهلاك تذكرة `student_activation_index` ذريًا، وإضافة فهارس `users` المركبة لدالة إشعارات الدفع في `firestore.indexes.json`، وإكمال `firebase.json` و`.firebaserc` وسكربت النشر `scripts/deploy_firebase.sh`.
- **تفعيل Firebase App Check**: تمت إضافة `firebase-appcheck-recaptcha` و`firebase-appcheck-debug` وتفعيل `configureAppCheck` عبر `core/config/AppCheckConfig.kt` لحماية موارد Firebase في التطوير والإنتاج.

---

## 1. استكمال النشر الخارجي (External Deployment)

### نشر الدوال السحابية والفهارس وقواعد التخزين
- **الوضع الحالي**: جميع الملفات مهيأة ومترابطة في المستودع (`firebase.json`, `.firebaserc`, `firestore.rules`, `firestore.indexes.json`, `storage.rules`, `functions/index.js`, `scripts/deploy_firebase.sh`) كما نُشرت قواعد `firestore.rules` مباشرة.
- **المتطلب المتبقي (خارج بيئة AI Studio لعدم وجود جلسة OAuth لـ Firebase CLI)**:
  1. تسجيل الدخول وتشغيل سكربت النشر الجاهز من جهازك:
     `firebase login`
     `bash scripts/deploy_firebase.sh`
     (أو مباشرة: `firebase deploy --project gen-lang-client-0723638232 --only firestore:rules,firestore:indexes,storage,functions`).
  2. ضبط المتغير البيئي `ADMIN_BOOTSTRAP_EMAIL` في إعدادات الدالة `bootstrapSystemAdmin`.
  3. اختبار وصول إشعار FCM فعليًا على جهاز/محاكي مسجل بخدمات Google Play بعد اكتمال نشر `sendTargetedPushNotification`.

---

## 2. تحصين الإصدار النهائي والأداء (Release Hardening & Performance)

### أ. تفعيل R8/Minify ومراقبة الأعطال (Crashlytics)
- **الوضع الحالي**: خيار `isMinifyEnabled` مضبوط على `false` في `release` داخل `app/build.gradle.kts`، ولا توجد خدمة تتبع أعطال مثل Firebase Crashlytics بعد.
- **المقترح**:
  1. تفعيل `isMinifyEnabled = true` و`isShrinkResources = true` مع قواعد `proguard-rules.pro` متوافقة مع Firebase وCompose.
  2. إضافة Firebase Crashlytics لمتابعة الأعطال والتنبيهات في الإنتاج.
  3. التأكد من ضبط مفتاح `recaptcha_site_key` الإنتاجي لـ App Check وتسجيل بصمات `SHA-1` و`SHA-256` لمفتاح التوقيع النهائي (Play App Signing / Upload Key) في لوحة Firebase.

### ب. تقسيم الصفحات (Pagination) للقوائم الكبيرة
- **الوضع الحالي**: استعلامات القوائم الأساسية (`posts`, `notifications`, `tasks`, `audit_logs`) تجلب المستندات دون حد `.limit(...)` أو تحميل تدريجي عند التمرير.
- **المقترح**: إضافة `.limit(...)` وتحميل تدريجي (`startAfter`) في الاستعلامات المتزايدة لتقليل استهلاك القراءات وتسريع الأداء مع نمو عدد الطلبة.

---

## 3. استكمال الاختبارات وضمان الجودة (Testing & QA)

### أ. اختبارات Robolectric وواجهة Compose
- **الوضع الحالي**: تنجح اختبارات الوحدة المنطقية في `AcademicImportAndRbacTest` و`ExampleUnitTest` (بما فيها اختبارات المرفقات وذاكرة التذكيرات وتعيين روابط إشعارات FCM)، بينما يحتاج `ExampleRobolectricTest` إلى بيئة متصلة بالإنترنت لتنزيل Robolectric SDK 36، ولا توجد اختبارات واجهة `ComposeTestRule` بعد.
- **المقترح**:
  1. تخزين حزمة Robolectric SDK محليًا أو تفعيل خط اختبار متصل في CI/CD.
  2. إضافة اختبارات واجهة Compose بالاستفادة من وسوم `Modifier.testTag(...)` لاختبار: تسجيل الانتساب، ظهور `statusReason` عند الرفض، إنشاء المحاضرات التعويضية، مرفقات المهام، ومعاينة الجمهور قبل الإرسال.

### ب. اختبارات حية لقواعد Cloud Storage و`fcm_tokens`
- **الوضع الحالي**: `firestore.test.js` يتحقق من قواعد الأمان؛ يلزم تشغيل محاكي Firestore وStorage معًا لاختبار رفع وتنزيل مرفقات المهام واللوائح والتحقق من عزل `/users/{uid}/fcm_tokens` لكل مستخدم.
- **المقترح**: تشغيل `firebase emulators:exec --only firestore,storage` ضمن خط التحقق قبل الإطلاق.

---

## 4. تحسينات تجربة المستخدم والتوطين (UX & Feature Polish)

### أ. استكمال نقل النصوص المتبقية إلى `strings.xml`
- **الوضع الحالي**: تم نقل نصوص الميزات المضافة مؤخرًا إلى `app/src/main/res/values/strings.xml`، بينما ما تزال معظم نصوص الشاشات القديمة ورسائل الخطأ مكتوبة مباشرة في ملفات Kotlin (~239 موضعًا تقريبًا).
- **المقترح**: استكمال نقل النصوص المتبقية تدريجيًا إلى `strings.xml` لتوحيد الصياغة العربية وتسهيل الصيانة.

### ب. تصدير الجدول الدراسي بصيغة PDF والتقويم (`.ics`)
- **الوضع الحالي**: يدعم التطبيق تصدير التقارير الدورية بصيغة CSV وتصدير اللوائح بصيغة PDF، بينما يُعرض الجدول الدراسي الأسبوعي والمحاضرات التعويضية داخل الشاشة فقط.
- **المقترح**: إضافة زر لتصدير جدول الطالب أو القسم كملف **PDF منسق أسبوعيًا** أو ملف **تقويم `.ics`** لإضافة مواعيد المحاضرات مباشرة إلى تقويم الهاتف.

### ج. شارة «متاح دون إنترنت» للمرفقات واللوائح المخزنة محليًا
- **الوضع الحالي**: يعمل شريط حالة انقطاع الإنترنت داخل التطبيق.
- **المقترح**: إضافة شارة صغيرة توضح الملفات واللوائح التي سبق تنزيلها في ذاكرة الجهاز وإتاحتها دون إنترنت.
