package com.uniface.repository

import com.uniface.entity.QuizQuestion
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface QuizQuestionRepository : JpaRepository<QuizQuestion, Long> {
    fun findByQuizIdOrderByIdAsc(quizId: Long): List<QuizQuestion>
}
