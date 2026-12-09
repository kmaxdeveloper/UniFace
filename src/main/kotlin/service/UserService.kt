package com.uniface.service

import com.uniface.config.Loggable

import com.uniface.data.Role
import com.uniface.dto.TeacherDto
import com.uniface.entity.Student
import com.uniface.entity.User
import com.uniface.dto.UserDto // Controller'dan keladigan ma'lumotlar
import com.uniface.dto.teacher.TeacherUpdateDto
import com.uniface.entity.Teacher
import com.uniface.repository.StudentGroupRepository
import com.uniface.repository.StudentRepository
import com.uniface.repository.SubjectRepository
import com.uniface.repository.TeacherRepository
import com.uniface.repository.UserRepository
import jakarta.transaction.Transactional
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.security.SecureRandom

data class StudentRegistrationResult(
    val student: Student,
    val username: String,
    val rawPassword: String
)

@Service
class UserService(
    private val userRepository: UserRepository,
    private val teacherRepository: TeacherRepository,
    private val subjectRepository: SubjectRepository,
    private val studentRepository: StudentRepository,
    private val groupRepository: StudentGroupRepository,
    private val passwordEncoder: PasswordEncoder
) {

    @Transactional
    @Loggable(action = "CREATE_TEACHER", category = "DATABASE")
    fun saveTeacher(dto: TeacherDto) {
        // 1. Userni yaratamiz
        val user = userRepository.save(User(
            fullName = dto.fullName,
            username = dto.username,
            password = passwordEncoder.encode(dto.password),
            role = Role.ROLE_TEACHER
        ))

        // 2. Teacher obyektini yaratamiz
        val teacher = Teacher(
            fullName = dto.fullName,
            user = user,
            department = dto.department,
            faculty = dto.faculty,
            points = dto.points,
            status = dto.status
        )

        // 3. Domla bera oladigan fanlarni biriktiramiz
        if (dto.subjectIds.isNotEmpty()) {
            val subjects = subjectRepository.findAllById(dto.subjectIds)
            teacher.subjects = subjects.toMutableSet()
        }

        // 4. Saqlash
        teacherRepository.save(teacher)
    }

    @Transactional
    @Loggable(action = "UPDATE_TEACHER", category = "DATABASE")
    fun updateTeacherFull(userId: Long, dto: TeacherUpdateDto) {
        val user = userRepository.findById(userId)
            .orElseThrow { Exception("Foydalanuvchi topilmadi!") }

        user.username = dto.username
        user.fullName = dto.fullName
        if (!dto.password.isNullOrBlank()) {
            user.password = passwordEncoder.encode(dto.password)
        }

        val teacher = teacherRepository.findByUserId(userId)
            ?: throw Exception("Ushbu userda o'qituvchi profili mavjud emas!")

        teacher.fullName = dto.fullName
        teacher.department = dto.department
        teacher.faculty = dto.faculty
        teacher.status = dto.status

        // Fanlarni ham yangilab qo'yamiz (agar yangi ro'yxat kelsa)
        if (dto.subjectIds.isNotEmpty()) {
            val subjects = subjectRepository.findAllById(dto.subjectIds)
            teacher.subjects = subjects.toMutableSet()
        }

        userRepository.save(user)
        teacherRepository.save(teacher)
    }

    @Transactional // Bu juda muhim!
    fun getAllTeachers(): List<Teacher> {
        val teachers = teacherRepository.findAll()
        // Har bir o'qituvchining fanlarini "o'yg'otib" (initialize) qo'yamiz
        teachers.forEach {
            it.subjects.size
        }
        return teachers
    }

    @Transactional
    fun updateUser(id: Long, request: UserDto): User {
        val user = userRepository.findById(id).orElseThrow { RuntimeException("Foydalanuvchi topilmadi") }
        user.fullName = request.fullName
        if (!request.password.isNullOrBlank()) {
            user.password = passwordEncoder.encode(request.password)
        }
        return userRepository.save(user)
    }

    @Transactional
    @Loggable(action = "CREATE_STUDENT", category = "DATABASE")
    fun registerStudent(
        studentId: String,
        fullName: String,
        groupId: Long,
        password: String?,
        image: MultipartFile?,
        username: String? = null
    ): StudentRegistrationResult {
        if (studentRepository.existsById(studentId)) {
            throw IllegalArgumentException("Bu ID bilan talaba allaqachon ro'yxatdan o'tgan!")
        }

        val resolvedUsername = if (!username.isNullOrBlank()) {
            val clean = username.trim().lowercase()
            if (userRepository.existsByUsername(clean)) {
                throw IllegalArgumentException("Bu username band: $clean")
            }
            clean
        } else {
            generateUniqueStudentUsername(fullName, studentId)
        }

        val rawPassword = if (!password.isNullOrBlank()) {
            val trimmed = password.trim()
            if (trimmed.length > 8) {
                throw IllegalArgumentException("Parol maksimal 8 ta belgidan iborat bo'lishi kerak!")
            }
            trimmed
        } else {
            generateStudentPassword(8)
        }

        val group = groupRepository.findById(groupId).orElseThrow {
            IllegalArgumentException("Guruh topilmadi: ID=$groupId")
        }

        val savedPhotoPath = if (image != null && !image.isEmpty) {
            saveStudentPhoto(studentId, image)
        } else {
            null
        }

        val savedUser = userRepository.save(
            User(
                fullName = fullName,
                username = resolvedUsername,
                password = passwordEncoder.encode(rawPassword),
                role = Role.ROLE_STUDENT
            )
        )

        val student = Student(
            studentId = studentId,
            fullName = fullName,
            faceId = "STUDENT_$studentId",
            group = group,
            user = savedUser,
            photoPath = savedPhotoPath
        )

        val savedStudent = studentRepository.save(student)
        return StudentRegistrationResult(savedStudent, resolvedUsername, rawPassword)
    }

    fun generateUniqueStudentUsername(fullName: String, studentId: String): String {
        val base = buildBaseUsername(fullName, studentId)
        if (!userRepository.existsByUsername(base)) return base

        var suffix = 2
        while (true) {
            val suffixStr = suffix.toString()
            val maxBaseLen = (24 - suffixStr.length).coerceAtLeast(1)
            val candidate = "${base.take(maxBaseLen)}$suffixStr"
            if (!userRepository.existsByUsername(candidate)) return candidate
            suffix++
        }
    }

    fun generateStudentPassword(length: Int = 8): String {
        val safeLen = length.coerceIn(1, 8)
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return buildString(safeLen) {
            repeat(safeLen) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private fun buildBaseUsername(fullName: String, studentId: String): String {
        val transliterated = transliterateToAscii(fullName)
            .lowercase()
            .replace(Regex("['`‘’ʻʼ]"), "")
        val parts = transliterated
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }
            .take(2)

        val joined = parts.joinToString("_").take(20).trimEnd('_')
        if (joined.isNotBlank()) return joined

        val safeId = studentId.lowercase().replace(Regex("[^a-z0-9]"), "").take(16)
        return if (safeId.isNotBlank()) "st_$safeId" else "student"
    }

    private fun transliterateToAscii(input: String): String {
        val map = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d",
            'е' to "e", 'ё' to "yo", 'ж' to "j", 'з' to "z", 'и' to "i",
            'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
            'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t",
            'у' to "u", 'ф' to "f", 'х' to "x", 'ц' to "ts", 'ч' to "ch",
            'ш' to "sh", 'щ' to "sh", 'ъ' to "", 'ы' to "i", 'ь' to "",
            'э' to "e", 'ю' to "yu", 'я' to "ya", 'ў' to "o", 'қ' to "q",
            'ғ' to "g", 'ҳ' to "h"
        )
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            sb.append(map[ch] ?: ch)
        }
        return sb.toString()
    }

    private fun saveStudentPhoto(studentId: String, image: MultipartFile): String {
        val uploadDir = Paths.get("uploads", "students")
        Files.createDirectories(uploadDir)

        val originalExt = image.originalFilename
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp") }
            ?: "jpg"

        val safeStudentId = studentId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val fileName = "${safeStudentId}_${System.currentTimeMillis()}.$originalExt"
        val targetPath = uploadDir.resolve(fileName)

        image.inputStream.use { input ->
            Files.copy(input, targetPath, StandardCopyOption.REPLACE_EXISTING)
        }

        return targetPath.toString().replace("\\", "/")
    }
}