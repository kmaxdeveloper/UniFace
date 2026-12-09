package com.uniface.entity

import com.uniface.data.GradeType
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "grade_records")
class GradeRecord(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    var student: Student? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    var teacher: Teacher? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var gradeType: GradeType = GradeType.CURRENT,

    @Column(nullable = false)
    var score: Double = 0.0,

    @Column(nullable = false)
    var maxScore: Double = 100.0,

    @Column(nullable = false)
    var semester: Int = 1,

    @Column(columnDefinition = "TEXT")
    var comment: String? = null,

    @Column(nullable = false)
    var createdAt: LocalDateTime = LocalDateTime.now()
)
