package com.uniface.academic.controller

import com.uniface.academic.service.RoleAssignmentService
import com.uniface.data.Role
import com.uniface.entity.UserRoleAssignment
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/academic/admin/roles")
class AcademicRoleAdminController(
    private val roleAssignmentService: RoleAssignmentService
) {

    @PostMapping("/assign")
    @PreAuthorize("hasAnyAuthority('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_RECTOR', 'ROLE_VICE_RECTOR')")
    fun assignRole(
        @RequestBody request: AssignRoleRequest,
        authentication: Authentication
    ): ResponseEntity<UserRoleAssignmentResponse> {
        val saved = roleAssignmentService.assignRole(
            userId = request.userId,
            role = request.role,
            tenantId = request.tenantId,
            facultyId = request.facultyId,
            departmentId = request.departmentId,
            positionTitle = request.positionTitle,
            assignedBy = authentication.name
        )
        return ResponseEntity.ok(saved.toResponse())
    }

    @DeleteMapping("/{assignmentId}")
    @PreAuthorize("hasAnyAuthority('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_RECTOR', 'ROLE_VICE_RECTOR')")
    fun revokeRole(@PathVariable assignmentId: Long): ResponseEntity<Map<String, Any>> {
        roleAssignmentService.revokeRole(assignmentId)
        return ResponseEntity.ok(mapOf("revoked" to true, "assignmentId" to assignmentId))
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasAnyAuthority('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_RECTOR', 'ROLE_VICE_RECTOR', 'ROLE_ACADEMIC_AFFAIRS')")
    fun getUserRoles(@PathVariable userId: Long): ResponseEntity<List<UserRoleAssignmentResponse>> {
        return ResponseEntity.ok(roleAssignmentService.getUserRoles(userId).map { it.toResponse() })
    }

    @GetMapping("/tenant/{tenantId}")
    @PreAuthorize("hasAnyAuthority('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_RECTOR', 'ROLE_VICE_RECTOR', 'ROLE_ACADEMIC_AFFAIRS')")
    fun getTenantRoles(@PathVariable tenantId: String): ResponseEntity<List<UserRoleAssignmentResponse>> {
        return ResponseEntity.ok(roleAssignmentService.getTenantRoles(tenantId).map { it.toResponse() })
    }

    private fun UserRoleAssignment.toResponse() = UserRoleAssignmentResponse(
        id = id ?: 0L,
        userId = user.id ?: 0L,
        username = user.username,
        role = role,
        tenantId = tenantId,
        facultyId = facultyId,
        departmentId = departmentId,
        positionTitle = positionTitle,
        active = active,
        assignedBy = assignedBy,
        assignedAt = assignedAt.toString()
    )
}

data class AssignRoleRequest(
    val userId: Long,
    val role: Role,
    val tenantId: String = "default",
    val facultyId: Long? = null,
    val departmentId: Long? = null,
    val positionTitle: String? = null
)

data class UserRoleAssignmentResponse(
    val id: Long,
    val userId: Long,
    val username: String,
    val role: Role,
    val tenantId: String,
    val facultyId: Long?,
    val departmentId: Long?,
    val positionTitle: String?,
    val active: Boolean,
    val assignedBy: String?,
    val assignedAt: String
)
