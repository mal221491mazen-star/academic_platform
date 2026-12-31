import 'package:cloud_firestore/cloud_firestore.dart';

import '../../core/models/academic_enums.dart';

int _readRegTs(dynamic v) {
  if (v is Timestamp) return v.millisecondsSinceEpoch;
  if (v is int) return v;
  return 0;
}

class RegulationDocument {
  const RegulationDocument({
    required this.id,
    required this.documentCode,
    required this.title,
    required this.summary,
    required this.version,
    required this.effectiveDateLabel,
    required this.scope,
    this.departmentId = '',
    this.categoryLabel = 'لائحة أكاديمية',
    this.pdfUrl = '',
    this.fileName = '',
    this.fileSizeLabel = '',
    this.searchableText = '',
    this.updatedByUid = '',
    this.updatedByName = '',
    this.updatedAtMillis = 0,
    this.active = true,
  });

  final String id;
  final String documentCode;
  final String title;
  final String summary;
  final String version;
  final String effectiveDateLabel;
  final RegulationScope scope;
  final String departmentId;
  final String categoryLabel;
  final String pdfUrl;
  final String fileName;
  final String fileSizeLabel;
  final String searchableText;
  final String updatedByUid;
  final String updatedByName;
  final int updatedAtMillis;
  final bool active;

  factory RegulationDocument.fromMap(String id, Map<String, dynamic> data) =>
      RegulationDocument(
        id: id,
        documentCode: (data['documentCode'] as String?) ?? '',
        title: (data['title'] as String?) ?? '',
        summary: (data['summary'] as String?) ?? '',
        version: (data['version'] as String?) ?? '1.0',
        effectiveDateLabel: (data['effectiveDateLabel'] as String?) ?? '',
        scope: RegulationScope.fromRaw(data['scope'] as String?),
        departmentId: (data['departmentId'] as String?) ?? '',
        categoryLabel: (data['categoryLabel'] as String?) ?? 'لائحة أكاديمية',
        pdfUrl: (data['pdfUrl'] as String?) ?? '',
        fileName: (data['fileName'] as String?) ?? '',
        fileSizeLabel: (data['fileSizeLabel'] as String?) ?? '',
        searchableText: (data['searchableText'] as String?) ?? '',
        updatedByUid: (data['updatedByUid'] as String?) ?? '',
        updatedByName: (data['updatedByName'] as String?) ?? '',
        updatedAtMillis: _readRegTs(data['updatedAt']),
        active: (data['active'] as bool?) ?? true,
      );
}
