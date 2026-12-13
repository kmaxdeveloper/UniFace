package com.uniface.academic.service

import com.uniface.config.Loggable
import com.uniface.data.AcademicRole
import com.uniface.data.Role
import com.uniface.data.ScopeLevel
import com.uniface.entity.User
import com.uniface.entity.academic.*
import com.uniface.repository.UserRepository
import com.uniface.repository.UserRoleAssignmentRepository
import com.uniface.repository.academic.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.*

@Service
class DocumentWorkflowService(
    private val documentRepository: AcademicDocumentRepository,
    private val templateRepository: WorkflowTemplateRepository,
    private val stepRepository: WorkflowStepRepository,
    private val approvalRecordRepository: ApprovalRecordRepository,
    private val userRepository: UserRepository,
    private val userRoleAssignmentRepository: UserRoleAssignmentRepository,
    private val signatureService: DocumentSignatureService,
    private val pdfQrStampService: PdfQrStampService
) {

    @Transactional
    @Loggable(action = "CREATE_ACADEMIC_DOCUMENT", category = "ACADEMIC_WORKFLOW")
    fun createDraft(
        authorUsername: String,
        tenantId: String,
        facultyId: Long?,
        departmentId: Long?,
        documentType: AcademicDocumentType,
        title: String,
        contentJson: String
    ): AcademicDocument {
        val author = getUserByUsername(authorUsername)
        val docCode = "DOC-${documentType.name.take(3)}-${UUID.randomUUID().toString().take(8).uppercase()}"
        val contentHash = signatureService.computeContentHash(tenantId, documentType.name, title, 1, contentJson)

        val document = AcademicDocument(
            documentCode = docCode,
            tenantId = tenantId,
            facultyId = facultyId,
            departmentId = departmentId,
            authorUserId = author.id ?: throw IllegalStateException("User ID null"),
            authorFullName = author.fullName.ifBlank { author.username },
            documentType = documentType,
            title = title,
            version = 1,
            contentJson = contentJson,
            contentHash = contentHash,
            status = AcademicDocumentStatus.DRAFT,
            currentStepOrder = 0,
            editLocked = false,
            immutable = false
        )
        return documentRepository.save(document)
    }

    @Transactional
    @Loggable(action = "UPDATE_ACADEMIC_DOCUMENT", category = "ACADEMIC_WORKFLOW")
    fun updateDraft(
        documentId: Long,
        title: String,
        contentJson: String
    ): AcademicDocument {
        val document = getDocument(documentId)
        if (document.immutable) {
            throw IllegalStateException("Tasdiqlangan hujjat o'zgarmas (IMMUTABLE) holatda")
        }
        if (document.editLocked) {
            throw IllegalStateException("Yuborilgan hujjat tahrirlash uchun qulflangan (LOCKED)")
        }

        val nextVersion = if (document.status == AcademicDocumentStatus.REJECTED) document.version + 1 else document.version
        document.title = title
        document.contentJson = contentJson
        document.version = nextVersion
        document.contentHash = signatureService.computeContentHash(
            document.tenantId, document.documentType.name, title, nextVersion, contentJson
        )
        document.updatedAt = Instant.now()
        return documentRepository.save(document)
    }

    @Transactional
    @Loggable(action = "SUBMIT_ACADEMIC_DOCUMENT", category = "ACADEMIC_WORKFLOW")
    fun submit(documentId: Long, actorUsername: String, comment: String? = null): AcademicDocument {
        val document = getDocument(documentId)
        if (document.immutable) {
            throw IllegalStateException("Hujjat allaqachon tasdiqlangan va o'zgarmas")
        }
        if (document.status == AcademicDocumentStatus.IN_REVIEW) {
            throw IllegalStateException("Hujjat allaqachon ko'rib chiqish jarayonida")
        }

        val actor = getUserByUsername(actorUsername)
        val template = getOrCreateDefaultTemplate(document.tenantId, document.documentType)

        // Oldingi bosqichlarni tozalab, shablon asosida yangi bosqichlar yaratamiz
        val existingSteps = stepRepository.findAllByDocumentIdOrderByStepOrderAsc(documentId)
        if (existingSteps.isNotEmpty()) {
            stepRepository.deleteAll(existingSteps)
        }

        val newSteps = template.steps.sortedBy { it.stepOrder }.map { def ->
            WorkflowStep(
                document = document,
                stepOrder = def.stepOrder,
                requiredRole = def.requiredRole,
                scopeLevel = def.scopeLevel,
                stepTitle = def.stepTitle,
                status = WorkflowStepStatus.PENDING
            )
        }
        stepRepository.saveAll(newSteps)

        val firstStepOrder = newSteps.minOfOrNull { it.stepOrder }
            ?: throw IllegalStateException("Workflow shablonida bosqichlar mavjud emas")

        document.status = AcademicDocumentStatus.IN_REVIEW
        document.editLocked = true
        document.currentStepOrder = firstStepOrder
        document.updatedAt = Instant.now()
        val savedDoc = documentRepository.save(document)

        appendApprovalRecord(
            document = savedDoc,
            stepOrder = 0,
            action = ApprovalAction.SUBMIT,
            actor = actor,
            actorRole = actor.role,
            comment = comment ?: "Hujjat tasdiqlash zanjiriga yuborildi"
        )

        return savedDoc
    }

    @Transactional
    @Loggable(action = "APPROVE_ACADEMIC_DOCUMENT", category = "ACADEMIC_WORKFLOW")
    fun approve(documentId: Long, actorUsername: String, comment: String? = null): AcademicDocument {
        val document = getDocument(documentId)
        if (document.status != AcademicDocumentStatus.IN_REVIEW || document.immutable) {
            throw IllegalStateException("Hujjat tasdiqlash bosqichida emas")
        }

        val actor = getUserByUsername(actorUsername)
        val steps = stepRepository.findAllByDocumentIdOrderByStepOrderAsc(documentId)
        val currentStep = steps.firstOrNull { it.stepOrder == document.currentStepOrder }
            ?: throw IllegalStateException("Joriy bosqich topilmadi: ${document.currentStepOrder}")

        val now = Instant.now()
        currentStep.status = WorkflowStepStatus.APPROVED
        currentStep.actedByUserId = actor.id
        currentStep.actedByName = actor.fullName.ifBlank { actor.username }
        currentStep.actedAt = now
        currentStep.comment = comment
        stepRepository.save(currentStep)

        val actorRole = resolveActorRoleForStep(actor, currentStep.requiredRole, document.tenantId)
        appendApprovalRecord(
            document = document,
            stepOrder = currentStep.stepOrder,
            action = ApprovalAction.APPROVE,
            actor = actor,
            actorRole = actorRole,
            comment = comment
        )

        val nextStep = steps.firstOrNull { it.stepOrder > currentStep.stepOrder && it.status == WorkflowStepStatus.PENDING }
        if (nextStep != null) {
            document.currentStepOrder = nextStep.stepOrder
            document.updatedAt = now
            return documentRepository.save(document)
        }

        // Barcha bosqichlar yakunlandi -> APPROVED & IMMUTABLE + QR PDF
        document.status = AcademicDocumentStatus.APPROVED
        document.immutable = true
        document.editLocked = true
        document.approvedAt = now
        document.updatedAt = now

        val allRecords = approvalRecordRepository.findAllByDocumentIdOrderByIdAsc(documentId)
        val stampedPdf = pdfQrStampService.generateStampedPdf(document, allRecords)
        document.pdfStoragePath = stampedPdf.storagePath
        document.pdfSha256Hash = stampedPdf.pdfSha256Hash

        return documentRepository.save(document)
    }

    @Transactional
    @Loggable(action = "REJECT_ACADEMIC_DOCUMENT", category = "ACADEMIC_WORKFLOW")
    fun reject(documentId: Long, actorUsername: String, reason: String): AcademicDocument {
        if (reason.isBlank()) {
            throw IllegalArgumentException("Rad etish sababi (izoh) majburiy")
        }

        val document = getDocument(documentId)
        if (document.status != AcademicDocumentStatus.IN_REVIEW || document.immutable) {
            throw IllegalStateException("Faqat ko'rib chiqilayotgan hujjatni rad etish mumkin")
        }

        val actor = getUserByUsername(actorUsername)
        val steps = stepRepository.findAllByDocumentIdOrderByStepOrderAsc(documentId)
        val currentStep = steps.firstOrNull { it.stepOrder == document.currentStepOrder }
            ?: throw IllegalStateException("Joriy bosqich topilmadi")

        val now = Instant.now()
        currentStep.status = WorkflowStepStatus.REJECTED
        currentStep.actedByUserId = actor.id
        currentStep.actedByName = actor.fullName.ifBlank { actor.username }
        currentStep.actedAt = now
        currentStep.comment = reason
        stepRepository.save(currentStep)

        val actorRole = resolveActorRoleForStep(actor, currentStep.requiredRole, document.tenantId)
        appendApprovalRecord(
            document = document,
            stepOrder = currentStep.stepOrder,
            action = ApprovalAction.REJECT,
            actor = actor,
            actorRole = actorRole,
            comment = reason
        )

        val previousStep = steps.lastOrNull { it.stepOrder < currentStep.stepOrder }
        if (previousStep != null) {
            previousStep.status = WorkflowStepStatus.PENDING
            previousStep.actedAt = null
            previousStep.actedByUserId = null
            previousStep.actedByName = null
            stepRepository.save(previousStep)
            document.currentStepOrder = previousStep.stepOrder
            document.status = AcademicDocumentStatus.IN_REVIEW
        } else {
            // 1-bosqich rad etilsa, muallifga qaytadi va tahrirlash ochiladi
            document.status = AcademicDocumentStatus.REJECTED
            document.editLocked = false
            document.currentStepOrder = 0
        }
        document.updatedAt = now
        return documentRepository.save(document)
    }

    @Transactional(readOnly = true)
    fun getDocumentDetails(documentId: Long): DocumentDetailsView {
        val doc = getDocument(documentId)
        val steps = stepRepository.findAllByDocumentIdOrderByStepOrderAsc(documentId)
        val records = approvalRecordRepository.findAllByDocumentIdOrderByIdAsc(documentId)
        val verification = signatureService.verifyChain(doc, records)
        return DocumentDetailsView(doc, steps, records, verification)
    }

    @Transactional(readOnly = true)
    fun verifyByDocumentCode(documentCode: String): PublicDocumentVerificationView {
        val doc = documentRepository.findByDocumentCode(documentCode)
            ?: throw NoSuchElementException("Hujjat topilmadi: $documentCode")
        val records = approvalRecordRepository.findAllByDocumentCodeOrderByIdAsc(documentCode)
        val chainResult = signatureService.verifyChain(doc, records)

        val pdfHashValid = if (doc.pdfStoragePath != null && doc.pdfSha256Hash != null) {
            try {
                val bytes = pdfQrStampService.readPdfBytes(doc.pdfStoragePath!!)
                signatureService.sha256Hex(bytes) == doc.pdfSha256Hash
            } catch (_: Exception) {
                false
            }
        } else {
            doc.status != AcademicDocumentStatus.APPROVED
        }

        return PublicDocumentVerificationView(
            documentCode = doc.documentCode,
            tenantId = doc.tenantId,
            documentType = doc.documentType.name,
            title = doc.title,
            version = doc.version,
            status = doc.status.name,
            authorFullName = doc.authorFullName,
            contentHash = doc.contentHash,
            pdfSha256Hash = doc.pdfSha256Hash,
            contentHashValid = chainResult.contentHashValid,
            chainValid = chainResult.chainValid,
            pdfHashValid = pdfHashValid,
            approvedAt = doc.approvedAt,
            approvals = records
        )
    }

    @Transactional
    fun saveTemplate(
        tenantId: String,
        documentType: AcademicDocumentType,
        name: String,
        stepInputs: List<WorkflowStepInput>
    ): WorkflowTemplate {
        val existing = templateRepository.findByTenantIdAndDocumentTypeAndActiveTrue(tenantId, documentType)
        if (existing != null) {
            existing.active = false
            templateRepository.save(existing)
        }

        val template = WorkflowTemplate(
            tenantId = tenantId,
            documentType = documentType,
            name = name,
            active = true
        )
        stepInputs.sortedBy { it.stepOrder }.forEach { input ->
            template.steps.add(
                WorkflowStepDefinition(
                    template = template,
                    stepOrder = input.stepOrder,
                    requiredRole = input.requiredRole,
                    scopeLevel = input.scopeLevel,
                    stepTitle = input.stepTitle
                )
            )
        }
        return templateRepository.save(template)
    }

    private fun getOrCreateDefaultTemplate(tenantId: String, documentType: AcademicDocumentType): WorkflowTemplate {
        templateRepository.findByTenantIdAndDocumentTypeAndActiveTrue(tenantId, documentType)?.let { return it }

        val defaultSteps = when (documentType) {
            AcademicDocumentType.GRADE_SHEET -> listOf(
                WorkflowStepInput(1, Role.ROLE_HEAD_OF_DEPARTMENT, ScopeLevel.DEPARTMENT, "Kafedra mudiri tasdig'i"),
                WorkflowStepInput(2, Role.ROLE_DEAN, ScopeLevel.FACULTY, "Fakultet dekani tasdig'i")
            )
            else -> listOf(
                WorkflowStepInput(1, Role.ROLE_HEAD_OF_DEPARTMENT, ScopeLevel.DEPARTMENT, "Kafedra mudiri tasdig'i"),
                WorkflowStepInput(2, Role.ROLE_DEAN, ScopeLevel.FACULTY, "Fakultet dekani tasdig'i"),
                WorkflowStepInput(3, Role.ROLE_ACADEMIC_AFFAIRS, ScopeLevel.INSTITUTION, "O'quv-uslubiy boshqarma tekshiruvi"),
                WorkflowStepInput(4, Role.ROLE_VICE_RECTOR, ScopeLevel.INSTITUTION, "Prorektor yakuniy tasdig'i")
            )
        }
        return saveTemplate(tenantId, documentType, "Standart $documentType zanjiri", defaultSteps)
    }

    private fun appendApprovalRecord(
        document: AcademicDocument,
        stepOrder: Int,
        action: ApprovalAction,
        actor: User,
        actorRole: Role,
        comment: String?
    ): ApprovalRecord {
        val docId = document.id ?: throw IllegalStateException("Document ID null")
        val previousHash = approvalRecordRepository.findTopByDocumentIdOrderByIdDesc(docId)?.approvalHash
            ?: DocumentSignatureService.GENESIS_HASH
        val now = Instant.now()
        val actorId = actor.id ?: throw IllegalStateException("Actor ID null")

        val approvalHash = signatureService.computeApprovalHash(
            documentCode = document.documentCode,
            documentVersion = document.version,
            stepOrder = stepOrder,
            action = action,
            actorUserId = actorId,
            actorRole = actorRole,
            contentHash = document.contentHash,
            previousApprovalHash = previousHash,
            timestampUtc = now
        )

        val position = AcademicRole.fromRole(actorRole)?.positionTitle ?: actorRole.name

        val record = ApprovalRecord(
            documentId = docId,
            documentCode = document.documentCode,
            documentVersion = document.version,
            stepOrder = stepOrder,
            action = action,
            actorUserId = actorId,
            actorUsername = actor.username,
            actorFullName = actor.fullName.ifBlank { actor.username },
            actorRole = actorRole,
            actorPosition = position,
            tenantId = document.tenantId,
            facultyId = document.facultyId,
            departmentId = document.departmentId,
            contentHash = document.contentHash,
            previousApprovalHash = previousHash,
            approvalHash = approvalHash,
            comment = comment,
            createdAtUtc = now
        )
        return approvalRecordRepository.save(record)
    }

    private fun resolveActorRoleForStep(actor: User, requiredRole: Role, tenantId: String): Role {
        val userId = actor.id ?: return actor.role
        val assignments = userRoleAssignmentRepository.findAllByUserIdAndTenantIdAndActiveTrue(userId, tenantId)
        return assignments.firstOrNull { it.role == requiredRole }?.role ?: actor.role
    }

    private fun getDocument(documentId: Long): AcademicDocument =
        documentRepository.findById(documentId)
            .orElseThrow { NoSuchElementException("Hujjat topilmadi: $documentId") }

    private fun getUserByUsername(username: String): User =
        userRepository.findByUsername(username)
            ?: throw NoSuchElementException("Foydalanuvchi topilmadi: $username")
}

data class WorkflowStepInput(
    val stepOrder: Int,
    val requiredRole: Role,
    val scopeLevel: ScopeLevel,
    val stepTitle: String
)

data class DocumentDetailsView(
    val document: AcademicDocument,
    val steps: List<WorkflowStep>,
    val approvalRecords: List<ApprovalRecord>,
    val chainVerification: ChainVerificationResult
)

data class PublicDocumentVerificationView(
    val documentCode: String,
    val tenantId: String,
    val documentType: String,
    val title: String,
    val version: Int,
    val status: String,
    val authorFullName: String,
    val contentHash: String,
    val pdfSha256Hash: String?,
    val contentHashValid: Boolean,
    val chainValid: Boolean,
    val pdfHashValid: Boolean,
    val approvedAt: Instant?,
    val approvals: List<ApprovalRecord>
)
