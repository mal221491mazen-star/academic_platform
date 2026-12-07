package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.SessionType
import com.example.domain.model.WeekdayArabic
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CourseScheduleDto(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.ALL.name,
    val dayOfWeek: String = WeekdayArabic.SATURDAY.name,
    val startTime: String = "",
    val endTime: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val instructorName: String = "",
    val room: String = "",
    val sessionType: String = SessionType.LECTURE.name,
    val academicTerm: String = "الفصل الحالي",
    val notes: String = "",
    val active: Boolean = true,
    val importBatchId: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): CourseScheduleEntry = CourseScheduleEntry(
        id = id,
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        dayOfWeek = WeekdayArabic.fromRaw(dayOfWeek),
        startTime = startTime,
        endTime = endTime,
        courseCode = courseCode,
        courseName = courseName,
        instructorName = instructorName,
        room = room,
        sessionType = SessionType.fromRaw(sessionType),
        academicTerm = academicTerm,
        notes = notes,
        active = active,
        importBatchId = importBatchId,
        createdByUid = createdByUid,
        updatedByUid = updatedByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )

    companion object {
        fun toCreateMap(entry: CourseScheduleEntry): Map<String, Any> = mapOf(
            "collegeId" to entry.collegeId,
            "departmentId" to entry.departmentId,
            "majorId" to entry.majorId,
            "groupId" to entry.groupId,
            "academicYear" to entry.academicYear.name,
            "dayOfWeek" to entry.dayOfWeek.name,
            "startTime" to entry.startTime,
            "endTime" to entry.endTime,
            "courseCode" to entry.courseCode,
            "courseName" to entry.courseName,
            "instructorName" to entry.instructorName,
            "room" to entry.room,
            "sessionType" to entry.sessionType.name,
            "academicTerm" to entry.academicTerm,
            "importBatchId" to entry.importBatchId,
            "notes" to entry.notes,
            "active" to entry.active,
            "createdByUid" to entry.createdByUid,
            "updatedByUid" to entry.updatedByUid.ifBlank { entry.createdByUid },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(entry: CourseScheduleEntry): Map<String, Any> = mapOf(
            "majorId" to entry.majorId,
            "groupId" to entry.groupId,
            "academicYear" to entry.academicYear.name,
            "dayOfWeek" to entry.dayOfWeek.name,
            "startTime" to entry.startTime,
            "endTime" to entry.endTime,
            "courseCode" to entry.courseCode,
            "courseName" to entry.courseName,
            "instructorName" to entry.instructorName,
            "room" to entry.room,
            "sessionType" to entry.sessionType.name,
            "academicTerm" to entry.academicTerm,
            "importBatchId" to entry.importBatchId,
            "notes" to entry.notes,
            "active" to entry.active,
            "updatedByUid" to entry.updatedByUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
