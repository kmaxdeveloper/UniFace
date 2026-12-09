package com.uniface.unit

import com.uniface.data.GradeType
import com.uniface.data.SubmissionStatus
import com.uniface.dto.CreateGradeRequest
import com.uniface.entity.*
import com.uniface.repository.*
import com.uniface.service.GradebookService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.*

class GradebookServiceTest {

    private val gradeRepo = mockk<GradeRecordRepository>(relaxed = true)
    private val studentRepo = mockk<StudentRepository>()
    private val subjectRepo = mockk<SubjectRepository>()
    private val teacherRepo = mockk<TeacherRepository>()
    private val submissionRepo = mockk<AssignmentSubmissionRepository>()

    private val service = GradebookService(gradeRepo, studentRepo, subjectRepo, teacherRepo, submissionRepo)

    @Test
    fun `addGrade validates score range and saves grade`() {
        val student = Student(studentId = "S001", fullName = "Vali")
        val subject = Subject("Algorithms").apply { id = 1L }
        val teacher = Teacher(fullName = "Ali", user = User(username = "ali_v"))

        every { studentRepo.findById("S001") } returns Optional.of(student)
        every { subjectRepo.findById(1L) } returns Optional.of(subject)
        every { teacherRepo.findByUserUsername("ali_v") } returns teacher
        every { gradeRepo.save(any()) } answers { firstArg<GradeRecord>().apply { id = 10L } }

        assertThrows<IllegalArgumentException> {
            service.addGrade(CreateGradeRequest("S001", 1L, GradeType.MIDTERM, 35.0, maxScore = 30.0), "ali_v")
        }

        val dto = service.addGrade(CreateGradeRequest("S001", 1L, GradeType.MIDTERM, 27.0, maxScore = 30.0), "ali_v")
        assertEquals(10L, dto.id)
        assertEquals(27.0, dto.score)
        assertEquals(GradeType.MIDTERM, dto.gradeType)
    }

    @Test
    fun `getStudentGradebook aggregates grade records and graded assignments into GPA`() {
        val group = StudentGroup(name = "611-21").apply { id = 1L }
        val student = Student(studentId = "S001", fullName = "Vali", group = group, user = User(username = "s001"))
        val algo = Subject("Algorithms").apply { id = 1L }
        val db = Subject("Databases").apply { id = 2L }

        val grades = listOf(
            GradeRecord(id = 1L, student = student, subject = algo, gradeType = GradeType.MIDTERM, score = 26.0, maxScore = 30.0, semester = 1),
            GradeRecord(id = 2L, student = student, subject = algo, gradeType = GradeType.FINAL, score = 45.0, maxScore = 50.0, semester = 1),
            GradeRecord(id = 3L, student = student, subject = db, gradeType = GradeType.FINAL, score = 75.0, maxScore = 100.0, semester = 1)
        )
        val submissions = listOf(
            AssignmentSubmission(
                id = 100L,
                assignment = Assignment(id = 5L, title = "Lab 1", maxScore = 20.0, subject = algo),
                student = student,
                status = SubmissionStatus.GRADED,
                score = 18.0
            )
        )

        every { studentRepo.findByUserUsername("s001") } returns student
        every { gradeRepo.findByStudentStudentIdOrderBySemesterAscCreatedAtDesc("S001") } returns grades
        every { submissionRepo.findByStudentStudentIdOrderBySubmittedAtDesc("S001") } returns submissions

        val gradebook = service.getStudentGradebook("s001")

        assertEquals(2, gradebook.subjects.size)
        val algoSummary = gradebook.subjects.first { it.subjectId == 1L }
        assertEquals(89.0, algoSummary.earnedScore)
        assertEquals(100.0, algoSummary.maxPossibleScore)
        assertEquals(5, algoSummary.numericGrade)
        assertEquals("A", algoSummary.letterGrade)
        assertEquals(4.0, algoSummary.gpaPoint)

        val dbSummary = gradebook.subjects.first { it.subjectId == 2L }
        assertEquals(4, dbSummary.numericGrade)
        assertEquals("B", dbSummary.letterGrade)
        assertEquals(3.0, dbSummary.gpaPoint)

        assertEquals(3.5, gradebook.overallGpa)
    }
}
