package com.uniface.controller.admin

import com.uniface.data.Role
import com.uniface.service.CreateStaffAccountRequest
import com.uniface.service.StaffAccountService
import com.uniface.service.StaffAccountView
import com.uniface.service.UpdateStaffAccountRequest
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*

@RestController
class SuperAdminController(
    private val staffAccountService: StaffAccountService
) {

    // --- SUPER ADMIN ENDPOINTLARI (Super Admin & Admin yaratish/boshqarish) ---

    @PostMapping("/api/v1/super-admin/users")
    @PreAuthorize("hasAuthority('ROLE_SUPER_ADMIN')")
    fun createPrivilegedOrStaffUser(
        @RequestBody request: CreateStaffAccountRequest,
        authentication: Authentication
    ): ResponseEntity<StaffAccountView> {
        return ResponseEntity.ok(
            staffAccountService.createAccount(
                request = request,
                actorUsername = authentication.name,
                allowPrivilegedAdminRoles = true
            )
        )
    }

    @GetMapping("/api/v1/super-admin/users")
    @PreAuthorize("hasAuthority('ROLE_SUPER_ADMIN')")
    fun listAllUsers(@RequestParam(required = false) role: Role?): ResponseEntity<List<StaffAccountView>> {
        return ResponseEntity.ok(staffAccountService.listAccounts(role))
    }

    @PutMapping("/api/v1/super-admin/users/{userId}")
    @PreAuthorize("hasAuthority('ROLE_SUPER_ADMIN')")
    fun updateUserBySuperAdmin(
        @PathVariable userId: Long,
        @RequestBody request: UpdateStaffAccountRequest
    ): ResponseEntity<StaffAccountView> {
        return ResponseEntity.ok(
            staffAccountService.updateAccount(userId, request, allowPrivilegedAdminRoles = true)
        )
    }

    @DeleteMapping("/api/v1/super-admin/users/{userId}")
    @PreAuthorize("hasAuthority('ROLE_SUPER_ADMIN')")
    fun deleteUserBySuperAdmin(
        @PathVariable userId: Long,
        authentication: Authentication
    ): ResponseEntity<Map<String, Any>> {
        staffAccountService.deleteAccount(userId, authentication.name)
        return ResponseEntity.ok(mapOf("deleted" to true, "userId" to userId))
    }

    // --- ADMIN ENDPOINTLARI (Akademik xodimlar: Kafedra mudiri, Dekan, Prorektor, Rektor va b.) ---

    @PostMapping("/api/v1/admin/users/staff")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_SUPER_ADMIN')")
    fun createAcademicStaff(
        @RequestBody request: CreateStaffAccountRequest,
        authentication: Authentication
    ): ResponseEntity<StaffAccountView> {
        return ResponseEntity.ok(
            staffAccountService.createAccount(
                request = request,
                actorUsername = authentication.name,
                allowPrivilegedAdminRoles = false
            )
        )
    }

    @GetMapping("/api/v1/admin/users/staff")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_SUPER_ADMIN')")
    fun listStaff(@RequestParam(required = false) role: Role?): ResponseEntity<List<StaffAccountView>> {
        return ResponseEntity.ok(staffAccountService.listAccounts(role))
    }

    @PutMapping("/api/v1/admin/users/staff/{userId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_SUPER_ADMIN')")
    fun updateAcademicStaff(
        @PathVariable userId: Long,
        @RequestBody request: UpdateStaffAccountRequest
    ): ResponseEntity<StaffAccountView> {
        return ResponseEntity.ok(
            staffAccountService.updateAccount(userId, request, allowPrivilegedAdminRoles = false)
        )
    }
}
