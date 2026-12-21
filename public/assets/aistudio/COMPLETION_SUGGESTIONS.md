# مقترحات استكمال التطبيق وجاهزيته للإطلاق (App Completion Suggestions)

تستعرض هذه الوثيقة ما تم إنجازه بالفعل في **تطبيق منصة الخدمات الأكاديمية للقسم** وما يتبقى لتحويله إلى نسخة إنتاجية متكاملة وجاهزة للإطلاق على أجهزة المستخدمين.

---

## 0. ما تم إنجازه وتفعيله بالفعل ✅

- **الهيكلة المعمارية MVC + Feature-Driven**: تم ترحيل كامل التطبيق إلى معمارية **MVC القائمة على الميزات** (`core/` + `features/<feature>/{model, controller, view}/`) مع 10 ميزات مستقلة (`auth`, `onboarding`, `notifications`, `announcements`, `tasks`, `regulations`, `profile`, `schedule`, `governance`, `portal`)، واعتماد `MvcController` مع `rememberMvcController` في Compose دون استيراد أي ميزة داخل `core/`.
- **الرفع والتحميل الفعلي عبر Firebase Cloud Storage (بما في ذلك مرفقات المهام)**: تمت إضافة `firebase-storage` وبناء `FirebaseCloudStorageModel` و`StoragePathResolver` لرفع اللوائح ومرفقات المنشورات ومرفقات المهام (`tasks`) عبر `TaskAttachmentPolicy` و`FirestoreTasksModel` و`TaskDialogs` مع شريط تقدم الرفع، وتطهير أسماء الملفات العربية، وحفظ روابط التنزيل السحابية (`https://`) في Firestore.
- **الإشعارات الفورية في الخلفية عبر Firebase Cloud Messaging (FCM)**: تمت إضافة `firebase-messaging` وتنفيذ `AcademicFirebaseMessagingService` و`FcmTokenModel` و`FcmPayloadHelper` مع تخزين رموز الأجهزة محميًا في `/users/{uid}/fcm_tokens/{tokenHash}` (مالك الحساب فقط عبر قواعد الأمان)، ومزامنة الرمز عند الدخول أو تبديل `notificationsEnabled` وإزالته عند تسجيل الخروج، مع دالة خلفية `sendTargetedPushNotification` في `functions/index.js` لإرسال إشعارات الدفع وفق `audienceKey` وتنظيف الرموز غير الصالحة وفتح الشاشة المستهدفة عند النقر مع منع التكرار.
- **إدارة المحاضرات التعويضية والتغييرات المؤقتة (`schedule_exceptions`)**: تم بناء نموذج الإدارة والعرض والتقويم وقواعد الأمان (`ScheduleExceptionPolicy`, `ScheduleExceptionComponents`, `firestore.rules`) مع دعم الشعبة/المجموعة، الحضور أو رابط عن بُعد، سياسة إلزامية السبب على مستوى القسم، والحالات الأربع (`مسودة`، `منشورة`، `ملغاة`، `منتهية`).
- **تصدير الجدول الأسبوعي بصيغة PDF والتقويم (`.ics`)**: تمت إضافة `ScheduleCalendarExporter` (تنسيق RFC 5545 متوافق مع الأوقات العربية والمحاضرات التعويضية والملغاة) و`ScheduleExportManager` لإنشاء وحفظ ملفات PDF و`.ics` عبر `MediaStore.Downloads` أو `FileProvider` مع أزرار تصدير متاحة لجميع المستخدمين بما فيهم الطلبة في `ScheduleScreen`.
- **شارة «متاح دون إنترنت» للمرفقات واللوائح المخزنة محليًا**: تم إنشاء `OfflineCacheRegistry` كمصدر موحد لمسارات الكاش وتفعيل `OfflineAvailableBadge` في بطاقات اللوائح (`RegulationsScreen`) ومرفقات المهام (`TaskDialogs`) ومرفقات المنشورات (`PostDetailAndEditorScreens`) مع تراجع تلقائي للملف المخزن محليًا عند تعذر التحميل أو انقطاع الاتصال.
- **تحصين بناء الإصدار عبر R8 وقواعد ProGuard**: تم تفعيل `isMinifyEnabled = true` و`isShrinkResources = true` في `buildTypes.release` داخل `app/build.gradle.kts` مع إعداد قواعد `app/proguard-rules.pro` كاملة لنماذج Firestore DTOs ومكتبات Firebase وCredential Manager وCoroutines ومكونات `AndroidManifest.xml`.
- **موثوقية تذكيرات المهام بعد إعادة تشغيل الهاتف**: تمت إضافة إذن `RECEIVE_BOOT_COMPLETED` ومستقبل `BootCompletedReceiver` مع `TaskReminderSnapshotCodec` لإعادة جدولة تذكيرات الـ 24 ساعة للمهام النشطة غير المكتملة تلقائيًا بعد إعادة تشغيل الجهاز أو تحديث التطبيق.
- **مؤشر حالة الاتصال (Offline Banner)**: تمت إضافة إذن `ACCESS_NETWORK_STATE` ومراقب `NetworkConnectivityObserver` لعرض شريط تنبيه عربي هادئ داخل التطبيق عند انقطاع الإنترنت يوضح عرض آخر البيانات المخزنة محليًا.
- **تحويل تهيئة البيانات النموذجية إلى إجراء إداري صريح اختياري**: تمت إزالة التعبئة التلقائية للبيانات التجريبية عند دخول المشرف المؤسس، واستبدالها بزر إداري اختياري مؤكد في شاشة إدارة القسم عبر `seedOptionalSamplePortalData(...)`.
- **تجهيز قواعد النسخ الاحتياطي وفهارس Firestore**: تم تحديث `backup_rules.xml` و`data_extraction_rules.xml` لاستبعاد بيانات الجلسة والتفضيلات المؤقتة، وإنشاء `firestore.indexes.json` وربطه داخل `firebase.json`، وتوسيع `app/src/main/res/values/strings.xml` بالنصوص العربية للميزات والشاشات المعدلة.
- **تجهيز وربط الدوال السحابية والفهارس وقواعد التخزين**: تمت إضافة `firebase-functions` وبناء `AcademicFunctionsClient` و`FunctionsFallbackPolicy` لربط `assignAcademicRole` و`bootstrapSystemAdmin` و`claimStudentRosterEnrollment` مع تراجع آمن للكتابة المحمية بقواعد Firestore قبل النشر، ومواءمة `claimStudentRosterEnrollment` مع بصمة `SHA-256(STUDENT_NUMBER:ACTIVATION_CODE)` واستهلاك تذكرة `student_activation_index` ذريًا، وإضافة فهارس `users` المركبة لدالة إشعارات الدفع في `firestore.indexes.json`، وإكمال `firebase.json` و`.firebaserc` وسكربت النشر `scripts/deploy_firebase.sh`.
- **تفعيل Firebase App Check**: تمت إضافة `firebase-appcheck-recaptcha` و`firebase-appcheck-debug` وتفعيل `configureAppCheck` عبر `core/config/AppCheckConfig.kt` لحماية موارد Firebase في التطوير والإنتاج.
- **توسيع الاختبارات (وحدة + واجهة Compose)**: تمت إضافة اختبارات وحدة لـ `ScheduleCalendarExporter` و`OfflineCacheRegistry` في `AcademicImportAndRbacTest.kt` وإضافة مجموعة اختبارات واجهة Compose عبر Robolectric في `PortalKeyFlowsComposeTest.kt`.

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

