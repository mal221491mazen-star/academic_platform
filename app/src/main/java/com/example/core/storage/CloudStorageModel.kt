package com.example.core.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.RegulationScope
import com.example.core.model.UploadedFileResult
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

interface CloudStorageModel {
    suspend fun uploadRegulationPdf(
        localUriString: String,
        scope: RegulationScope,
        departmentId: String,
        regulationId: String,
        originalFileName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun uploadPostAttachment(
        localUriString: String,
        scope: AcademicPostScope,
        departmentId: String,
        postId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun uploadTaskAttachment(
        localUriString: String,
        departmentId: String,
        taskId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun downloadStorageFile(
        urlOrReference: String,
        destinationFile: File,
        onProgress: (Float) -> Unit = {}
    ): Result<File>

    fun isFirebaseStorageUrl(urlOrRef: String): Boolean
}

class FirebaseCloudStorageModel(
    private val appContext: Context,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : CloudStorageModel {

    override suspend fun uploadRegulationPdf(
        localUriString: String,
        scope: RegulationScope,
        departmentId: String,
        regulationId: String,
        originalFileName: String,
        onProgress: (Float) -> Unit
    ): Result<UploadedFileResult> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(localUriString)
            val resolvedMime = appContext.contentResolver.getType(uri)
                ?.takeIf { it.isNotBlank() } ?: MIME_PDF
            if (!resolvedMime.equals(MIME_PDF, ignoreCase = true) &&
                !originalFileName.endsWith(".pdf", ignoreCase = true)
            ) {
                return@withContext Result.failure(
                    IllegalArgumentException("ملف اللائحة يجب أن يكون بصيغة PDF فقط.")
                )
            }
            val fileSize = queryUriSizeBytes(uri)
            if (fileSize > MAX_REGULATION_PDF_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("حجم ملف PDF يتجاوز الحد الأقصى المسموح (20 م.ب).")
                )
            }

            val seed = UUID.randomUUID().toString().replace("-", "").take(8)
            val safeName = StoragePathResolver.sanitizePdfFileName(originalFileName, seed)
            val storagePath = StoragePathResolver.regulationStoragePath(
                scope = scope,
                departmentId = departmentId,
                regulationId = regulationId,
                sanitizedFileName = safeName
            )
            uploadUriToPath(
                uri = uri,
                storagePath = storagePath,
                sanitizedFileName = safeName,
                mimeType = MIME_PDF,
                knownSizeBytes = fileSize,
                onProgress = onProgress
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapStorageError(e, isUpload = true))
        }
    }

    override suspend fun uploadPostAttachment(
        localUriString: String,
        scope: AcademicPostScope,
        departmentId: String,
        postId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): Result<UploadedFileResult> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(localUriString)
            val resolvedMime = (mimeType.ifBlank {
                appContext.contentResolver.getType(uri).orEmpty()
            }).ifBlank { "application/octet-stream" }

            if (resolvedMime !in AcademicPost.ALLOWED_MIME_TYPES && !resolvedMime.startsWith("image/")) {
                return@withContext Result.failure(
                    IllegalArgumentException("نوع الملف ($originalFileName) غير مسموح به.")
                )
            }
            val fileSize = queryUriSizeBytes(uri)
            if (fileSize > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("حجم الملف ($originalFileName) يتجاوز 10 ميجابايت المسموح بها.")
                )
            }

