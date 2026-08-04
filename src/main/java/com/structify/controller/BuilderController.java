package com.structify.controller;

import com.structify.dto.ProjectDto;
import com.structify.model.Builder;
import com.structify.model.Project;
import com.structify.model.ProjectImage;
import com.structify.model.User;
import com.structify.repository.UserRepository;
import com.structify.service.BuilderService;
import com.structify.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
public class BuilderController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BuilderService builderService;

    @Autowired
    private ProjectService projectService;

    /**
     * Checks builder's license verification status. If pending or rejected, forwards to /builder/verify.
     * Otherwise, shows dashboard metrics and stats.
     */
    @GetMapping("/builder/dashboard")
    public String builderDashboard(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }

        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("Logged-in user not found."));

        Optional<Builder> builderOpt = builderService.findByUserId(user.getId());
        if (builderOpt.isEmpty()) {
            return "redirect:/login?logout=true";
        }

        Builder builder = builderOpt.get();
        model.addAttribute("builder", builder);

        // Redirect pending or rejected builders to the status info screen
        if (!"APPROVED".equals(builder.getVerificationStatus())) {
            return "redirect:/builder/verify";
        }

        // Calculate profile completeness score
        int completed = 0;
        int totalFields = 6;
        if (builder.getCompanyName() != null && !builder.getCompanyName().trim().isEmpty()) completed++;
        if (builder.getLocation() != null && !builder.getLocation().trim().isEmpty()) completed++;
        if (builder.getContactNumber() != null && !builder.getContactNumber().trim().isEmpty()) completed++;
        if (builder.getSpecialization() != null && !builder.getSpecialization().trim().isEmpty()) completed++;
        if (builder.getBio() != null && !builder.getBio().trim().isEmpty()) completed++;
        if (builder.getProfilePictureUrl() != null && !builder.getProfilePictureUrl().trim().isEmpty()) completed++;
        int profileCompleteness = (completed * 100) / totalFields;

        // Fetch portfolio statistics
        long projectCount = projectService.getProjectCount(builder.getId());

        model.addAttribute("profileCompleteness", profileCompleteness);
        model.addAttribute("projectCount", projectCount);

        return "builder/dashboard";
    }

    /**
     * Displays a status screen for pending or rejected builders.
     */
    @GetMapping("/builder/verify")
    public String verificationStatusPage(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }

        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("Logged-in user not found."));

        Optional<Builder> builderOpt = builderService.findByUserId(user.getId());
        if (builderOpt.isEmpty()) {
            return "redirect:/login?logout=true";
        }

        model.addAttribute("builder", builderOpt.get());
        return "builder/verify";
    }

    /**
     * Display profile settings form.
     */
    @GetMapping("/builder/profile")
    public String editProfileForm(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        model.addAttribute("builder", builder);
        return "builder/profile";
    }

    /**
     * Process profile updates.
     */
    @PostMapping("/builder/profile")
    public String updateProfile(Principal principal, @ModelAttribute("builder") Builder profileData, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        if (profileData.getBudgetRangeMin() != null) {
            profileData.setBudgetRangeMin(profileData.getBudgetRangeMin().divide(java.math.BigDecimal.valueOf(84), 2, java.math.RoundingMode.HALF_UP));
        }
        if (profileData.getBudgetRangeMax() != null) {
            profileData.setBudgetRangeMax(profileData.getBudgetRangeMax().divide(java.math.BigDecimal.valueOf(84), 2, java.math.RoundingMode.HALF_UP));
        }

        builderService.updateProfile(builder.getId(), profileData);
        Builder updated = builderService.findByUserId(builder.getUser().getId())
                .orElseThrow(() -> new IllegalStateException("Updated builder not found."));

        model.addAttribute("builder", updated);
        model.addAttribute("successMsg", "Your business profile has been updated successfully.");
        return "builder/profile";
    }

    /**
     * Display past completed projects list.
     */
    @GetMapping("/builder/portfolio")
    public String viewPortfolio(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        model.addAttribute("builder", builder);
        model.addAttribute("projects", projectService.getPortfolioByBuilder(builder.getId()));
        return "builder/portfolio";
    }

    /**
     * Display project creation form.
     */
    @GetMapping("/builder/portfolio/new")
    public String newProjectForm(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        model.addAttribute("builder", builder);
        model.addAttribute("projectDto", new ProjectDto());
        return "builder/project-form";
    }

    /**
     * Process new project registration.
     */
    @PostMapping("/builder/portfolio/new")
    public String saveProject(Principal principal, @Valid @ModelAttribute("projectDto") ProjectDto projectDto, BindingResult result, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        if (result.hasErrors()) {
            model.addAttribute("builder", builder);
            return "builder/project-form";
        }

        if (projectDto.getBudget() != null) {
            projectDto.setBudget(projectDto.getBudget().divide(java.math.BigDecimal.valueOf(84), 2, java.math.RoundingMode.HALF_UP));
        }

        projectService.saveProject(builder, projectDto);
        return "redirect:/builder/portfolio";
    }

    /**
     * Display project modification form.
     */
    @GetMapping("/builder/portfolio/{id}/edit")
    public String editProjectForm(@PathVariable("id") UUID id, Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        Project project = projectService.getProjectById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found with ID: " + id));

        if (!project.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/portfolio";
        }

        ProjectDto dto = new ProjectDto();
        dto.setTitle(project.getTitle());
        dto.setDescription(project.getDescription());
        if (project.getBudget() != null) {
            dto.setBudget(project.getBudget().multiply(java.math.BigDecimal.valueOf(84)).setScale(0, java.math.RoundingMode.HALF_UP));
        }
        dto.setLocation(project.getLocation());
        dto.setCompletedDate(project.getCompletedDate());

        String urls = project.getImages().stream()
                .map(ProjectImage::getImageUrl)
                .collect(Collectors.joining("\n"));
        dto.setImageUrls(urls);

        model.addAttribute("builder", builder);
        model.addAttribute("projectDto", dto);
        model.addAttribute("projectId", id);
        return "builder/project-form";
    }

    /**
     * Process project changes.
     */
    @PostMapping("/builder/portfolio/{id}/edit")
    public String updateProject(@PathVariable("id") UUID id, Principal principal, @Valid @ModelAttribute("projectDto") ProjectDto projectDto, BindingResult result, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        Project project = projectService.getProjectById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found with ID: " + id));

        if (!project.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/portfolio";
        }

        if (result.hasErrors()) {
            model.addAttribute("builder", builder);
            model.addAttribute("projectId", id);
            return "builder/project-form";
        }

        if (projectDto.getBudget() != null) {
            projectDto.setBudget(projectDto.getBudget().divide(java.math.BigDecimal.valueOf(84), 2, java.math.RoundingMode.HALF_UP));
        }

        projectService.updateProject(id, projectDto);
        return "redirect:/builder/portfolio";
    }

    /**
     * Process project deletion.
     */
    @PostMapping("/builder/portfolio/{id}/delete")
    public String deleteProject(@PathVariable("id") UUID id, Principal principal) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        Project project = projectService.getProjectById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found with ID: " + id));

        if (!project.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/portfolio";
        }

        projectService.deleteProject(id);
        return "redirect:/builder/portfolio";
    }

    private Builder getAuthenticatedBuilder(Principal principal) {
        if (principal == null) {
            return null;
        }
        User user = userRepository.findByEmail(principal.getName()).orElse(null);
        if (user == null) {
            return null;
        }
        Builder builder = builderService.findByUserId(user.getId()).orElse(null);
        if (builder == null) {
            return null;
        }
        if (!"APPROVED".equals(builder.getVerificationStatus())) {
            return null;
        }
        return builder;
    }
}
