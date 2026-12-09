package com.uniface.dto

import com.uniface.data.SubmissionStatus

data class AssignmentSubmissionDto(
    val id: Long,
    val assignmentId: Long,
    val assignmentTitle: String,
    val studentId: String,
    val studentName: String,
    val answerText: String?,
    val fileName: String?,
    val fileSize: Long?,
    val downloadUrl: String?,
    val submittedAt: String,
    val status: SubmissionStatus,
    val score: Double?,
    val maxScore: Double,
    val feedback: String?,
    val gradedAt: String?
)
