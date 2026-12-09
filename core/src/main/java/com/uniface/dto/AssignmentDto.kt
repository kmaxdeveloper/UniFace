package com.uniface.dto

data class AssignmentDto(
    val id: Long,
    val title: String,
    val description: String?,
    val maxScore: Double,
    val dueDate: String,
    val subjectId: Long,
    val subjectName: String,
    val groupId: Long?,
    val groupName: String?,
    val topicId: Long?,
    val topicTitle: String?,
    val teacherName: String?,
    val attachmentName: String?,
    val attachmentUrl: String?,
    val createdAt: String
)
