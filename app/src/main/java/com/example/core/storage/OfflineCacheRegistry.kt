package com.example.core.storage

import java.io.File

/**
 * Single source of truth for deterministic local cache paths used by downloaded
 * regulations, task attachments, and post attachments.
 * Pure Kotlin helper safe for local JVM unit tests.
 */
object OfflineCacheRegistry {
    const val REGULATIONS_SUBDIR = "regulations"
    const val ATTACHMENTS_SUBDIR = "attachments"

    fun sanitizeRegulationFileName(raw: String, fallbackCode: String): String {
        val base = raw.trim().ifBlank { "${fallbackCode.lowercase()}.pdf" }
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        return if (base.endsWith(".pdf", ignoreCase = true)) base else "$base.pdf"
    }

    fun regulationCacheFile(
        cacheRootDir: File,
        regulationId: String,
        fileName: String,
        documentCode: String
    ): File {
        val dir = File(cacheRootDir, REGULATIONS_SUBDIR)
        val safeName = sanitizeRegulationFileName(fileName, documentCode)
        return File(dir, "${regulationId}_$safeName")
    }

    fun attachmentCacheFile(
        cacheRootDir: File,
        fileName: String,
        mimeType: String,
        urlOrReference: String
    ): File {
        val ref = urlOrReference.trim()
        val dir = File(cacheRootDir, ATTACHMENTS_SUBDIR)
        val seed = (ref.hashCode().toUInt()).toString(16)
        val safeName = StoragePathResolver.sanitizeAttachmentFileName(
            rawFileName = fileName,
            mimeType = mimeType,
            uniqueSeed = seed
        )
        return File(dir, safeName)
    }

    fun isCachedNonEmpty(file: File): Boolean = file.exists() && file.isFile && file.length() > 0L

    fun isRegulationCached(
        cacheRootDir: File,
        regulationId: String,
        fileName: String,
        documentCode: String
    ): Boolean = isCachedNonEmpty(
        regulationCacheFile(cacheRootDir, regulationId, fileName, documentCode)
    )

    fun isAttachmentCached(
        cacheRootDir: File,
        fileName: String,
        mimeType: String,
        urlOrReference: String
    ): Boolean {
        if (urlOrReference.trim().isEmpty()) return false
        return isCachedNonEmpty(
            attachmentCacheFile(cacheRootDir, fileName, mimeType, urlOrReference)
        )
    }
}
