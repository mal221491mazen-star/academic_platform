package com.example.core.model

data class AuthUserSession(
    val uid: String,
    val displayName: String,
    val email: String
)

sealed class RosterClaimOutcome {
    data class BoundSuccess(
        val rosterEntry: StudentRosterEntry,
        val method: StudentVerificationMethod
    ) : RosterClaimOutcome()

    data class PendingManualReview(
        val reasonAr: String,
        val matchedEntry: StudentRosterEntry? = null
    ) : RosterClaimOutcome()

    data class ConflictBlocked(
        val reasonAr: String
    ) : RosterClaimOutcome()
}

data class BatchCommitOutcome(
    val batchId: String,
    val createdCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val failedDetails: List<String> = emptyList()
)

data class UploadedFileResult(
    val storagePath: String,
    val downloadUrl: String,
    val sanitizedFileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

data class StudentRosterCommitResult(
    val batchOutcome: BatchCommitOutcome,
    val issuedActivationCodes: Map<String, String> = emptyMap()
)

data class SchedulePublishCommitResult(
    val batchOutcome: BatchCommitOutcome,
    val publishedAnnouncementId: String?,
    val dispatchAttempted: Boolean,
    val dispatchSucceeded: Boolean,
    val dispatchErrorMessage: String? = null,
    val targetedStudentCount: Int = 0
)
