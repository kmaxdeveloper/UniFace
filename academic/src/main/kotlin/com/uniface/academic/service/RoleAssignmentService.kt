package com.uniface.academic.service

import com.uniface.config.Loggable
import com.uniface.data.AcademicRole
import com.uniface.data.Role
import com.uniface.entity.UserRoleAssignment
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RoleAssignmentService(
    private val userRepository: UserRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository
) {

    @Transactional
    @Loggable(action = "ASSIGN_USER_ROLE", category = "ACADEMIC_RBAC")
    fun assignRole(
        userId: Long,
        role: Role,
        tenantId: String,
        facultyId: Long?,
        departmentId: Long?,
        positionTitle: String?,
        assignedBy: String
    ): UserRoleAssignment {
        val user = userRepository.findById(userId)
            .orElseThrow { NoSuchElementException("Foydalanuvchi topilmadi: $userId") }

        val exists = userRoleAssignmentRepository
            .existsByUserIdAndRoleAndTenantIdAndFacultyIdAndDepartmentIdAndActiveTrue(
                userId, role, tenantId, facultyId, departmentId
            )
        if (exists) {
            throw IllegalStateException("Ushbu rol va tashkiliy ko'lam allaqachon biriktirilgan")
        }

        val resolvedPosition = positionTitle
            ?: AcademicRole.fromRole(role)?.positionTitle
            ?: role.name

        val assignment = UserRoleAssignment(
            user = user,
            role = role,
            tenantId = tenantId,
            facultyId = facultyId,
            departmentId = departmentId,
            positionTitle = resolvedPosition,
            active = true,
            assignedBy = assignedBy
        )
        return userRoleAssignmentRepository.save(assignment)
    }

    @Transactional
    @Loggable(action = "REVOKE_USER_ROLE", category = "ACADEMIC_RBAC")
    fun revokeRole(assignmentId: Long) {
        val assignment = userRoleAssignmentRepository.findById(assignmentId)
            .orElseThrow { NoSuchElementException("Rol biriktiruvi topilmadi: $assignmentId") }
        assignment.active = false
        userRoleAssignmentRepository.save(assignment)
    }

    @Transactional(readOnly = true)
    fun getUserRoles(userId: Long): List<UserRoleAssignment> =
        userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(userId)

    @Transactional(readOnly = true)
    fun getTenantRoles(tenantId: String): List<UserRoleAssignment> =
        userRoleAssignmentRepository.findAllByTenantIdAndActiveTrue(tenantId)
}
