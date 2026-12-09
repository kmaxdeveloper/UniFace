package com.uniface.unit

import com.uniface.dto.CreateAnnouncementRequest
import com.uniface.entity.*
import com.uniface.repository.*
import com.uniface.service.AnnouncementService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.*

class AnnouncementServiceTest {

    private val announcementRepo = mockk<AnnouncementRepository>(relaxed = true)
    private val notificationRepo = mockk<NotificationRepository>(relaxed = true)
    private val userRepo = mockk<UserRepository>()
    private val subjectRepo = mockk<SubjectRepository>()
    private val groupRepo = mockk<StudentGroupRepository>()
    private val studentRepo = mockk<StudentRepository>()

    private val service = AnnouncementService(
        announcementRepo, notificationRepo, userRepo, subjectRepo, groupRepo, studentRepo
    )

    @Test
    fun `createAnnouncement notifies all students in target group`() {
        val author = User(id = 1L, username = "ali_v", fullName = "Ali Valiyev")
        val group = StudentGroup(name = "611-21").apply { id = 10L }
        val studentUser1 = User(id = 2L, username = "s001")
        val student1 = Student(studentId = "S001", fullName = "Vali", group = group, user = studentUser1)

        every { userRepo.findByUsername("ali_v") } returns author
        every { groupRepo.findById(10L) } returns Optional.of(group)
        every { announcementRepo.save(any()) } answers { firstArg<Announcement>().apply { id = 50L } }
        every { studentRepo.findAllByGroupId(10L) } returns listOf(student1)

        val dto = service.createAnnouncement(
            CreateAnnouncementRequest(title = "Muhim e'lon", content = "Ertaga dars 10:00 da", groupId = 10L, isPinned = true),
            "ali_v"
        )

        assertEquals(50L, dto.id)
        assertTrue(dto.isPinned)
        verify { notificationRepo.saveAll(match<List<Notification>> { it.size == 1 && it[0].user == studentUser1 }) }
    }

    @Test
    fun `markAsRead denies access to another users notification`() {
        val owner = User(id = 2L, username = "s001")
        val notif = Notification(id = 7L, user = owner, title = "Hi", message = "Msg")

        every { notificationRepo.findById(7L) } returns Optional.of(notif)

        assertThrows<IllegalAccessException> {
            service.markAsRead(7L, "other_user")
        }
    }

    @Test
    fun `markAllAsRead marks unread notifications as read`() {
        val user = User(id = 2L, username = "s001")
        val n1 = Notification(id = 1L, user = user, title = "T1", message = "M1", isRead = false)
        val n2 = Notification(id = 2L, user = user, title = "T2", message = "M2", isRead = false)

        every { notificationRepo.findByUserUsernameAndIsReadFalse("s001") } returns listOf(n1, n2)

        val count = service.markAllAsRead("s001")

        assertEquals(2, count)
        assertTrue(n1.isRead)
        assertTrue(n2.isRead)
        verify { notificationRepo.saveAll(listOf(n1, n2)) }
    }
}
