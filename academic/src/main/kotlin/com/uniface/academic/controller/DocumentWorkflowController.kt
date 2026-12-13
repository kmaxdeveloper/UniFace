package com.uniface.academic.controller

import com.uniface.academic.service.DocumentDetailsView
import com.uniface.academic.service.DocumentWorkflowService
import com.uniface.academic.service.PdfQrStampService
import com.uniface.academic.service.WorkflowStepInput
import com.uniface.entity.academic.AcademicDocument
import com.uniface.entity.academic.AcademicDocumentType
import com.uniface.entity.academic.WorkflowTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/academic/documents")
class DocumentWorkflowController(
    private val workflowService: DocumentWorkflowService,
    private val pdfQrStampService: PdfQrStampService
) {

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    fun createDraft(
        @RequestBody request: CreateDocumentRequest,
        authentication: Authentication
    ): ResponseEntity<AcademicDocument> {
        val doc = workflowService.createDraft(
            authorUsername = authentication.name,
            tenantId = request.tenantId,
            facultyId = request.facultyId,
            departmentId = request.departmentId,
            documentType = request.documentType,
            title = request.title,
            contentJson = request.contentJson
        )
        return ResponseEntity.ok(doc)
    }

    @PutMapping("/{id}")
    @PreAuthorize("@workflowAccess.canSubmitDocument(#id, authentication)")
    fun updateDraft(
        @PathVariable id: Long,
        @RequestBody request: UpdateDocumentRequest
    ): ResponseEntity<AcademicDocument> {
        return ResponseEntity.ok(workflowService.updateDraft(id, request.title, request.contentJson))
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@workflowAccess.canSubmitDocument(#id, authentication)")
    fun submit(
        @PathVariable id: Long,
        @RequestBody(required = false) request: ActionCommentRequest?,
        authentication: Authentication
    ): ResponseEntity<AcademicDocument> {
        return ResponseEntity.ok(workflowService.submit(id, authentication.name, request?.comment))
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@workflowAccess.canActOnDocument(#id, authentication)")
    fun approve(
        @PathVariable id: Long,
        @RequestBody(required = false) request: ActionCommentRequest?,
        authentication: Authentication
    ): ResponseEntity<AcademicDocument> {
        return ResponseEntity.ok(workflowService.approve(id, authentication.name, request?.comment))
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@workflowAccess.canActOnDocument(#id, authentication)")
    fun reject(
        @PathVariable id: Long,
        @RequestBody request: RejectDocumentRequest,
        authentication: Authentication
    ): ResponseEntity<AcademicDocument> {
        return ResponseEntity.ok(workflowService.reject(id, authentication.name, request.reason))
    }

    @GetMapping("/{id}")
    @PreAuthorize("@workflowAccess.canViewDocument(#id, authentication)")
    fun getDetails(@PathVariable id: Long): ResponseEntity<DocumentDetailsView> {
        return ResponseEntity.ok(workflowService.getDocumentDetails(id))
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("@workflowAccess.canViewDocument(#id, authentication)")
    fun downloadStampedPdf(@PathVariable id: Long): ResponseEntity<ByteArray> {
        val details = workflowService.getDocumentDetails(id)
        val path = details.document.pdfStoragePath
            ?: throw IllegalStateException("Hujjat hali to'liq tasdiqlanmagan yoki PDF generatsiya qilinmagan")
        val bytes = pdfQrStampService.readPdfBytes(path)
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"${details.document.documentCode}.pdf\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(bytes)
    }

    @PostMapping("/templates")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_RECTOR', 'ROLE_VICE_RECTOR', 'ROLE_ACADEMIC_AFFAIRS')")
    fun saveTemplate(@RequestBody request: SaveWorkflowTemplateRequest): ResponseEntity<WorkflowTemplate> {
        val saved = workflowService.saveTemplate(
            tenantId = request.tenantId,
            documentType = request.documentType,
            name = request.name,
            stepInputs = request.steps
        )
        return ResponseEntity.ok(saved)
    }
}

data class CreateDocumentRequest(
    val tenantId: String = "default",
    val facultyId: Long? = null,
    val departmentId: Long? = null,
    val documentType: AcademicDocumentType,
    val title: String,
    val contentJson: String
)

data class UpdateDocumentRequest(
    val title: String,
    val contentJson: String
)

data class ActionCommentRequest(
    val comment: String? = null
)

data class RejectDocumentRequest(
    val reason: String
)

data class SaveWorkflowTemplateRequest(
    val tenantId: String = "default",
    val documentType: AcademicDocumentType,
    val name: String,
    val steps: List<WorkflowStepInput>
)
