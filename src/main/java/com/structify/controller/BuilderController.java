package com.structify.controller;

import com.structify.dto.ProjectDto;
import com.structify.model.Appointment;
import com.structify.model.Builder;
import com.structify.model.Project;
import com.structify.model.ProjectImage;
import com.structify.model.User;
import com.structify.service.AppointmentService;
import com.structify.service.BuilderService;
import com.structify.service.FileStorageService;
import com.structify.service.ProjectService;
import com.structify.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/builder")
public class BuilderController {

    @Autowired
    private BuilderService builderService;

    @Autowired
    private UserService userService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private FileStorageService fileStorageService;

    private Builder getAuthenticatedBuilder(Principal principal) {
        if (principal == null) return null;
        User user = userService.findByEmail(principal.getName());
        if (user == null) return null;
        return builderService.findByUserId(user.getId()).orElse(null);
    }

    private int calculateProfileCompleteness(Builder builder) {
        int filled = 0;
        int total = 8;
        if (notBlank(builder.getCompanyName())) filled++;
        if (notBlank(builder.getLicenseNumber())) filled++;
        if (notBlank(builder.getSpecialization())) filled++;
        if (notBlank(builder.getLocation())) filled++;
        if (notBlank(builder.getContactNumber())) filled++;
        if (notBlank(builder.getBio())) filled++;
        if (notBlank(builder.getProfilePictureUrl())) filled++;
        if (builder.getBudgetRangeMax() != null && builder.getBudgetRangeMax().compareTo(BigDecimal.ZERO) > 0) filled++;
        return (int) Math.round((filled * 100.0) / total);
    }

    private boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        if (!"APPROVED".equalsIgnoreCase(builder.getVerificationStatus())) {
            return "redirect:/builder/verify";
        }

        List<Project> projects = projectService.getPortfolioByBuilder(builder.getId());
        List<Appointment> appointments = appointmentService.getBuilderAppointments(builder.getId());

        long pendingAppointments = appointments.stream()
                .filter(a -> "PENDING".equalsIgnoreCase(a.getStatus()))
                .count();

        model.addAttribute("builder", builder);
        model.addAttribute("projectCount", projects.size());
        model.addAttribute("projectsCount", projects.size());
        model.addAttribute("profileCompleteness", calculateProfileCompleteness(builder));
        model.addAttribute("appointmentsCount", appointments.size());
        model.addAttribute("pendingAppointmentsCount", pendingAppointments);
        model.addAttribute("recentAppointments", appointments.stream().limit(5).toList());

