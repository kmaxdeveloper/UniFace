package com.uniface.controller

import com.uniface.data.ApiResponse
import com.uniface.dto.AnnouncementDto
import com.uniface.dto.CreateAnnouncementRequest
import com.uniface.dto.NotificationDto
import com.uniface.service.AnnouncementService
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import java.security.Principal

@RestController
@RequestMapping("/api/v1")
class AnnouncementController(
    private val announcementService: AnnouncementService
) {

    // --- TEACHER / ADMIN ENDPOINTS ---

    @PostMapping("/teacher/announcements")
    fun createAnnouncement(
        @RequestBody request: CreateAnnouncementRequest,
        principal: Principal
    ): ResponseEntity<ApiResponse<AnnouncementDto>> {
        return try {
            val saved = announcementService.createAnnouncement(request, principal.name)
            ResponseEntity.ok(ApiResponse.success(saved, "E'lon joylandi"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @GetMapping("/teacher/announcements")
    fun getTeacherAnnouncements(principal: Principal): ResponseEntity<ApiResponse<List<AnnouncementDto>>> {
        return ResponseEntity.ok(ApiResponse.success(announcementService.getMyCreatedAnnouncements(principal.name), "OK"))
    }

    @DeleteMapping("/teacher/announcements/{announcementId}")
    fun deleteAnnouncement(
        @PathVariable announcementId: Long,
        authentication: Authentication
    ): ResponseEntity<ApiResponse<String>> {
        return try {
            val isAdmin = authentication.authorities.any { it.authority == "ROLE_ADMIN" }
            announcementService.deleteAnnouncement(announcementId, authentication.name, isAdmin)
            ResponseEntity.ok(ApiResponse.success("OK", "E'lon o'chirildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    // --- STUDENT & SHARED ENDPOINTS ---

    @GetMapping("/student/announcements")
    fun getStudentAnnouncements(principal: Principal): ResponseEntity<ApiResponse<List<AnnouncementDto>>> {
        return ResponseEntity.ok(ApiResponse.success(announcementService.getAnnouncementsForStudent(principal.name), "OK"))
    }

    @GetMapping("/announcements/subject/{subjectId}")
    fun getSubjectAnnouncements(@PathVariable subjectId: Long): ResponseEntity<ApiResponse<List<AnnouncementDto>>> {
        return ResponseEntity.ok(ApiResponse.success(announcementService.getAnnouncementsBySubject(subjectId), "OK"))
    }

    @GetMapping("/notifications")
    fun getNotifications(principal: Principal): ResponseEntity<ApiResponse<List<NotificationDto>>> {
        return ResponseEntity.ok(ApiResponse.success(announcementService.getMyNotifications(principal.name), "OK"))
    }

    @GetMapping("/notifications/unread-count")
    fun getUnreadCount(principal: Principal): ResponseEntity<ApiResponse<Map<String, Long>>> {
        val count = announcementService.getUnreadCount(principal.name)
        return ResponseEntity.ok(ApiResponse.success(mapOf("unreadCount" to count), "OK"))
    }

    @PatchMapping("/notifications/{notificationId}/read")
    fun markAsRead(
        @PathVariable notificationId: Long,
        principal: Principal
    ): ResponseEntity<ApiResponse<NotificationDto>> {
        return try {
            ResponseEntity.ok(ApiResponse.success(announcementService.markAsRead(notificationId, principal.name), "O'qildi"))
        } catch (e: IllegalAccessException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.message ?: "Ruxsat yo'q"))
        } catch (e: Exception) {
            ResponseEntity.badRequest().body(ApiResponse.error(e.message ?: "Xatolik yuz berdi"))
        }
    }

    @PatchMapping("/notifications/read-all")
    fun markAllAsRead(principal: Principal): ResponseEntity<ApiResponse<Map<String, Int>>> {
        val updated = announcementService.markAllAsRead(principal.name)
        return ResponseEntity.ok(ApiResponse.success(mapOf("markedRead" to updated), "Barchasi o'qildi"))
    }
}
