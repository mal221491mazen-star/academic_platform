package com.example.data.repository

import com.example.data.remote.dto.CourseScheduleDto
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.SessionType
import com.example.domain.model.WeekdayArabic
import com.example.domain.repository.ScheduleRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreScheduleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : ScheduleRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeDepartmentSchedule(
        departmentId: String,
        includeInactive: Boolean
    ): Flow<List<CourseScheduleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (includeInactive) {
            db.collection("course_schedules").whereEqualTo("departmentId", departmentId)
        } else {
            db.collection("course_schedules")
                .whereEqualTo("departmentId", departmentId)
                .whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourseScheduleDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "course_schedules")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllSchedules(): Flow<List<CourseScheduleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("course_schedules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourseScheduleDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "course_schedules")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun saveScheduleEntry(entry: CourseScheduleEntry, isNew: Boolean): Result<String> {
        var docPath = "course_schedules"
        return try {
            val uid = requireUserId()
            val docRef = if (isNew || entry.id.isBlank()) {
                db.collection("course_schedules").document()
            } else {
                db.collection("course_schedules").document(entry.id)
            }
            docPath = docRef.path
            if (isNew || entry.id.isBlank()) {
                docRef.set(CourseScheduleDto.toCreateMap(entry.copy(createdByUid = uid))).await()
            } else {
                docRef.update(CourseScheduleDto.toUpdateMap(entry)).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteScheduleEntry(scheduleId: String): Result<Unit> {
        val docPath = "course_schedules/$scheduleId"
        return try {
            requireUserId()
            require(scheduleId.isNotBlank())
            db.collection("course_schedules").document(scheduleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun seedInitialScheduleIfEmpty(creatorUid: String): Result<Unit> = try {
        val existing = db.collection("course_schedules").limit(1).get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val batch = db.batch()
            DefaultScheduleSeed.entries(uid).forEach { (id, entry) ->
                batch.set(db.collection("course_schedules").document(id), CourseScheduleDto.toCreateMap(entry))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "course_schedules")
        Result.failure(e)
    }
}

object DefaultScheduleSeed {
    fun entries(creatorUid: String): List<Pair<String, CourseScheduleEntry>> = listOf(
        "sched_cs101_sat" to CourseScheduleEntry(
            id = "sched_cs101_sat",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_1,
            dayOfWeek = WeekdayArabic.SATURDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "CS101",
            courseName = "مقدمة في البرمجة المهيكلة",
            instructorName = "د. خالد السالم",
            room = "قاعة 101 - المبنى أ",
            sessionType = SessionType.LECTURE,
            notes = "إحضار الكتاب المقرر للفصل الأول",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs102_sun" to CourseScheduleEntry(
            id = "sched_cs102_sun",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_1,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "10:15",
            endTime = "12:00",
            courseCode = "CS102L",
            courseName = "معمل البرمجة بلغة Kotlin",
            instructorName = "م. ريم العتيبي",
            room = "معمل الحاسوب 2",
            sessionType = SessionType.LAB,
            notes = "تطبيق عملي أسبوعي",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs201_sun" to CourseScheduleEntry(
            id = "sched_cs201_sun",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_se",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "CS201",
            courseName = "هياكل البيانات والخوارزميات",
            instructorName = "د. طارق المنصور",
            room = "قاعة 204 - الهندسة",
            sessionType = SessionType.LECTURE,
            notes = "",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_ai202_mon" to CourseScheduleEntry(
            id = "sched_ai202_mon",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.MONDAY,
            startTime = "09:00",
            endTime = "10:30",
            courseCode = "AI202",
            courseName = "مبادئ الذكاء الاصطناعي",
            instructorName = "د. سارة الحربي",
            room = "مدرج الخوارزمي",
            sessionType = SessionType.LECTURE,
            notes = "مراجعة نماذج البحث الذكي",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_ai202_lab_tue" to CourseScheduleEntry(
            id = "sched_ai202_lab_tue",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.TUESDAY,
            startTime = "11:00",
            endTime = "12:30",
            courseCode = "AI202L",
            courseName = "تطبيقات تعلم الآلة العملي",
            instructorName = "م. فيصل الدوسري",
            room = "معمل الذكاء الاصطناعي",
            sessionType = SessionType.LAB,
            notes = "",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_se305_wed" to CourseScheduleEntry(
            id = "sched_se305_wed",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_se",
            academicYear = AcademicYear.YEAR_3,
            dayOfWeek = WeekdayArabic.WEDNESDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "SE305",
            courseName = "معمارية البرمجيات وجودتها",
            instructorName = "د. عمر الشريف",
            room = "قاعة 305",
            sessionType = SessionType.LECTURE,
            notes = "مناقشة مشاريع Clean Architecture",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs410_thu" to CourseScheduleEntry(
            id = "sched_cs410_thu",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_4,
            dayOfWeek = WeekdayArabic.THURSDAY,
            startTime = "10:30",
            endTime = "12:00",
            courseCode = "CS410",
            courseName = "ندوة مشاريع التخرج",
            instructorName = "لجنة الإشراف الأكاديمي",
            room = "قاعة الاجتماعات الكبرى",
            sessionType = SessionType.TUTORIAL,
            notes = "عرض التقدم الأسبوعي للفرق",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_is201_mon" to CourseScheduleEntry(
            id = "sched_is201_mon",
            collegeId = "col_eng",
            departmentId = "dept_is",
            majorId = "major_bis",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.MONDAY,
            startTime = "10:00",
            endTime = "11:30",
            courseCode = "IS201",
            courseName = "نظم إدارة قواعد البيانات",
            instructorName = "د. نورة القحطاني",
            room = "قاعة 112",
            sessionType = SessionType.LECTURE,
            notes = "",
            active = true,
            createdByUid = creatorUid
        )
    )
}
