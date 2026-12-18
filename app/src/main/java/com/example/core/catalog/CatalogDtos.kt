package com.example.core.catalog

import androidx.annotation.Keep
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CollegeDto(
    @DocumentId val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): College = College(
        id = id,
        nameAr = nameAr,
        nameEn = nameEn,
        active = active,
        sortOrder = sortOrder.toInt()
    )

    companion object {
        fun toCreateMap(college: College): Map<String, Any> = mapOf(
            "nameAr" to college.nameAr,
            "nameEn" to college.nameEn,
            "active" to college.active,
            "sortOrder" to college.sortOrder.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DepartmentDto(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val code: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    val requireScheduleChangeReason: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): Department = Department(
        id = id,
        collegeId = collegeId,
        nameAr = nameAr,
        nameEn = nameEn,
        code = code,
        active = active,
        sortOrder = sortOrder.toInt(),
        requireScheduleChangeReason = requireScheduleChangeReason
    )

    companion object {
        fun toCreateMap(department: Department): Map<String, Any> = mapOf(
            "collegeId" to department.collegeId,
            "nameAr" to department.nameAr,
            "nameEn" to department.nameEn,
            "code" to department.code,
            "active" to department.active,
            "sortOrder" to department.sortOrder.toLong(),
            "requireScheduleChangeReason" to department.requireScheduleChangeReason,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class MajorDto(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val departmentId: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): Major = Major(
        id = id,
        collegeId = collegeId,
        departmentId = departmentId,
        nameAr = nameAr,
        nameEn = nameEn,
        active = active,
        sortOrder = sortOrder.toInt()
    )

    companion object {
        fun toCreateMap(major: Major): Map<String, Any> = mapOf(
            "collegeId" to major.collegeId,
            "departmentId" to major.departmentId,
            "nameAr" to major.nameAr,
            "nameEn" to major.nameEn,
            "active" to major.active,
            "sortOrder" to major.sortOrder.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class StudyGroupDto(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val nameAr: String = "",
    val code: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): StudyGroup = StudyGroup(
        id = id,
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        nameAr = nameAr,
        code = code,
        active = active,
        sortOrder = sortOrder.toInt()
    )

    companion object {
        fun toCreateMap(group: StudyGroup): Map<String, Any> = mapOf(
            "collegeId" to group.collegeId,
            "departmentId" to group.departmentId,
            "majorId" to group.majorId,
            "nameAr" to group.nameAr,
            "code" to group.code,
            "active" to group.active,
            "sortOrder" to group.sortOrder.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
