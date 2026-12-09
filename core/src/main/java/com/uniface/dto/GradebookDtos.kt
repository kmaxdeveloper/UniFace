package com.uniface.dto

import com.uniface.data.GradeType

data class CreateGradeRequest(
    val studentId: String,
    val subjectId: Long,
    val gradeType: GradeType = GradeType.CURRENT,
    val score: Double,
    val maxScore: Double = 100.0,
    val semester: Int = 1,
    val comment: String? = null
)

data class UpdateGradeRequest(
    val score: Double,
    val maxScore: Double? = null,
    val comment: String? = null
)

data class GradeRecordDto(
    val id: Long,
    val studentId: String,
    val studentName: String,
    val subjectId: Long,
    val subjectName: String,
    val teacherName: String?,
    val gradeType: GradeType,
    val score: Double,
    val maxScore: Double,
    val semester: Int,
    val comment: String?,
    val createdAt: String
)

data class SubjectGradeSummaryDto(
    val subjectId: Long,
    val subjectName: String,
    val semester: Int,
    val earnedScore: Double,
    val maxPossibleScore: Double,
    val percentage: Double,
    val numericGrade: Int,
    val letterGrade: String,
    val gpaPoint: Double,
    val records: List<GradeRecordDto>
)

data class StudentGradebookDto(
    val studentId: String,
    val fullName: String,
    val groupName: String?,
    val overallGpa: Double,
    val subjects: List<SubjectGradeSummaryDto>
)
