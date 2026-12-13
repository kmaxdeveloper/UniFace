package com.uniface.entity.academic

import com.uniface.data.Role
import com.uniface.data.ScopeLevel
import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(
    name = "academic_workflow_steps",
    indexes = [
        Index(name = "idx_wf_step_doc_order", columnList = "document_id, step_order")
    ]
)
class WorkflowStep(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    var document: AcademicDocument,

    @Column(name = "step_order", nullable = false)
    var stepOrder: Int,

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false, length = 64)
    var requiredRole: Role,

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_level", nullable = false, length = 32)
    var scopeLevel: ScopeLevel,

    @Column(name = "step_title", nullable = false, length = 150)
    var stepTitle: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var status: WorkflowStepStatus = WorkflowStepStatus.PENDING,

    @Column(name = "acted_by_user_id")
    var actedByUserId: Long? = null,

    @Column(name = "acted_by_name", length = 200)
    var actedByName: String? = null,

    @Column(name = "acted_at")
    var actedAt: Instant? = null,

    @Column(length = 1000)
    var comment: String? = null
)
