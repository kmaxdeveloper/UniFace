package com.uniface.dto

import java.time.LocalDateTime

data class CreateQuizRequest(
    val subjectId: Long,
    val groupId: Long? = null,
    val topicId: Long? = null,
    val title: String,
    val description: String? = null,
    val durationMinutes: Int = 30,
    val maxAttempts: Int = 1,
    val startsAt: LocalDateTime? = null,
    val endsAt: LocalDateTime? = null
)

data class CreateQuestionRequest(
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String,
    val points: Double = 1.0
)

data class SubmitQuizRequest(
    val answers: Map<Long, String>
)

data class QuizDto(
    val id: Long,
    val title: String,
    val description: String?,
    val durationMinutes: Int,
    val maxAttempts: Int,
    val isPublished: Boolean,
    val startsAt: String?,
    val endsAt: String?,
    val subjectId: Long,
    val subjectName: String,
    val groupId: Long?,
    val groupName: String?,
    val topicId: Long?,
    val topicTitle: String?,
    val teacherName: String?,
    val createdAt: String
)

data class QuizQuestionStudentDto(
    val id: Long,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val points: Double
)

data class QuizQuestionTeacherDto(
    val id: Long,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String,
    val points: Double
)

data class QuizAttemptDto(
    val id: Long,
    val quizId: Long,
    val quizTitle: String,
    val studentId: String,
    val studentName: String,
    val startedAt: String,
    val submittedAt: String?,
    val score: Double,
    val maxScore: Double,
    val correctCount: Int,
    val totalQuestions: Int,
    val isCompleted: Boolean
)

data class StartQuizResponse(
    val attemptId: Long,
    val quiz: QuizDto,
    val questions: List<QuizQuestionStudentDto>
)
