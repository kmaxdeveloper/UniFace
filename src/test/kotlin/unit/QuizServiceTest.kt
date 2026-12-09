package com.uniface.unit

import com.uniface.dto.SubmitQuizRequest
import com.uniface.entity.*
import com.uniface.repository.*
import com.uniface.service.QuizService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime
import java.util.*

class QuizServiceTest {

    private val quizRepo = mockk<QuizRepository>(relaxed = true)
    private val questionRepo = mockk<QuizQuestionRepository>(relaxed = true)
    private val attemptRepo = mockk<QuizAttemptRepository>(relaxed = true)
    private val subjectRepo = mockk<SubjectRepository>()
    private val groupRepo = mockk<StudentGroupRepository>()
    private val topicRepo = mockk<TopicRepository>()
    private val teacherRepo = mockk<TeacherRepository>()
    private val studentRepo = mockk<StudentRepository>()

    private val service = QuizService(
        quizRepo, questionRepo, attemptRepo, subjectRepo, groupRepo, topicRepo, teacherRepo, studentRepo
    )

    @Test
    fun `setPublishStatus rejects publishing quiz with zero questions`() {
        val teacher = Teacher(fullName = "Ali", user = User(username = "ali_v"))
        val quiz = Quiz(id = 1L, title = "Midterm", teacher = teacher)

        every { quizRepo.findById(1L) } returns Optional.of(quiz)
        every { questionRepo.findByQuizIdOrderByIdAsc(1L) } returns emptyList()

        assertThrows<IllegalStateException> {
            service.setPublishStatus(1L, true, "ali_v", isAdmin = false)
        }
    }

    @Test
    fun `startQuiz creates attempt and hides correct answers from student`() {
        val group = StudentGroup(name = "611-21").apply { id = 1L }
        val quiz = Quiz(
            id = 2L,
            title = "Quiz 1",
            isPublished = true,
            maxAttempts = 1,
            subject = Subject("Algorithms").apply { id = 1L },
            group = group
        )
        val student = Student(studentId = "S001", fullName = "Vali", group = group, user = User(username = "s001"))
        val questions = listOf(
            QuizQuestion(id = 10L, quiz = quiz, questionText = "2+2?", optionA = "3", optionB = "4", optionC = "5", optionD = "6", correctOption = "B", points = 2.0)
        )

        every { quizRepo.findById(2L) } returns Optional.of(quiz)
        every { studentRepo.findByUserUsername("s001") } returns student
        every { questionRepo.findByQuizIdOrderByIdAsc(2L) } returns questions
        every { attemptRepo.findByQuizIdAndStudentStudentIdAndIsCompletedFalse(2L, "S001") } returns null
        every { attemptRepo.countByQuizIdAndStudentStudentId(2L, "S001") } returns 0L
        every { attemptRepo.save(any()) } answers { firstArg<QuizAttempt>().apply { id = 99L } }

        val res = service.startQuiz(2L, "s001")

        assertEquals(99L, res.attemptId)
        assertEquals(1, res.questions.size)
        assertEquals("2+2?", res.questions[0].questionText)
    }

    @Test
    fun `submitQuiz auto-grades answers and calculates score`() {
        val quiz = Quiz(id = 2L, title = "Quiz 1", durationMinutes = 30)
        val student = Student(studentId = "S001", fullName = "Vali", user = User(username = "s001"))
        val attempt = QuizAttempt(id = 99L, quiz = quiz, student = student, startedAt = LocalDateTime.now().minusMinutes(5))
        val questions = listOf(
            QuizQuestion(id = 10L, quiz = quiz, questionText = "Q1", optionA = "1", optionB = "2", optionC = "3", optionD = "4", correctOption = "B", points = 5.0),
            QuizQuestion(id = 11L, quiz = quiz, questionText = "Q2", optionA = "1", optionB = "2", optionC = "3", optionD = "4", correctOption = "C", points = 5.0)
        )

        every { attemptRepo.findById(99L) } returns Optional.of(attempt)
        every { questionRepo.findByQuizIdOrderByIdAsc(2L) } returns questions
        every { attemptRepo.save(any()) } answers { firstArg() }

        val result = service.submitQuiz(99L, SubmitQuizRequest(mapOf(10L to "b", 11L to "A")), "s001")

        assertTrue(result.isCompleted)
        assertEquals(5.0, result.score)
        assertEquals(10.0, result.maxScore)
        assertEquals(1, result.correctCount)
        assertEquals(2, result.totalQuestions)
    }
}
