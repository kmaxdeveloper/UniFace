package com.uniface.entity.academic

import com.uniface.entity.Subject
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(
    name = "academic_years",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_acad_year_tenant_code", columnNames = ["tenant_id", "code"])
    ]
)
class AcademicYear(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(nullable = false, length = 32)
    var code: String, // Masalan: "2026-2027"

    @Column(name = "start_date", nullable = false)
    var startDate: LocalDate,

    @Column(name = "end_date", nullable = false)
    var endDate: LocalDate,

    @Column(nullable = false)
    var active: Boolean = true
)

@Entity
@Table(name = "academic_semesters")
class AcademicSemester(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    var academicYear: AcademicYear,

    @Column(name = "semester_number", nullable = false)
    var semesterNumber: Int, // 1 = Kuzgi, 2 = Bahorgi

    @Column(nullable = false, length = 100)
    var name: String,

    @Column(name = "start_date", nullable = false)
    var startDate: LocalDate,

    @Column(name = "end_date", nullable = false)
    var endDate: LocalDate,

    @Column(nullable = false)
    var active: Boolean = true
)

@Entity
@Table(name = "academic_curricula")
class AcademicCurriculum(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(name = "faculty_id")
    var facultyId: Long? = null,

    @Column(name = "department_id")
    var departmentId: Long? = null,

    @Column(nullable = false, length = 200)
    var programName: String, // Yo'nalish nomi

    @Column(nullable = false, length = 64)
    var programCode: String, // Masalan: "60610200"

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    var academicYear: AcademicYear,

    @Column(name = "approval_document_id")
    var approvalDocumentId: Long? = null,

    @OneToMany(mappedBy = "curriculum", cascade = [CascadeType.ALL], orphanRemoval = true)
    var subjects: MutableList<CurriculumSubject> = mutableListOf()
)

@Entity
@Table(name = "academic_curriculum_subjects")
class CurriculumSubject(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curriculum_id", nullable = false)
    var curriculum: AcademicCurriculum,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject,

    @Column(name = "semester_number", nullable = false)
    var semesterNumber: Int,

    @Column(nullable = false)
    var credits: Int = 4,

    @Column(name = "lecture_hours", nullable = false)
    var lectureHours: Int = 30,

    @Column(name = "practice_hours", nullable = false)
    var practiceHours: Int = 15,

    @Column(name = "lab_hours", nullable = false)
    var labHours: Int = 15,

    @Column(name = "self_study_hours", nullable = false)
    var selfStudyHours: Int = 60,

    @Column(nullable = false)
    var mandatory: Boolean = true
)
