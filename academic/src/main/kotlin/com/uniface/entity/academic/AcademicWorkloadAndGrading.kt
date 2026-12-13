package com.uniface.entity.academic

import com.uniface.entity.Student
import com.uniface.entity.StudentGroup
import com.uniface.entity.Subject
import com.uniface.entity.Teacher
import jakarta.persistence.*

@Entity
@Table(name = "academic_syllabi")
class Syllabus(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(name = "faculty_id")
    var facultyId: Long? = null,

    @Column(name = "department_id")
    var departmentId: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    var semester: AcademicSemester,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_teacher_id")
    var authorTeacher: Teacher? = null,

    @Column(nullable = false, length = 250)
    var title: String,

    @Column(columnDefinition = "TEXT")
    var objectives: String? = null,

    @Column(name = "approval_document_id")
    var approvalDocumentId: Long? = null,

    @OneToMany(mappedBy = "syllabus", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("weekNumber ASC")
    var topics: MutableList<SyllabusTopic> = mutableListOf()
)

@Entity
@Table(name = "academic_syllabus_topics")
class SyllabusTopic(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "syllabus_id", nullable = false)
    var syllabus: Syllabus,

    @Column(name = "week_number", nullable = false)
    var weekNumber: Int,

    @Column(nullable = false, length = 250)
    var title: String,

    @Column(name = "lesson_type", nullable = false, length = 32)
    var lessonType: String = "LECTURE", // LECTURE, PRACTICE, LAB

    @Column(nullable = false)
    var hours: Int = 2,

    @Column(columnDefinition = "TEXT")
    var description: String? = null
)

/**
 * O'qituvchi o'quv yuklamasi (:Matrix jadval tuzish moduli uchun tayyor).
 */
@Entity
@Table(
    name = "academic_teaching_assignments",
    indexes = [
        Index(name = "idx_teach_assign_tenant_sem", columnList = "tenant_id, semester_id"),
        Index(name = "idx_teach_assign_teacher", columnList = "teacher_id")
    ]
)
class TeachingAssignment(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(name = "faculty_id")
    var facultyId: Long? = null,

    @Column(name = "department_id")
    var departmentId: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    var semester: AcademicSemester,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    var teacher: Teacher,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    var group: StudentGroup? = null,

    @Column(name = "patok_name", length = 120)
    var patokName: String? = null,

    @Column(name = "lecture_hours", nullable = false)
    var lectureHours: Int = 0,

    @Column(name = "practice_hours", nullable = false)
    var practiceHours: Int = 0,

    @Column(name = "lab_hours", nullable = false)
    var labHours: Int = 0,

    @Column(name = "approval_document_id")
    var approvalDocumentId: Long? = null,

    @Column(nullable = false)
    var approved: Boolean = false
) {
    fun totalHours(): Int = lectureHours + practiceHours + labHours
}

/**
 * 100 ballik baholash tizimi va GPA yozuvi.
 */
@Entity
@Table(
    name = "academic_grade_entries",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_grade_entry_student_subject_sem",
            columnNames = ["tenant_id", "student_id", "subject_id", "semester_id"]
        )
    ]
)
class AcademicGradeEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    var semester: AcademicSemester,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    var student: Student,

    @Column(nullable = false)
    var credits: Int = 4,

    @Column(name = "current_score", nullable = false)
    var currentScore: Double = 0.0, // Joriy nazorat (0..30)

    @Column(name = "midterm_score", nullable = false)
    var midtermScore: Double = 0.0, // Oraliq nazorat (0..20)

    @Column(name = "final_score", nullable = false)
    var finalScore: Double = 0.0,   // Yakuniy nazorat (0..50)

    @Column(name = "total_score", nullable = false)
    var totalScore: Double = 0.0,   // Jami (0..100)

    @Column(name = "letter_grade", nullable = false, length = 8)
    var letterGrade: String = "F",

    @Column(name = "grade_point", nullable = false)
    var gradePoint: Double = 0.0,   // 0.0 .. 4.0 (yoki 5.0 shkalaga mos)

    @Column(name = "approval_document_id")
    var approvalDocumentId: Long? = null
) {
    fun recalculate() {
        val sum = (currentScore + midtermScore + finalScore).coerceIn(0.0, 100.0)
        totalScore = sum
        val (letter, point) = when {
            sum >= 90.0 -> "A" to 4.0
            sum >= 85.0 -> "A-" to 3.7
            sum >= 80.0 -> "B+" to 3.3
            sum >= 75.0 -> "B" to 3.0
            sum >= 70.0 -> "B-" to 2.7
            sum >= 65.0 -> "C+" to 2.3
            sum >= 60.0 -> "C" to 2.0
            sum >= 55.0 -> "D" to 1.0
            else -> "F" to 0.0
        }
        letterGrade = letter
        gradePoint = point
    }
}
