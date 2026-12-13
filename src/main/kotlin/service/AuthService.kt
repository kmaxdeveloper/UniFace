package com.uniface.service

import com.uniface.data.Role
import com.uniface.dto.LoginRequest
import com.uniface.repository.StudentRepository
import com.uniface.repository.TeacherRepository
import com.uniface.security.JwtUtils
import com.uniface.config.Loggable
import com.uniface.repository.SystemLogRepository
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

@Service
class AuthService(
    private val authenticationManager: AuthenticationManager,
    private val jwtUtils: JwtUtils,
    private val userRepository: UserRepository,
    private val studentRepository: StudentRepository,
    private val teacherRepository: TeacherRepository,
    private val systemLogRepository: SystemLogRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository
) {
    @Loggable(action = "USER_LOGIN", category = "AUTH")
    fun authenticate(request: LoginRequest): Map<String, Any> {
        // 1. Login va parolni Spring Security orqali tekshirish
        authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken(request.username, request.password)
        )

        // 2. Foydalanuvchini bazadan olish
        val user = userRepository.findByUsername(request.username)
            ?: throw UsernameNotFoundException("Foydalanuvchi topilmadi")

        // ✅ MUHIM: Foydalanuvchining asosiy roli + UserRoleAssignment rollarini JWT ga joylaymiz
        val assignedRoles = user.id?.let { userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(it) } ?: emptyList()
        val userRoles = (listOf(user.role.name) + assignedRoles.map { it.role.name }).distinct()

        // 3. Tokenni rollar bilan birga generatsiya qilish
        val token = jwtUtils.generateToken(user.username, userRoles)

        // 4. Response (Javob) tayyorlash
        val response = mutableMapOf<String, Any>(
            "token" to token,
            "role" to user.role.name,
            "roles" to userRoles,
            "username" to user.username,
            "userId" to (user.id ?: 0)
        )

        // 5. Role-ga qarab profil ma'lumotlarini qo'shish
        when (user.role) {
            Role.ROLE_STUDENT -> {
                val student = studentRepository.findByUser(user)
                response["studentId"] = student?.studentId ?: ""
                response["fullName"] = student?.fullName ?: ""
            }
            Role.ROLE_TEACHER -> {
                val teacher = teacherRepository.findByUser(user)
                response["teacherId"] = teacher?.id ?: 0
                response["fullName"] = teacher?.fullName ?: ""
            }
            Role.ROLE_ADMIN, Role.ROLE_SUPER_ADMIN -> {
                response["adminId"] = user.id ?: 0
                response["fullName"] = user.fullName.ifBlank {
                    if (user.role == Role.ROLE_SUPER_ADMIN) "Super Administrator" else "Administrator"
                }
            }

            Role.ROLE_HEAD_OF_DEPARTMENT,
            Role.ROLE_DEAN,
            Role.ROLE_VICE_DEAN,
            Role.ROLE_DECAN,
            Role.ROLE_ACADEMIC_AFFAIRS,
            Role.ROLE_VICE_RECTOR,
            Role.ROLE_RECTOR -> {
                response["fullName"] = user.fullName.ifBlank { user.username }
                response["assignments"] = assignedRoles.map {
                    mapOf(
                        "id" to it.id,
                        "role" to it.role.name,
                        "tenantId" to it.tenantId,
                        "facultyId" to it.facultyId,
                        "departmentId" to it.departmentId,
                        "positionTitle" to it.positionTitle
                    )
                }
            }
        }

        return response
    }
}