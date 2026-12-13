package com.uniface.repository.academic

import com.uniface.entity.academic.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AcademicYearRepository : JpaRepository<AcademicYear, Long> {
    fun findByTenantIdAndActiveTrue(tenantId: String): AcademicYear?
    fun findAllByTenantId(tenantId: String): List<AcademicYear>
}

@Repository
interface AcademicSemesterRepository : JpaRepository<AcademicSemester, Long> {
    fun findAllByTenantIdAndAcademicYearId(tenantId: String, academicYearId: Long): List<AcademicSemester>
    fun findByTenantIdAndActiveTrue(tenantId: String): AcademicSemester?
}

@Repository
interface AcademicCurriculumRepository : JpaRepository<AcademicCurriculum, Long> {
    fun findAllByTenantId(tenantId: String): List<AcademicCurriculum>
}

@Repository
interface SyllabusRepository : JpaRepository<Syllabus, Long> {
    fun findAllByTenantIdAndSemesterId(tenantId: String, semesterId: Long): List<Syllabus>
}

@Repository
interface TeachingAssignmentRepository : JpaRepository<TeachingAssignment, Long> {
    fun findAllByTenantIdAndSemesterId(tenantId: String, semesterId: Long): List<TeachingAssignment>
    fun findAllByTenantIdAndTeacherIdAndSemesterId(
        tenantId: String,
        teacherId: Long,
        semesterId: Long
    ): List<TeachingAssignment>
    fun findAllByTenantIdAndApprovedTrue(tenantId: String): List<TeachingAssignment>
}

@Repository
interface AcademicGradeEntryRepository : JpaRepository<AcademicGradeEntry, Long> {
    fun findAllByTenantIdAndStudentStudentIdAndSemesterId(
        tenantId: String,
        studentId: String,
        semesterId: Long
    ): List<AcademicGradeEntry>
    fun findAllByTenantIdAndStudentStudentId(tenantId: String, studentId: String): List<AcademicGradeEntry>
}
