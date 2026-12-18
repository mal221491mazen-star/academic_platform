package com.example.core.catalog

import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface CatalogModel {
    fun observeColleges(includeInactive: Boolean = false): Flow<List<College>>
    fun observeDepartments(includeInactive: Boolean = false): Flow<List<Department>>
    fun observeMajors(includeInactive: Boolean = false): Flow<List<Major>>
    fun observeStudyGroups(includeInactive: Boolean = false): Flow<List<StudyGroup>>
    suspend fun seedInitialCatalogIfEmpty(): Result<Unit>
    suspend fun saveCollege(college: College): Result<Unit>
    suspend fun saveDepartment(department: Department): Result<Unit>
    suspend fun updateDepartmentScheduleChangePolicy(departmentId: String, requireReason: Boolean): Result<Unit>
    suspend fun saveMajor(major: Major): Result<Unit>
    suspend fun saveStudyGroup(studyGroup: StudyGroup): Result<Unit>
}

class FirestoreCatalogModel(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CatalogModel {

    override fun observeColleges(includeInactive: Boolean): Flow<List<College>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val baseQuery = if (includeInactive) {
            db.collection("colleges")
        } else {
            db.collection("colleges").whereEqualTo("active", true)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        CollegeDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }.sortedBy { it.sortOrder }
                    items.ifEmpty { DefaultAcademicCatalog.colleges }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "colleges")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartments(includeInactive: Boolean): Flow<List<Department>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val baseQuery = if (includeInactive) {
            db.collection("departments")
        } else {
            db.collection("departments").whereEqualTo("active", true)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        DepartmentDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }.sortedBy { it.sortOrder }
                    items.ifEmpty { DefaultAcademicCatalog.departments }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "departments")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeMajors(includeInactive: Boolean): Flow<List<Major>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val baseQuery = if (includeInactive) {
            db.collection("majors")
        } else {
            db.collection("majors").whereEqualTo("active", true)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        MajorDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }.sortedBy { it.sortOrder }
                    items.ifEmpty { DefaultAcademicCatalog.majors }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "majors")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeStudyGroups(includeInactive: Boolean): Flow<List<StudyGroup>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val baseQuery = if (includeInactive) {
            db.collection("study_groups")
        } else {
            db.collection("study_groups").whereEqualTo("active", true)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        StudyGroupDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }.sortedBy { it.sortOrder }
                    items.ifEmpty { DefaultAcademicCatalog.studyGroups }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "study_groups")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun seedInitialCatalogIfEmpty(): Result<Unit> {
        var targetPath = "colleges"
        return try {
            val existingColleges = db.collection("colleges").limit(1).get().await()
            if (existingColleges.isEmpty) {
                val batch = db.batch()
                DefaultAcademicCatalog.colleges.forEach { college ->
                    batch.set(db.collection("colleges").document(college.id), CollegeDto.toCreateMap(college))
                }
                DefaultAcademicCatalog.departments.forEach { dept ->
                    batch.set(db.collection("departments").document(dept.id), DepartmentDto.toCreateMap(dept))
                }
                DefaultAcademicCatalog.majors.forEach { major ->
                    batch.set(db.collection("majors").document(major.id), MajorDto.toCreateMap(major))
                }
                DefaultAcademicCatalog.studyGroups.forEach { group ->
                    batch.set(db.collection("study_groups").document(group.id), StudyGroupDto.toCreateMap(group))
                }
                batch.commit().await()
            } else {
                targetPath = "study_groups"
                val existingGroups = db.collection("study_groups").limit(1).get().await()
                if (existingGroups.isEmpty) {
                    val groupBatch = db.batch()
                    DefaultAcademicCatalog.studyGroups.forEach { group ->
                        groupBatch.set(db.collection("study_groups").document(group.id), StudyGroupDto.toCreateMap(group))
                    }
                    groupBatch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    override suspend fun saveCollege(college: College): Result<Unit> = try {
        val docRef = if (college.id.isBlank()) db.collection("colleges").document() else db.collection("colleges").document(college.id)
        val exists = college.id.isNotBlank() && docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "nameAr" to college.nameAr,
                    "nameEn" to college.nameEn,
                    "active" to college.active,
                    "sortOrder" to college.sortOrder.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(CollegeDto.toCreateMap(college)).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "colleges/${college.id}")
        Result.failure(e)
    }

    override suspend fun saveDepartment(department: Department): Result<Unit> = try {
        val docRef = if (department.id.isBlank()) db.collection("departments").document() else db.collection("departments").document(department.id)
        val exists = department.id.isNotBlank() && docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "collegeId" to department.collegeId,
                    "nameAr" to department.nameAr,
                    "nameEn" to department.nameEn,
                    "code" to department.code,
                    "active" to department.active,
                    "sortOrder" to department.sortOrder.toLong(),
                    "requireScheduleChangeReason" to department.requireScheduleChangeReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(DepartmentDto.toCreateMap(department)).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "departments/${department.id}")
        Result.failure(e)
    }

    override suspend fun updateDepartmentScheduleChangePolicy(
        departmentId: String,
        requireReason: Boolean
    ): Result<Unit> = try {
        require(departmentId.isNotBlank())
        db.collection("departments").document(departmentId).update(
            mapOf(
                "requireScheduleChangeReason" to requireReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "departments/$departmentId")
        Result.failure(e)
    }

    override suspend fun saveMajor(major: Major): Result<Unit> = try {
        val docRef = if (major.id.isBlank()) db.collection("majors").document() else db.collection("majors").document(major.id)
        val exists = major.id.isNotBlank() && docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "collegeId" to major.collegeId,
                    "departmentId" to major.departmentId,
                    "nameAr" to major.nameAr,
                    "nameEn" to major.nameEn,
                    "active" to major.active,
                    "sortOrder" to major.sortOrder.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(MajorDto.toCreateMap(major)).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "majors/${major.id}")
        Result.failure(e)
    }

    override suspend fun saveStudyGroup(studyGroup: StudyGroup): Result<Unit> = try {
        val docRef = if (studyGroup.id.isBlank()) db.collection("study_groups").document() else db.collection("study_groups").document(studyGroup.id)
        val exists = studyGroup.id.isNotBlank() && docRef.get().await().exists()
        if (exists) {
            docRef.update(
                mapOf(
                    "collegeId" to studyGroup.collegeId,
                    "departmentId" to studyGroup.departmentId,
                    "majorId" to studyGroup.majorId,
                    "nameAr" to studyGroup.nameAr,
                    "code" to studyGroup.code,
                    "active" to studyGroup.active,
                    "sortOrder" to studyGroup.sortOrder.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(StudyGroupDto.toCreateMap(studyGroup)).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "study_groups/${studyGroup.id}")
        Result.failure(e)
    }
}

object DefaultAcademicCatalog {
    val colleges = listOf(
        College("col_eng", "كلية الهندسة وتقنية المعلومات", "Engineering & IT", true, 1),
        College("col_sci", "كلية العلوم الإدارية والإنسانية", "Administrative & Humanities", true, 2)
    )
    val departments = listOf(
        Department("dept_cs", "col_eng", "قسم علوم الحاسوب", "Computer Science", "CS", true, 1),
        Department("dept_is", "col_eng", "قسم نظم المعلومات", "Information Systems", "IS", true, 2),
        Department("dept_ce", "col_eng", "قسم هندسة الشبكات", "Network Engineering", "NE", true, 3),
        Department("dept_ba", "col_sci", "قسم إدارة الأعمال", "Business Administration", "BA", true, 4)
    )
    val majors = listOf(
        Major("major_ai", "col_eng", "dept_cs", "الذكاء الاصطناعي وعلوم البيانات", "AI & Data Science", true, 1),
        Major("major_se", "col_eng", "dept_cs", "هندسة البرمجيات", "Software Engineering", true, 2),
        Major("major_bis", "col_eng", "dept_is", "نظم المعلومات الإدارية", "Business Information Systems", true, 3),
        Major("major_sec", "col_eng", "dept_ce", "الأمن السيبراني والشبكات", "Cybersecurity & Networks", true, 4),
        Major("major_mgt", "col_sci", "dept_ba", "الإدارة الرقمية", "Digital Management", true, 5)
    )
    val studyGroups = listOf(
        StudyGroup("grp_cs_a", "col_eng", "dept_cs", "", "المجموعة A", "A", true, 1),
        StudyGroup("grp_cs_b", "col_eng", "dept_cs", "", "المجموعة B", "B", true, 2),
        StudyGroup("grp_is_a", "col_eng", "dept_is", "", "المجموعة A", "A", true, 3),
        StudyGroup("grp_ce_a", "col_eng", "dept_ce", "", "المجموعة A", "A", true, 4),
        StudyGroup("grp_ba_a", "col_sci", "dept_ba", "", "المجموعة A", "A", true, 5)
    )
}
