package com.insectwood.devflow.project;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMember.Key> {

    /** A scalar query, so the roles always come from the database and never from cached entities. */
    @Query("select m.id.role from ProjectMember m where m.id.projectId = :projectId and m.id.userId = :userId")
    List<ProjectRole> findRoles(UUID projectId, UUID userId);

    @Query("select m from ProjectMember m where m.id.userId = :userId")
    List<ProjectMember> findByUser(UUID userId);

    @Query("select m from ProjectMember m where m.id.projectId = :projectId order by m.createdAt, m.id.userId")
    List<ProjectMember> findByProject(UUID projectId);

    @Query("select count(m) from ProjectMember m where m.id.projectId = :projectId and m.id.role = :role")
    long countByRole(UUID projectId, ProjectRole role);
}
