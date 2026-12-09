package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.data.MaterialType
import com.uniface.dto.CourseMaterialDto
import com.uniface.entity.CourseMaterial
import com.uniface.repository.CourseMaterialRepository
import com.uniface.repository.SubjectRepository
import com.uniface.repository.TeacherRepository
import com.uniface.repository.TopicRepository
import jakarta.persistence.EntityNotFoundException
import jakarta.transaction.Transactional
import org.springframework.core.io.Resource
import org.springframework.core.io.UrlResource
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.time.format.DateTimeFormatter

@Service
class CourseMaterialService(
    private val materialRepository: CourseMaterialRepository,
    private val subjectRepository: SubjectRepository,
    private val topicRepository: TopicRepository,
    private val teacherRepository: TeacherRepository
) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    @Transactional
    @Loggable(action = "UPLOAD_COURSE_MATERIAL", category = "LMS")
    fun uploadMaterial(
        subjectId: Long,
        topicId: Long?,
        title: String,
        description: String?,
        type: MaterialType?,
        externalUrl: String?,
        file: MultipartFile?,
        uploaderUsername: String
    ): CourseMaterialDto {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            throw IllegalArgumentException("Material sarlavhasi bo'sh bo'lmasligi kerak")
        }

        val hasFile = file != null && !file.isEmpty
        val cleanUrl = externalUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (!hasFile && cleanUrl == null) {
            throw IllegalArgumentException("Fayl yoki tashqi havola (externalUrl) yuborilishi shart")
        }

        val subject = subjectRepository.findById(subjectId)
            .orElseThrow { EntityNotFoundException("Fan topilmadi: ID=$subjectId") }

        val topic = topicId?.let { id ->
            val found = topicRepository.findById(id)
                .orElseThrow { EntityNotFoundException("Mavzu topilmadi: ID=$id") }
            if (found.subject?.id != subject.id) {
                throw IllegalArgumentException("Tanlangan mavzu ushbu fanga tegishli emas")
            }
            found
        }

        val teacher = teacherRepository.findByUserUsername(uploaderUsername)
        val storedFile = if (hasFile) saveMaterialFile(subjectId, file!!) else null
        val resolvedType = type ?: inferType(storedFile?.originalName, cleanUrl)

        val material = CourseMaterial(
            title = cleanTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            type = resolvedType,
            filePath = storedFile?.relativePath,
            fileName = storedFile?.originalName,
            fileSize = storedFile?.size,
            externalUrl = cleanUrl,
            subject = subject,
            topic = topic,
            uploadedBy = teacher
        )

        return materialRepository.save(material).toDto()
    }

    @Transactional
    fun getMaterialsBySubject(subjectId: Long, topicId: Long?): List<CourseMaterialDto> {
        val list = if (topicId != null) {
            materialRepository.findBySubjectIdAndTopicIdOrderByCreatedAtDesc(subjectId, topicId)
        } else {
            materialRepository.findBySubjectIdOrderByCreatedAtDesc(subjectId)
        }
        return list.map { it.toDto() }
    }

    @Transactional
    fun getMaterialsByTopic(topicId: Long): List<CourseMaterialDto> =
        materialRepository.findByTopicIdOrderByCreatedAtDesc(topicId).map { it.toDto() }

    fun getMaterialResource(materialId: Long): Pair<CourseMaterial, Resource> {
        val material = materialRepository.findById(materialId)
            .orElseThrow { EntityNotFoundException("Material topilmadi: ID=$materialId") }

        val pathStr = material.filePath
            ?: throw IllegalArgumentException("Ushbu materialda yuklab olinadigan fayl mavjud emas")

        val path = Paths.get(pathStr).normalize()
        val resource = UrlResource(path.toUri())
        if (!resource.exists() || !resource.isReadable) {
            throw EntityNotFoundException("Fayl serverda topilmadi: ${material.fileName}")
        }

        return material to resource
    }

    @Transactional
    @Loggable(action = "DELETE_COURSE_MATERIAL", category = "LMS")
    fun deleteMaterial(materialId: Long, requesterUsername: String, isAdmin: Boolean) {
        val material = materialRepository.findById(materialId)
            .orElseThrow { EntityNotFoundException("Material topilmadi: ID=$materialId") }

        val ownerUsername = material.uploadedBy?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz yuklagan materialni o'chira olasiz")
        }

        material.filePath?.let { pathStr ->
            runCatching { Files.deleteIfExists(Paths.get(pathStr)) }
        }

        materialRepository.delete(material)
    }

    private fun saveMaterialFile(subjectId: Long, file: MultipartFile): StoredFileInfo {
        val uploadDir = Paths.get("uploads", "materials", subjectId.toString())
        Files.createDirectories(uploadDir)

        val originalName = file.originalFilename?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() } ?: "material"
        val safeName = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val storedName = "${System.currentTimeMillis()}_$safeName"
        val targetPath = uploadDir.resolve(storedName)

        file.inputStream.use { input ->
            Files.copy(input, targetPath, StandardCopyOption.REPLACE_EXISTING)
        }

        return StoredFileInfo(
            relativePath = targetPath.toString().replace("\\", "/"),
            originalName = originalName,
            size = file.size
        )
    }

    private fun inferType(fileName: String?, externalUrl: String?): MaterialType {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase()
        if (ext != null) {
            return when (ext) {
                "pdf" -> MaterialType.PDF
                "ppt", "pptx", "key" -> MaterialType.SLIDE
                "mp4", "mkv", "webm", "mov", "avi" -> MaterialType.VIDEO
                "doc", "docx", "txt", "md" -> MaterialType.DOCUMENT
                else -> MaterialType.OTHER
            }
        }
        val url = externalUrl?.lowercase() ?: return MaterialType.OTHER
        return if (url.contains("youtube.com") || url.contains("youtu.be") || url.contains("vimeo.com")) {
            MaterialType.VIDEO
        } else {
            MaterialType.LINK
        }
    }

    private fun CourseMaterial.toDto(): CourseMaterialDto = CourseMaterialDto(
        id = id,
        title = title,
        description = description,
        type = type,
        fileName = fileName,
        fileSize = fileSize,
        downloadUrl = if (filePath != null) "/api/v1/materials/$id/download" else null,
        externalUrl = externalUrl,
        subjectId = subject?.id ?: 0L,
        subjectName = subject?.name ?: "",
        topicId = topic?.id,
        topicTitle = topic?.title,
        uploadedBy = uploadedBy?.fullName,
        createdAt = createdAt.format(formatter)
    )

    private data class StoredFileInfo(
        val relativePath: String,
        val originalName: String,
        val size: Long
    )
}
