package com.example.features.portal.model

import com.example.core.model.AcademicPost
import com.example.core.model.Department
import com.example.core.model.PostStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.features.regulations.model.RegulationDocument
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.tasks.model.AcademicTask

/**
 * Generates privacy-preserving UTF-8 BOM CSV exports strictly scoped to the caller's role.
 * Never outputs raw student numbers, emails, UIDs, activation code hashes, or personal PII rows.
 */
object GovernanceReportExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun buildRoleScopedCsv(
        actor: UserProfile,
        departments: List<Department>,
        users: List<UserProfile>,
        posts: List<AcademicPost>,
        tasks: List<AcademicTask>,
        schedules: List<CourseScheduleEntry>,
        regulations: List<RegulationDocument>,
        completedTaskIds: Set<String>
    ): String {
        val sb = StringBuilder(UTF8_BOM)
        val deptNames = departments.associate { it.id to it.nameAr }

        when {
            actor.isSystemAdmin || actor.isDean || actor.isDepartmentHead -> {
                val scopedDeptIds = if (actor.isSystemAdmin) {
                    departments.map { it.id }
                } else {
                    actor.assignedDepartmentIds.distinct()
                }
                sb.appendLine("section,department_id,department_name,approved_students,pending_students,published_posts,active_tasks,active_schedule_sessions,active_regulations")
                scopedDeptIds.forEach { deptId ->
                    val deptUsers = users.filter { it.departmentId == deptId && it.role == UserRole.STUDENT }
                    val approvedCount = deptUsers.count { it.verificationStatus == VerificationStatus.APPROVED }
                    val pendingCount = deptUsers.count { it.verificationStatus == VerificationStatus.PENDING }
                    val publishedPostsCount = posts.count { it.departmentId == deptId && it.status == PostStatus.PUBLISHED }
                    val activeTasksCount = tasks.count { it.departmentId == deptId && it.active }
                    val activeScheduleCount = schedules.count { it.departmentId == deptId && it.active }
                    val activeRegsCount = regulations.count { it.departmentId == deptId && it.active }
                    sb.appendLine(
                        listOf(
                            "DEPARTMENT_SUMMARY",
                            deptId,
                            deptNames[deptId] ?: deptId,
                            approvedCount.toString(),
                            pendingCount.toString(),
                            publishedPostsCount.toString(),
                            activeTasksCount.toString(),
                            activeScheduleCount.toString(),
                            activeRegsCount.toString()
                        ).joinToString(",") { csvCell(it) }
                    )
                }
                sb.appendLine()
                sb.appendLine("section,department_id,course_code,course_name,task_title,task_type,priority,points")
                tasks.filter {
                    it.active && (actor.isSystemAdmin || it.departmentId in scopedDeptIds)
                }.forEach { task ->
                    sb.appendLine(
                        listOf(
                            "ACTIVE_TASK",
                            task.departmentId,
                            task.courseCode,
                            task.courseName,
                            task.title,
                            task.taskType.arabicLabel,
                            task.priority.arabicLabel,
                            task.points.toString()
                        ).joinToString(",") { csvCell(it) }
                    )
                }
            }

            actor.isFacultyMember -> {
                val allowedDepts = actor.assignedDepartmentIds.toSet()
                val allowedCourses = actor.assignedCourseCodes.map { it.trim().uppercase() }.toSet()
                sb.appendLine("section,department_id,course_code,course_name,task_title,task_type,priority,points")
                tasks.filter { task ->
                    task.active &&
                        task.departmentId in allowedDepts &&
                        task.courseCode.trim().uppercase() in allowedCourses
                }.forEach { task ->
                    sb.appendLine(
                        listOf(
                            "FACULTY_COURSE_TASK",
                            task.departmentId,
                            task.courseCode,
                            task.courseName,
                            task.title,
                            task.taskType.arabicLabel,
                            task.priority.arabicLabel,
                            task.points.toString()
                        ).joinToString(",") { csvCell(it) }
                    )
                }
            }

            else -> {
                sb.appendLine("section,field,value")
                sb.appendLine(listOf("OWN_AFFILIATION", "role", actor.role.arabicLabel).joinToString(",") { csvCell(it) })
                sb.appendLine(listOf("OWN_AFFILIATION", "verification_status", actor.verificationStatus.arabicLabel).joinToString(",") { csvCell(it) })
                sb.appendLine(listOf("OWN_AFFILIATION", "department", deptNames[actor.departmentId] ?: actor.departmentId).joinToString(",") { csvCell(it) })
                sb.appendLine(listOf("OWN_AFFILIATION", "academic_year", actor.academicYear.arabicLabel).joinToString(",") { csvCell(it) })
                sb.appendLine()
                sb.appendLine("section,day,time_range,course_code,course_name,room,session_type")
                schedules.filter { it.active }.forEach { s ->
                    sb.appendLine(
                        listOf(
                            "OWN_SCHEDULE",
                            s.dayOfWeek.arabicLabel,
                            "${s.startTime}-${s.endTime}",
                            s.courseCode,
                            s.courseName,
                            s.room,
                            s.sessionType.arabicLabel
                        ).joinToString(",") { csvCell(it) }
                    )
                }
                sb.appendLine()
                sb.appendLine("section,course_code,task_title,task_type,completed")
                tasks.filter { it.active }.forEach { task ->
                    sb.appendLine(
                        listOf(
                            "OWN_TASK",
                            task.courseCode,
                            task.title,
                            task.taskType.arabicLabel,
                            if (task.id in completedTaskIds) "نعم" else "لا"
                        ).joinToString(",") { csvCell(it) }
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val neutralized = if (clean.isNotEmpty() && clean[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$clean"
        } else {
            clean
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
