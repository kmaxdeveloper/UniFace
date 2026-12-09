package com.uniface.controller

import com.uniface.data.ApiResponse
import com.uniface.data.MaterialType
import com.uniface.dto.CourseMaterialDto
import com.uniface.service.CourseMaterialService
import org.springframework.core.io.Resource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.security.Principal

@RestController
@RequestMapping("/api/v1")
class CourseMaterialController(
    private val materialService: CourseMaterialService
) {

    @PostMapping("/teacher/materials", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadMaterial(
        @RequestParam subjectId: Long,
        @RequestParam(required = false) topicId: Long?,
        @RequestParam title: String,
        @RequestParam(required = false) description: String?,
        @RequestParam(required = false) type: MaterialType?,
        @RequestParam(required = false) externalUrl: String?,
        @RequestParam(required = false) file: MultipartFile?,
        principal: Principal
    ): ResponseEntity<ApiResponse<CourseMaterialDto>> {
        return try {
            val saved = materialService.uploadMaterial(
                subjectId = subjectId,
                topicId = topicId,
                title = title,
                description = description,
                type = type,
                externalUrl = externalUrl,
                file = file,
                uploaderUsername = principal.name
            )
            ResponseEntity.ok(ApiResponse.success(saved, "Material muvaffaqiyatli yuklandi"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @DeleteMapping("/teacher/materials/{materialId}")
    fun deleteMaterial(
        @PathVariable materialId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<String>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            materialService.deleteMaterial(materialId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success("OK", "Material o'chirildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/materials/subject/{subjectId}")
    fun getBySubject(
        @PathVariable subjectId: Long,
        @RequestParam(required = false) topicId: Long?
    ): ResponseEntity<ApiResponse<List<CourseMaterialDto>>> {
        val materials = materialService.getMaterialsBySubject(subjectId, topicId)
        return ResponseEntity.ok(ApiResponse.success(materials, "OK"))
    }

    @GetMapping("/materials/topic/{topicId}")
    fun getByTopic(@PathVariable topicId: Long): ResponseEntity<ApiResponse<List<CourseMaterialDto>>> {
        val materials = materialService.getMaterialsByTopic(topicId)
        return ResponseEntity.ok(ApiResponse.success(materials, "OK"))
    }

    @GetMapping("/materials/{materialId}/download")
    fun downloadMaterial(@PathVariable materialId: Long): ResponseEntity<Resource> {
        val (material, resource) = materialService.getMaterialResource(materialId)
        val fileName = material.fileName ?: "material"
        val contentType = material.filePath
            ?.let { runCatching { Files.probeContentType(Paths.get(it)) }.getOrNull() }
            ?: MediaType.APPLICATION_OCTET_STREAM_VALUE

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(contentType))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$fileName\"")
            .body(resource)
    }
}
