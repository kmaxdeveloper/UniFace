package com.uniface.repository

import com.uniface.entity.Notification
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface NotificationRepository : JpaRepository<Notification, Long> {
    fun findByUserUsernameOrderByCreatedAtDesc(username: String): List<Notification>
    fun countByUserUsernameAndIsReadFalse(username: String): Long
    fun findByUserUsernameAndIsReadFalse(username: String): List<Notification>
}
