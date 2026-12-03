package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AcademicYear
import com.example.domain.model.RegulationDocument
import com.example.domain.model.RegulationScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RegulationDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val documentCode: String = "",
    val scope: String = RegulationScope.UNIVERSITY.name,
    val collegeId: String = "",
    val departmentId: String = "",
    val academicLevel: String = AcademicYear.ALL.name,
    val versionLabel: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val pdfUrl: String = "",
    val articleHighlights: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): RegulationDocument = RegulationDocument(
        id = id,
        title = title,
        description = description,
        documentCode = documentCode,
        scope = RegulationScope.fromRaw(scope),
        collegeId = collegeId,
        departmentId = departmentId,
        academicLevel = AcademicYear.fromRaw(academicLevel),
        versionLabel = versionLabel,
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        pdfUrl = pdfUrl,
        articleHighlights = articleHighlights,
        active = active,
        createdByUid = createdByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )

    companion object {
        fun toCreateMap(doc: RegulationDocument): Map<String, Any> = mapOf(
            "title" to doc.title,
            "description" to doc.description,
            "documentCode" to doc.documentCode,
            "scope" to doc.scope.name,
            "collegeId" to doc.collegeId,
            "departmentId" to if (doc.scope == RegulationScope.UNIVERSITY) "" else doc.departmentId,
            "academicLevel" to doc.academicLevel.name,
            "versionLabel" to doc.versionLabel,
            "fileName" to doc.fileName,
            "fileSizeBytes" to doc.fileSizeBytes,
            "pdfUrl" to doc.pdfUrl,
            "articleHighlights" to doc.articleHighlights,
            "active" to doc.active,
            "createdByUid" to doc.createdByUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(doc: RegulationDocument): Map<String, Any> = mapOf(
            "title" to doc.title,
            "description" to doc.description,
            "documentCode" to doc.documentCode,
            "scope" to doc.scope.name,
            "collegeId" to doc.collegeId,
            "departmentId" to if (doc.scope == RegulationScope.UNIVERSITY) "" else doc.departmentId,
            "academicLevel" to doc.academicLevel.name,
            "versionLabel" to doc.versionLabel,
            "fileName" to doc.fileName,
            "fileSizeBytes" to doc.fileSizeBytes,
            "pdfUrl" to doc.pdfUrl,
            "articleHighlights" to doc.articleHighlights,
            "active" to doc.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
