import 'package:cloud_firestore/cloud_firestore.dart';

import '../../core/models/academic_enums.dart';
import '../../core/models/academic_post.dart';
import '../../core/models/user_profile.dart';

int _readMillis(dynamic v) {
  if (v is Timestamp) return v.millisecondsSinceEpoch;
  if (v is int) return v;
  return 0;
}

class CourseScheduleEntry {
  const CourseScheduleEntry({
    required this.id,
    required this.collegeId,
    required this.departmentId,
    required this.majorId,
    this.groupId = '',
    required this.academicYear,
    required this.dayOfWeek,
    required this.startTime,
    required this.endTime,
    required this.courseCode,
    required this.courseName,
    required this.instructorName,
    required this.room,
    required this.sessionType,
    this.academicTerm = 'الفصل الحالي',
    this.notes = '',
    this.active = true,
    this.importBatchId = '',
    this.createdByUid = '',
    this.updatedByUid = '',
    this.createdAtMillis = 0,
    this.updatedAtMillis = 0,
  });

  final String id;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final WeekdayArabic dayOfWeek;
  final String startTime;
  final String endTime;
  final String courseCode;
  final String courseName;
  final String instructorName;
  final String room;
  final SessionType sessionType;
  final String academicTerm;
  final String notes;
  final bool active;
  final String importBatchId;
  final String createdByUid;
  final String updatedByUid;
  final int createdAtMillis;
  final int updatedAtMillis;

