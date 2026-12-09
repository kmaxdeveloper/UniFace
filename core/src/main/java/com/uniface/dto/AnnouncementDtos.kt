package com.uniface.dto

import com.uniface.data.NotificationType

data class CreateAnnouncementRequest(
    val title: String,
    val content: String,
    val subjectId: Long? = null,
    val groupId: Long? = null,
    val isPinned: Boolean = false
)

data class AnnouncementDto(
    val id: Long,
    val title: String,
    val content: String,
    val subjectId: Long?,
    val subjectName: String?,
    val groupId: Long?,
    val groupName: String?,
    val authorName: String,
    val isPinned: Boolean,
    val createdAt: String
)

data class NotificationDto(
    val id: Long,
    val title: String,
    val message: String,
    val type: NotificationType,
    val referenceId: Long?,
    val isRead: Boolean,
    val createdAt: String
)
