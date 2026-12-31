import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/firebase_config.dart';
import '../../core/models/academic_enums.dart';
import '../../core/models/user_profile.dart';
import 'schedule_models.dart';

class ScheduleService {
  ScheduleService(this._db);

  final FirebaseFirestore _db;

  Stream<List<CourseScheduleEntry>> observeSchedules(UserProfile profile) {
    Query<Map<String, dynamic>> query = _db
        .collection('course_schedules')
        .where('active', isEqualTo: true);
    if (!profile.isSystemAdmin) {
      if (profile.isStaff || profile.isFacultyMember) {
        if (profile.assignedDepartmentIds.isEmpty) return Stream.value(const []);
        query = query.where(
          'departmentId',
          whereIn: profile.assignedDepartmentIds.take(10).toList(),
        );
      } else {
        if (profile.departmentId.isEmpty) return Stream.value(const []);
        query = query.where('departmentId', isEqualTo: profile.departmentId);
      }
    }
    return query.snapshots().map(
          (snap) => snap.docs
              .map((d) => CourseScheduleEntry.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Stream<List<ScheduleException>> observeScheduleExceptions(
    UserProfile profile,
  ) {
    if (profile.isSystemAdmin) {
      return _db.collection('schedule_exceptions').snapshots().map(
            (snap) => snap.docs
                .map((d) => ScheduleException.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    if (profile.isStaff || profile.isFacultyMember) {
      if (profile.assignedDepartmentIds.isEmpty) return Stream.value(const []);
      return _db
          .collection('schedule_exceptions')
          .where(
            'departmentId',
            whereIn: profile.assignedDepartmentIds.take(10).toList(),
          )
          .snapshots()
          .map(
            (snap) => snap.docs
                .map((d) => ScheduleException.fromMap(d.id, d.data()))
                .toList(),
          );
    }
    final keys = profile.studentAudienceKeys();
    if (keys.isEmpty) return Stream.value(const []);
    return _db
        .collection('schedule_exceptions')
        .where('status', isEqualTo: ScheduleChangeStatus.published.raw)
        .where('audienceKey', whereIn: keys.take(10).toList())
        .snapshots()
        .map(
          (snap) => snap.docs
              .map((d) => ScheduleException.fromMap(d.id, d.data()))
              .toList(),
        );
  }

  Future<void> saveScheduleEntry({
    required UserProfile actor,
    required CourseScheduleEntry entry,
  }) async {
    final docRef = entry.id.trim().isEmpty
        ? _db.collection('course_schedules').doc()
        : _db.collection('course_schedules').doc(entry.id);
    await docRef.set({
      'collegeId': entry.collegeId,
      'departmentId': entry.departmentId,
      'majorId': entry.majorId,
      'groupId': entry.groupId,
      'academicYear': entry.academicYear.raw,
      'dayOfWeek': entry.dayOfWeek.raw,
      'startTime': entry.startTime,
      'endTime': entry.endTime,
      'courseCode': entry.courseCode.trim().toUpperCase(),
      'courseName': entry.courseName.trim(),
      'instructorName': entry.instructorName.trim(),
      'room': entry.room.trim(),
      'sessionType': entry.sessionType.raw,
      'academicTerm': entry.academicTerm,
      'notes': entry.notes.trim(),
      'active': entry.active,
      'updatedByUid': actor.uid,
      'updatedAt': FieldValue.serverTimestamp(),
      if (entry.id.trim().isEmpty) 'createdByUid': actor.uid,
      if (entry.id.trim().isEmpty) 'createdAt': FieldValue.serverTimestamp(),
    }, SetOptions(merge: true));
  }

  Future<void> saveScheduleException({
    required UserProfile actor,
    required ScheduleException entry,
  }) async {
    final docRef = entry.id.trim().isEmpty
        ? _db.collection('schedule_exceptions').doc()
        : _db.collection('schedule_exceptions').doc(entry.id);
    await docRef.set({
      'collegeId': entry.collegeId,
      'departmentId': entry.departmentId,
      'majorId': entry.majorId,
      'groupId': entry.groupId,
      'academicYear': entry.academicYear.raw,
      'audienceKey': entry.audienceKey,
      'linkedScheduleId': entry.linkedScheduleId,
      'courseCode': entry.courseCode,
      'courseName': entry.courseName,
      'instructorName': entry.instructorName,
      'changeType': entry.changeType.raw,
      'status': entry.status.raw,
      'deliveryMode': entry.deliveryMode.raw,
      'onlineMeetingUrl': entry.onlineMeetingUrl,
      'makeupRelation': entry.makeupRelation.raw,
      'eventDate': Timestamp.fromMillisecondsSinceEpoch(entry.eventDateMillis),
      'eventDateLabel': entry.eventDateLabel,
      'dayOfWeek': entry.dayOfWeek.raw,
      'originalTimeRange': entry.originalTimeRange,
      'originalRoom': entry.originalRoom,
      'newStartTime': entry.newStartTime,
      'newEndTime': entry.newEndTime,
      'newRoom': entry.newRoom,
      'sessionType': entry.sessionType.raw,
      'reason': entry.reason,
      'notifyAudience': entry.notifyAudience,
      'updatedByUid': actor.uid,
      'updatedAt': FieldValue.serverTimestamp(),
      if (entry.id.trim().isEmpty) 'createdByUid': actor.uid,
      if (entry.id.trim().isEmpty) 'createdByName': actor.displayName,
      if (entry.id.trim().isEmpty) 'createdAt': FieldValue.serverTimestamp(),
    }, SetOptions(merge: true));
  }
}

final scheduleServiceProvider = Provider<ScheduleService>((ref) {
  return ScheduleService(ref.watch(firestoreProvider));
});
