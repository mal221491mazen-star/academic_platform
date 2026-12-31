# منصة القسم — النسخة المحولة إلى Flutter (`flutter-convert-app`)

تطبيق Flutter متكامل (Dart 3 / Flutter 3 + Riverpod + Material 3 RTL) يحوّل تطبيق **منصة القسم** الأكاديمي بالكامل للعمل على نفس البنية السحابية الحية في Firebase دون أي تغيير في مخطط البيانات أو قواعد الأمان.

## التوافق مع البنية الخلفية الحية (Firebase)
- **معرّف المشروع (Project ID):** `gen-lang-client-0723638232`
- **قاعدة بيانات Firestore المسماة (Named Database):** `ai-studio-android-d8c37d98-7d49-42e6-9607-3386cb1858fd` (يتم ربطها تلقائياً عبر `FirebaseFirestore.instanceFor(...)`)
- **حاوية التخزين (Storage Bucket):** `gen-lang-client-0723638232.firebasestorage.app`
- **منطقة الدوال السحابية (Cloud Functions Region):** `us-central1`
  - `bootstrapSystemAdmin`
  - `assignAcademicRole`
  - `claimStudentRosterEnrollment`
  - `sendTargetedPushNotification`
- **معرّف حزمة Android (`applicationId`):** `com.aistudio.academicdept.kqvtrm`

## هيكلة المشروع (Feature-Driven)
- `lib/core/` — طبقة أساسية معزولة تماماً (لا تستورد أي ملف من `lib/features/`):
  - `config/` تهيئة Firebase بقاعدة البيانات المسماة، عميل Cloud Functions مع سياسة Fallback، ومراقب الاتصال بالإنترنت.
  - `models/` جميع نماذج و Enum المنصة بنفس القيم النصية الكبيرة (Uppercase) المتوافقة مع `firestore.rules` ونظام الاستهداف ذي المفاتيح التسعة.
  - `storage/` مسارات Storage المتوافقة مع `storage.rules`، سجل التخزين المؤقت المحلي (`OfflineCacheRegistry`)، وخدمة التنزيل/الرفع.
  - `spreadsheet/` محلل `.xlsx`/`.csv` مع رفض ملفات `.xls` القديمة وترميز SHA-256 لرموز التفعيل.
  - `notifications/` مزامنة رموز FCM وتذكيرات المهام المحلية قبل 24 ساعة.
  - `theme/`, `l10n/`, `ui/`, `services/`.
- `lib/features/` — الوحدات الوظيفية الكاملة:
  - `auth/` (Google Sign-In + Bootstrapping)
  - `onboarding/` (ربط الكشف برمز التفعيل أو مراجعة رئيس القسم + شاشة انتظار الاعتماد)
  - `announcements/` (إعلانات القسم والجامعة والمرفقات السحابية مع شارة التوفر دون إنترنت)
  - `schedule/` (عرض بطاقات/جدول/شبكة أسبوعية، تصدير PDF و `.ics` متاح لجميع المستخدمين، المحاضرات التعويضية، واستيراد Excel)
  - `tasks/` (المهام والتكاليف، الإنجاز الشخصي، المرفقات السحابية، وتذكير 24 ساعة)
  - `regulations/` (اللوائح الجامعية ولوائح القسم مع شارة «متاح دون إنترنت» للملفات المحفوظة محلياً)
  - `notifications/` (التنبيهات الموجهة وحالة القراءة والانتقال المباشر)
  - `governance/` (اعتماد الطلبة، إسناد الأدوار والتفويضات المؤقتة، طلبات تعديل الانتساب، استيراد كشف الطلبة، تقارير CSV الآمنة، وخيار التهيئة النموذجية الاختياري لمشرف النظام فقط)
  - `profile/` و `portal/` (هيكل متجاوب `NavigationBar` للهواتف و `NavigationRail` للأجهزة اللوحية).

## خطوات التشغيل والبناء محلياً
1. انسخ ملف `google-services.json` من مشروع Android (`../app/google-services.json`) إلى `flutter-convert-app/android/app/google-services.json`، أو شغّل:
   ```bash
   flutterfire configure --project=gen-lang-client-0723638232
   ```
2. ثبّت الحزم:
   ```bash
   cd flutter-convert-app
   flutter pub get
   ```
3. تحقق من الكود وشغّل الاختبارات:
   ```bash
   flutter analyze
   flutter test
   ```
4. بناء نسخة الإصدار (Android Release مع R8 و ProGuard وتعتيم Dart):
   ```bash
   flutter build apk --release --obfuscate --split-debug-info=build/symbols
   ```

> **ملاحظة لإشعارات iOS:** قاعدة `fcm_tokens` الحالية في `firestore.rules` تتحقق من `platform == 'ANDROID'`. قبل تفعيل الإشعارات السحابية على iOS، حدّث القاعدة في المشروع الجذري لتقبل `data.platform in ['ANDROID', 'IOS']` وأضف `GoogleService-Info.plist` داخل `ios/Runner/`.
