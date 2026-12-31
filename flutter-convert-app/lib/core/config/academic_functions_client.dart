import 'package:cloud_functions/cloud_functions.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/academic_enums.dart';
import 'firebase_config.dart';

/// Pure-Dart policy deciding when a callable Cloud Function error means the
/// function has not been deployed yet (safe to fall back to Firestore rules-enforced writes)
/// versus a real authorization/validation error returned by the deployed function.
class FunctionsFallbackPolicy {
  static bool isFunctionUnavailable(String? codeName, String? message) {
    final code = (codeName ?? '').trim().toUpperCase().replaceAll('-', '_');
    final msg = (message ?? '').trim().toUpperCase();
    switch (code) {
      case 'UNIMPLEMENTED':
        return true;
      case 'NOT_FOUND':
        final isRosterDomainNotFound =
            msg.contains('ROSTER') || msg.contains('STUDENT');
        return !isRosterDomainNotFound;
      default:
        return false;
    }
  }
}

class ClaimRosterServerResult {
  const ClaimRosterServerResult({
    required this.collegeId,
    required this.departmentId,
    required this.majorId,
    required this.groupId,
    required this.academicYear,
    required this.verificationMethod,
  });

  final String collegeId;
  final String departmentId;
  final String majorId;
  final String groupId;
  final AcademicYear academicYear;
  final StudentVerificationMethod verificationMethod;
}

sealed class FunctionsCallResult<T> {
  const FunctionsCallResult();
}

class FunctionsCallSuccess<T> extends FunctionsCallResult<T> {
  const FunctionsCallSuccess(this.value);
  final T value;
}

class FunctionsCallUnavailable<T> extends FunctionsCallResult<T> {
  const FunctionsCallUnavailable();
}

class FunctionsCallFailure<T> extends FunctionsCallResult<T> {
  const FunctionsCallFailure(this.error, {this.codeName});
  final Object error;
  final String? codeName;
}

class AcademicFunctionsClient {
  AcademicFunctionsClient(this._functions);

  final FirebaseFunctions _functions;

  Future<FunctionsCallResult<void>> bootstrapSystemAdmin() {
    return _invokeCallable<void>('bootstrapSystemAdmin', const {}, (_) {});
  }

  Future<FunctionsCallResult<void>> assignAcademicRole({
    required String targetUid,
    required UserRole role,
    required VerificationStatus verificationStatus,
    required List<String> assignedDepartmentIds,
    required List<String> assignedCourseCodes,
    required bool canManageDepartmentHeads,
    required bool canApproveStudents,
    required bool canManageContentAndSchedules,
    required int delegationExpiresAtMillis,
  }) {
    return _invokeCallable<void>('assignAcademicRole', {
      'targetUid': targetUid,
      'role': role.raw,
      'verificationStatus': verificationStatus.raw,
      'assignedDepartmentIds': assignedDepartmentIds,
      'assignedCourseCodes': assignedCourseCodes,
      'canManageDepartmentHeads': canManageDepartmentHeads,
      'canApproveStudents': canApproveStudents,
      'canManageContentAndSchedules': canManageContentAndSchedules,
      'delegationExpiresAtMillis': delegationExpiresAtMillis,
    }, (_) {});
  }

  Future<FunctionsCallResult<ClaimRosterServerResult>>
      claimStudentRosterEnrollment({
    required String studentNumber,
    required String activationCode,
    required String displayName,
  }) {
    return _invokeCallable<ClaimRosterServerResult>(
      'claimStudentRosterEnrollment',
      {
        'studentNumber': studentNumber,
        'activationCode': activationCode,
        'displayName': displayName,
      },
      (raw) {
        if (raw is! Map) {
          throw StateError(
            'Unexpected response from claimStudentRosterEnrollment',
          );
        }
        if (raw['bound'] != true) {
          throw StateError('Student roster enrollment was not bound.');
        }
        return ClaimRosterServerResult(
          collegeId: (raw['collegeId'] as String?) ?? '',
          departmentId: (raw['departmentId'] as String?) ?? '',
          majorId: (raw['majorId'] as String?) ?? '',
          groupId: (raw['groupId'] as String?) ?? '',
          academicYear: AcademicYear.fromRaw(raw['academicYear'] as String?),
          verificationMethod: StudentVerificationMethod.fromRaw(
            raw['verificationMethod'] as String?,
          ),
        );
      },
    );
  }

  Future<FunctionsCallResult<T>> _invokeCallable<T>(
    String name,
    Map<String, dynamic> payload,
    T Function(dynamic raw) mapper,
  ) async {
    try {
      final result = await _functions.httpsCallable(name).call(payload);
      return FunctionsCallSuccess<T>(mapper(result.data));
    } on FirebaseFunctionsException catch (e) {
      if (FunctionsFallbackPolicy.isFunctionUnavailable(e.code, e.message)) {
        return FunctionsCallUnavailable<T>();
      }
      return FunctionsCallFailure<T>(e, codeName: e.code);
    } catch (e) {
      return FunctionsCallFailure<T>(e);
    }
  }
}

final academicFunctionsClientProvider = Provider<AcademicFunctionsClient>((ref) {
  return AcademicFunctionsClient(ref.watch(firebaseFunctionsProvider));
});