            val seed = UUID.randomUUID().toString().replace("-", "").take(8)
            val safeName = StoragePathResolver.sanitizeAttachmentFileName(
                rawFileName = originalFileName,
                mimeType = resolvedMime,
                uniqueSeed = seed
            )
            val storagePath = StoragePathResolver.postAttachmentStoragePath(
                scope = scope,
                departmentId = departmentId,
                postId = postId,
                sanitizedFileName = safeName
            )
            uploadUriToPath(
                uri = uri,
                storagePath = storagePath,
                sanitizedFileName = safeName,
                mimeType = resolvedMime,
                knownSizeBytes = fileSize,
                onProgress = onProgress
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapStorageError(e, isUpload = true))
        }
    }

    override suspend fun uploadTaskAttachment(
        localUriString: String,
        departmentId: String,
        taskId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): Result<UploadedFileResult> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(localUriString)
            val resolvedMime = (mimeType.ifBlank {
                appContext.contentResolver.getType(uri).orEmpty()
            }).ifBlank { "application/octet-stream" }

            if (resolvedMime !in AcademicPost.ALLOWED_MIME_TYPES && !resolvedMime.startsWith("image/")) {
                return@withContext Result.failure(
                    IllegalArgumentException("نوع الملف ($originalFileName) غير مسموح به.")
                )
            }
            val fileSize = queryUriSizeBytes(uri)
            if (fileSize > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("حجم الملف ($originalFileName) يتجاوز 10 ميجابايت المسموح بها.")
                )
            }

            val seed = UUID.randomUUID().toString().replace("-", "").take(8)
            val safeName = StoragePathResolver.sanitizeAttachmentFileName(
                rawFileName = originalFileName,
                mimeType = resolvedMime,
                uniqueSeed = seed
            )
            val storagePath = StoragePathResolver.taskAttachmentStoragePath(
                departmentId = departmentId,
                taskId = taskId,
                sanitizedFileName = safeName
            )
            uploadUriToPath(
                uri = uri,
                storagePath = storagePath,
                sanitizedFileName = safeName,
                mimeType = resolvedMime,
                knownSizeBytes = fileSize,
                onProgress = onProgress
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapStorageError(e, isUpload = true))
        }
    }

    override suspend fun downloadStorageFile(
        urlOrReference: String,
        destinationFile: File,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            destinationFile.parentFile?.mkdirs()
            val ref = storage.getReferenceFromUrl(urlOrReference.trim())
            val downloadTask = ref.getFile(destinationFile)
            downloadTask.addOnProgressListener { snap ->
                if (snap.totalByteCount > 0L) {
                    val fraction = (snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat())
                        .coerceIn(0f, 1f)
                    onProgress(fraction)
                }
            }
            downloadTask.await()
            onProgress(1f)
            Result.success(destinationFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapStorageError(e, isUpload = false))
        }
    }

    override fun isFirebaseStorageUrl(urlOrRef: String): Boolean =
        StoragePathResolver.isFirebaseStorageUrl(urlOrRef)

    private suspend fun uploadUriToPath(
        uri: Uri,
        storagePath: String,
        sanitizedFileName: String,
        mimeType: String,
        knownSizeBytes: Long,
        onProgress: (Float) -> Unit
    ): Result<UploadedFileResult> {
        val ref = storage.reference.child(storagePath)
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .build()
        val uploadTask = ref.putFile(uri, metadata)
        uploadTask.addOnProgressListener { snap ->
            if (snap.totalByteCount > 0L) {
                val fraction = (snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat())
                    .coerceIn(0f, 0.96f)
                onProgress(fraction)
            }
        }
        val snapshot = uploadTask.await()
        val finalSize = snapshot.totalByteCount.takeIf { it > 0L } ?: knownSizeBytes
        val downloadUrl = ref.downloadUrl.await().toString()
        onProgress(1f)
        return Result.success(
            UploadedFileResult(
                storagePath = storagePath,
                downloadUrl = downloadUrl,
                sanitizedFileName = sanitizedFileName,
                sizeBytes = finalSize,
                mimeType = mimeType
            )
        )
    }

    private fun queryUriSizeBytes(uri: Uri): Long {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > 0L) return size
                    }
                }
            }
        return appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.length.takeIf { it > 0L } ?: 0L
        } ?: 0L
    }

    private fun mapStorageError(error: Exception, isUpload: Boolean): Exception {
        if (error is StorageException) {
            val message = when (error.errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_NOT_AUTHORIZED -> if (isUpload) {
                    "ليست لديك صلاحية رفع الملفات إلى هذا المسار السحابي."
                } else {
                    "ليست لديك صلاحية تنزيل هذا الملف من التخزين السحابي."
                }
                StorageException.ERROR_OBJECT_NOT_FOUND ->
                    "الملف غير موجود في التخزين السحابي."
                StorageException.ERROR_QUOTA_EXCEEDED ->
                    "تم تجاوز الحصة التخزينية المسموحة في السحابة."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "انتهت مهلة الاتصال بالتخزين السحابي؛ يرجى التحقق من الشبكة والمحاولة مجددًا."
                StorageException.ERROR_CANCELED ->
                    "تم إلغاء العملية."
                else -> error.localizedMessage ?: if (isUpload) "تعذر رفع الملف إلى التخزين السحابي." else "تعذر تنزيل الملف من التخزين السحابي."
            }
            return IllegalStateException(message, error)
        }
        return error
    }

    companion object {
        private const val MIME_PDF = "application/pdf"
        private const val MAX_REGULATION_PDF_BYTES = 20L * 1024L * 1024L
    }
}
