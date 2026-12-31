import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../config/firebase_config.dart';
import '../models/academic_catalog_models.dart';

class CatalogService {
  CatalogService(this._db);

  final FirebaseFirestore _db;

  Stream<List<College>> observeColleges({bool includeInactive = false}) {
    final q = includeInactive
        ? _db.collection('colleges')
        : _db.collection('colleges').where('active', isEqualTo: true);
    return q.snapshots().map((snap) {
      final list = snap.docs
          .map((d) => College.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder));
      return list.isEmpty ? DefaultAcademicCatalog.colleges : list;
    });
  }

  Stream<List<Department>> observeDepartments({bool includeInactive = false}) {
    final q = includeInactive
        ? _db.collection('departments')
        : _db.collection('departments').where('active', isEqualTo: true);
    return q.snapshots().map((snap) {
      final list = snap.docs
          .map((d) => Department.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder));
      return list.isEmpty ? DefaultAcademicCatalog.departments : list;
    });
  }

  Stream<List<Major>> observeMajors({bool includeInactive = false}) {
    final q = includeInactive
        ? _db.collection('majors')
        : _db.collection('majors').where('active', isEqualTo: true);
    return q.snapshots().map((snap) {
      final list = snap.docs
          .map((d) => Major.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder));
      return list.isEmpty ? DefaultAcademicCatalog.majors : list;
    });
  }

  Stream<List<StudyGroup>> observeStudyGroups({bool includeInactive = false}) {
    final q = includeInactive
        ? _db.collection('study_groups')
        : _db.collection('study_groups').where('active', isEqualTo: true);
    return q.snapshots().map((snap) {
      final list = snap.docs
          .map((d) => StudyGroup.fromMap(d.id, d.data()))
          .toList()
        ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder));
      return list.isEmpty ? DefaultAcademicCatalog.studyGroups : list;
    });
  }

  Future<void> updateDepartmentScheduleChangePolicy(
    String departmentId,
    bool requireReason,
  ) async {
    await _db.collection('departments').doc(departmentId).update({
      'requireScheduleChangeReason': requireReason,
      'updatedAt': FieldValue.serverTimestamp(),
    });
  }

  Future<void> saveDepartment(Department department) async {
    final ref = department.id.isEmpty
        ? _db.collection('departments').doc()
        : _db.collection('departments').doc(department.id);
    await ref.set(department.toCreateMap(), SetOptions(merge: true));
  }

  Future<void> saveMajor(Major major) async {
    final ref = major.id.isEmpty
        ? _db.collection('majors').doc()
        : _db.collection('majors').doc(major.id);
    await ref.set(major.toCreateMap(), SetOptions(merge: true));
  }

  Future<void> saveStudyGroup(StudyGroup group) async {
    final ref = group.id.isEmpty
        ? _db.collection('study_groups').doc()
        : _db.collection('study_groups').doc(group.id);
    await ref.set(group.toCreateMap(), SetOptions(merge: true));
  }
}

final catalogServiceProvider = Provider<CatalogService>((ref) {
  return CatalogService(ref.watch(firestoreProvider));
});

final collegesProvider = StreamProvider<List<College>>(
  (ref) => ref.watch(catalogServiceProvider).observeColleges(),
);

final departmentsProvider = StreamProvider<List<Department>>(
  (ref) => ref.watch(catalogServiceProvider).observeDepartments(),
);

final majorsProvider = StreamProvider<List<Major>>(
  (ref) => ref.watch(catalogServiceProvider).observeMajors(),
);

final studyGroupsProvider = StreamProvider<List<StudyGroup>>(
  (ref) => ref.watch(catalogServiceProvider).observeStudyGroups(),
);
