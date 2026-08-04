package com.structify.repository;

import com.structify.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {
    List<Project> findByBuilderIdOrderByCompletedDateDesc(UUID builderId);
    long countByBuilderId(UUID builderId);
}
