package com.uniface.loader

import com.uniface.data.Role
import com.uniface.entity.User
import com.uniface.repository.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class DataLoader(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    @Value("\${app.seed.super-admin.username:superAdmin}") private val superAdminUsername: String,
    @Value("\${app.seed.super-admin.password:superAdmin123}") private val superAdminPassword: String
) : CommandLineRunner {

    override fun run(vararg args: String?) {
        seedUserIfMissing(
            username = superAdminUsername,
            rawPassword = superAdminPassword,
            fullName = "Asosiy Super Admin",
            role = Role.ROLE_SUPER_ADMIN
        )

        seedUserIfMissing(
            username = "mainAdmin",
            rawPassword = "mainAdmin",
            fullName = "Asosiy Admin",
            role = Role.ROLE_ADMIN
        )
    }

    private fun seedUserIfMissing(
        username: String,
        rawPassword: String,
        fullName: String,
        role: Role
    ) {
        if (userRepository.findByUsername(username) == null) {
            userRepository.save(
                User(
                    username = username,
                    password = passwordEncoder.encode(rawPassword),
                    fullName = fullName,
                    role = role
                )
            )
            println("✅ Default ${role.name} yaratildi: login: $username")
        } else {
            println("ℹ️ ${role.name} ($username) allaqachon bazada bor, qayta yaratilmadi.")
        }
    }
}
