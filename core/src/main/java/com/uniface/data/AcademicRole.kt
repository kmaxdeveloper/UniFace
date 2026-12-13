package com.uniface.data

/**
 * Tashkiliy ko'lam darajasi (RBAC Scope).
 */
enum class ScopeLevel {
    NONE,
    DEPARTMENT,
    FACULTY,
    INSTITUTION
}

/**
 * Akademik va hujjat aylanishi ruxsatlari.
 */
enum class AcademicPermission {
    DOC_CREATE,
    DOC_SUBMIT,
    DOC_APPROVE_DEPARTMENT,
    DOC_APPROVE_FACULTY,
    DOC_APPROVE_INSTITUTION,
    DOC_APPROVE_FINAL,
    DOC_REJECT,
    WORKLOAD_MANAGE,
    CURRICULUM_MANAGE,
    SYLLABUS_MANAGE,
    GRADE_SHEET_SIGN,
    ROLE_ASSIGN
}

/**
 * Akademik-ma'muriy rollar, ularning tashkiliy ko'lami va ruxsatlari.
 */
enum class AcademicRole(
    val role: Role,
    val scopeLevel: ScopeLevel,
    val positionTitle: String,
    val permissions: Set<AcademicPermission>
) {
    SUPER_ADMIN(
        role = Role.ROLE_SUPER_ADMIN,
        scopeLevel = ScopeLevel.INSTITUTION,
        positionTitle = "Super Administrator",
        permissions = AcademicPermission.entries.toSet()
    ),
    ADMIN(
        role = Role.ROLE_ADMIN,
        scopeLevel = ScopeLevel.INSTITUTION,
        positionTitle = "Tizim administratori",
        permissions = AcademicPermission.entries.toSet()
    ),
    TEACHER(
        role = Role.ROLE_TEACHER,
        scopeLevel = ScopeLevel.DEPARTMENT,
        positionTitle = "O'qituvchi",
        permissions = setOf(
            AcademicPermission.DOC_CREATE,
            AcademicPermission.DOC_SUBMIT,
            AcademicPermission.SYLLABUS_MANAGE,
            AcademicPermission.GRADE_SHEET_SIGN
        )
    ),
    HEAD_OF_DEPARTMENT(
        role = Role.ROLE_HEAD_OF_DEPARTMENT,
        scopeLevel = ScopeLevel.DEPARTMENT,
        positionTitle = "Kafedra mudiri",
        permissions = setOf(
            AcademicPermission.DOC_CREATE,
            AcademicPermission.DOC_SUBMIT,
            AcademicPermission.DOC_APPROVE_DEPARTMENT,
            AcademicPermission.DOC_REJECT,
            AcademicPermission.WORKLOAD_MANAGE,
            AcademicPermission.SYLLABUS_MANAGE
        )
    ),
    DEAN(
        role = Role.ROLE_DEAN,
        scopeLevel = ScopeLevel.FACULTY,
        positionTitle = "Fakultet dekani",
        permissions = setOf(
            AcademicPermission.DOC_CREATE,
            AcademicPermission.DOC_SUBMIT,
            AcademicPermission.DOC_APPROVE_FACULTY,
            AcademicPermission.DOC_REJECT,
            AcademicPermission.CURRICULUM_MANAGE,
            AcademicPermission.GRADE_SHEET_SIGN
        )
    ),
    VICE_DEAN(
        role = Role.ROLE_VICE_DEAN,
        scopeLevel = ScopeLevel.FACULTY,
        positionTitle = "Dekan o'rinbosari",
        permissions = setOf(
            AcademicPermission.DOC_APPROVE_FACULTY,
            AcademicPermission.DOC_REJECT,
            AcademicPermission.GRADE_SHEET_SIGN
        )
    ),
    ACADEMIC_AFFAIRS(
        role = Role.ROLE_ACADEMIC_AFFAIRS,
        scopeLevel = ScopeLevel.INSTITUTION,
        positionTitle = "O'quv-uslubiy boshqarma",
        permissions = setOf(
            AcademicPermission.DOC_APPROVE_INSTITUTION,
            AcademicPermission.DOC_REJECT,
            AcademicPermission.WORKLOAD_MANAGE,
            AcademicPermission.CURRICULUM_MANAGE
        )
    ),
    VICE_RECTOR(
        role = Role.ROLE_VICE_RECTOR,
        scopeLevel = ScopeLevel.INSTITUTION,
        positionTitle = "O'quv ishlari bo'yicha prorektor",
        permissions = setOf(
            AcademicPermission.DOC_APPROVE_FINAL,
            AcademicPermission.DOC_REJECT,
            AcademicPermission.WORKLOAD_MANAGE,
            AcademicPermission.CURRICULUM_MANAGE,
            AcademicPermission.ROLE_ASSIGN
        )
    ),
    RECTOR(
        role = Role.ROLE_RECTOR,
        scopeLevel = ScopeLevel.INSTITUTION,
        positionTitle = "Rektor",
        permissions = AcademicPermission.entries.toSet()
    );

    companion object {
        fun fromRole(role: Role): AcademicRole? {
            if (role == Role.ROLE_DECAN) return DEAN
            return entries.firstOrNull { it.role == role }
        }
    }
}
