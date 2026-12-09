package com.uniface.repository

import com.uniface.entity.Assignment
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AssignmentRepository : JpaRepository<Assignment, Long> {
    fun findBySubjectIdOrderByDueDateAsc(subjectId: Long): List<Assignment>
    fun findByGroupIdOrderByDueDateAsc(groupId: Long): List<Assignment>
    fun findByTeacherIdOrderByCreatedAtDesc(teacherId: Long): List<Assignment>
}
