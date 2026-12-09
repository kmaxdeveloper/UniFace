package com.uniface.repository

import com.uniface.entity.GradeRecord
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface GradeRecordRepository : JpaRepository<GradeRecord, Long> {
    fun findByStudentStudentIdAndSubjectIdOrderByCreatedAtDesc(studentId: String, subjectId: Long): List<GradeRecord>
    fun findByStudentStudentIdOrderBySemesterAscCreatedAtDesc(studentId: String): List<GradeRecord>
    fun findBySubjectIdAndStudentGroupIdOrderByCreatedAtDesc(subjectId: Long, groupId: Long): List<GradeRecord>
}
