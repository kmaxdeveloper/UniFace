package com.uniface.academic.controller

import com.uniface.academic.service.AcademicManagementService
import com.uniface.academic.service.GpaSummary
import com.uniface.entity.academic.AcademicGradeEntry
import com.uniface.entity.academic.AcademicSemester
import com.uniface.entity.academic.AcademicYear
import com.uniface.entity.academic.TeachingAssignment
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@RestController
@RequestMapping("/api/v1/academic/structure")
class AcademicStructureController(
    private val academicService: AcademicManagementService
) {

    @PostMapping("/years")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACADEMIC_AFFAIRS', 'ROLE_VICE_RECTOR', 'ROLE_RECTOR')")
    fun createYear(@RequestBody req: CreateYearRequest): ResponseEntity<AcademicYear> =
        ResponseEntity.ok(academicService.createAcademicYear(req.tenantId, req.code, req.startDate, req.endDate))

    @PostMapping("/semesters")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACADEMIC_AFFAIRS', 'ROLE_VICE_RECTOR', 'ROLE_RECTOR')")
    fun createSemester(@RequestBody req: CreateSemesterRequest): ResponseEntity<AcademicSemester> =
        ResponseEntity.ok(
            academicService.createSemester(
                req.tenantId, req.academicYearId, req.semesterNumber, req.name, req.startDate, req.endDate
            )
        )

    @PostMapping("/workloads")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_HEAD_OF_DEPARTMENT', 'ROLE_DEAN', 'ROLE_ACADEMIC_AFFAIRS')")
    fun createTeachingAssignment(@RequestBody req: CreateTeachingAssignmentRequest): ResponseEntity<TeachingAssignment> =
        ResponseEntity.ok(
            academicService.createTeachingAssignment(
                tenantId = req.tenantId,
                semesterId = req.semesterId,
                teacherId = req.teacherId,
                subjectId = req.subjectId,
                facultyId = req.facultyId,
                departmentId = req.departmentId,
                patokName = req.patokName,
                lectureHours = req.lectureHours,
                practiceHours = req.practiceHours,
                labHours = req.labHours
            )
        )

    @PostMapping("/grades")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_TEACHER', 'ROLE_HEAD_OF_DEPARTMENT', 'ROLE_DEAN')")
    fun recordGrade(@RequestBody req: RecordGradeRequest): ResponseEntity<AcademicGradeEntry> =
        ResponseEntity.ok(
            academicService.recordGrade(
                tenantId = req.tenantId,
                semesterId = req.semesterId,
                subjectId = req.subjectId,
                studentId = req.studentId,
                credits = req.credits,
                currentScore = req.currentScore,
                midtermScore = req.midtermScore,
                finalScore = req.finalScore
            )
        )

    @GetMapping("/gpa/{studentId}")
    @PreAuthorize("isAuthenticated()")
    fun getGpa(
        @PathVariable studentId: String,
        @RequestParam(defaultValue = "default") tenantId: String,
        @RequestParam(required = false) semesterId: Long?
    ): ResponseEntity<GpaSummary> =
        ResponseEntity.ok(academicService.calculateStudentGpa(tenantId, studentId, semesterId))
}

data class CreateYearRequest(
    val tenantId: String = "default",
    val code: String,
    val startDate: LocalDate,
    val endDate: LocalDate
)

data class CreateSemesterRequest(
    val tenantId: String = "default",
    val academicYearId: Long,
    val semesterNumber: Int,
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate
)

data class CreateTeachingAssignmentRequest(
    val tenantId: String = "default",
    val semesterId: Long,
    val teacherId: Long,
    val subjectId: Long,
    val facultyId: Long? = null,
    val departmentId: Long? = null,
    val patokName: String? = null,
    val lectureHours: Int = 0,
    val practiceHours: Int = 0,
    val labHours: Int = 0
)

data class RecordGradeRequest(
    val tenantId: String = "default",
    val semesterId: Long,
    val subjectId: Long,
    val studentId: String,
    val credits: Int = 4,
    val currentScore: Double,
    val midtermScore: Double,
    val finalScore: Double
)
