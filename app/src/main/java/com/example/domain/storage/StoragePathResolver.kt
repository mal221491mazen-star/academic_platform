package com.example.domain.storage

import com.example.domain.model.AcademicPostScope
import com.example.domain.model.RegulationScope

object StoragePathResolver {

    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    private val validPdfNameRegex = Regex("^[a-zA-Z0-9._\\-]{1,176}\\.[pP][dD][fF]$")
    private val validAttachmentNameRegex = Regex("^[a-zA-Z0-9._\\-]{3,180}$")
    private val firebasestorageAppHostRegex =
        Regex("^https://[^/]+\\.firebasestorage\\.app(/|\\?|$)", RegexOption.IGNORE_CASE)

    fun isValidStorageId(id: String): Boolean = validIdRegex.matches(id)

    fun sanitizePdfFileName(rawFileName: String, uniqueSeed: String): String {
        val withoutExt = rawFileName.trim()
            .replace(Regex("\\.[pP][dD][fF]$"), "")
        val asciiStem = withoutExt
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.', '-')
            .ifBlank { "reg" }
        val cleanSeed = sanitizeSeed(uniqueSeed)
        val suffix = "_$cleanSeed.pdf"
        val maxStemLen = (180 - suffix.length).coerceAtLeast(1)
        val finalName = asciiStem.take(maxStemLen) + suffix
        require(validPdfNameRegex.matches(finalName) && finalName.length in 5..180) {
            "Invalid sanitized PDF file name: $finalName"
        }
        return finalName
    }

    fun sanitizeAttachmentFileName(
        rawFileName: String,
        mimeType: String,
        uniqueSeed: String
    ): String {
        val trimmed = rawFileName.trim()
        val lastDot = trimmed.lastIndexOf('.')
        val rawExt = if (lastDot in 1 until trimmed.length - 1) {
            trimmed.substring(lastDot + 1)
                .lowercase()
                .replace(Regex("[^a-z0-9]"), "")
        } else {
            ""
        }
        val ext = rawExt.takeIf { it.length in 1..8 } ?: extensionForMimeType(mimeType)
        val rawStem = if (lastDot > 0) trimmed.substring(0, lastDot) else trimmed
        val asciiStem = rawStem
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.', '-')
            .ifBlank { "att" }
        val cleanSeed = sanitizeSeed(uniqueSeed)
        val suffix = "_$cleanSeed.$ext"
        val maxStemLen = (180 - suffix.length).coerceAtLeast(1)
        val finalName = asciiStem.take(maxStemLen) + suffix
        require(validAttachmentNameRegex.matches(finalName)) {
            "Invalid sanitized attachment file name: $finalName"
        }
        return finalName
    }

    fun regulationStoragePath(
        scope: RegulationScope,
        departmentId: String,
        regulationId: String,
        sanitizedFileName: String
    ): String {
        require(validIdRegex.matches(regulationId)) {
            "Invalid regulationId for storage path: $regulationId"
        }
        require(validPdfNameRegex.matches(sanitizedFileName) && sanitizedFileName.length in 5..180) {
            "Invalid regulation PDF filename for storage path: $sanitizedFileName"
        }
        return when (scope) {
            RegulationScope.UNIVERSITY -> "regulations/university/$regulationId/$sanitizedFileName"
            RegulationScope.DEPARTMENT -> {
                require(validIdRegex.matches(departmentId)) {
                    "Invalid departmentId for regulation storage path: $departmentId"
                }
                "regulations/departments/$departmentId/$regulationId/$sanitizedFileName"
            }
        }
    }

    fun postAttachmentStoragePath(
        scope: AcademicPostScope,
        departmentId: String,
        postId: String,
        sanitizedFileName: String
    ): String {
        require(validIdRegex.matches(postId)) {
            "Invalid postId for storage path: $postId"
        }
        require(validAttachmentNameRegex.matches(sanitizedFileName)) {
            "Invalid attachment filename for storage path: $sanitizedFileName"
        }
        return when (scope) {
            AcademicPostScope.UNIVERSITY -> "posts/university/$postId/$sanitizedFileName"
            AcademicPostScope.DEPARTMENT -> {
                require(validIdRegex.matches(departmentId)) {
                    "Invalid departmentId for post storage path: $departmentId"
                }
                "posts/$departmentId/$postId/$sanitizedFileName"
            }
        }
    }

    fun taskAttachmentStoragePath(
        departmentId: String,
        taskId: String,
        sanitizedFileName: String
    ): String {
        require(validIdRegex.matches(departmentId)) {
            "Invalid departmentId for task storage path: $departmentId"
        }
        require(validIdRegex.matches(taskId)) {
            "Invalid taskId for storage path: $taskId"
        }
        require(validAttachmentNameRegex.matches(sanitizedFileName)) {
            "Invalid attachment filename for storage path: $sanitizedFileName"
        }
        return "tasks/$departmentId/$taskId/$sanitizedFileName"
    }

    fun isFirebaseStorageUrl(urlOrRef: String): Boolean {
        val trimmed = urlOrRef.trim()
        if (trimmed.isEmpty()) return false
        return trimmed.startsWith("gs://", ignoreCase = true) ||
            trimmed.startsWith("https://firebasestorage.googleapis.com/", ignoreCase = true) ||
            firebasestorageAppHostRegex.containsMatchIn(trimmed)
    }

    private fun sanitizeSeed(seed: String): String {
        val clean = seed.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            .trim('_', '-')
            .take(24)
        return clean.ifBlank { "01" }
    }

    private fun extensionForMimeType(mimeType: String): String {
        return when (mimeType.trim().lowercase()) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            "image/jpeg", "image/jpg" -> "jpg"
            "image/webp" -> "webp"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.ms-excel" -> "xls"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "text/plain" -> "txt"
            else -> {
                if (mimeType.trim().lowercase().startsWith("image/")) {
                    mimeType.substringAfter("image/")
                        .substringBefore(';')
                        .lowercase()
                        .replace(Regex("[^a-z0-9]"), "")
                        .take(6)
                        .ifBlank { "img" }
                } else {
                    "bin"
                }
            }
        }
    }
}
