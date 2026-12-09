package com.uniface.dto

import com.uniface.data.MaterialType

data class CourseMaterialDto(
    val id: Long,
    val title: String,
    val description: String?,
    val type: MaterialType,
    val fileName: String?,
    val fileSize: Long?,
    val downloadUrl: String?,
    val externalUrl: String?,
    val subjectId: Long,
    val subjectName: String,
    val topicId: Long?,
    val topicTitle: String?,
    val uploadedBy: String?,
    val createdAt: String
)
