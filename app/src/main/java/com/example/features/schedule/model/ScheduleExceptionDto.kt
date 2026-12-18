package com.example.features.schedule.model

import androidx.annotation.Keep
import com.example.core.model.AcademicYear
import com.example.core.model.WeekdayArabic
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ScheduleExceptionDto(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.ALL.name,
    val audienceKey: String = "",
    val linkedScheduleId: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val instructorName: String = "",
    val changeType: String = ScheduleChangeType.MAKEUP_LECTURE.name,
    val status: String = ScheduleChangeStatus.PUBLISHED.name,
    val deliveryMode: String = ScheduleDeliveryMode.IN_PERSON.name,
    val onlineMeetingUrl: String = "",
    val makeupRelation: String = MakeupRelationType.ADDITIONAL.name,
    val eventDateMillis: Long = 0L,
    val eventDateLabel: String = "",
    val dayOfWeek: String = WeekdayArabic.SATURDAY.name,
    val originalTimeRange: String = "",
    val originalRoom: String = "",
    val newStartTime: String = "",
    val newEndTime: String = "",
    val newRoom: String = "",
    val sessionType: String = SessionType.LECTURE.name,
    val reason: String = "",
    val notifyAudience: Boolean = true,
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ScheduleException = ScheduleException(
        id = id,
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        audienceKey = audienceKey,
        linkedScheduleId = linkedScheduleId,
        courseCode = courseCode,
        courseName = courseName,
        instructorName = instructorName,
        changeType = ScheduleChangeType.fromRaw(changeType),
        status = ScheduleChangeStatus.fromRaw(status),
        deliveryMode = ScheduleDeliveryMode.fromRaw(deliveryMode),
        onlineMeetingUrl = onlineMeetingUrl,
        makeupRelation = MakeupRelationType.fromRaw(makeupRelation),
        eventDateMillis = eventDateMillis,
        eventDateLabel = eventDateLabel,
        dayOfWeek = WeekdayArabic.fromRaw(dayOfWeek),
        originalTimeRange = originalTimeRange,
        originalRoom = originalRoom,
        newStartTime = newStartTime,
        newEndTime = newEndTime,
        newRoom = newRoom,
        sessionType = SessionType.fromRaw(sessionType),
        reason = reason,
        notifyAudience = notifyAudience,
        createdByUid = createdByUid,
        createdByName = createdByName,
        updatedByUid = updatedByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )

    companion object {
        fun toCreateMap(entry: ScheduleException): Map<String, Any> = mapOf(
            "collegeId" to entry.collegeId,
            "departmentId" to entry.departmentId,
            "majorId" to entry.majorId,
            "groupId" to entry.groupId,
            "academicYear" to entry.academicYear.name,
            "audienceKey" to entry.audienceKey,
            "linkedScheduleId" to entry.linkedScheduleId,
            "courseCode" to entry.courseCode,
            "courseName" to entry.courseName,
            "instructorName" to entry.instructorName,
            "changeType" to entry.changeType.name,
            "status" to entry.status.name,
            "deliveryMode" to entry.deliveryMode.name,
            "onlineMeetingUrl" to entry.onlineMeetingUrl,
            "makeupRelation" to entry.makeupRelation.name,
            "eventDateMillis" to entry.eventDateMillis,
            "eventDateLabel" to entry.eventDateLabel,
            "dayOfWeek" to entry.dayOfWeek.name,
            "originalTimeRange" to entry.originalTimeRange,
            "originalRoom" to entry.originalRoom,
            "newStartTime" to entry.newStartTime,
            "newEndTime" to entry.newEndTime,
            "newRoom" to entry.newRoom,
            "sessionType" to entry.sessionType.name,
            "reason" to entry.reason,
            "notifyAudience" to entry.notifyAudience,
            "createdByUid" to entry.createdByUid,
            "createdByName" to entry.createdByName,
            "updatedByUid" to entry.updatedByUid.ifBlank { entry.createdByUid },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(entry: ScheduleException): Map<String, Any> = mapOf(
            "majorId" to entry.majorId,
            "groupId" to entry.groupId,
            "academicYear" to entry.academicYear.name,
            "audienceKey" to entry.audienceKey,
            "linkedScheduleId" to entry.linkedScheduleId,
            "courseCode" to entry.courseCode,
            "courseName" to entry.courseName,
            "instructorName" to entry.instructorName,
            "changeType" to entry.changeType.name,
            "status" to entry.status.name,
            "deliveryMode" to entry.deliveryMode.name,
            "onlineMeetingUrl" to entry.onlineMeetingUrl,
            "makeupRelation" to entry.makeupRelation.name,
            "eventDateMillis" to entry.eventDateMillis,
            "eventDateLabel" to entry.eventDateLabel,
            "dayOfWeek" to entry.dayOfWeek.name,
            "originalTimeRange" to entry.originalTimeRange,
            "originalRoom" to entry.originalRoom,
            "newStartTime" to entry.newStartTime,
            "newEndTime" to entry.newEndTime,
            "newRoom" to entry.newRoom,
            "sessionType" to entry.sessionType.name,
            "reason" to entry.reason,
            "notifyAudience" to entry.notifyAudience,
            "updatedByUid" to entry.updatedByUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
