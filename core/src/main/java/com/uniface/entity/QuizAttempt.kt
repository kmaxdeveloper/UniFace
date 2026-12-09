package com.uniface.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "quiz_attempts")
class QuizAttempt(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    var quiz: Quiz? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    var student: Student? = null,

    @Column(nullable = false)
    var startedAt: LocalDateTime = LocalDateTime.now(),

    var submittedAt: LocalDateTime? = null,

    @Column(nullable = false)
    var score: Double = 0.0,

    @Column(nullable = false)
    var maxScore: Double = 0.0,

    @Column(nullable = false)
    var correctCount: Int = 0,

    @Column(nullable = false)
    var totalQuestions: Int = 0,

    @Column(nullable = false)
    var isCompleted: Boolean = false
)
