package com.uniface.academic

import com.uniface.academic.security.WorkflowAccessEvaluator
import com.uniface.academic.service.DocumentSignatureService
import com.uniface.academic.service.PdfQrStampService
import com.uniface.data.Role
import com.uniface.data.ScopeLevel
import com.uniface.entity.User
import com.uniface.entity.UserRoleAssignment
import com.uniface.entity.academic.*
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import com.uniface.repository.academic.AcademicDocumentRepository
import com.uniface.repository.academic.WorkflowStepRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import java.nio.file.Path
import java.time.Instant
import java.util.*

class DocumentWorkflowAndSignatureTest {

    private val signatureService = DocumentSignatureService("Test_Secret_Key_For_Unit_Tests_2026")

    @Test
    fun `canonical content hash and chained approval hash verify cleanly and detect tampering`() {
        val contentJson = """{"hours": 120, "subject": "Algorithms"}"""
        val contentHash = signatureService.computeContentHash(
            tenantId = "tatu",
            documentType = AcademicDocumentType.WORKLOAD.name,
            title = "2026-2027 Yuklama",
            version = 1,
            contentJson = contentJson
        )

        val doc = AcademicDocument(
            id = 1L,
            documentCode = "DOC-WOR-12345678",
            tenantId = "tatu",
            facultyId = 10L,
            departmentId = 20L,
            authorUserId = 100L,
            authorFullName = "Ali Valiyev",
            documentType = AcademicDocumentType.WORKLOAD,
            title = "2026-2027 Yuklama",
            version = 1,
            contentJson = contentJson,
            contentHash = contentHash,
            status = AcademicDocumentStatus.APPROVED
        )

        val t1 = Instant.parse("2026-12-10T08:00:00Z")
        val h1 = signatureService.computeApprovalHash(
            doc.documentCode, 1, 0, ApprovalAction.SUBMIT, 100L, Role.ROLE_TEACHER,
            contentHash, DocumentSignatureService.GENESIS_HASH, t1
        )
        val r1 = ApprovalRecord(
            id = 1L, documentId = 1L, documentCode = doc.documentCode, documentVersion = 1,
            stepOrder = 0, action = ApprovalAction.SUBMIT, actorUserId = 100L, actorUsername = "ali",
            actorFullName = "Ali Valiyev", actorRole = Role.ROLE_TEACHER, actorPosition = "O'qituvchi",
            tenantId = "tatu", facultyId = 10L, departmentId = 20L,
            contentHash = contentHash, previousApprovalHash = DocumentSignatureService.GENESIS_HASH,
            approvalHash = h1, comment = "Yuborildi", createdAtUtc = t1
        )

        val t2 = Instant.parse("2026-12-10T09:00:00Z")
        val h2 = signatureService.computeApprovalHash(
            doc.documentCode, 1, 1, ApprovalAction.APPROVE, 101L, Role.ROLE_HEAD_OF_DEPARTMENT,
            contentHash, h1, t2
        )
        val r2 = ApprovalRecord(
            id = 2L, documentId = 1L, documentCode = doc.documentCode, documentVersion = 1,
            stepOrder = 1, action = ApprovalAction.APPROVE, actorUserId = 101L, actorUsername = "mudir",
            actorFullName = "Karim Karimov", actorRole = Role.ROLE_HEAD_OF_DEPARTMENT,
            actorPosition = "Kafedra mudiri", tenantId = "tatu", facultyId = 10L, departmentId = 20L,
            contentHash = contentHash, previousApprovalHash = h1, approvalHash = h2,
            comment = "Tasdiqlandi", createdAtUtc = t2
        )

        val validResult = signatureService.verifyChain(doc, listOf(r1, r2))
        assertTrue(validResult.contentHashValid)
        assertTrue(validResult.chainValid)
        assertNull(validResult.brokenAtRecordId)

        // Tamper with contentJson
        doc.contentJson = """{"hours": 999, "subject": "Algorithms"}"""
        val tamperedDocResult = signatureService.verifyChain(doc, listOf(r1, r2))
        assertFalse(tamperedDocResult.contentHashValid)
        assertFalse(tamperedDocResult.chainValid)
    }

