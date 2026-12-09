package com.uniface.entity

import com.uniface.data.SubmissionStatus
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(
    name = "assignment_submissions",
    uniqueConstraints = [UniqueConstraint(columnNames = ["assignment_id", "student_id"])]
)
class AssignmentSubmission(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id", nullable = false)
    var assignment: Assignment? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    var student: Student? = null,

    @Column(columnDefinition = "TEXT")
    var answerText: String? = null,

    var filePath: String? = null,
    var fileName: String? = null,
    var fileSize: Long? = null,

    @Column(nullable = false)
    var submittedAt: LocalDateTime = LocalDateTime.now(),

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: SubmissionStatus = SubmissionStatus.SUBMITTED,

    var score: Double? = null,

    @Column(columnDefinition = "TEXT")
    var feedback: String? = null,

    var gradedAt: LocalDateTime? = null
)
