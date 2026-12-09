package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.data.SubmissionStatus
import com.uniface.dto.*
import com.uniface.entity.GradeRecord
import com.uniface.repository.*
import jakarta.persistence.EntityNotFoundException
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Service
class GradebookService(
    private val gradeRepository: GradeRecordRepository,
    private val studentRepository: StudentRepository,
    private val subjectRepository: SubjectRepository,
    private val teacherRepository: TeacherRepository,
    private val submissionRepository: AssignmentSubmissionRepository
) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    @Transactional
    @Loggable(action = "ADD_GRADE", category = "LMS")
    fun addGrade(request: CreateGradeRequest, graderUsername: String): GradeRecordDto {
        if (request.maxScore <= 0) throw IllegalArgumentException("Maksimal ball 0 dan katta bo'lishi kerak")
        if (request.score < 0 || request.score > request.maxScore) {
            throw IllegalArgumentException("Ball 0 dan ${request.maxScore} gacha bo'lishi kerak")
        }
        if (request.semester < 1) throw IllegalArgumentException("Semestr kamida 1 bo'lishi kerak")

        val student = studentRepository.findById(request.studentId)
            .orElseThrow { EntityNotFoundException("Talaba topilmadi: ID=${request.studentId}") }
        val subject = subjectRepository.findById(request.subjectId)
            .orElseThrow { EntityNotFoundException("Fan topilmadi: ID=${request.subjectId}") }
        val teacher = teacherRepository.findByUserUsername(graderUsername)

        val record = GradeRecord(
            student = student,
            subject = subject,
            teacher = teacher,
            gradeType = request.gradeType,
            score = request.score,
            maxScore = request.maxScore,
            semester = request.semester,
            comment = request.comment?.trim()?.takeIf { it.isNotEmpty() }
        )

        return gradeRepository.save(record).toDto()
    }

    @Transactional
    @Loggable(action = "UPDATE_GRADE", category = "LMS")
    fun updateGrade(
        gradeId: Long,
        request: UpdateGradeRequest,
        requesterUsername: String,
        isAdmin: Boolean
    ): GradeRecordDto {
        val record = gradeRepository.findById(gradeId)
            .orElseThrow { EntityNotFoundException("Baho yozuvi topilmadi: ID=$gradeId") }

        val ownerUsername = record.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz qo'ygan bahoni tahrirlay olasiz")
        }

        val newMax = request.maxScore ?: record.maxScore
        if (newMax <= 0) throw IllegalArgumentException("Maksimal ball 0 dan katta bo'lishi kerak")
        if (request.score < 0 || request.score > newMax) {
            throw IllegalArgumentException("Ball 0 dan $newMax gacha bo'lishi kerak")
        }

        record.score = request.score
        record.maxScore = newMax
        request.comment?.let { comment ->
            record.comment = comment.trim().takeIf { it.isNotEmpty() }
        }

        return gradeRepository.save(record).toDto()
    }

    @Transactional
    @Loggable(action = "DELETE_GRADE", category = "LMS")
    fun deleteGrade(gradeId: Long, requesterUsername: String, isAdmin: Boolean) {
        val record = gradeRepository.findById(gradeId)
            .orElseThrow { EntityNotFoundException("Baho yozuvi topilmadi: ID=$gradeId") }

        val ownerUsername = record.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz qo'ygan bahoni o'chira olasiz")
        }

        gradeRepository.delete(record)
    }

    @Transactional
    fun getStudentGradebook(studentUsername: String): StudentGradebookDto {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")

        val gradeRecords = gradeRepository.findByStudentStudentIdOrderBySemesterAscCreatedAtDesc(student.studentId)
        val gradedSubmissions = submissionRepository.findByStudentStudentIdOrderBySubmittedAtDesc(student.studentId)
            .filter { it.status == SubmissionStatus.GRADED && it.score != null && it.assignment?.subject != null }

        val recordsBySubjectAndSem = gradeRecords.groupBy { (it.subject?.id ?: 0L) to it.semester }
        val submissionsBySubject = gradedSubmissions.groupBy { it.assignment?.subject?.id ?: 0L }

        val allKeys = (recordsBySubjectAndSem.keys + submissionsBySubject.keys.map { it to 1 }).distinct()
            .filter { it.first != 0L }
            .groupBy { it.first }
            .flatMap { (subjectId, pairs) ->
                val explicitSemesters = pairs.filter { recordsBySubjectAndSem.containsKey(it) }
                explicitSemesters.ifEmpty { listOf(subjectId to 1) }
            }

        val summaries = allKeys.map { (subjectId, semester) ->
            val records = recordsBySubjectAndSem[subjectId to semester].orEmpty()
            val assignmentSubs = if (semester == (recordsBySubjectAndSem.keys.filter { it.first == subjectId }.minOfOrNull { it.second } ?: 1)) {
                submissionsBySubject[subjectId].orEmpty()
            } else {
                emptyList()
            }

            val subjectName = records.firstOrNull()?.subject?.name
                ?: assignmentSubs.firstOrNull()?.assignment?.subject?.name
                ?: ""

            val earned = records.sumOf { it.score } + assignmentSubs.sumOf { it.score ?: 0.0 }
            val maxPossible = records.sumOf { it.maxScore } + assignmentSubs.sumOf { it.assignment?.maxScore ?: 0.0 }
            val pct = if (maxPossible > 0) ((earned * 100.0 / maxPossible) * 100.0).roundToInt() / 100.0 else 0.0
            val (numeric, letter, gpaPoint) = mapPercentageToScale(pct)

            SubjectGradeSummaryDto(
                subjectId = subjectId,
                subjectName = subjectName,
                semester = semester,
                earnedScore = earned,
                maxPossibleScore = maxPossible,
                percentage = pct,
                numericGrade = numeric,
                letterGrade = letter,
                gpaPoint = gpaPoint,
                records = records.map { it.toDto() }
            )
        }

        val overallGpa = if (summaries.isNotEmpty()) {
            ((summaries.map { it.gpaPoint }.average()) * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }

        return StudentGradebookDto(
            studentId = student.studentId,
            fullName = student.fullName,
            groupName = student.group?.name,
            overallGpa = overallGpa,
            subjects = summaries
        )
    }

    @Transactional
    fun getStudentSubjectGrades(studentUsername: String, subjectId: Long): List<GradeRecordDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        return gradeRepository.findByStudentStudentIdAndSubjectIdOrderByCreatedAtDesc(student.studentId, subjectId)
            .map { it.toDto() }
    }

    @Transactional
    fun getSubjectGradesForGroup(subjectId: Long, groupId: Long): List<GradeRecordDto> {
        return gradeRepository.findBySubjectIdAndStudentGroupIdOrderByCreatedAtDesc(subjectId, groupId)
            .map { it.toDto() }
    }

    private fun mapPercentageToScale(percentage: Double): Triple<Int, String, Double> = when {
        percentage >= 86.0 -> Triple(5, "A", 4.0)
        percentage >= 71.0 -> Triple(4, "B", 3.0)
        percentage >= 56.0 -> Triple(3, "C", 2.0)
        else -> Triple(2, "F", 0.0)
    }

    private fun GradeRecord.toDto(): GradeRecordDto = GradeRecordDto(
        id = id,
        studentId = student?.studentId ?: "",
        studentName = student?.fullName ?: "",
        subjectId = subject?.id ?: 0L,
        subjectName = subject?.name ?: "",
        teacherName = teacher?.fullName,
        gradeType = gradeType,
        score = score,
        maxScore = maxScore,
        semester = semester,
        comment = comment,
        createdAt = createdAt.format(formatter)
    )
}
