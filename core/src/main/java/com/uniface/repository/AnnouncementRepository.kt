package com.uniface.repository

import com.uniface.entity.Announcement
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AnnouncementRepository : JpaRepository<Announcement, Long> {
    fun findByGroupIdOrGroupIsNullOrderByIsPinnedDescCreatedAtDesc(groupId: Long): List<Announcement>
    fun findByGroupIsNullOrderByIsPinnedDescCreatedAtDesc(): List<Announcement>
    fun findBySubjectIdOrderByIsPinnedDescCreatedAtDesc(subjectId: Long): List<Announcement>
    fun findByAuthorIdOrderByCreatedAtDesc(authorId: Long): List<Announcement>
}
