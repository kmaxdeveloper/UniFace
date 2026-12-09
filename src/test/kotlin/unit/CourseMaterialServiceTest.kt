package com.uniface.unit

import com.uniface.data.MaterialType
import com.uniface.entity.CourseMaterial
import com.uniface.entity.Subject
import com.uniface.entity.Teacher
import com.uniface.entity.Topic
import com.uniface.entity.User
import com.uniface.repository.CourseMaterialRepository
import com.uniface.repository.SubjectRepository
import com.uniface.repository.TeacherRepository
import com.uniface.repository.TopicRepository
import com.uniface.service.CourseMaterialService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.mock.web.MockMultipartFile
import java.nio.file.Files
import java.nio.file.Paths
import java.util.*

class CourseMaterialServiceTest {

    private val materialRepo = mockk<CourseMaterialRepository>(relaxed = true)
    private val subjectRepo = mockk<SubjectRepository>()
    private val topicRepo = mockk<TopicRepository>()
    private val teacherRepo = mockk<TeacherRepository>()

    private val service = CourseMaterialService(materialRepo, subjectRepo, topicRepo, teacherRepo)

    @Test
    fun `uploadMaterial with PDF file infers PDF type and saves file`() {
        val subject = Subject("Algorithms", "CSE101").apply { id = 1L }
        val topic = Topic("Sorting", subject).apply { id = 10L }
        val teacher = Teacher(fullName = "Ali Valiyev", user = User(username = "ali_v"))
        val file = MockMultipartFile("file", "lecture1.pdf", "application/pdf", "PDF-DATA".toByteArray())

        every { subjectRepo.findById(1L) } returns Optional.of(subject)
        every { topicRepo.findById(10L) } returns Optional.of(topic)
        every { teacherRepo.findByUserUsername("ali_v") } returns teacher
        every { materialRepo.save(any()) } answers {
            firstArg<CourseMaterial>().apply { id = 100L }
        }

        val dto = service.uploadMaterial(
            subjectId = 1L,
            topicId = 10L,
            title = "1-Ma'ruza",
            description = "Saralash algoritmlari",
            type = null,
            externalUrl = null,
            file = file,
            uploaderUsername = "ali_v"
        )

        assertEquals(100L, dto.id)
        assertEquals(MaterialType.PDF, dto.type)
        assertEquals("lecture1.pdf", dto.fileName)
        assertEquals("/api/v1/materials/100/download", dto.downloadUrl)
        assertEquals("Sorting", dto.topicTitle)

        // Cleanup created test file
        val savedEntity = io.mockk.slot<CourseMaterial>()
        verify { materialRepo.save(capture(savedEntity)) }
        savedEntity.captured.filePath?.let { Files.deleteIfExists(Paths.get(it)) }
    }

    @Test
    fun `uploadMaterial with YouTube link infers VIDEO type`() {
        val subject = Subject("Algorithms", "CSE101").apply { id = 1L }

        every { subjectRepo.findById(1L) } returns Optional.of(subject)
        every { teacherRepo.findByUserUsername("admin") } returns null
        every { materialRepo.save(any()) } answers {
            firstArg<CourseMaterial>().apply { id = 101L }
        }

        val dto = service.uploadMaterial(
            subjectId = 1L,
            topicId = null,
            title = "Video dars",
            description = null,
            type = null,
            externalUrl = "https://youtu.be/dQw4w9WgXcQ",
            file = null,
            uploaderUsername = "admin"
        )

        assertEquals(MaterialType.VIDEO, dto.type)
        assertNull(dto.downloadUrl)
        assertEquals("https://youtu.be/dQw4w9WgXcQ", dto.externalUrl)
    }

    @Test
    fun `uploadMaterial throws when neither file nor url provided`() {
        assertThrows<IllegalArgumentException> {
            service.uploadMaterial(1L, null, "Test", null, null, null, null, "ali_v")
        }
    }

    @Test
    fun `uploadMaterial throws when topic belongs to another subject`() {
        val subject1 = Subject("Algorithms", "CSE101").apply { id = 1L }
        val subject2 = Subject("Databases", "CSE102").apply { id = 2L }
        val topic = Topic("SQL", subject2).apply { id = 20L }

        every { subjectRepo.findById(1L) } returns Optional.of(subject1)
        every { topicRepo.findById(20L) } returns Optional.of(topic)

        assertThrows<IllegalArgumentException> {
            service.uploadMaterial(1L, 20L, "Test", null, null, "https://example.com", null, "ali_v")
        }
    }

    @Test
    fun `deleteMaterial denies non-owner teacher`() {
        val owner = Teacher(fullName = "Owner", user = User(username = "owner_teacher"))
        val material = CourseMaterial(id = 5L, title = "Doc", uploadedBy = owner)

        every { materialRepo.findById(5L) } returns Optional.of(material)

        assertThrows<IllegalAccessException> {
            service.deleteMaterial(5L, "other_teacher", isAdmin = false)
        }
    }
}
