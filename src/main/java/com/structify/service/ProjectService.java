package com.structify.service;

import com.structify.dto.ProjectDto;
import com.structify.model.Builder;
import com.structify.model.Project;
import com.structify.model.ProjectImage;
import com.structify.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ProjectService {

    @Autowired
    private ProjectRepository projectRepository;

    /**
     * Retrieves all projects for a builder.
     */
    public List<Project> getPortfolioByBuilder(UUID builderId) {
        return projectRepository.findByBuilderIdOrderByCompletedDateDesc(builderId);
    }

    /**
     * Retrieves a project by its ID.
     */
    public Optional<Project> getProjectById(UUID projectId) {
        return projectRepository.findById(projectId);
    }

    /**
     * Saves a new project record.
     */
    @Transactional
    public Project saveProject(Builder builder, ProjectDto dto) {
        Project project = new Project(
                builder,
                dto.getTitle(),
                dto.getDescription(),
                dto.getBudget(),
                dto.getLocation(),
                dto.getCompletedDate()
        );

        parseAndAddImages(project, dto.getImageUrls());
        return projectRepository.save(project);
    }

    /**
     * Updates an existing project record.
     */
    @Transactional
    public Project updateProject(UUID projectId, ProjectDto dto) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new IllegalArgumentException("Project not found with ID: " + projectId));

        project.setTitle(dto.getTitle());
        project.setDescription(dto.getDescription());
        project.setBudget(dto.getBudget());
        project.setLocation(dto.getLocation());
        project.setCompletedDate(dto.getCompletedDate());

        parseAndAddImages(project, dto.getImageUrls());
        return projectRepository.save(project);
    }

    /**
     * Deletes a project.
     */
    @Transactional
    public void deleteProject(UUID projectId) {
        if (projectRepository.existsById(projectId)) {
            projectRepository.deleteById(projectId);
        }
    }

    /**
     * Counts the total projects for a builder.
     */
    public long getProjectCount(UUID builderId) {
        return projectRepository.countByBuilderId(builderId);
    }

    private void parseAndAddImages(Project project, String imageUrlsStr) {
        project.getImages().clear();
        if (imageUrlsStr != null && !imageUrlsStr.trim().isEmpty()) {
            String[] urls = imageUrlsStr.split("\\r?\\n|,");
            for (String url : urls) {
                String trimmedUrl = url.trim();
                if (!trimmedUrl.isEmpty()) {
                    project.getImages().add(new ProjectImage(project, trimmedUrl));
                }
            }
        }
    }
}
