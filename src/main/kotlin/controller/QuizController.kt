package com.uniface.controller

import com.uniface.data.ApiResponse
import com.uniface.dto.*
import com.uniface.service.QuizService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import java.security.Principal

@RestController
@RequestMapping("/api/v1")
class QuizController(
    private val quizService: QuizService
) {

    // --- TEACHER / ADMIN ENDPOINTS ---

    @PostMapping("/teacher/quizzes")
    fun createQuiz(
        @RequestBody request: CreateQuizRequest,
        principal: Principal
    ): ResponseEntity<ApiResponse<QuizDto>> {
        return try {
            ResponseEntity.ok(ApiResponse.success(quizService.createQuiz(request, principal.name), "Test yaratildi"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PostMapping("/teacher/quizzes/{quizId}/questions")
    fun addQuestion(
        @PathVariable quizId: Long,
        @RequestBody request: CreateQuestionRequest,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<QuizQuestionTeacherDto>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val q = quizService.addQuestion(quizId, request, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(q, "Savol qo'shildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PatchMapping("/teacher/quizzes/{quizId}/publish")
    fun publishQuiz(
        @PathVariable quizId: Long,
        @RequestParam(defaultValue = "true") published: Boolean,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<QuizDto>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val updated = quizService.setPublishStatus(quizId, published, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(updated, "Test holati yangilandi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/teacher/quizzes")
    fun getTeacherQuizzes(principal: Principal): ResponseEntity<ApiResponse<List<QuizDto>>> {
        return ResponseEntity.ok(ApiResponse.success(quizService.getTeacherQuizzes(principal.name), "OK"))
    }

    @GetMapping("/teacher/quizzes/{quizId}/questions")
    fun getQuizQuestions(
        @PathVariable quizId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<List<QuizQuestionTeacherDto>>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val list = quizService.getQuizQuestionsForTeacher(quizId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(list, "OK"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/teacher/quizzes/{quizId}/attempts")
    fun getQuizAttempts(
        @PathVariable quizId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<List<QuizAttemptDto>>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            val list = quizService.getQuizAttemptsForTeacher(quizId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success(list, "OK"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @DeleteMapping("/teacher/quizzes/{quizId}")
    fun deleteQuiz(
        @PathVariable quizId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<String>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            quizService.deleteQuiz(quizId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success("OK", "Test o'chirildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    // --- STUDENT ENDPOINTS ---

    @GetMapping("/student/quizzes")
    fun getStudentQuizzes(principal: Principal): ResponseEntity<ApiResponse<List<QuizDto>>> {
        return ResponseEntity.ok(ApiResponse.success(quizService.getAvailableQuizzesForStudent(principal.name), "OK"))
    }

    @PostMapping("/student/quizzes/{quizId}/start")
    fun startQuiz(
        @PathVariable quizId: Long,
        principal: Principal
    ): ResponseEntity<ApiResponse<StartQuizResponse>> {
        return try {
            ResponseEntity.ok(ApiResponse.success(quizService.startQuiz(quizId, principal.name), "Test boshlandi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PostMapping("/student/quizzes/attempts/{attemptId}/submit")
    fun submitQuiz(
        @PathVariable attemptId: Long,
        @RequestBody request: SubmitQuizRequest,
        principal: Principal
    ): ResponseEntity<ApiResponse<QuizAttemptDto>> {
        return try {
            ResponseEntity.ok(ApiResponse.success(quizService.submitQuiz(attemptId, request, principal.name), "Test yakunlandi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/student/quizzes/attempts")
    fun getMyAttempts(principal: Principal): ResponseEntity<ApiResponse<List<QuizAttemptDto>>> {
        return ResponseEntity.ok(ApiResponse.success(quizService.getMyAttempts(principal.name), "OK"))
    }
}