## 2. استكمال تحصين الإصدار والأداء (Release Hardening & Performance)

### أ. مراقبة الأعطال (Crashlytics) وبناء Release الموقّع
- **الوضع الحالي**: تم تفعيل R8 وتقليص الموارد وإعداد قواعد `proguard-rules.pro`. لا تزال خدمة تتبع الأعطال مثل Firebase Crashlytics غير مضافة.
- **المقترح**:
  1. إضافة Firebase Crashlytics لمتابعة الأعطال والتنبيهات في الإنتاج مع رفع ملفات الرموز (`mapping.txt`).
  2. تجربة بناء `assembleRelease` الموقّع في بيئة تحتوي متغيرات `KEYSTORE_PATH` و`STORE_PASSWORD` و`KEY_PASSWORD` للتحقق العملي من قواعد ProGuard.
  3. التأكد من ضبط مفتاح `recaptcha_site_key` الإنتاجي لـ App Check وتسجيل بصمات `SHA-1` و`SHA-256` لمفتاح التوقيع النهائي في لوحة Firebase.

### ب. تقسيم الصفحات (Pagination) للقوائم الكبيرة
- **الوضع الحالي**: استعلامات القوائم الأساسية (`posts`, `notifications`, `tasks`, `audit_logs`) تجلب المستندات دون حد `.limit(...)` أو تحميل تدريجي عند التمرير.
- **المقترح**: إضافة `.limit(...)` وتحميل تدريجي (`startAfter`) في الاستعلامات المتزايدة لتقليل استهلاك القراءات وتسريع الأداء مع نمو عدد الطلبة.

---

## 3. استكمال تشغيل الاختبارات في بيئة متصلة (Testing & QA)

### أ. تشغيل اختبارات Robolectric / Compose UI
- **الوضع الحالي**: تم بناء وتجميع `PortalKeyFlowsComposeTest.kt` ونجحت اختبارات الوحدة المنطقية في `AcademicImportAndRbacTest` و`ExampleUnitTest`. يتطلب **تشغيل** اختبارات Robolectric (`ExampleRobolectricTest`, `PortalKeyFlowsComposeTest`) بيئة متصلة بالإنترنت لتنزيل Robolectric SDK 36.
- **المقترح**: تشغيل `./gradlew :app:testDebugUnitTest` ضمن خط CI/CD متصل بالإنترنت أو مع تخزين حزمة Robolectric SDK محليًا.

### ب. اختبارات حية لقواعد Cloud Storage و`fcm_tokens`
- **الوضع الحالي**: `firestore.test.js` يتحقق من قواعد الأمان؛ يلزم تشغيل محاكي Firestore وStorage معًا لاختبار رفع وتنزيل مرفقات المهام واللوائح والتحقق من عزل `/users/{uid}/fcm_tokens` لكل مستخدم.
- **المقترح**: تشغيل `firebase emulators:exec --only firestore,storage` ضمن خط التحقق قبل الإطلاق.

---

## 4. استكمال توطين النصوص المتبقية (String Localization)

- **الوضع الحالي**: تم نقل نصوص الشاشات والميزات التي جرى تعديلها (التصدير، شارة التوفر دون إنترنت، أزرار بطاقات اللوائح، مرفقات المهام، شريط انقطاع الإنترنت، وزر تهيئة البيانات النموذجية) إلى `app/src/main/res/values/strings.xml`.
- **المقترح**: استكمال نقل النصوص العربية المتبقية في الشاشات غير المعدلة تدريجيًا إلى `strings.xml` لتوحيد الصياغة وتسهيل الصيانة.
