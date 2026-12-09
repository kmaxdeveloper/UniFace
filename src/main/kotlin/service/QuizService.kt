package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.dto.*
import com.uniface.entity.Quiz
import com.uniface.entity.QuizAttempt
import com.uniface.entity.QuizQuestion
import com.uniface.repository.*
import jakarta.persistence.EntityNotFoundException
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class QuizService(
    private val quizRepository: QuizRepository,
    private val questionRepository: QuizQuestionRepository,
    private val attemptRepository: QuizAttemptRepository,
    private val subjectRepository: SubjectRepository,
    private val groupRepository: StudentGroupRepository,
    private val topicRepository: TopicRepository,
    private val teacherRepository: TeacherRepository,
    private val studentRepository: StudentRepository
) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    @Transactional
    @Loggable(action = "CREATE_QUIZ", category = "LMS")
    fun createQuiz(request: CreateQuizRequest, creatorUsername: String): QuizDto {
        val cleanTitle = request.title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("Test sarlavhasi bo'sh bo'lmasligi kerak")
        if (request.durationMinutes <= 0) throw IllegalArgumentException("Davomiyligi 0 dan katta bo'lishi kerak")
        if (request.maxAttempts <= 0) throw IllegalArgumentException("Urinishlar soni kamida 1 bo'lishi kerak")

        val subject = subjectRepository.findById(request.subjectId)
            .orElseThrow { EntityNotFoundException("Fan topilmadi: ID=${request.subjectId}") }

        val group = request.groupId?.let { id ->
            groupRepository.findById(id).orElseThrow { EntityNotFoundException("Guruh topilmadi: ID=$id") }
        }

        val topic = request.topicId?.let { id ->
            val found = topicRepository.findById(id).orElseThrow { EntityNotFoundException("Mavzu topilmadi: ID=$id") }
            if (found.subject?.id != subject.id) {
                throw IllegalArgumentException("Tanlangan mavzu ushbu fanga tegishli emas")
            }
            found
        }

        val teacher = teacherRepository.findByUserUsername(creatorUsername)

        val quiz = Quiz(
            title = cleanTitle,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            durationMinutes = request.durationMinutes,
            maxAttempts = request.maxAttempts,
            startsAt = request.startsAt,
            endsAt = request.endsAt,
            subject = subject,
            group = group,
            topic = topic,
            teacher = teacher
        )

        return quizRepository.save(quiz).toDto()
    }

    @Transactional
    fun addQuestion(
        quizId: Long,
        request: CreateQuestionRequest,
        requesterUsername: String,
        isAdmin: Boolean
    ): QuizQuestionTeacherDto {
        val quiz = findQuizWithOwnershipCheck(quizId, requesterUsername, isAdmin)

        val correct = request.correctOption.trim().uppercase()
        if (correct !in setOf("A", "B", "C", "D")) {
            throw IllegalArgumentException("To'g'ri javob faqat A, B, C yoki D bo'lishi kerak")
        }
        if (request.points <= 0) throw IllegalArgumentException("Savol bali 0 dan katta bo'lishi kerak")
        if (request.questionText.isBlank()) throw IllegalArgumentException("Savol matni bo'sh bo'lmasligi kerak")

        val question = QuizQuestion(
            quiz = quiz,
            questionText = request.questionText.trim(),
            optionA = request.optionA.trim(),
            optionB = request.optionB.trim(),
            optionC = request.optionC.trim(),
            optionD = request.optionD.trim(),
            correctOption = correct,
            points = request.points
        )

        return questionRepository.save(question).toTeacherDto()
    }

    @Transactional
    @Loggable(action = "PUBLISH_QUIZ", category = "LMS")
    fun setPublishStatus(
        quizId: Long,
        published: Boolean,
        requesterUsername: String,
        isAdmin: Boolean
    ): QuizDto {
        val quiz = findQuizWithOwnershipCheck(quizId, requesterUsername, isAdmin)

        if (published && questionRepository.findByQuizIdOrderByIdAsc(quizId).isEmpty()) {
            throw IllegalStateException("Kamida 1 ta savol qo'shilmaguncha testni nashr qilib bo'lmaydi")
        }

        quiz.isPublished = published
        return quizRepository.save(quiz).toDto()
    }

    @Transactional
    fun getTeacherQuizzes(teacherUsername: String): List<QuizDto> {
        val teacher = teacherRepository.findByUserUsername(teacherUsername)
            ?: throw EntityNotFoundException("Ustoz profili topilmadi")
        return quizRepository.findByTeacherIdOrderByCreatedAtDesc(teacher.id!!).map { it.toDto() }
    }

    @Transactional
    fun getQuizQuestionsForTeacher(
        quizId: Long,
        requesterUsername: String,
        isAdmin: Boolean
    ): List<QuizQuestionTeacherDto> {
        findQuizWithOwnershipCheck(quizId, requesterUsername, isAdmin)
        return questionRepository.findByQuizIdOrderByIdAsc(quizId).map { it.toTeacherDto() }
    }

    @Transactional
    fun getQuizAttemptsForTeacher(
        quizId: Long,
        requesterUsername: String,
        isAdmin: Boolean
    ): List<QuizAttemptDto> {
        findQuizWithOwnershipCheck(quizId, requesterUsername, isAdmin)
        return attemptRepository.findByQuizIdOrderBySubmittedAtDesc(quizId).map { it.toDto() }
    }

    @Transactional
    fun getAvailableQuizzesForStudent(studentUsername: String): List<QuizDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        val groupId = student.group?.id ?: return emptyList()
        return quizRepository.findByGroupIdAndIsPublishedTrueOrderByCreatedAtDesc(groupId).map { it.toDto() }
    }

    @Transactional
    @Loggable(action = "START_QUIZ", category = "LMS")
    fun startQuiz(quizId: Long, studentUsername: String): StartQuizResponse {
        val quiz = quizRepository.findById(quizId)
            .orElseThrow { EntityNotFoundException("Test topilmadi: ID=$quizId") }

        if (!quiz.isPublished) throw IllegalStateException("Bu test hali nashr qilinmagan")

        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")

        if (quiz.group != null && student.group?.id != quiz.group?.id) {
            throw IllegalAccessException("Bu test sizning guruhingiz uchun emas")
        }

        val now = LocalDateTime.now()
        quiz.startsAt?.let { if (now.isBefore(it)) throw IllegalStateException("Test hali boshlanmagan") }
        quiz.endsAt?.let { if (now.isAfter(it)) throw IllegalStateException("Test topshirish muddati tugagan") }

        val questions = questionRepository.findByQuizIdOrderByIdAsc(quizId)
        if (questions.isEmpty()) throw IllegalStateException("Testda savollar mavjud emas")

        val existingOpen = attemptRepository.findByQuizIdAndStudentStudentIdAndIsCompletedFalse(quizId, student.studentId)
        val attempt = if (existingOpen != null) {
            existingOpen
        } else {
            val attemptsCount = attemptRepository.countByQuizIdAndStudentStudentId(quizId, student.studentId)
            if (attemptsCount >= quiz.maxAttempts) {
                throw IllegalStateException("Siz ushbu test uchun barcha urinishlardan foydalanib bo'ldingiz")
            }
            attemptRepository.save(
                QuizAttempt(
                    quiz = quiz,
                    student = student,
                    startedAt = now,
                    maxScore = questions.sumOf { it.points },
                    totalQuestions = questions.size
                )
            )
        }

        return StartQuizResponse(
            attemptId = attempt.id,
            quiz = quiz.toDto(),
            questions = questions.map { it.toStudentDto() }
        )
    }

    @Transactional
    @Loggable(action = "SUBMIT_QUIZ", category = "LMS")
    fun submitQuiz(attemptId: Long, request: SubmitQuizRequest, studentUsername: String): QuizAttemptDto {
        val attempt = attemptRepository.findById(attemptId)
            .orElseThrow { EntityNotFoundException("Urinish topilmadi: ID=$attemptId") }

        if (attempt.student?.user?.username != studentUsername) {
            throw IllegalAccessException("Bu urinish sizga tegishli emas")
        }
        if (attempt.isCompleted) {
            throw IllegalStateException("Bu test urinishi allaqachon yakunlangan")
        }

        val quiz = attempt.quiz ?: throw IllegalStateException("Test ma'lumoti topilmadi")
        val now = LocalDateTime.now()
        val deadline = attempt.startedAt.plusMinutes(quiz.durationMinutes.toLong()).plusMinutes(1)
        if (now.isAfter(deadline)) {
            throw IllegalStateException("Test vaqti tugagan")
        }

        val questions = questionRepository.findByQuizIdOrderByIdAsc(quiz.id)
        var earnedScore = 0.0
        var correctCount = 0

        for (q in questions) {
            val chosen = request.answers[q.id]?.trim()?.uppercase()
            if (chosen != null && chosen == q.correctOption.uppercase()) {
                earnedScore += q.points
                correctCount++
            }
        }

        attempt.score = earnedScore
        attempt.maxScore = questions.sumOf { it.points }
        attempt.correctCount = correctCount
        attempt.totalQuestions = questions.size
        attempt.submittedAt = now
        attempt.isCompleted = true

        return attemptRepository.save(attempt).toDto()
    }

    @Transactional
    fun getMyAttempts(studentUsername: String): List<QuizAttemptDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        return attemptRepository.findByStudentStudentIdOrderByStartedAtDesc(student.studentId).map { it.toDto() }
    }

    @Transactional
    @Loggable(action = "DELETE_QUIZ", category = "LMS")
    fun deleteQuiz(quizId: Long, requesterUsername: String, isAdmin: Boolean) {
        val quiz = findQuizWithOwnershipCheck(quizId, requesterUsername, isAdmin)
        attemptRepository.deleteAll(attemptRepository.findByQuizIdOrderBySubmittedAtDesc(quizId))
        questionRepository.deleteAll(questionRepository.findByQuizIdOrderByIdAsc(quizId))
        quizRepository.delete(quiz)
    }

    private fun findQuizWithOwnershipCheck(quizId: Long, requesterUsername: String, isAdmin: Boolean): Quiz {
        val quiz = quizRepository.findById(quizId)
            .orElseThrow { EntityNotFoundException("Test topilmadi: ID=$quizId") }
        val ownerUsername = quiz.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz yaratgan testni boshqara olasiz")
        }
        return quiz
    }

    private fun Quiz.toDto(): QuizDto = QuizDto(
        id = id,
        title = title,
        description = description,
        durationMinutes = durationMinutes,
        maxAttempts = maxAttempts,
        isPublished = isPublished,
        startsAt = startsAt?.format(formatter),
        endsAt = endsAt?.format(formatter),
        subjectId = subject?.id ?: 0L,
        subjectName = subject?.name ?: "",
        groupId = group?.id,
        groupName = group?.name,
        topicId = topic?.id,
        topicTitle = topic?.title,
        teacherName = teacher?.fullName,
        createdAt = createdAt.format(formatter)
    )

    private fun QuizQuestion.toStudentDto(): QuizQuestionStudentDto = QuizQuestionStudentDto(
        id = id,
        questionText = questionText,
        optionA = optionA,
        optionB = optionB,
        optionC = optionC,
        optionD = optionD,
        points = points
    )

    private fun QuizQuestion.toTeacherDto(): QuizQuestionTeacherDto = QuizQuestionTeacherDto(
        id = id,
        questionText = questionText,
        optionA = optionA,
        optionB = optionB,
        optionC = optionC,
        optionD = optionD,
        correctOption = correctOption,
        points = points
    )

    private fun QuizAttempt.toDto(): QuizAttemptDto = QuizAttemptDto(
        id = id,
        quizId = quiz?.id ?: 0L,
        quizTitle = quiz?.title ?: "",
        studentId = student?.studentId ?: "",
        studentName = student?.fullName ?: "",
        startedAt = startedAt.format(formatter),
        submittedAt = submittedAt?.format(formatter),
        score = score,
        maxScore = maxScore,
        correctCount = correctCount,
        totalQuestions = totalQuestions,
        isCompleted = isCompleted
    )
}
