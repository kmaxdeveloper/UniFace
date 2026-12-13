package com.uniface.academic.security

import com.uniface.data.Role
import com.uniface.data.ScopeLevel
import com.uniface.entity.User
import com.uniface.entity.UserRoleAssignment
import com.uniface.entity.academic.AcademicDocument
import com.uniface.entity.academic.AcademicDocumentStatus
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import com.uniface.repository.academic.AcademicDocumentRepository
import com.uniface.repository.academic.WorkflowStepRepository
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Component

/**
 * Spring Security @PreAuthorize uchun custom RBAC + Tashkiliy Scope tekshiruvchi.
 * Masalan: @PreAuthorize("@workflowAccess.canActOnDocument(#documentId, authentication)")
 */
@Component("workflowAccess")
class WorkflowAccessEvaluator(
    private val userRepository: UserRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository,
    private val documentRepository: AcademicDocumentRepository,
    private val workflowStepRepository: WorkflowStepRepository
) {

    fun canActOnDocument(documentId: Long, authentication: Authentication?): Boolean {
        val user = resolveUser(authentication) ?: return false
        val document = documentRepository.findById(documentId).orElse(null) ?: return false

        if (document.status != AcademicDocumentStatus.IN_REVIEW || document.immutable) {
            return false
        }

        val currentStep = workflowStepRepository
            .findByDocumentIdAndStepOrder(documentId, document.currentStepOrder)
            ?: return false

        val assignments = getActiveAssignments(user)
        if (hasInstitutionAdminOverride(user, assignments, document.tenantId)) {
            return true
        }

        return assignments.any { assignment ->
            assignment.tenantId == document.tenantId &&
                assignment.role == currentStep.requiredRole &&
                matchesScope(assignment, currentStep.scopeLevel, document)
        }
    }

    fun canSubmitDocument(documentId: Long, authentication: Authentication?): Boolean {
        val user = resolveUser(authentication) ?: return false
        val document = documentRepository.findById(documentId).orElse(null) ?: return false
        if (document.immutable) return false

        if (document.authorUserId == user.id) return true
        val assignments = getActiveAssignments(user)
        return hasInstitutionAdminOverride(user, assignments, document.tenantId)
    }

    fun canViewDocument(documentId: Long, authentication: Authentication?): Boolean {
        val user = resolveUser(authentication) ?: return false
        val document = documentRepository.findById(documentId).orElse(null) ?: return false
        if (document.authorUserId == user.id) return true

        val assignments = getActiveAssignments(user)
        if (hasInstitutionAdminOverride(user, assignments, document.tenantId)) return true

        return assignments.any { assignment ->
            assignment.tenantId == document.tenantId && when {
                assignment.role in setOf(Role.ROLE_ACADEMIC_AFFAIRS, Role.ROLE_VICE_RECTOR, Role.ROLE_RECTOR) -> true
                assignment.role in setOf(Role.ROLE_DEAN, Role.ROLE_VICE_DEAN, Role.ROLE_DECAN) ->
                    document.facultyId != null && assignment.facultyId == document.facultyId
                assignment.role == Role.ROLE_HEAD_OF_DEPARTMENT ->
                    document.departmentId != null && assignment.departmentId == document.departmentId
                else -> false
            }
        }
    }

    fun hasRoleInScope(
        authentication: Authentication?,
        role: Role,
        tenantId: String,
        facultyId: Long?,
        departmentId: Long?
    ): Boolean {
        val user = resolveUser(authentication) ?: return false
        val assignments = getActiveAssignments(user)
        if (hasInstitutionAdminOverride(user, assignments, tenantId)) return true

        return assignments.any { a ->
            a.tenantId == tenantId &&
                a.role == role &&
                (facultyId == null || a.facultyId == facultyId) &&
                (departmentId == null || a.departmentId == departmentId)
        }
    }

    private fun matchesScope(
        assignment: UserRoleAssignment,
        scopeLevel: ScopeLevel,
        document: AcademicDocument
    ): Boolean {
        return when (scopeLevel) {
            ScopeLevel.NONE -> true
            ScopeLevel.DEPARTMENT ->
                document.departmentId != null && assignment.departmentId == document.departmentId
            ScopeLevel.FACULTY ->
                document.facultyId != null && assignment.facultyId == document.facultyId
            ScopeLevel.INSTITUTION -> true
        }
    }

    private fun hasInstitutionAdminOverride(
        user: User,
        assignments: List<UserRoleAssignment>,
        tenantId: String
    ): Boolean {
        if (user.role in setOf(Role.ROLE_SUPER_ADMIN, Role.ROLE_ADMIN, Role.ROLE_RECTOR)) return true
        return assignments.any {
            it.tenantId == tenantId && it.role in setOf(Role.ROLE_SUPER_ADMIN, Role.ROLE_ADMIN, Role.ROLE_RECTOR)
        }
    }

    private fun getActiveAssignments(user: User): List<UserRoleAssignment> {
        val userId = user.id ?: return emptyList()
        return userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(userId)
    }

    private fun resolveUser(authentication: Authentication?): User? {
        if (authentication == null || !authentication.isAuthenticated) return null
        return userRepository.findByUsername(authentication.name)
    }
}
