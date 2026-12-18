package com.example.features.regulations.model

import com.example.core.model.AcademicYear
import com.example.core.model.RegulationScope

data class RegulationDocument(
    val id: String,
    val title: String,
    val description: String,
    val documentCode: String,
    val scope: RegulationScope,
    val collegeId: String,
    val departmentId: String,
    val academicLevel: AcademicYear,
    val versionLabel: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pdfUrl: String,
    val articleHighlights: String,
    val active: Boolean = true,
    val createdByUid: String,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val formattedSize: String
        get() = when {
            fileSizeBytes <= 0L -> "PDF رسمي"
            fileSizeBytes < 1024L -> "$fileSizeBytes بايت"
            fileSizeBytes < 1024L * 1024L -> "${fileSizeBytes / 1024L} ك.ب"
            else -> String.format("%.1f م.ب", fileSizeBytes / (1024.0 * 1024.0))
        }
}
