package com.uniface.entity.academic

import com.uniface.data.Role
import com.uniface.data.ScopeLevel
import jakarta.persistence.*

@Entity
@Table(
    name = "academic_workflow_templates",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_workflow_template_tenant_type",
            columnNames = ["tenant_id", "document_type", "active"]
        )
    ]
)
class WorkflowTemplate(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 64)
    var documentType: AcademicDocumentType,

    @Column(nullable = false, length = 200)
    var name: String,

    @Column(nullable = false)
    var active: Boolean = true,

    @OneToMany(mappedBy = "template", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("stepOrder ASC")
    var steps: MutableList<WorkflowStepDefinition> = mutableListOf()
)

@Entity
@Table(name = "academic_workflow_step_definitions")
class WorkflowStepDefinition(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    var template: WorkflowTemplate,

    @Column(name = "step_order", nullable = false)
    var stepOrder: Int,

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false, length = 64)
    var requiredRole: Role,

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_level", nullable = false, length = 32)
    var scopeLevel: ScopeLevel,

    @Column(name = "step_title", nullable = false, length = 150)
    var stepTitle: String
)
