package com.uniface.entity

import com.uniface.data.MaterialType
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "course_materials")
class CourseMaterial(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false)
    var title: String = "",

    @Column(columnDefinition = "TEXT")
    var description: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var type: MaterialType = MaterialType.OTHER,

    var filePath: String? = null,
    var fileName: String? = null,
    var fileSize: Long? = null,
    var externalUrl: String? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    var subject: Subject? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    var topic: Topic? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by_teacher_id")
    var uploadedBy: Teacher? = null,

    @Column(nullable = false)
    var createdAt: LocalDateTime = LocalDateTime.now()
)
