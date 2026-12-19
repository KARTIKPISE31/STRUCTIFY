package com.structify.controller;

import com.structify.model.Builder;
import com.structify.model.Project;
import com.structify.model.Review;
import com.structify.service.BuilderService;
import com.structify.service.ProjectService;
import com.structify.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Controller
public class UserController {

    @Autowired
    private BuilderService builderService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private com.structify.service.AppointmentService appointmentService;

    @Autowired
    private com.structify.service.UserService userService;

    /**
     * Display standard client dashboard.
     */
    @GetMapping("/user/dashboard")
    public String userDashboard() {
        return "user/dashboard";
    }

    /**
     * Display searchable and filterable directory of approved builders.
     */
    @GetMapping("/user/builders")
    public String browseBuilders(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "specialization", required = false) String specialization,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "minBudget", required = false) BigDecimal minBudget,
            @RequestParam(value = "maxBudget", required = false) BigDecimal maxBudget,
            @RequestParam(value = "minExperience", required = false) Integer minExperience,
            @RequestParam(value = "minRating", required = false) BigDecimal minRating,
            Model model
    ) {
        // Clean empty string inputs to null for proper DB queries
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String cleanSpecialization = (specialization != null && !specialization.trim().isEmpty()) ? specialization.trim() : null;
        String cleanLocation = (location != null && !location.trim().isEmpty()) ? location.trim() : null;

        List<Builder> builders = builderService.searchVettedBuilders(
                cleanKeyword, cleanSpecialization, cleanLocation, minBudget, maxBudget, minExperience, minRating
        );

        model.addAttribute("builders", builders);
        model.addAttribute("specializations", builderService.getDistinctSpecializations());
        model.addAttribute("locations", builderService.getDistinctLocations());

        // Echo parameters back to the view
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedSpecialization", specialization);
        model.addAttribute("selectedLocation", location);
        model.addAttribute("minBudget", minBudget);
        model.addAttribute("maxBudget", maxBudget);
        model.addAttribute("minExperience", minExperience);
        model.addAttribute("minRating", minRating);

        return "user/builders";
    }

    /**
     * Display detailed profile and portfolio gallery of a vetted builder.
     */
    @GetMapping("/user/builders/{id}")
    public String viewBuilderProfile(@PathVariable("id") UUID id, java.security.Principal principal, Model model) {
        Optional<Builder> builderOpt = builderService.getBuilderById(id);
        if (builderOpt.isEmpty() || !"APPROVED".equals(builderOpt.get().getVerificationStatus())) {
            return "redirect:/user/builders";
        }

        Builder builder = builderOpt.get();
        List<Project> projects = projectService.getPortfolioByBuilder(builder.getId());
        List<Review> reviews = reviewService.getBuilderReviews(builder.getId());

        boolean canReview = false;
        boolean isOwnerBuilder = false;
        if (principal != null) {
            com.structify.model.User currentUser = userService.findByEmail(principal.getName());
            if (currentUser != null) {
                isOwnerBuilder = builder.getUser().getId().equals(currentUser.getId());
                canReview = !isOwnerBuilder && appointmentService.hasConfirmedConsultation(currentUser.getId(), builder.getId());
            }
        }

        model.addAttribute("builder", builder);
        model.addAttribute("projects", projects);
        model.addAttribute("reviews", reviews);
        model.addAttribute("canReview", canReview);
        model.addAttribute("isOwnerBuilder", isOwnerBuilder);

        return "user/builder-profile";
    }

    /**
     * Display dedicated full page for a specific project.
     */
    @GetMapping({"/user/projects/{id}", "/projects/{id}"})
    public String viewProjectDetail(@PathVariable("id") UUID id, Model model) {
        Optional<Project> projectOpt = projectService.getProjectById(id);
        if (projectOpt.isEmpty()) {
            return "redirect:/user/builders";
        }

        Project project = projectOpt.get();
        model.addAttribute("project", project);
        model.addAttribute("builder", project.getBuilder());

        return "user/project-detail";
    }
}
