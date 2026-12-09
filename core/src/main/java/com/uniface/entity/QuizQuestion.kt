package com.uniface.entity

import jakarta.persistence.*

@Entity
@Table(name = "quiz_questions")
class QuizQuestion(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    var quiz: Quiz? = null,

    @Column(columnDefinition = "TEXT", nullable = false)
    var questionText: String = "",

    @Column(nullable = false)
    var optionA: String = "",

    @Column(nullable = false)
    var optionB: String = "",

    @Column(nullable = false)
    var optionC: String = "",

    @Column(nullable = false)
    var optionD: String = "",

    @Column(nullable = false, length = 1)
    var correctOption: String = "A",

    @Column(nullable = false)
    var points: Double = 1.0
)
