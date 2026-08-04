package com.structify.controller;

import com.structify.model.Builder;
import com.structify.service.BuilderService;
import com.structify.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import java.util.List;
import java.util.UUID;

@Controller
public class AdminController {

    @Autowired
    private BuilderService builderService;

    @Autowired
    private UserService userService;

    /**
     * Renders the master admin dashboard console.
     */
    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {
        model.addAttribute("totalUsers", userService.countTotalUsers());
        model.addAttribute("clientCount", userService.countUsersByRoleName("ROLE_USER"));
        model.addAttribute("builderCount", userService.countUsersByRoleName("ROLE_BUILDER"));
        model.addAttribute("pendingVerifications", builderService.getPendingBuilders().size());
        return "admin/dashboard";
    }

    /**
     * Shows a table of all contractor profiles awaiting verification.
     */
    @GetMapping("/admin/verify-queue")
    public String verifyQueue(Model model) {
        List<Builder> pendingBuilders = builderService.getPendingBuilders();
        model.addAttribute("pendingBuilders", pendingBuilders);
        return "admin/verify-queue";
    }

    /**
     * Approves builder verification request.
     */
    @PostMapping("/admin/builders/{id}/approve")
    public String approveBuilder(@PathVariable("id") UUID id) {
        builderService.approveBuilder(id);
        return "redirect:/admin/verify-queue?approved=true";
    }

    /**
     * Rejects builder verification request.
     */
    @PostMapping("/admin/builders/{id}/reject")
    public String rejectBuilder(@PathVariable("id") UUID id) {
        builderService.rejectBuilder(id);
        return "redirect:/admin/verify-queue?rejected=true";
    }

    /**
     * Shows all users for administration.
     */
    @GetMapping("/admin/users")
    public String listUsers(Model model) {
        model.addAttribute("users", userService.getAllUsers());
        return "admin/users";
    }

    /**
     * Toggle a user's status between ACTIVE and BLOCKED.
     */
    @PostMapping("/admin/users/{id}/toggle-status")
    public String toggleUserStatus(@PathVariable("id") UUID id) {
        userService.toggleUserStatus(id);
        return "redirect:/admin/users?updated=true";
    }
}
