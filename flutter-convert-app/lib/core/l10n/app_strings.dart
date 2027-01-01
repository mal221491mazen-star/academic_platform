/// Centralized Arabic UI strings matching `app/src/main/res/values/strings.xml`.
class AppStrings {
  static const String appName = 'منصة القسم';
  static const String platformSubtitle = 'منصة الخدمات الأكاديمية للقسم';
  static const String signInGoogle = 'تسجيل الدخول بحساب Google';
  static const String signOut = 'تسجيل الخروج';
  static const String actionCancel = 'إلغاء';
  static const String actionSave = 'حفظ';
  static const String actionDelete = 'حذف';
  static const String actionConfirm = 'تأكيد';

  // Portal tab titles
  static const String titleTabFeed = 'إعلانات القسم';
  static const String titleTabSchedule = 'جدول المحاضرات';
  static const String titleTabTasks = 'المهام والواجبات';
  static const String titleTabRegulations = 'اللوائح الأكاديمية';
  static const String titleTabNotifications = 'التنبيهات';
  static const String titleTabAdmin = 'إدارة القسم';
  static const String titleTabAdminDean = 'إشراف الكلية والأقسام';
  static const String titleTabProfile = 'الملف الأكاديمي';

  // Offline connectivity banner
  static const String offlineBannerIconCd = 'لا يوجد اتصال بالإنترنت';
  static const String offlineBannerMessage =
      'أنت غير متصل بالإنترنت حاليًا — يتم عرض آخر البيانات المخزنة محليًا';

  // Offline cached files badge
  static const String offlineAvailableBadge = 'متاح دون إنترنت';
  static const String offlineAvailableBadgeCd =
      'هذا الملف محفوظ محليًا ومتاح دون إنترنت';
  static const String regulationViewPdf = 'عرض PDF';
  static const String regulationDownloading = 'جارٍ التنزيل';
  static const String regulationDownloaded = 'تم التنزيل';
  static const String regulationDownload = 'تنزيل';

  // Task cloud attachments
  static String taskAttachmentsTitle(int count) => 'المرفقات ($count)';
  static const String taskAttachmentsHelper =
      'يمكنك إرفاق ملفات PDF أو صور أو Word أو Excel أو ملفات نصية (بحد أقصى 5 ملفات، 10 م.ب للملف).';
  static const String taskAttachFileButton = 'إرفاق ملف من الجهاز';
  static const String taskAttachmentPendingUpload = 'سيُرفع عند الحفظ';
  static const String taskAttachmentCloudReady = 'مرفق سحابي';
  static const String taskAttachmentDownloadError =
      'تعذر تنزيل المرفق من التخزين السحابي.';
  static const String taskAttachmentInvalidLink =
      'لا يوجد رابط تنزيل صالح لهذا المرفق.';

  // Schedule PDF & ICS export
  static const String scheduleExportPdf = 'تصدير PDF';
  static const String scheduleExportIcs = 'تصدير للتقويم (.ics)';
  static const String scheduleExportPdfCd = 'تصدير الجدول الأسبوعي بصيغة PDF';
  static const String scheduleExportIcsCd =
      'تصدير الجدول الأسبوعي والتغييرات المؤقتة إلى ملف تقويم';
  static const String scheduleExportEmpty =
      'لا توجد محاضرات معروضة للتصدير حاليًا';
  static String scheduleExportPdfSuccess(String name, String loc) =>
      'تم حفظ جدول المحاضرات ($name) في $loc';
  static const String scheduleExportPdfError = 'تعذر تصدير الجدول بصيغة PDF';
  static String scheduleExportIcsSuccess(String name, String loc) =>
      'تم إنشاء ملف التقويم ($name) وحفظه في $loc';
  static const String scheduleExportIcsError =
      'تعذر تصدير ملف التقويم (.ics)';
  static const String scheduleExportShareTitle =
      'مشاركة ملف الجدول أو إضافته للتقويم';

  // Optional admin sample data seeding
  static const String adminSeedSampleTitle = 'بيانات العرض النموذجية (اختياري)';
  static const String adminSeedSampleDesc =
      'يبدأ النظام الآن بدون تعبئة تلقائية للبيانات التجريبية. يمكنك إضافة جداول وإعلانات ولوائح ومهام نموذجية عند الحاجة للتجربة فقط.';
  static const String adminSeedSampleButton =
      'تهيئة بيانات نموذجية (اختياري)';
  static const String adminSeedSampleDialogTitle =
      'تأكيد إضافة بيانات نموذجية';
  static const String adminSeedSampleDialogBody =
      'سيتم إضافة أمثلة نموذجية للأقسام الفارغة فقط (جدول، إعلانات، لوائح، ومهام) دون استبدال أي بيانات فعلية موجودة.';
  static const String adminSeedSampleConfirm = 'إضافة الأمثلة';
  static const String adminSeedSampleSuccess =
      'تمت تهيئة البيانات النموذجية للأقسام الفارغة بنجاح';
  static const String adminSeedSampleError =
      'تعذر تهيئة البيانات النموذجية';

  // Appearance & theme preference
  static const String themeSectionTitle = 'المظهر والوضع الليلي';
  static const String themeSectionSubtitle =
      'اختر المظهر المريح للقراءة مع حفظ اختيارك تلقائيًا';
  static const String themeModeSystem = 'النظام';
  static const String themeModeLight = 'فاتح';
  static const String themeModeDark = 'داكن';

  // Bookmarks & saved items
  static const String savedItemsTitle = 'العناصر المحفوظة في المفضلة';
  static const String savedItemsSubtitle =
      'وصول سريع للإعلانات واللوائح التي حفظتها للمراجعة لاحقًا';
  static String savedAnnouncementsCount(int count) => 'إعلانات محفوظة ($count)';
  static String savedRegulationsCount(int count) => 'لوائح محفوظة ($count)';
  static String filterSavedChip(int count) => 'المحفوظات ($count)';
  static const String bookmarkAddCd = 'حفظ في المفضلة';
  static const String bookmarkRemoveCd = 'إزالة من المفضلة';
  static const String bookmarkAddedFeedback = 'تم الحفظ في المفضلة';
  static const String bookmarkRemovedFeedback = 'تمت الإزالة من المفضلة';
  static const String emptySavedAnnouncementsTitle = 'لا توجد إعلانات محفوظة بعد';
  static const String emptySavedAnnouncementsSubtitle =
      'اضغط على أيقونة الحفظ في أي إعلان مهم للرجوع إليه بسرعة لاحقًا.';
  static const String emptySavedRegulationsTitle = 'لا توجد لوائح محفوظة بعد';
  static const String emptySavedRegulationsSubtitle =
      'اضغط على أيقونة الحفظ في أي لائحة أكاديمية لإضافتها إلى المفضلة.';
}
