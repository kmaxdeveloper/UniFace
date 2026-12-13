package com.uniface.entity.academic

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(
    name = "academic_documents",
    indexes = [
        Index(name = "idx_acad_doc_code", columnList = "document_code", unique = true),
        Index(name = "idx_acad_doc_tenant_status", columnList = "tenant_id, status"),
        Index(name = "idx_acad_doc_scope", columnList = "tenant_id, faculty_id, department_id")
    ]
)
class AcademicDocument(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "document_code", nullable = false, unique = true, length = 64)
    var documentCode: String,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(name = "faculty_id")
    var facultyId: Long? = null,

    @Column(name = "department_id")
    var departmentId: Long? = null,

    @Column(name = "author_user_id", nullable = false)
    var authorUserId: Long,

    @Column(name = "author_full_name", nullable = false, length = 200)
    var authorFullName: String = "",

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 64)
    var documentType: AcademicDocumentType,

    @Column(nullable = false, length = 300)
    var title: String,

    @Column(nullable = false)
    var version: Int = 1,

    @Column(name = "content_json", columnDefinition = "TEXT", nullable = false)
    var contentJson: String = "{}",

    @Column(name = "content_hash", nullable = false, length = 64)
    var contentHash: String = "",

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var status: AcademicDocumentStatus = AcademicDocumentStatus.DRAFT,

    @Column(name = "current_step_order", nullable = false)
    var currentStepOrder: Int = 0,

    @Column(name = "edit_locked", nullable = false)
    var editLocked: Boolean = false,

    @Column(name = "immutable_flag", nullable = false)
    var immutable: Boolean = false,

    @Column(name = "pdf_storage_path", length = 500)
    var pdfStoragePath: String? = null,

    @Column(name = "pdf_sha256_hash", length = 64)
    var pdfSha256Hash: String? = null,

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),

    @Column(name = "approved_at")
    var approvedAt: Instant? = null
)