        return "builder/dashboard";
    }

    @GetMapping("/verify")
    public String verifyStatus(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        model.addAttribute("builder", builder);
        return "builder/verify";
    }

    @GetMapping("/profile")
    public String profile(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        model.addAttribute("builder", builder);
        return "builder/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(
            @RequestParam("companyName") String companyName,
            @RequestParam(value = "bio", required = false) String bio,
            @RequestParam("specialization") String specialization,
            @RequestParam("location") String location,
            @RequestParam("budgetRangeMin") BigDecimal budgetRangeMin,
            @RequestParam("budgetRangeMax") BigDecimal budgetRangeMax,
            @RequestParam("contactNumber") String contactNumber,
            @RequestParam("experienceYears") Integer experienceYears,
            @RequestParam(value = "profilePictureUrl", required = false) String profilePictureUrl,
            @RequestParam(value = "profileImageFile", required = false) MultipartFile profileImageFile,
            @RequestParam(value = "licenseDocumentFile", required = false) MultipartFile licenseDocumentFile,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        try {
            if (budgetRangeMin != null && budgetRangeMax != null && budgetRangeMin.compareTo(budgetRangeMax) > 0) {
                redirectAttributes.addFlashAttribute("errorMsg", "Minimum budget cannot exceed maximum budget.");
                return "redirect:/builder/profile";
            }

            builder.setCompanyName(companyName.trim());
            builder.setBio(bio != null ? bio.trim() : "");
            builder.setSpecialization(specialization.trim());
            builder.setLocation(location.trim());
            builder.setBudgetRangeMin(budgetRangeMin);
            builder.setBudgetRangeMax(budgetRangeMax);
            builder.setContactNumber(contactNumber.trim());
            builder.setExperienceYears(experienceYears);

            if (profileImageFile != null && !profileImageFile.isEmpty()) {
                String uploadedUrl = fileStorageService.storeImage(profileImageFile, "profiles");
                builder.setProfilePictureUrl(uploadedUrl);
            } else if (profilePictureUrl != null && !profilePictureUrl.trim().isEmpty()) {
                builder.setProfilePictureUrl(profilePictureUrl.trim());
            }

            if (licenseDocumentFile != null && !licenseDocumentFile.isEmpty()) {
                String docUrl = fileStorageService.storeDocument(licenseDocumentFile, "licenses");
                builder.setLicenseDocumentUrl(docUrl);
            }

            builderService.saveBuilder(builder);
            redirectAttributes.addFlashAttribute("successMsg", "Profile updated successfully!");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }

        return "redirect:/builder/profile";
    }

    @GetMapping("/portfolio")
    public String portfolio(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        List<Project> projects = projectService.getPortfolioByBuilder(builder.getId());
        model.addAttribute("builder", builder);
        model.addAttribute("projects", projects);
        return "builder/portfolio";
    }

    @GetMapping("/portfolio/new")
    public String newProjectForm(Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        model.addAttribute("projectDto", new ProjectDto());
        model.addAttribute("projectId", null);
        model.addAttribute("builder", builder);
        return "builder/project-form";
    }

    @PostMapping("/portfolio/new")
    public String createProject(
            @Valid @ModelAttribute("projectDto") ProjectDto projectDto,
            BindingResult result,
            @RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles,
            Principal principal,
            Model model,
            RedirectAttributes redirectAttributes) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        if (result.hasErrors()) {
            model.addAttribute("projectId", null);
            model.addAttribute("builder", builder);
            return "builder/project-form";
        }

        try {
            appendUploadedImages(projectDto, imageFiles);
            projectService.saveProject(builder, projectDto);
            redirectAttributes.addFlashAttribute("successMsg", "Project added to your portfolio!");
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMsg", e.getMessage());
            model.addAttribute("projectId", null);
            model.addAttribute("builder", builder);
            return "builder/project-form";
        }

        return "redirect:/builder/portfolio";
    }

    @GetMapping("/portfolio/{id}/edit")
    public String editProjectForm(@PathVariable("id") UUID id, Principal principal, Model model) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        Project project = projectService.getProjectById(id).orElse(null);
        if (project == null || !project.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/portfolio";
        }

        String existingUrls = project.getImages().stream()
                .map(ProjectImage::getImageUrl)
                .collect(Collectors.joining("\n"));
        ProjectDto dto = new ProjectDto(
                project.getTitle(),
                project.getDescription(),
                project.getBudget(),
                project.getLocation(),
                project.getCompletedDate(),
                existingUrls
        );

        model.addAttribute("projectDto", dto);
        model.addAttribute("projectId", project.getId());
        model.addAttribute("builder", builder);
        return "builder/project-form";
    }

    @PostMapping("/portfolio/{id}/edit")
    public String updateProject(
            @PathVariable("id") UUID id,
            @Valid @ModelAttribute("projectDto") ProjectDto projectDto,
            BindingResult result,
            @RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles,
            Principal principal,
            Model model,
            RedirectAttributes redirectAttributes) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }
        Project existing = projectService.getProjectById(id).orElse(null);
        if (existing == null || !existing.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/portfolio";
        }

        if (result.hasErrors()) {
            model.addAttribute("projectId", id);
            model.addAttribute("builder", builder);
            return "builder/project-form";
        }

        try {
            appendUploadedImages(projectDto, imageFiles);
            projectService.updateProject(id, projectDto);
            redirectAttributes.addFlashAttribute("successMsg", "Project updated successfully!");
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMsg", e.getMessage());
            model.addAttribute("projectId", id);
            model.addAttribute("builder", builder);
            return "builder/project-form";
        }

        return "redirect:/builder/portfolio";
    }

    @PostMapping("/portfolio/save")
    public String saveProjectLegacy(
            @RequestParam(value = "id", required = false) UUID id,
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam("cost") BigDecimal cost,
            @RequestParam("location") String location,
            @RequestParam(value = "imageUrl", required = false) String imageUrl,
            Principal principal) {

        Builder builder = getAuthenticatedBuilder(principal);
        if (builder == null) {
            return "redirect:/login";
        }

        ProjectDto dto = new ProjectDto(title, description, cost, location, null, imageUrl);
        if (id != null) {
            Project existing = projectService.getProjectById(id).orElse(null);
            if (existing != null && existing.getBuilder().getId().equals(builder.getId())) {
                projectService.updateProject(id, dto);
            }
        } else {
            projectService.saveProject(builder, dto);
        }

        return "redirect:/builder/portfolio";
    }

    @PostMapping("/portfolio/{id}/delete")
    public String deleteProject(@PathVariable("id") UUID id, Principal principal) {
        Builder builder = getAuthenticatedBuilder(principal);
        if (builder != null) {
            Project project = projectService.getProjectById(id).orElse(null);
            if (project != null && project.getBuilder().getId().equals(builder.getId())) {
                projectService.deleteProject(id);
            }
        }
        return "redirect:/builder/portfolio";
    }

    private void appendUploadedImages(ProjectDto dto, MultipartFile[] imageFiles) {
        if (imageFiles == null || imageFiles.length == 0) {
            return;
        }
        List<String> urls = new ArrayList<>();
        if (dto.getImageUrls() != null && !dto.getImageUrls().trim().isEmpty()) {
            urls.add(dto.getImageUrls().trim());
        }
        for (MultipartFile file : imageFiles) {
            if (file != null && !file.isEmpty()) {
                String stored = fileStorageService.storeImage(file, "projects");
                if (stored != null) {
                    urls.add(stored);
                }
            }
        }
        dto.setImageUrls(String.join("\n", urls));
    }
}
