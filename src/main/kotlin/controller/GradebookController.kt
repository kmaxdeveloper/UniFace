package com.uniface.controller

import com.uniface.data.ApiResponse
import com.uniface.dto.*
import com.uniface.service.GradebookService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import java.security.Principal

@RestController
@RequestMapping("/api/v1")
class GradebookController(
    private val gradebookService: GradebookService
) {

    // --- TEACHER / ADMIN ENDPOINTS ---

    @PostMapping("/teacher/grades")
    fun addGrade(
        @RequestBody request: CreateGradeRequest,
        principal: Principal
    ): ResponseEntity<ApiResponse<GradeRecordDto>> {
        return try {
            val saved = gradebookService.addGrade(request, principal.name)
            ResponseEntity.ok(ApiResponse.success(saved, "Baho qo'yildi"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PutMapping("/teacher/grades/{gradeId}")
    fun updateGrade(
        @PathVariable gradeId: Long,
        @RequestBody request: UpdateGradeRequest,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<GradeRecordDto>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val updated = gradebookService.updateGrade(gradeId, request, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(updated, "Baho yangilandi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @DeleteMapping("/teacher/grades/{gradeId}")
    fun deleteGrade(
        @PathVariable gradeId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<String>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            gradebookService.deleteGrade(gradeId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success("OK", "Baho o'chirildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/teacher/grades/subject/{subjectId}/group/{groupId}")
    fun getGroupGrades(
        @PathVariable subjectId: Long,
        @PathVariable groupId: Long
    ): ResponseEntity<ApiResponse<List<GradeRecordDto>>> {
        val list = gradebookService.getSubjectGradesForGroup(subjectId, groupId)
        return ResponseEntity.ok(ApiResponse.success(list, "OK"))
    }

    // --- STUDENT ENDPOINTS ---

    @GetMapping("/student/grades")
    fun getStudentGradebook(principal: Principal): ResponseEntity<ApiResponse<StudentGradebookDto>> {
        return ResponseEntity.ok(ApiResponse.success(gradebookService.getStudentGradebook(principal.name), "OK"))
    }

    @GetMapping("/student/grades/subject/{subjectId}")
    fun getStudentSubjectGrades(
        @PathVariable subjectId: Long,
        principal: Principal
    ): ResponseEntity<ApiResponse<List<GradeRecordDto>>> {
        val list = gradebookService.getStudentSubjectGrades(principal.name, subjectId)
        return ResponseEntity.ok(ApiResponse.success(list, "OK"))
    }
}
