package com.structify.controller;

import com.structify.model.User;
import com.structify.service.FileStorageService;
import com.structify.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
public class ProfileController {

    @Autowired
    private UserService userService;

    @Autowired
    private FileStorageService fileStorageService;

    @GetMapping({"/profile", "/user/profile"})
    public String viewProfile(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        if (user == null) {
            return "redirect:/login";
        }
        model.addAttribute("account", user);
        model.addAttribute("dashboardUrl", resolveDashboardUrl(user));
        return "profile";
    }

    @PostMapping({"/profile", "/user/profile"})
    public String updateProfile(
            @RequestParam(value = "fullName", required = false) String fullName,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "bio", required = false) String bio,
            @RequestParam(value = "profilePictureUrl", required = false) String profilePictureUrl,
            @RequestParam(value = "avatarFile", required = false) MultipartFile avatarFile,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        if (user == null) {
            return "redirect:/login";
        }

        try {
            String finalAvatar = profilePictureUrl;
            if (avatarFile != null && !avatarFile.isEmpty()) {
                finalAvatar = fileStorageService.storeImage(avatarFile, "avatars");
            }
            userService.updateAccountProfile(user, fullName, phone, city, bio, finalAvatar);
            redirectAttributes.addFlashAttribute("successMsg", "Account profile updated successfully.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/profile";
    }

    @PostMapping({"/profile/password", "/user/profile/password"})
    public String changePassword(
            @RequestParam("currentPassword") String currentPassword,
            @RequestParam("newPassword") String newPassword,
            @RequestParam("confirmPassword") String confirmPassword,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userService.findByEmail(principal.getName());
        if (user == null) {
            return "redirect:/login";
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("passwordError", "New passwords do not match.");
            return "redirect:/profile";
        }
        try {
            userService.changePassword(user, currentPassword, newPassword);
            redirectAttributes.addFlashAttribute("passwordSuccess", "Password updated successfully.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("passwordError", e.getMessage());
        }
        return "redirect:/profile";
    }

    private String resolveDashboardUrl(User user) {
        String role = user.getRole() != null ? user.getRole().getName() : "";
        if ("ROLE_ADMIN".equals(role)) return "/admin/dashboard";
        if ("ROLE_BUILDER".equals(role)) return "/builder/dashboard";
        return "/user/dashboard";
    }
}
