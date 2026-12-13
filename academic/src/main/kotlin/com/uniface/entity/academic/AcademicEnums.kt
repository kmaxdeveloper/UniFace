package com.uniface.entity.academic

enum class AcademicDocumentType {
    WORKLOAD,
    SYLLABUS,
    CURRICULUM,
    INDIVIDUAL_PLAN,
    GRADE_SHEET
}

enum class AcademicDocumentStatus {
    DRAFT,
    IN_REVIEW,
    REJECTED,
    APPROVED
}

enum class WorkflowStepStatus {
    PENDING,
    APPROVED,
    REJECTED,
    SKIPPED
}

enum class ApprovalAction {
    SUBMIT,
    APPROVE,
    REJECT
}
