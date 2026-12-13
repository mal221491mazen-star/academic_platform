package com.example.data.repository

import com.example.data.remote.dto.PostDto
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AcademicPost
import com.example.domain.model.PostStatus
import com.example.domain.model.UserProfile
import com.example.domain.repository.PostRepository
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestorePostRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : PostRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observePublishedPostsForStudent(profile: UserProfile): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        val keys = profile.studentAudienceKeys()
        if (uid.isNullOrBlank() || !profile.isApproved || keys.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("status", PostStatus.PUBLISHED.name)
                .whereIn("audienceKey", keys)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.publishedAtMillis ?: it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartmentPosts(departmentId: String): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("departmentId", departmentId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    private fun observePublishedUniversityPosts(): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("status", PostStatus.PUBLISHED.name)
                .whereEqualTo("audienceKey", AcademicPost.UNIVERSITY_AUDIENCE_KEY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllPosts(): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeRecentAnnouncements(
        profile: UserProfile,
        managementDeptId: String?
    ): Flow<List<AcademicPost>> {
        val baseFlow = when {
            profile.isSystemAdmin -> observeAllPosts()
            profile.isDepartmentHead || profile.isDean || profile.isFacultyMember -> {
                val targetDept = managementDeptId
                    ?.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
                val uniFlow = observePublishedUniversityPosts()
                if (targetDept.isBlank()) uniFlow
                else combine(observeDepartmentPosts(targetDept), uniFlow) { deptPosts, uniPosts ->
                    val visibleDeptPosts = if (profile.isFacultyMember) {
                        deptPosts.filter { post ->
                            post.status == PostStatus.PUBLISHED ||
                                profile.canManageCourse(post.departmentId, post.courseCode)
                        }
                    } else {
                        deptPosts
                    }
                    (visibleDeptPosts + uniPosts).distinctBy { it.id }
                }
            }
            else -> observePublishedPostsForStudent(profile)
        }
        return baseFlow.map { posts ->
            posts.filter { it.category == com.example.domain.model.PostCategory.ANNOUNCEMENT }
                .sortedWith(
                    compareByDescending<AcademicPost> { it.pinned }
                        .thenByDescending { it.publishedAtMillis ?: it.updatedAtMillis }
                )
        }
    }

    override suspend fun getPostById(postId: String): Result<AcademicPost?> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            val snap = db.collection("posts").document(postId).get().await()
            val post = if (snap.exists()) {
                snap.toObject(
                    PostDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
            } else null
            Result.success(post)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun savePost(post: AcademicPost, isNew: Boolean): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val docRef = if (isNew || post.id.isBlank()) {
                db.collection("posts").document()
            } else {
                db.collection("posts").document(post.id)
            }
            docPath = docRef.path
            if (isNew || post.id.isBlank()) {
                val payload = PostDto.toCreateMap(post.copy(createdByUid = uid, updatedByUid = uid))
                docRef.set(payload).await()
            } else {
                val payload = PostDto.toUpdateMap(post.copy(updatedByUid = uid))
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePostStatus(
        postId: String,
        newStatus: PostStatus,
        updatedByUid: String
    ): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            check(uid == updatedByUid)
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == PostStatus.PUBLISHED) {
                updates["publishedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("posts").document(postId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePostPinned(
        postId: String,
        pinned: Boolean,
        updatedByUid: String
    ): Result<Unit> {
        val docPath = "posts/$postId"
        return try {
            val uid = requireUserId()
            check(uid == updatedByUid)
            val updates = mapOf<String, Any>(
                "pinned" to pinned,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(postId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun seedInitialAnnouncementsIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String?
    ): Result<Unit> = try {
        val scopedDept = departmentId?.takeIf { it.isNotBlank() }
        val baseQuery = db.collection("posts")
            .whereEqualTo("category", com.example.domain.model.PostCategory.ANNOUNCEMENT.name)
        val existing = (if (scopedDept != null) {
            baseQuery.whereEqualTo("departmentId", scopedDept)
        } else {
            baseQuery
        }).limit(1).get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val author = creatorName.ifBlank { "رئاسة القسم" }
            val candidates = DefaultAnnouncementSeed.entries(uid, author).let { all ->
                if (scopedDept != null) all.filter { it.second.departmentId == scopedDept } else all
            }
            if (candidates.isEmpty() && scopedDept != null) {
                return Result.failure(
                    IllegalStateException("لا توجد إعلانات نموذجية جاهزة لهذا القسم؛ يمكنك نشر إعلان جديد مباشرة.")
                )
            }
            val batch = db.batch()
            candidates.forEach { (id, post) ->
                batch.set(db.collection("posts").document(id), PostDto.toCreateMap(post))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "posts")
        Result.failure(e)
    }
}

object DefaultAnnouncementSeed {
    fun entries(creatorUid: String, creatorName: String): List<Pair<String, AcademicPost>> = listOf(
        "ann_cs_welcome_term" to AcademicPost(
            id = "ann_cs_welcome_term",
            title = "بدء التسجيل الأكاديمي وتثبيت الجداول للفصل الدراسي",
            content = "يرجى من جميع طلبة قسم علوم الحاسوب مراجعة جداول المحاضرات والمعامل المحدّثة وتثبيت المقررات مع المرشد الأكاديمي قبل نهاية الأسبوع الجاري.",
            category = com.example.domain.model.PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = com.example.domain.model.AcademicYear.ALL,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", com.example.domain.model.AcademicYear.ALL),
            notifyAudience = true,
            pinned = true,
            announcementType = com.example.domain.model.AnnouncementType.ACADEMIC_UPDATE,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_cs_ai_lab" to AcademicPost(
            id = "ann_cs_ai_lab",
            title = "تحديث موعد معمل الذكاء الاصطناعي - السنة الثانية",
            content = "ننوه لطلبة تخصص الذكاء الاصطناعي في السنة الثانية بأن جلسة المعمل التطبيقي انتقلت إلى معمل الذكاء الاصطناعي بالدور الثاني وفق الجدول الأسبوعي الجديد.",
            category = com.example.domain.model.PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = com.example.domain.model.AcademicYear.YEAR_2,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "major_ai", com.example.domain.model.AcademicYear.YEAR_2),
            notifyAudience = true,
            pinned = false,
            announcementType = com.example.domain.model.AnnouncementType.URGENT,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_cs_grad_seminar" to AcademicPost(
            id = "ann_cs_grad_seminar",
            title = "فتح باب اعتماد مقترحات مشاريع التخرج",
            content = "تستقبل لجنة المشاريع في القسم مقترحات فرق التخرج للعام الجامعي الحالي مرفقة بأسماء الأعضاء والمشرف الأكاديمي عبر النماذج المعتمدة في قسم اللوائح.",
            category = com.example.domain.model.PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = com.example.domain.model.AcademicYear.YEAR_4,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", com.example.domain.model.AcademicYear.YEAR_4),
            notifyAudience = true,
            pinned = false,
            announcementType = com.example.domain.model.AnnouncementType.GENERAL_NEWS,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_is_orientation" to AcademicPost(
            id = "ann_is_orientation",
            title = "اللقاء التعريفي لطلبة قسم نظم المعلومات",
            content = "يدعو قسم نظم المعلومات جميع الطلبة الجدد والمستمرين لحضور اللقاء الإرشادي لمناقشة الخطة الدراسية وتوزيع المشاريع التطبيقية.",
            category = com.example.domain.model.PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_is",
            majorId = "",
            academicYear = com.example.domain.model.AcademicYear.ALL,
            audienceKey = AcademicPost.buildAudienceKey("dept_is", "", com.example.domain.model.AcademicYear.ALL),
            notifyAudience = true,
            pinned = true,
            announcementType = com.example.domain.model.AnnouncementType.EVENT,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        )
    )
}
