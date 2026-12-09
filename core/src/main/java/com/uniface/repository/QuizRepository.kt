package com.uniface.repository

import com.uniface.entity.Quiz
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface QuizRepository : JpaRepository<Quiz, Long> {
    fun findBySubjectIdAndIsPublishedTrueOrderByCreatedAtDesc(subjectId: Long): List<Quiz>
    fun findByGroupIdAndIsPublishedTrueOrderByCreatedAtDesc(groupId: Long): List<Quiz>
    fun findByTeacherIdOrderByCreatedAtDesc(teacherId: Long): List<Quiz>
}
