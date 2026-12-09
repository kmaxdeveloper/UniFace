package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.data.SubmissionStatus
import com.uniface.dto.AssignmentDto
import com.uniface.dto.AssignmentSubmissionDto
import com.uniface.entity.Assignment
import com.uniface.entity.AssignmentSubmission
import com.uniface.repository.*
import jakarta.persistence.EntityNotFoundException
import jakarta.transaction.Transactional
import org.springframework.core.io.Resource
import org.springframework.core.io.UrlResource
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class AssignmentService(
    private val assignmentRepository: AssignmentRepository,
    private val submissionRepository: AssignmentSubmissionRepository,
    private val subjectRepository: SubjectRepository,
    private val groupRepository: StudentGroupRepository,
    private val topicRepository: TopicRepository,
    private val teacherRepository: TeacherRepository,
    private val studentRepository: StudentRepository
) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    @Transactional
    @Loggable(action = "CREATE_ASSIGNMENT", category = "LMS")
    fun createAssignment(
        subjectId: Long,
        groupId: Long?,
        topicId: Long?,
        title: String,
        description: String?,
        maxScore: Double,
        dueDate: LocalDateTime,
        attachment: MultipartFile?,
        creatorUsername: String
    ): AssignmentDto {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("Topshiriq sarlavhasi bo'sh bo'lmasligi kerak")
        if (maxScore <= 0) throw IllegalArgumentException("Maksimal ball 0 dan katta bo'lishi kerak")

        val subject = subjectRepository.findById(subjectId)
            .orElseThrow { EntityNotFoundException("Fan topilmadi: ID=$subjectId") }

        val group = groupId?.let { id ->
            groupRepository.findById(id)
                .orElseThrow { EntityNotFoundException("Guruh topilmadi: ID=$id") }
        }

        val topic = topicId?.let { id ->
            val found = topicRepository.findById(id)
                .orElseThrow { EntityNotFoundException("Mavzu topilmadi: ID=$id") }
            if (found.subject?.id != subject.id) {
                throw IllegalArgumentException("Tanlangan mavzu ushbu fanga tegishli emas")
            }
            found
        }

        val teacher = teacherRepository.findByUserUsername(creatorUsername)
        val storedFile = if (attachment != null && !attachment.isEmpty) {
            saveFile(Paths.get("uploads", "assignments", subjectId.toString()), attachment)
        } else null

        val assignment = Assignment(
            title = cleanTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            maxScore = maxScore,
            dueDate = dueDate,
            subject = subject,
            group = group,
            topic = topic,
            teacher = teacher,
            attachmentPath = storedFile?.relativePath,
            attachmentName = storedFile?.originalName
        )

        return assignmentRepository.save(assignment).toDto()
    }

    @Transactional
    fun getAssignmentsBySubject(subjectId: Long): List<AssignmentDto> =
        assignmentRepository.findBySubjectIdOrderByDueDateAsc(subjectId).map { it.toDto() }

    @Transactional
    fun getAssignmentsForStudent(studentUsername: String): List<AssignmentDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        val groupId = student.group?.id ?: return emptyList()
        return assignmentRepository.findByGroupIdOrderByDueDateAsc(groupId).map { it.toDto() }
    }

    @Transactional
    fun getAssignmentsForTeacher(teacherUsername: String): List<AssignmentDto> {
        val teacher = teacherRepository.findByUserUsername(teacherUsername)
            ?: throw EntityNotFoundException("Ustoz profili topilmadi")
        return assignmentRepository.findByTeacherIdOrderByCreatedAtDesc(teacher.id!!).map { it.toDto() }
    }

    @Transactional
    @Loggable(action = "SUBMIT_ASSIGNMENT", category = "LMS")
    fun submitAssignment(
        assignmentId: Long,
        studentUsername: String,
        answerText: String?,
        file: MultipartFile?
    ): AssignmentSubmissionDto {
        val hasFile = file != null && !file.isEmpty
        val cleanAnswer = answerText?.trim()?.takeIf { it.isNotEmpty() }
        if (!hasFile && cleanAnswer == null) {
            throw IllegalArgumentException("Javob matni yoki fayl yuborilishi shart")
        }

        val assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow { EntityNotFoundException("Topshiriq topilmadi: ID=$assignmentId") }

        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")

        if (assignment.group != null && student.group?.id != assignment.group?.id) {
            throw IllegalAccessException("Bu topshiriq sizning guruhingiz uchun emas")
        }

        val existing = submissionRepository.findByAssignmentIdAndStudentStudentId(assignmentId, student.studentId)
        if (existing != null && existing.status == SubmissionStatus.GRADED) {
            throw IllegalStateException("Baholangan topshiriqni qayta yuborish mumkin emas")
        }

        val storedFile = if (hasFile) {
            saveFile(Paths.get("uploads", "submissions", assignmentId.toString()), file!!)
        } else null

        val now = LocalDateTime.now()
        val status = if (now.isAfter(assignment.dueDate)) SubmissionStatus.LATE else SubmissionStatus.SUBMITTED

        val submission = existing?.apply {
            this.answerText = cleanAnswer ?: this.answerText
            if (storedFile != null) {
                this.filePath?.let { oldPath -> runCatching { Files.deleteIfExists(Paths.get(oldPath)) } }
                this.filePath = storedFile.relativePath
                this.fileName = storedFile.originalName
                this.fileSize = storedFile.size
            }
            this.submittedAt = now
            this.status = status
        } ?: AssignmentSubmission(
            assignment = assignment,
            student = student,
            answerText = cleanAnswer,
            filePath = storedFile?.relativePath,
            fileName = storedFile?.originalName,
            fileSize = storedFile?.size,
            submittedAt = now,
            status = status
        )

        return submissionRepository.save(submission).toDto()
    }

    @Transactional
    @Loggable(action = "GRADE_SUBMISSION", category = "LMS")
    fun gradeSubmission(
        submissionId: Long,
        score: Double,
        feedback: String?,
        graderUsername: String,
        isAdmin: Boolean
    ): AssignmentSubmissionDto {
        val submission = submissionRepository.findById(submissionId)
            .orElseThrow { EntityNotFoundException("Topshirilgan ish topilmadi: ID=$submissionId") }

        val assignment = submission.assignment
            ?: throw IllegalStateException("Topshiriq ma'lumoti topilmadi")

        val ownerUsername = assignment.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != graderUsername) {
            throw IllegalAccessException("Siz faqat o'zingizning topshiriqlaringizni baholay olasiz")
        }

        if (score < 0 || score > assignment.maxScore) {
            throw IllegalArgumentException("Ball 0 dan ${assignment.maxScore} gacha bo'lishi kerak")
        }

        submission.score = score
        submission.feedback = feedback?.trim()?.takeIf { it.isNotEmpty() }
        submission.status = SubmissionStatus.GRADED
        submission.gradedAt = LocalDateTime.now()

        return submissionRepository.save(submission).toDto()
    }

    @Transactional
    fun getSubmissionsForAssignment(
        assignmentId: Long,
        requesterUsername: String,
        isAdmin: Boolean
    ): List<AssignmentSubmissionDto> {
        val assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow { EntityNotFoundException("Topshiriq topilmadi: ID=$assignmentId") }

        val ownerUsername = assignment.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingizning topshiriqlaringiz javoblarini ko'ra olasiz")
        }

        return submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId).map { it.toDto() }
    }

    @Transactional
    fun getMySubmissions(studentUsername: String): List<AssignmentSubmissionDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        return submissionRepository.findByStudentStudentIdOrderBySubmittedAtDesc(student.studentId).map { it.toDto() }
    }

    fun getAssignmentAttachmentResource(assignmentId: Long): Pair<String, Resource> {
        val assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow { EntityNotFoundException("Topshiriq topilmadi: ID=$assignmentId") }
        val path = assignment.attachmentPath
            ?: throw IllegalArgumentException("Ushbu topshiriqda biriktirilgan fayl yo'q")
        return loadResource(path, assignment.attachmentName ?: "attachment")
    }

    fun getSubmissionFileResource(submissionId: Long): Pair<String, Resource> {
        val submission = submissionRepository.findById(submissionId)
            .orElseThrow { EntityNotFoundException("Topshirilgan ish topilmadi: ID=$submissionId") }
        val path = submission.filePath
            ?: throw IllegalArgumentException("Ushbu javobda yuklangan fayl yo'q")
        return loadResource(path, submission.fileName ?: "submission")
    }

    @Transactional
    @Loggable(action = "DELETE_ASSIGNMENT", category = "LMS")
    fun deleteAssignment(assignmentId: Long, requesterUsername: String, isAdmin: Boolean) {
        val assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow { EntityNotFoundException("Topshiriq topilmadi: ID=$assignmentId") }

        val ownerUsername = assignment.teacher?.user?.username
        if (!isAdmin && ownerUsername != null && ownerUsername != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz yaratgan topshiriqni o'chira olasiz")
        }

        val submissions = submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId)
        submissions.forEach { sub ->
            sub.filePath?.let { runCatching { Files.deleteIfExists(Paths.get(it)) } }
        }
        submissionRepository.deleteAll(submissions)

        assignment.attachmentPath?.let { runCatching { Files.deleteIfExists(Paths.get(it)) } }
        assignmentRepository.delete(assignment)
    }

    private fun loadResource(pathStr: String, fallbackName: String): Pair<String, Resource> {
        val resource = UrlResource(Paths.get(pathStr).normalize().toUri())
        if (!resource.exists() || !resource.isReadable) {
            throw EntityNotFoundException("Fayl serverda topilmadi: $fallbackName")
        }
        return fallbackName to resource
    }

    private fun saveFile(uploadDir: java.nio.file.Path, file: MultipartFile): StoredFile {
        Files.createDirectories(uploadDir)
        val originalName = file.originalFilename?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() } ?: "file"
        val safeName = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetPath = uploadDir.resolve("${System.currentTimeMillis()}_$safeName")

        file.inputStream.use { input ->
            Files.copy(input, targetPath, StandardCopyOption.REPLACE_EXISTING)
        }

        return StoredFile(
            relativePath = targetPath.toString().replace("\\", "/"),
            originalName = originalName,
            size = file.size
        )
    }

    private fun Assignment.toDto(): AssignmentDto = AssignmentDto(
        id = id,
        title = title,
        description = description,
        maxScore = maxScore,
        dueDate = dueDate.format(formatter),
        subjectId = subject?.id ?: 0L,
        subjectName = subject?.name ?: "",
        groupId = group?.id,
        groupName = group?.name,
        topicId = topic?.id,
        topicTitle = topic?.title,
        teacherName = teacher?.fullName,
        attachmentName = attachmentName,
        attachmentUrl = if (attachmentPath != null) "/api/v1/assignments/$id/attachment" else null,
        createdAt = createdAt.format(formatter)
    )

    private fun AssignmentSubmission.toDto(): AssignmentSubmissionDto = AssignmentSubmissionDto(
        id = id,
        assignmentId = assignment?.id ?: 0L,
        assignmentTitle = assignment?.title ?: "",
        studentId = student?.studentId ?: "",
        studentName = student?.fullName ?: "",
        answerText = answerText,
        fileName = fileName,
        fileSize = fileSize,
        downloadUrl = if (filePath != null) "/api/v1/assignments/submissions/$id/download" else null,
        submittedAt = submittedAt.format(formatter),
        status = status,
        score = score,
        maxScore = assignment?.maxScore ?: 100.0,
        feedback = feedback,
        gradedAt = gradedAt?.format(formatter)
    )

    private data class StoredFile(
        val relativePath: String,
        val originalName: String,
        val size: Long
    )
}
