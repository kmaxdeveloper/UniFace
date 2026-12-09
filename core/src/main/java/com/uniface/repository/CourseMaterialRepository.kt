package com.uniface.repository

import com.uniface.entity.CourseMaterial
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface CourseMaterialRepository : JpaRepository<CourseMaterial, Long> {
    fun findBySubjectIdOrderByCreatedAtDesc(subjectId: Long): List<CourseMaterial>
    fun findByTopicIdOrderByCreatedAtDesc(topicId: Long): List<CourseMaterial>
    fun findBySubjectIdAndTopicIdOrderByCreatedAtDesc(subjectId: Long, topicId: Long): List<CourseMaterial>
}
