package com.example.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.model.PostAttachment
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object AttachmentFileManager {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    suspend fun ensureLocalAttachmentFile(
        context: Context,
        attachment: PostAttachment
    ): Result<File> = withContext(Dispatchers.IO) {
        val ref = attachment.urlOrReference.trim()
        val targetFile = OfflineCacheRegistry.attachmentCacheFile(
            cacheRootDir = context.cacheDir,
            fileName = attachment.fileName,
            mimeType = attachment.mimeType,
            urlOrReference = ref
        )
        targetFile.parentFile?.mkdirs()

        runCatching {
            when {
                StoragePathResolver.isFirebaseStorageUrl(ref) -> {
                    FirebaseStorage.getInstance()
                        .getReferenceFromUrl(ref)
                        .getFile(targetFile)
                        .await()
                }
                ref.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder().url(ref).build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("فشل تنزيل المرفق من الخادم (HTTP ${response.code}).")
                        }
                        val body = response.body ?: throw IllegalStateException("المرفق المستلم فارغ.")
                        FileOutputStream(targetFile).use { out ->
                            body.byteStream().copyTo(out)
                        }
                    }
                }
                ref.startsWith("content://", ignoreCase = true) -> {
                    val uri = Uri.parse(ref)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(targetFile).use { out ->
                            input.copyTo(out)
                        }
                    } ?: throw IllegalStateException("تعذر قراءة الملف المرفق.")
                }
                else -> throw IllegalStateException("لا يوجد مسار تنزيل صالح لهذا المرفق.")
            }
            targetFile
        }.recoverCatching { err ->
            if (OfflineCacheRegistry.isCachedNonEmpty(targetFile)) {
                targetFile
            } else {
                throw err
            }
        }
    }

    fun openFileWithProvider(
        context: Context,
        file: File,
        mimeType: String,
        onError: (String) -> Unit
    ) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType.trim().ifBlank { "*/*" }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure {
            onError("لا يوجد تطبيق مثبت لفتح هذا النوع من الملفات (${file.name}).")
        }
    }
}
