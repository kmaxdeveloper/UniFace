package com.uniface.controller

import com.uniface.data.ApiResponse
import com.uniface.dto.AssignmentDto
import com.uniface.dto.AssignmentSubmissionDto
import com.uniface.service.AssignmentService
import org.springframework.core.io.Resource
import org.springframework.format.annotation.DateTimeFormat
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
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/v1")
class AssignmentController(
    private val assignmentService: AssignmentService
) {

    // --- TEACHER / ADMIN ENDPOINTS ---

    @PostMapping("/teacher/assignments", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun createAssignment(
        @RequestParam subjectId: Long,
        @RequestParam(required = false) groupId: Long?,
        @RequestParam(required = false) topicId: Long?,
        @RequestParam title: String,
        @RequestParam(required = false) description: String?,
        @RequestParam(defaultValue = "100.0") maxScore: Double,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) dueDate: LocalDateTime,
        @RequestParam(required = false) attachment: MultipartFile?,
        principal: Principal
    ): ResponseEntity<ApiResponse<AssignmentDto>> {
        return try {
            val created = assignmentService.createAssignment(
                subjectId = subjectId,
                groupId = groupId,
                topicId = topicId,
                title = title,
                description = description,
                maxScore = maxScore,
                dueDate = dueDate,
                attachment = attachment,
                creatorUsername = principal.name
            )
            ResponseEntity.ok(ApiResponse.success(created, "Topshiriq yaratildi"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/teacher/assignments")
    fun getTeacherAssignments(principal: Principal): ResponseEntity<ApiResponse<List<AssignmentDto>>> {
        return ResponseEntity.ok(ApiResponse.success(assignmentService.getAssignmentsForTeacher(principal.name), "OK"))
    }

    @GetMapping("/teacher/assignments/{assignmentId}/submissions")
    fun getAssignmentSubmissions(
        @PathVariable assignmentId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<List<AssignmentSubmissionDto>>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val list = assignmentService.getSubmissionsForAssignment(assignmentId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(list, "OK"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PostMapping("/teacher/assignments/submissions/{submissionId}/grade")
    fun gradeSubmission(
        @PathVariable submissionId: Long,
        @RequestParam score: Double,
        @RequestParam(required = false) feedback: String?,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<AssignmentSubmissionDto>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val graded = assignmentService.gradeSubmission(submissionId, score, feedback, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(graded, "Topshiriq baholandi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @DeleteMapping("/teacher/assignments/{assignmentId}")
    fun deleteAssignment(
        @PathVariable assignmentId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<String>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            assignmentService.deleteAssignment(assignmentId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success("OK", "Topshiriq o'chirildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    // --- STUDENT ENDPOINTS ---

    @GetMapping("/student/assignments")
    fun getStudentAssignments(principal: Principal): ResponseEntity<ApiResponse<List<AssignmentDto>>> {
        return ResponseEntity.ok(ApiResponse.success(assignmentService.getAssignmentsForStudent(principal.name), "OK"))
    }

    @PostMapping("/student/assignments/{assignmentId}/submit", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun submitAssignment(
        @PathVariable assignmentId: Long,
        @RequestParam(required = false) answerText: String?,
        @RequestParam(required = false) file: MultipartFile?,
        principal: Principal
    ): ResponseEntity<ApiResponse<AssignmentSubmissionDto>> {
        return try {
            val submitted = assignmentService.submitAssignment(assignmentId, principal.name, answerText, file)
            ResponseEntity.ok(ApiResponse.success(submitted, "Topshiriq muvaffaqiyatli yuborildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/student/assignments/submissions")
    fun getMySubmissions(principal: Principal): ResponseEntity<ApiResponse<List<AssignmentSubmissionDto>>> {
        return ResponseEntity.ok(ApiResponse.success(assignmentService.getMySubmissions(principal.name), "OK"))
    }

    // --- SHARED AUTHENTICATED ENDPOINTS ---

    @GetMapping("/assignments/subject/{subjectId}")
    fun getBySubject(@PathVariable subjectId: Long): ResponseEntity<ApiResponse<List<AssignmentDto>>> {
        return ResponseEntity.ok(ApiResponse.success(assignmentService.getAssignmentsBySubject(subjectId), "OK"))
    }

    @GetMapping("/assignments/{assignmentId}/attachment")
    fun downloadAttachment(@PathVariable assignmentId: Long): ResponseEntity<Resource> {
        val (fileName, resource) = assignmentService.getAssignmentAttachmentResource(assignmentId)
        return fileResponse(fileName, resource)
    }

    @GetMapping("/assignments/submissions/{submissionId}/download")
    fun downloadSubmission(@PathVariable submissionId: Long): ResponseEntity<Resource> {
        val (fileName, resource) = assignmentService.getSubmissionFileResource(submissionId)
        return fileResponse(fileName, resource)
    }

    private fun fileResponse(fileName: String, resource: Resource): ResponseEntity<Resource> {
        val contentType = runCatching { Files.probeContentType(Paths.get(fileName)) }.getOrNull()
            ?: MediaType.APPLICATION_OCTET_STREAM_VALUE
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(contentType))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$fileName\"")
            .body(resource)
    }
}
