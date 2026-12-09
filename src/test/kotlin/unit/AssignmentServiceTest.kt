package com.uniface.unit

import com.uniface.data.SubmissionStatus
import com.uniface.entity.*
import com.uniface.repository.*
import com.uniface.service.AssignmentService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.mock.web.MockMultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.time.LocalDateTime
import java.util.*

class AssignmentServiceTest {

    private val assignmentRepo = mockk<AssignmentRepository>(relaxed = true)
    private val submissionRepo = mockk<AssignmentSubmissionRepository>(relaxed = true)
    private val subjectRepo = mockk<SubjectRepository>()
    private val groupRepo = mockk<StudentGroupRepository>()
    private val topicRepo = mockk<TopicRepository>()
    private val teacherRepo = mockk<TeacherRepository>()
    private val studentRepo = mockk<StudentRepository>()

    private val service = AssignmentService(
        assignmentRepo, submissionRepo, subjectRepo, groupRepo, topicRepo, teacherRepo, studentRepo
    )

    @Test
    fun `submitAssignment before dueDate sets SUBMITTED status`() {
        val group = StudentGroup(name = "611-21").apply { id = 1L }
        val assignment = Assignment(
            id = 10L,
            title = "Lab 1",
            maxScore = 100.0,
            dueDate = LocalDateTime.now().plusDays(2),
            subject = Subject("Algorithms").apply { id = 1L },
            group = group
        )
        val student = Student(studentId = "S001", fullName = "Vali", group = group, user = User(username = "s001"))
        val file = MockMultipartFile("file", "solution.zip", "application/zip", "ZIP".toByteArray())

        every { assignmentRepo.findById(10L) } returns Optional.of(assignment)
        every { studentRepo.findByUserUsername("s001") } returns student
        every { submissionRepo.findByAssignmentIdAndStudentStudentId(10L, "S001") } returns null
        every { submissionRepo.save(any()) } answers {
            firstArg<AssignmentSubmission>().apply { id = 50L }
        }

        val dto = service.submitAssignment(10L, "s001", "Tayyor", file)

        assertEquals(50L, dto.id)
        assertEquals(SubmissionStatus.SUBMITTED, dto.status)
        assertEquals("solution.zip", dto.fileName)
        assertEquals("/api/v1/assignments/submissions/50/download", dto.downloadUrl)

        val savedSlot = io.mockk.slot<AssignmentSubmission>()
        io.mockk.verify { submissionRepo.save(capture(savedSlot)) }
        savedSlot.captured.filePath?.let { Files.deleteIfExists(Paths.get(it)) }
    }

    @Test
    fun `submitAssignment after dueDate sets LATE status`() {
        val assignment = Assignment(
            id = 11L,
            title = "Lab 2",
            dueDate = LocalDateTime.now().minusHours(1),
            subject = Subject("Algorithms").apply { id = 1L }
        )
        val student = Student(studentId = "S001", fullName = "Vali", user = User(username = "s001"))

        every { assignmentRepo.findById(11L) } returns Optional.of(assignment)
        every { studentRepo.findByUserUsername("s001") } returns student
        every { submissionRepo.findByAssignmentIdAndStudentStudentId(11L, "S001") } returns null
        every { submissionRepo.save(any()) } answers { firstArg<AssignmentSubmission>().apply { id = 51L } }

        val dto = service.submitAssignment(11L, "s001", "Kechikkan javob", null)

        assertEquals(SubmissionStatus.LATE, dto.status)
    }

    @Test
    fun `submitAssignment rejects resubmission when already GRADED`() {
        val assignment = Assignment(id = 12L, title = "Lab 3", dueDate = LocalDateTime.now().plusDays(1))
        val student = Student(studentId = "S001", fullName = "Vali")
        val graded = AssignmentSubmission(id = 60L, assignment = assignment, student = student, status = SubmissionStatus.GRADED)

        every { assignmentRepo.findById(12L) } returns Optional.of(assignment)
        every { studentRepo.findByUserUsername("s001") } returns student
        every { submissionRepo.findByAssignmentIdAndStudentStudentId(12L, "S001") } returns graded

        assertThrows<IllegalStateException> {
            service.submitAssignment(12L, "s001", "Yangi javob", null)
        }
    }

    @Test
    fun `gradeSubmission validates score range and updates status`() {
        val teacher = Teacher(fullName = "Ali", user = User(username = "ali_v"))
        val assignment = Assignment(id = 13L, title = "Lab 4", maxScore = 50.0, teacher = teacher)
        val submission = AssignmentSubmission(
            id = 70L,
            assignment = assignment,
            student = Student(studentId = "S001", fullName = "Vali"),
            status = SubmissionStatus.SUBMITTED
        )

        every { submissionRepo.findById(70L) } returns Optional.of(submission)
        every { submissionRepo.save(any()) } answers { firstArg() }

        assertThrows<IllegalArgumentException> {
            service.gradeSubmission(70L, 60.0, "Ko'p", "ali_v", isAdmin = false)
        }

        val graded = service.gradeSubmission(70L, 45.0, "Yaxshi!", "ali_v", isAdmin = false)
        assertEquals(SubmissionStatus.GRADED, graded.status)
        assertEquals(45.0, graded.score)
        assertEquals("Yaxshi!", graded.feedback)
    }
}