  factory CourseScheduleEntry.fromMap(String id, Map<String, dynamic> data) =>
      CourseScheduleEntry(
        id: id,
        collegeId: (data['collegeId'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        majorId: (data['majorId'] as String?) ?? '',
        groupId: (data['groupId'] as String?) ?? '',
        academicYear: AcademicYear.fromRaw(data['academicYear'] as String?),
        dayOfWeek: WeekdayArabic.fromRaw(data['dayOfWeek'] as String?),
        startTime: (data['startTime'] as String?) ?? '',
        endTime: (data['endTime'] as String?) ?? '',
        courseCode: (data['courseCode'] as String?) ?? '',
        courseName: (data['courseName'] as String?) ?? '',
        instructorName: (data['instructorName'] as String?) ?? '',
        room: (data['room'] as String?) ?? '',
        sessionType: SessionType.fromRaw(data['sessionType'] as String?),
        academicTerm: (data['academicTerm'] as String?) ?? 'الفصل الحالي',
        notes: (data['notes'] as String?) ?? '',
        active: (data['active'] as bool?) ?? true,
        importBatchId: (data['importBatchId'] as String?) ?? '',
        createdByUid: (data['createdByUid'] as String?) ?? '',
        updatedByUid: (data['updatedByUid'] as String?) ?? '',
        createdAtMillis: _readMillis(data['createdAt']),
        updatedAtMillis: _readMillis(data['updatedAt']),
      );
}

class ScheduleException {
  const ScheduleException({
    this.id = '',
    required this.collegeId,
    required this.departmentId,
    this.majorId = '',
    this.groupId = '',
    this.academicYear = AcademicYear.all,
    required this.audienceKey,
    this.linkedScheduleId = '',
    required this.courseCode,
    required this.courseName,
    this.instructorName = '',
    required this.changeType,
    this.status = ScheduleChangeStatus.published,
    this.deliveryMode = ScheduleDeliveryMode.inPerson,
    this.onlineMeetingUrl = '',
    this.makeupRelation = MakeupRelationType.additional,
    required this.eventDateMillis,
    required this.eventDateLabel,
    required this.dayOfWeek,
    this.originalTimeRange = '',
    this.originalRoom = '',
    this.newStartTime = '',
    this.newEndTime = '',
    this.newRoom = '',
    this.sessionType = SessionType.lecture,
    this.reason = '',
    this.notifyAudience = true,
    this.createdByUid = '',
    this.createdByName = '',
    this.updatedByUid = '',
    this.createdAtMillis = 0,
    this.updatedAtMillis = 0,
  });

  final String id;
  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final String audienceKey;
  final String linkedScheduleId;
  final String courseCode;
  final String courseName;
  final String instructorName;
  final ScheduleChangeType changeType;
  final ScheduleChangeStatus status;
  final ScheduleDeliveryMode deliveryMode;
  final String onlineMeetingUrl;
  final MakeupRelationType makeupRelation;
  final int eventDateMillis;
  final String eventDateLabel;
  final WeekdayArabic dayOfWeek;
  final String originalTimeRange;
  final String originalRoom;
  final String newStartTime;
  final String newEndTime;
  final String newRoom;
  final SessionType sessionType;
  final String reason;
  final bool notifyAudience;
  final String createdByUid;
  final String createdByName;
  final String updatedByUid;
  final int createdAtMillis;
  final int updatedAtMillis;

  ScheduleException copyWith({
    String? id,
    ScheduleChangeType? changeType,
    ScheduleChangeStatus? status,
    ScheduleDeliveryMode? deliveryMode,
    String? onlineMeetingUrl,
    String? newRoom,
  }) =>
      ScheduleException(
        id: id ?? this.id,
        collegeId: collegeId,
        departmentId: departmentId,
        majorId: majorId,
        groupId: groupId,
        academicYear: academicYear,
        audienceKey: audienceKey,
        linkedScheduleId: linkedScheduleId,
        courseCode: courseCode,
        courseName: courseName,
        instructorName: instructorName,
        changeType: changeType ?? this.changeType,
        status: status ?? this.status,
        deliveryMode: deliveryMode ?? this.deliveryMode,
        onlineMeetingUrl: onlineMeetingUrl ?? this.onlineMeetingUrl,
        makeupRelation: makeupRelation,
        eventDateMillis: eventDateMillis,
        eventDateLabel: eventDateLabel,
        dayOfWeek: dayOfWeek,
        originalTimeRange: originalTimeRange,
        originalRoom: originalRoom,
        newStartTime: newStartTime,
        newEndTime: newEndTime,
        newRoom: newRoom ?? this.newRoom,
        sessionType: sessionType,
        reason: reason,
        notifyAudience: notifyAudience,
        createdByUid: createdByUid,
        createdByName: createdByName,
        updatedByUid: updatedByUid,
        createdAtMillis: createdAtMillis,
        updatedAtMillis: updatedAtMillis,
      );

  factory ScheduleException.fromMap(String id, Map<String, dynamic> data) =>
      ScheduleException(
        id: id,
        collegeId: (data['collegeId'] as String?) ?? '',
        departmentId: (data['departmentId'] as String?) ?? '',
        majorId: (data['majorId'] as String?) ?? '',
        groupId: (data['groupId'] as String?) ?? '',
        academicYear: AcademicYear.fromRaw(data['academicYear'] as String?),
        audienceKey: (data['audienceKey'] as String?) ?? '',
        linkedScheduleId: (data['linkedScheduleId'] as String?) ?? '',
        courseCode: (data['courseCode'] as String?) ?? '',
        courseName: (data['courseName'] as String?) ?? '',
        instructorName: (data['instructorName'] as String?) ?? '',
        changeType: ScheduleChangeType.fromRaw(data['changeType'] as String?),
        status: ScheduleChangeStatus.fromRaw(data['status'] as String?),
        deliveryMode:
            ScheduleDeliveryMode.fromRaw(data['deliveryMode'] as String?),
        onlineMeetingUrl: (data['onlineMeetingUrl'] as String?) ?? '',
        makeupRelation:
            MakeupRelationType.fromRaw(data['makeupRelation'] as String?),
        eventDateMillis: _readMillis(data['eventDate']),
        eventDateLabel: (data['eventDateLabel'] as String?) ?? '',
        dayOfWeek: WeekdayArabic.fromRaw(data['dayOfWeek'] as String?),
        originalTimeRange: (data['originalTimeRange'] as String?) ?? '',
        originalRoom: (data['originalRoom'] as String?) ?? '',
        newStartTime: (data['newStartTime'] as String?) ?? '',
        newEndTime: (data['newEndTime'] as String?) ?? '',
        newRoom: (data['newRoom'] as String?) ?? '',
        sessionType: SessionType.fromRaw(data['sessionType'] as String?),
        reason: (data['reason'] as String?) ?? '',
        notifyAudience: (data['notifyAudience'] as bool?) ?? true,
        createdByUid: (data['createdByUid'] as String?) ?? '',
        createdByName: (data['createdByName'] as String?) ?? '',
        updatedByUid: (data['updatedByUid'] as String?) ?? '',
        createdAtMillis: _readMillis(data['createdAt']),
        updatedAtMillis: _readMillis(data['updatedAt']),
      );
}

class ScheduleExceptionPolicy {
  static final RegExp _dateLabelRegex = RegExp(r'^\d{4}-\d{2}-\d{2}$');
  static final RegExp _onlineUrlRegex =
      RegExp(r'^https?://.{4,490}$', caseSensitive: false);

  static int? parseMinutes(String raw) {
    final parts = raw.trim().split(':');
    if (parts.length != 2) return null;
    final h = int.tryParse(parts[0]);
    final m = int.tryParse(parts[1]);
    if (h == null || m == null || h < 0 || h > 23 || m < 0 || m > 59) {
      return null;
    }
    return h * 60 + m;
  }

  static ScheduleException validateAndBuildEntry({
    required UserProfile actor,
    String? existingId,
    required String collegeId,
    required String departmentId,
    required String majorId,
    String groupId = '',
    required AcademicYear academicYear,
    String linkedScheduleId = '',
    required String courseCode,
    required String courseName,
    required String instructorName,
    required ScheduleChangeType changeType,
    ScheduleChangeStatus status = ScheduleChangeStatus.published,
    ScheduleDeliveryMode deliveryMode = ScheduleDeliveryMode.inPerson,
    String onlineMeetingUrl = '',
    MakeupRelationType makeupRelation = MakeupRelationType.additional,
    required int eventDateMillis,
    required String eventDateLabel,
    required WeekdayArabic dayOfWeek,
    String originalTimeRange = '',
    String originalRoom = '',
    String newStartTime = '',
    String newEndTime = '',
    String newRoom = '',
    SessionType sessionType = SessionType.lecture,
    String reason = '',
    bool requireReasonByPolicy = false,
    bool notifyAudience = true,
  }) {
    final cleanCode = courseCode.trim().toUpperCase();
    if (!actor.canManageCourse(departmentId, cleanCode)) {
      throw StateError(
        actor.isFacultyMember
            ? 'يمكن لعضو هيئة التدريس تسجيل التغييرات للمقررات المسندة إليه فقط.'
            : 'ليست لديك صلاحية إدارة المحاضرات التعويضية لهذا القسم.',
      );
    }

    final cleanName = courseName.trim();
    final cleanInstructor = instructorName.trim();
    final cleanDateLabel = eventDateLabel.trim();
    final cleanReason = reason.trim();
    final cleanStart = newStartTime.trim();
    final cleanEnd = newEndTime.trim();
    final cleanUrl = onlineMeetingUrl.trim();
    final cleanRoom = deliveryMode == ScheduleDeliveryMode.online
        ? (newRoom.trim().isEmpty ? 'عن بُعد' : newRoom.trim())
        : newRoom.trim();

    if (departmentId.trim().isEmpty) {
      throw ArgumentError('يرجى اختيار القسم الأكاديمي.');
    }
    if (cleanCode.isEmpty || cleanCode.length > 30) {
      throw ArgumentError('يرجى إدخال رمز المقرر بشكل صحيح.');
    }
    if (cleanName.length < 2 || cleanName.length > 150) {
      throw ArgumentError('يرجى إدخال اسم المقرر (حرفان على الأقل).');
    }
    if (cleanInstructor.length < 2 || cleanInstructor.length > 120) {
      throw ArgumentError('يرجى إدخال اسم المدرس.');
    }
    if (eventDateMillis <= 0 || !_dateLabelRegex.hasMatch(cleanDateLabel)) {
      throw ArgumentError('يرجى تحديد تاريخ صالح للحدث الأكاديمي.');
    }
    if (requireReasonByPolicy && cleanReason.length < 5) {
      throw ArgumentError('سياسة القسم تُلزم بكتابة سبب التغيير (5 أحرف على الأقل).');
    }

    final requiresTime = changeType == ScheduleChangeType.makeupLecture ||
        changeType == ScheduleChangeType.timeChange;
    final requiresLocation = changeType == ScheduleChangeType.makeupLecture ||
        changeType == ScheduleChangeType.roomChange;

    if (requiresTime) {
      final sMin = parseMinutes(cleanStart);
      final eMin = parseMinutes(cleanEnd);
      if (sMin == null || eMin == null || eMin <= sMin) {
        throw ArgumentError('يرجى إدخال وقت البداية والنهاية بصيغة صحيحة.');
      }
    }
    if (requiresLocation &&
        deliveryMode == ScheduleDeliveryMode.inPerson &&
        cleanRoom.isEmpty) {
      throw ArgumentError('يرجى تحديد القاعة أو المعمل البديل.');
    }
    if (requiresLocation &&
        deliveryMode == ScheduleDeliveryMode.online &&
        !_onlineUrlRegex.hasMatch(cleanUrl)) {
      throw ArgumentError('يرجى إدخال رابط محاضرة صحيح يبدأ بـ https:// أو http://.');
    }

    final audienceKey = AcademicPost.buildAudienceKey(
      departmentId: departmentId,
      majorId: majorId,
      groupId: groupId.trim(),
      academicYear: academicYear,
    );

    return ScheduleException(
      id: existingId ?? '',
      collegeId: collegeId,
      departmentId: departmentId,
      majorId: majorId,
      groupId: groupId.trim(),
      academicYear: academicYear,
      audienceKey: audienceKey,
      linkedScheduleId: linkedScheduleId,
      courseCode: cleanCode,
      courseName: cleanName,
      instructorName: cleanInstructor,
      changeType: changeType,
      status: status,
      deliveryMode: deliveryMode,
      onlineMeetingUrl: cleanUrl,
      makeupRelation: makeupRelation,
      eventDateMillis: eventDateMillis,
      eventDateLabel: cleanDateLabel,
      dayOfWeek: dayOfWeek,
      originalTimeRange: originalTimeRange,
      originalRoom: originalRoom,
      newStartTime: cleanStart,
      newEndTime: cleanEnd,
      newRoom: cleanRoom,
      sessionType: sessionType,
      reason: cleanReason,
      notifyAudience: notifyAudience,
      createdByUid: actor.uid,
      createdByName: actor.displayName,
      updatedByUid: actor.uid,
    );
  }
}
