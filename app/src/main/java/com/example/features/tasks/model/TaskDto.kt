package com.example.features.tasks.model

import androidx.annotation.Keep
import com.example.core.model.AcademicYear
import com.example.core.model.PostAttachment
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class TaskAttachmentDto(
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val urlOrReference: String = ""
) {
    fun toDomain(): PostAttachment = PostAttachment(
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        urlOrReference = urlOrReference
    )
}

@Keep
@IgnoreExtraProperties
data class TaskDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val taskType: String = AcademicTaskType.ASSIGNMENT.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.ALL.name,
    val audienceKey: String = "",
    val dueAtMillis: Long = 0L,
    val points: Int = 0,
    val instructorName: String = "",
    val submissionMethod: String = "",
    val attachments: List<TaskAttachmentDto> = emptyList(),
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(
        completed: Boolean = false,
        completedAtMillis: Long? = null
    ): AcademicTask = AcademicTask(
        id = id,
        title = title,
        description = description,
        courseCode = courseCode,
        courseName = courseName,
        taskType = AcademicTaskType.fromRaw(taskType),
        priority = TaskPriority.fromRaw(priority),
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        audienceKey = audienceKey,
        dueAtMillis = dueAtMillis,
        points = points,
        instructorName = instructorName,
        submissionMethod = submissionMethod,
        attachments = attachments.map { it.toDomain() },
        active = active,
        createdByUid = createdByUid,
        createdByName = createdByName,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L,
        completed = completed,
        completedAtMillis = completedAtMillis
    )

    companion object {
        private fun attachmentsToMaps(attachments: List<PostAttachment>): List<Map<String, Any>> =
            attachments.map {
                mapOf(
                    "fileName" to it.fileName,
                    "mimeType" to it.mimeType,
                    "sizeBytes" to it.sizeBytes,
                    "urlOrReference" to it.urlOrReference
                )
            }

        fun toCreateMap(task: AcademicTask): Map<String, Any> = mapOf(
            "title" to task.title,
            "description" to task.description,
            "courseCode" to task.courseCode,
            "courseName" to task.courseName,
            "taskType" to task.taskType.name,
            "priority" to task.priority.name,
            "collegeId" to task.collegeId,
            "departmentId" to task.departmentId,
            "majorId" to task.majorId,
            "groupId" to task.groupId,
            "academicYear" to task.academicYear.name,
            "audienceKey" to task.audienceKey,
            "dueAtMillis" to task.dueAtMillis,
            "points" to task.points,
            "instructorName" to task.instructorName,
            "submissionMethod" to task.submissionMethod,
            "attachments" to attachmentsToMaps(task.attachments),
            "active" to task.active,
            "createdByUid" to task.createdByUid,
            "createdByName" to task.createdByName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(task: AcademicTask): Map<String, Any> = mapOf(
            "title" to task.title,
            "description" to task.description,
            "courseCode" to task.courseCode,
            "courseName" to task.courseName,
            "taskType" to task.taskType.name,
            "priority" to task.priority.name,
            "majorId" to task.majorId,
            "groupId" to task.groupId,
            "academicYear" to task.academicYear.name,
            "audienceKey" to task.audienceKey,
            "dueAtMillis" to task.dueAtMillis,
            "points" to task.points,
            "instructorName" to task.instructorName,
            "submissionMethod" to task.submissionMethod,
            "attachments" to attachmentsToMaps(task.attachments),
            "active" to task.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CompletedTaskMarkerDto(
    @DocumentId val id: String = "",
    val taskId: String = "",
    @ServerTimestamp val completedAt: Timestamp? = null
)
