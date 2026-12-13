package com.uniface.entity

import com.uniface.data.Role
import jakarta.persistence.*
import java.time.Instant

/**
 * Foydalanuvchiga biriktirilgan rol va tashkiliy ko'lam (B2B/B2G multi-tenant).
 * Bir foydalanuvchi bir vaqtning o'zida bir nechta rolga ega bo'lishi mumkin
 * (masalan, ROLE_TEACHER + muayyan departmentId uchun ROLE_HEAD_OF_DEPARTMENT).
 */
@Entity
@Table(
    name = "user_role_assignments",
    indexes = [
        Index(name = "idx_ura_user_active", columnList = "user_id, active"),
        Index(name = "idx_ura_tenant_role", columnList = "tenant_id, role")
    ]
)
class UserRoleAssignment(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    var role: Role,

    @Column(name = "tenant_id", nullable = false, length = 64)
    var tenantId: String = "default",

    @Column(name = "faculty_id")
    var facultyId: Long? = null,

    @Column(name = "department_id")
    var departmentId: Long? = null,

    @Column(name = "position_title", length = 150)
    var positionTitle: String? = null,

    @Column(nullable = false)
    var active: Boolean = true,

    @Column(name = "assigned_by", length = 100)
    var assignedBy: String? = null,

    @Column(name = "assigned_at", nullable = false)
    var assignedAt: Instant = Instant.now()
)
