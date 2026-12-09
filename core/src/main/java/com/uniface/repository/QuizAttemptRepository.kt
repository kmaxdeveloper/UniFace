package com.uniface.repository

import com.uniface.entity.QuizAttempt
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface QuizAttemptRepository : JpaRepository<QuizAttempt, Long> {
    fun findByQuizIdOrderBySubmittedAtDesc(quizId: Long): List<QuizAttempt>
    fun findByStudentStudentIdOrderByStartedAtDesc(studentId: String): List<QuizAttempt>
    fun countByQuizIdAndStudentStudentId(quizId: Long, studentId: String): Long
    fun findByQuizIdAndStudentStudentIdAndIsCompletedFalse(quizId: Long, studentId: String): QuizAttempt?
}
