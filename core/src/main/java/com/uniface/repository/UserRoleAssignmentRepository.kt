package com.uniface.repository

import com.uniface.data.Role
import com.uniface.entity.UserRoleAssignment
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface UserRoleAssignmentRepository : JpaRepository<UserRoleAssignment, Long> {

    fun findAllByUserIdAndActiveTrue(userId: Long): List<UserRoleAssignment>

    fun findAllByUserUsernameAndActiveTrue(username: String): List<UserRoleAssignment>

    fun findAllByTenantIdAndActiveTrue(tenantId: String): List<UserRoleAssignment>

    fun findAllByUserIdAndTenantIdAndActiveTrue(userId: Long, tenantId: String): List<UserRoleAssignment>

    fun existsByUserIdAndRoleAndTenantIdAndFacultyIdAndDepartmentIdAndActiveTrue(
        userId: Long,
        role: Role,
        tenantId: String,
        facultyId: Long?,
        departmentId: Long?
    ): Boolean
}
