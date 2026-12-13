package com.uniface.repository.academic

import com.uniface.entity.academic.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface WorkflowTemplateRepository : JpaRepository<WorkflowTemplate, Long> {
    fun findByTenantIdAndDocumentTypeAndActiveTrue(
        tenantId: String,
        documentType: AcademicDocumentType
    ): WorkflowTemplate?
}

@Repository
interface AcademicDocumentRepository : JpaRepository<AcademicDocument, Long> {
    fun findByDocumentCode(documentCode: String): AcademicDocument?
    fun findAllByTenantIdOrderByCreatedAtDesc(tenantId: String): List<AcademicDocument>
    fun findAllByAuthorUserIdOrderByCreatedAtDesc(authorUserId: Long): List<AcademicDocument>
    fun findAllByTenantIdAndStatusOrderByCreatedAtDesc(
        tenantId: String,
        status: AcademicDocumentStatus
    ): List<AcademicDocument>
}

@Repository
interface WorkflowStepRepository : JpaRepository<WorkflowStep, Long> {
    fun findAllByDocumentIdOrderByStepOrderAsc(documentId: Long): List<WorkflowStep>
    fun findByDocumentIdAndStepOrder(documentId: Long, stepOrder: Int): WorkflowStep?
}

@Repository
interface ApprovalRecordRepository : JpaRepository<ApprovalRecord, Long> {
    fun findAllByDocumentIdOrderByIdAsc(documentId: Long): List<ApprovalRecord>
    fun findTopByDocumentIdOrderByIdDesc(documentId: Long): ApprovalRecord?
    fun findAllByDocumentCodeOrderByIdAsc(documentCode: String): List<ApprovalRecord>
}
