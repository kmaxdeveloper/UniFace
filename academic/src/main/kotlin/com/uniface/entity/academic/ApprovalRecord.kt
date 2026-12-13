package com.uniface.entity.academic

import com.uniface.data.Role
import jakarta.persistence.*
import java.time.Instant

/**
 * O'zgarmas (append-only) kriptografik tasdiqlash yozuvi (Non-repudiation).
 * Har bir yozuv hujjat contentHash'i va oldingi bosqich approvalHash'i bilan zanjirlanadi.
 */
@Entity
@Table(
    name = "academic_approval_records",
    indexes = [
        Index(name = "idx_approval_rec_doc", columnList = "document_id, id"),
        Index(name = "idx_approval_rec_code", columnList = "document_code")
    ]
)
class ApprovalRecord(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "document_id", nullable = false)
    val documentId: Long,

    @Column(name = "document_code", nullable = false, length = 64)
    val documentCode: String,

    @Column(name = "document_version", nullable = false)
    val documentVersion: Int,

    @Column(name = "step_order", nullable = false)
    val stepOrder: Int,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    val action: ApprovalAction,

    @Column(name = "actor_user_id", nullable = false)
    val actorUserId: Long,

    @Column(name = "actor_username", nullable = false, length = 100)
    val actorUsername: String,

    @Column(name = "actor_full_name", nullable = false, length = 200)
    val actorFullName: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 64)
    val actorRole: Role,

    @Column(name = "actor_position", nullable = false, length = 150)
    val actorPosition: String,

    @Column(name = "tenant_id", nullable = false, length = 64)
    val tenantId: String,

    @Column(name = "faculty_id")
    val facultyId: Long? = null,

    @Column(name = "department_id")
    val departmentId: Long? = null,

    @Column(name = "content_hash", nullable = false, length = 64)
    val contentHash: String,

    @Column(name = "previous_approval_hash", nullable = false, length = 64)
    val previousApprovalHash: String,

    @Column(name = "approval_hash", nullable = false, length = 64)
    val approvalHash: String,

    @Column(length = 1000)
    val comment: String? = null,

    @Column(name = "created_at_utc", nullable = false)
    val createdAtUtc: Instant = Instant.now()
)
