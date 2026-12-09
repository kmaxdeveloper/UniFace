package com.uniface.service

import com.uniface.config.Loggable
import com.uniface.data.NotificationType
import com.uniface.dto.AnnouncementDto
import com.uniface.dto.CreateAnnouncementRequest
import com.uniface.dto.NotificationDto
import com.uniface.entity.Announcement
import com.uniface.entity.Notification
import com.uniface.repository.*
import jakarta.persistence.EntityNotFoundException
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.format.DateTimeFormatter

@Service
class AnnouncementService(
    private val announcementRepository: AnnouncementRepository,
    private val notificationRepository: NotificationRepository,
    private val userRepository: UserRepository,
    private val subjectRepository: SubjectRepository,
    private val groupRepository: StudentGroupRepository,
    private val studentRepository: StudentRepository
) {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    @Transactional
    @Loggable(action = "CREATE_ANNOUNCEMENT", category = "LMS")
    fun createAnnouncement(request: CreateAnnouncementRequest, authorUsername: String): AnnouncementDto {
        val cleanTitle = request.title.trim()
        val cleanContent = request.content.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("E'lon sarlavhasi bo'sh bo'lmasligi kerak")
        if (cleanContent.isEmpty()) throw IllegalArgumentException("E'lon matni bo'sh bo'lmasligi kerak")

        val author = userRepository.findByUsername(authorUsername)
            ?: throw EntityNotFoundException("Foydalanuvchi topilmadi: $authorUsername")

        val subject = request.subjectId?.let { id ->
            subjectRepository.findById(id).orElseThrow { EntityNotFoundException("Fan topilmadi: ID=$id") }
        }
        val group = request.groupId?.let { id ->
            groupRepository.findById(id).orElseThrow { EntityNotFoundException("Guruh topilmadi: ID=$id") }
        }

        val saved = announcementRepository.save(
            Announcement(
                title = cleanTitle,
                content = cleanContent,
                subject = subject,
                group = group,
                author = author,
                isPinned = request.isPinned
            )
        )

        notifyTargetStudents(saved)
        return saved.toDto()
    }

    @Transactional
    fun getAnnouncementsForStudent(studentUsername: String): List<AnnouncementDto> {
        val student = studentRepository.findByUserUsername(studentUsername)
            ?: throw EntityNotFoundException("Talaba profili topilmadi")
        val groupId = student.group?.id
        val list = if (groupId != null) {
            announcementRepository.findByGroupIdOrGroupIsNullOrderByIsPinnedDescCreatedAtDesc(groupId)
        } else {
            announcementRepository.findByGroupIsNullOrderByIsPinnedDescCreatedAtDesc()
        }
        return list.map { it.toDto() }
    }

    @Transactional
    fun getAnnouncementsBySubject(subjectId: Long): List<AnnouncementDto> =
        announcementRepository.findBySubjectIdOrderByIsPinnedDescCreatedAtDesc(subjectId).map { it.toDto() }

    @Transactional
    fun getMyCreatedAnnouncements(authorUsername: String): List<AnnouncementDto> {
        val author = userRepository.findByUsername(authorUsername)
            ?: throw EntityNotFoundException("Foydalanuvchi topilmadi")
        return announcementRepository.findByAuthorIdOrderByCreatedAtDesc(author.id!!).map { it.toDto() }
    }

    @Transactional
    @Loggable(action = "DELETE_ANNOUNCEMENT", category = "LMS")
    fun deleteAnnouncement(announcementId: Long, requesterUsername: String, isAdmin: Boolean) {
        val announcement = announcementRepository.findById(announcementId)
            .orElseThrow { EntityNotFoundException("E'lon topilmadi: ID=$announcementId") }

        if (!isAdmin && announcement.author?.username != requesterUsername) {
            throw IllegalAccessException("Siz faqat o'zingiz yaratgan e'lonni o'chira olasiz")
        }

        announcementRepository.delete(announcement)
    }

    @Transactional
    fun getMyNotifications(username: String): List<NotificationDto> =
        notificationRepository.findByUserUsernameOrderByCreatedAtDesc(username).map { it.toDto() }

    fun getUnreadCount(username: String): Long =
        notificationRepository.countByUserUsernameAndIsReadFalse(username)

    @Transactional
    fun markAsRead(notificationId: Long, username: String): NotificationDto {
        val notification = notificationRepository.findById(notificationId)
            .orElseThrow { EntityNotFoundException("Bildirishnoma topilmadi: ID=$notificationId") }

        if (notification.user?.username != username) {
            throw IllegalAccessException("Bu bildirishnoma sizga tegishli emas")
        }

        notification.isRead = true
        return notificationRepository.save(notification).toDto()
    }

    @Transactional
    fun markAllAsRead(username: String): Int {
        val unread = notificationRepository.findByUserUsernameAndIsReadFalse(username)
        unread.forEach { it.isRead = true }
        notificationRepository.saveAll(unread)
        return unread.size
    }

    private fun notifyTargetStudents(announcement: Announcement) {
        val targetStudents = if (announcement.group != null) {
            studentRepository.findAllByGroupId(announcement.group!!.id!!)
        } else {
            studentRepository.findAll()
        }

        val notifications = targetStudents.mapNotNull { student ->
            val user = student.user ?: return@mapNotNull null
            Notification(
                user = user,
                title = announcement.title,
                message = announcement.content.take(250),
                type = NotificationType.ANNOUNCEMENT,
                referenceId = announcement.id
            )
        }

        if (notifications.isNotEmpty()) {
            notificationRepository.saveAll(notifications)
        }
    }

    private fun Announcement.toDto(): AnnouncementDto = AnnouncementDto(
        id = id,
        title = title,
        content = content,
        subjectId = subject?.id,
        subjectName = subject?.name,
        groupId = group?.id,
        groupName = group?.name,
        authorName = author?.fullName ?: author?.username ?: "",
        isPinned = isPinned,
        createdAt = createdAt.format(formatter)
    )

    private fun Notification.toDto(): NotificationDto = NotificationDto(
        id = id,
        title = title,
        message = message,
        type = type,
        referenceId = referenceId,
        isRead = isRead,
        createdAt = createdAt.format(formatter)
    )
}
