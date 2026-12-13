package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.data.AcademicRole
import com.uniface.data.Role
import com.uniface.entity.User
import com.uniface.entity.UserRoleAssignment
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StaffAccountService(
    private val userRepository: UserRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository,
    private val passwordEncoder: PasswordEncoder
) {

    @Transactional
    @Loggable(action = "CREATE_STAFF_ACCOUNT", category = "USER_MANAGEMENT")
    fun createAccount(
        request: CreateStaffAccountRequest,
        actorUsername: String,
        allowPrivilegedAdminRoles: Boolean
    ): StaffAccountView {
        val cleanUsername = request.username.trim()
        require(cleanUsername.isNotBlank()) { "Username bo'sh bo'lishi mumkin emas" }
        require(request.password.length >= 6) { "Parol kamida 6 ta belgidan iborat bo'lishi kerak" }

        if (userRepository.existsByUsername(cleanUsername)) {
            throw IllegalArgumentException("Bu username allaqachon band: $cleanUsername")
        }

        if (!allowPrivilegedAdminRoles && request.role in setOf(Role.ROLE_SUPER_ADMIN, Role.ROLE_ADMIN)) {
            throw IllegalStateException("Faqat ROLE_SUPER_ADMIN boshqa Admin yoki Super Admin yarata oladi")
        }

        val user = userRepository.save(
            User(
                username = cleanUsername,
                password = passwordEncoder.encode(request.password),
                fullName = request.fullName.trim().ifBlank { cleanUsername },
                role = request.role
            )
        )

        val shouldCreateAssignment = request.assignScope ||
            request.facultyId != null ||
            request.departmentId != null ||
            request.role in setOf(
                Role.ROLE_HEAD_OF_DEPARTMENT,
                Role.ROLE_DEAN,
                Role.ROLE_VICE_DEAN,
                Role.ROLE_ACADEMIC_AFFAIRS,
                Role.ROLE_VICE_RECTOR,
                Role.ROLE_RECTOR
            )

        if (shouldCreateAssignment) {
            val position = request.positionTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: AcademicRole.fromRole(request.role)?.positionTitle
                ?: request.role.name

            userRoleAssignmentRepository.save(
                UserRoleAssignment(
                    user = user,
                    role = request.role,
                    tenantId = request.tenantId.trim().ifBlank { "default" },
                    facultyId = request.facultyId,
                    departmentId = request.departmentId,
                    positionTitle = position,
                    active = true,
                    assignedBy = actorUsername
                )
            )
        }

        return toView(user)
    }

    @Transactional(readOnly = true)
    fun listAccounts(role: Role? = null): List<StaffAccountView> {
        val users = if (role != null) userRepository.findAllByRole(role) else userRepository.findAll()
        return users.map { toView(it) }
    }

    @Transactional
    @Loggable(action = "UPDATE_STAFF_ACCOUNT", category = "USER_MANAGEMENT")
    fun updateAccount(
        userId: Long,
        request: UpdateStaffAccountRequest,
        allowPrivilegedAdminRoles: Boolean
    ): StaffAccountView {
        val user = userRepository.findById(userId)
            .orElseThrow { NoSuchElementException("Foydalanuvchi topilmadi: $userId") }

        if (!allowPrivilegedAdminRoles && user.role in setOf(Role.ROLE_SUPER_ADMIN, Role.ROLE_ADMIN)) {
            throw IllegalStateException("Admin yoki Super Admin hisobini tahrirlash uchun Super Admin huquqi kerak")
        }

        request.role?.let { newRole ->
            if (!allowPrivilegedAdminRoles && newRole in setOf(Role.ROLE_SUPER_ADMIN, Role.ROLE_ADMIN)) {
                throw IllegalStateException("Faqat ROLE_SUPER_ADMIN Admin yoki Super Admin rolini bera oladi")
            }
            user.role = newRole
        }

        request.fullName?.takeIf { it.isNotBlank() }?.let { user.fullName = it.trim() }
        request.password?.takeIf { it.isNotBlank() }?.let {
            require(it.length >= 6) { "Parol kamida 6 ta belgidan iborat bo'lishi kerak" }
            user.password = passwordEncoder.encode(it)
        }

        return toView(userRepository.save(user))
    }

    @Transactional
    @Loggable(action = "DELETE_STAFF_ACCOUNT", category = "USER_MANAGEMENT")
    fun deleteAccount(userId: Long, actorUsername: String) {
        val user = userRepository.findById(userId)
            .orElseThrow { NoSuchElementException("Foydalanuvchi topilmadi: $userId") }
        if (user.username == actorUsername) {
            throw IllegalStateException("O'zingizning hisobingizni o'chira olmaysiz")
        }
        val assignments = userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(userId)
        if (assignments.isNotEmpty()) {
            userRoleAssignmentRepository.deleteAll(assignments)
        }
        userRepository.delete(user)
    }

    private fun toView(user: User): StaffAccountView {
        val uid = user.id ?: 0L
        val assignments = if (uid > 0) {
            userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(uid).map {
                ScopeAssignmentSummary(
                    id = it.id ?: 0L,
                    role = it.role,
                    tenantId = it.tenantId,
                    facultyId = it.facultyId,
                    departmentId = it.departmentId,
                    positionTitle = it.positionTitle
                )
            }
        } else {
            emptyList()
        }

        return StaffAccountView(
            id = uid,
            username = user.username,
            fullName = user.fullName,
            role = user.role,
            assignments = assignments
        )
    }
}

data class CreateStaffAccountRequest(
    val username: String,
    val password: String,
    val fullName: String,
    val role: Role,
    val tenantId: String = "default",
    val facultyId: Long? = null,
    val departmentId: Long? = null,
    val positionTitle: String? = null,
    val assignScope: Boolean = false
)

data class UpdateStaffAccountRequest(
    val fullName: String? = null,
    val password: String? = null,
    val role: Role? = null
)

data class ScopeAssignmentSummary(
    val id: Long,
    val role: Role,
    val tenantId: String,
    val facultyId: Long?,
    val departmentId: Long?,
    val positionTitle: String?
)

data class StaffAccountView(
    val id: Long,
    val username: String,
    val fullName: String,
    val role: Role,
    val assignments: List<ScopeAssignmentSummary>
)
