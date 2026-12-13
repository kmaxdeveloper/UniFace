package com.uniface.academic.service

import com.uniface.config.Loggable
import com.uniface.entity.academic.*
import com.uniface.repository.StudentRepository
import com.uniface.repository.SubjectRepository
import com.uniface.repository.TeacherRepository
import com.uniface.repository.academic.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class AcademicManagementService(
    private val academicYearRepository: AcademicYearRepository,
    private val semesterRepository: AcademicSemesterRepository,
    private val teachingAssignmentRepository: TeachingAssignmentRepository,
    private val gradeEntryRepository: AcademicGradeEntryRepository,
    private val teacherRepository: TeacherRepository,
    private val subjectRepository: SubjectRepository,
    private val studentRepository: StudentRepository
) {

    @Transactional
    @Loggable(action = "CREATE_ACADEMIC_YEAR", category = "ACADEMIC_STRUCTURE")
    fun createAcademicYear(
        tenantId: String,
        code: String,
        startDate: LocalDate,
        endDate: LocalDate
    ): AcademicYear {
        return academicYearRepository.save(
            AcademicYear(tenantId = tenantId, code = code, startDate = startDate, endDate = endDate, active = true)
        )
    }

    @Transactional
    @Loggable(action = "CREATE_ACADEMIC_SEMESTER", category = "ACADEMIC_STRUCTURE")
    fun createSemester(
        tenantId: String,
        academicYearId: Long,
        semesterNumber: Int,
        name: String,
        startDate: LocalDate,
        endDate: LocalDate
    ): AcademicSemester {
        val year = academicYearRepository.findById(academicYearId)
            .orElseThrow { NoSuchElementException("O'quv yili topilmadi: $academicYearId") }
        return semesterRepository.save(
            AcademicSemester(
                tenantId = tenantId,
                academicYear = year,
                semesterNumber = semesterNumber,
                name = name,
                startDate = startDate,
                endDate = endDate,
                active = true
            )
        )
    }

    @Transactional
    @Loggable(action = "CREATE_TEACHING_ASSIGNMENT", category = "ACADEMIC_WORKLOAD")
    fun createTeachingAssignment(
        tenantId: String,
        semesterId: Long,
        teacherId: Long,
        subjectId: Long,
        facultyId: Long?,
        departmentId: Long?,
        patokName: String?,
        lectureHours: Int,
        practiceHours: Int,
        labHours: Int
    ): TeachingAssignment {
        val semester = semesterRepository.findById(semesterId)
            .orElseThrow { NoSuchElementException("Semestr topilmadi: $semesterId") }
        val teacher = teacherRepository.findById(teacherId)
            .orElseThrow { NoSuchElementException("O'qituvchi topilmadi: $teacherId") }
        val subject = subjectRepository.findById(subjectId)
            .orElseThrow { NoSuchElementException("Fan topilmadi: $subjectId") }

        return teachingAssignmentRepository.save(
            TeachingAssignment(
                tenantId = tenantId,
                facultyId = facultyId,
                departmentId = departmentId,
                semester = semester,
                teacher = teacher,
                subject = subject,
                patokName = patokName,
                lectureHours = lectureHours,
                practiceHours = practiceHours,
                labHours = labHours,
                approved = false
            )
        )
    }

    @Transactional
    @Loggable(action = "RECORD_STUDENT_GRADE", category = "ACADEMIC_GRADING")
    fun recordGrade(
        tenantId: String,
        semesterId: Long,
        subjectId: Long,
        studentId: String,
        credits: Int,
        currentScore: Double,
        midtermScore: Double,
        finalScore: Double
    ): AcademicGradeEntry {
        val semester = semesterRepository.findById(semesterId)
            .orElseThrow { NoSuchElementException("Semestr topilmadi: $semesterId") }
        val subject = subjectRepository.findById(subjectId)
            .orElseThrow { NoSuchElementException("Fan topilmadi: $subjectId") }
        val student = studentRepository.findById(studentId)
            .orElseThrow { NoSuchElementException("Talaba topilmadi: $studentId") }

        val entry = AcademicGradeEntry(
            tenantId = tenantId,
            semester = semester,
            subject = subject,
            student = student,
            credits = credits,
            currentScore = currentScore,
            midtermScore = midtermScore,
            finalScore = finalScore
        )
        entry.recalculate()
        return gradeEntryRepository.save(entry)
    }

    @Transactional(readOnly = true)
    fun calculateStudentGpa(tenantId: String, studentId: String, semesterId: Long?): GpaSummary {
        val entries = if (semesterId != null) {
            gradeEntryRepository.findAllByTenantIdAndStudentStudentIdAndSemesterId(tenantId, studentId, semesterId)
        } else {
            gradeEntryRepository.findAllByTenantIdAndStudentStudentId(tenantId, studentId)
        }
        if (entries.isEmpty()) {
            return GpaSummary(studentId = studentId, totalCredits = 0, gpa = 0.0, averageScore = 0.0)
        }
        val totalCredits = entries.sumOf { it.credits }.coerceAtLeast(1)
        val weightedPoints = entries.sumOf { it.gradePoint * it.credits }
        val gpa = Math.round((weightedPoints / totalCredits) * 100.0) / 100.0
        val avgScore = Math.round((entries.sumOf { it.totalScore } / entries.size) * 100.0) / 100.0
        return GpaSummary(
            studentId = studentId,
            totalCredits = entries.sumOf { it.credits },
            gpa = gpa,
            averageScore = avgScore
        )
    }
}

data class GpaSummary(
    val studentId: String,
    val totalCredits: Int,
    val gpa: Double,
    val averageScore: Double
)
