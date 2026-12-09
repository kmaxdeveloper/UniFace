package com.uniface.repository

import com.uniface.entity.AssignmentSubmission
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AssignmentSubmissionRepository : JpaRepository<AssignmentSubmission, Long> {
    fun findByAssignmentIdOrderBySubmittedAtDesc(assignmentId: Long): List<AssignmentSubmission>
    fun findByStudentStudentIdOrderBySubmittedAtDesc(studentId: String): List<AssignmentSubmission>
    fun findByAssignmentIdAndStudentStudentId(assignmentId: Long, studentId: String): AssignmentSubmission?
}