    @Test
    fun `pdf qr stamp service generates pdf with valid sha256 and qr footer`(@TempDir tempDir: Path) {
        val pdfService = PdfQrStampService(
            signatureService = signatureService,
            verifyBaseUrl = "https://timora.uz/verify/",
            storageDir = tempDir.toString()
        )
        val contentJson = """{"subject": "Kotlin Backend", "credits": 5}"""
        val contentHash = signatureService.computeContentHash("tatu", "SYLLABUS", "Kotlin Syllabus", 1, contentJson)
        val doc = AcademicDocument(
            id = 5L,
            documentCode = "DOC-SYL-ABCDEF12",
            tenantId = "tatu",
            authorUserId = 1L,
            authorFullName = "Sardorbek",
            documentType = AcademicDocumentType.SYLLABUS,
            title = "Kotlin Syllabus",
            version = 1,
            contentJson = contentJson,
            contentHash = contentHash,
            status = AcademicDocumentStatus.APPROVED,
            immutable = true
        )

        val result = pdfService.generateStampedPdf(doc, emptyList())
        assertTrue(result.pdfBytes.isNotEmpty())
        assertEquals(64, result.pdfSha256Hash.length)
        assertEquals("https://timora.uz/verify/DOC-SYL-ABCDEF12", result.verifyUrl)
        assertEquals(result.pdfSha256Hash, signatureService.sha256Hex(pdfService.readPdfBytes(result.storagePath)))
    }

    @Test
    fun `workflow access evaluator enforces departmentId and facultyId scope`() {
        val userRepo = mockk<UserRepository>()
        val uraRepo = mockk<UserRoleAssignmentRepository>()
        val docRepo = mockk<AcademicDocumentRepository>()
        val stepRepo = mockk<WorkflowStepRepository>()

        val evaluator = WorkflowAccessEvaluator(userRepo, uraRepo, docRepo, stepRepo)

        val hodUser = User(id = 10L, username = "hod_di", fullName = "Kafedra Mudiri", role = Role.ROLE_TEACHER)
        val doc = AcademicDocument(
            id = 50L, documentCode = "DOC-1", tenantId = "tatu",
            facultyId = 1L, departmentId = 20L, authorUserId = 99L,
            documentType = AcademicDocumentType.WORKLOAD, title = "Test",
            status = AcademicDocumentStatus.IN_REVIEW, currentStepOrder = 1
        )
        val step = WorkflowStep(
            id = 1L, document = doc, stepOrder = 1,
            requiredRole = Role.ROLE_HEAD_OF_DEPARTMENT,
            scopeLevel = ScopeLevel.DEPARTMENT, stepTitle = "Kafedra"
        )

        every { userRepo.findByUsername("hod_di") } returns hodUser
        every { docRepo.findById(50L) } returns Optional.of(doc)
        every { stepRepo.findByDocumentIdAndStepOrder(50L, 1) } returns step

        val auth = UsernamePasswordAuthenticationToken("hod_di", "pass", emptyList())

        // Boshqa kafedra (departmentId = 99) -> rad etilishi kerak
        every { uraRepo.findAllByUserIdAndActiveTrue(10L) } returns listOf(
            UserRoleAssignment(id = 1L, user = hodUser, role = Role.ROLE_HEAD_OF_DEPARTMENT, tenantId = "tatu", facultyId = 1L, departmentId = 99L)
        )
        assertFalse(evaluator.canActOnDocument(50L, auth))

        // O'z kafedrasi (departmentId = 20) -> ruxsat berilishi kerak
        every { uraRepo.findAllByUserIdAndActiveTrue(10L) } returns listOf(
            UserRoleAssignment(id = 1L, user = hodUser, role = Role.ROLE_HEAD_OF_DEPARTMENT, tenantId = "tatu", facultyId = 1L, departmentId = 20L)
        )
        assertTrue(evaluator.canActOnDocument(50L, auth))
    }
}
