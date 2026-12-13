package com.uniface.service

import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

@Service
class CustomUserDetailsService(
    private val userRepository: UserRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository
) : UserDetailsService {

    override fun loadUserByUsername(username: String): UserDetails {
        val user = userRepository.findByUsername(username)
            ?: throw UsernameNotFoundException("Foydalanuvchi topilmadi: $username")

        val assignedRoles = user.id?.let { userId ->
            userRoleAssignmentRepository.findAllByUserIdAndActiveTrue(userId).map { it.role.name }
        } ?: emptyList()

        val authorities = (listOf(user.role.name) + assignedRoles)
            .distinct()
            .map { SimpleGrantedAuthority(it) }

        return User(
            user.username,
            user.password,
            authorities
        )
    }
}