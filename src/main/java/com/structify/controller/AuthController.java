package com.structify.controller;

import com.structify.dto.BuilderRegistrationDto;
import com.structify.dto.UserRegistrationDto;
import com.structify.service.BuilderService;
import com.structify.service.FileStorageService;
import com.structify.service.PasswordResetService;
import com.structify.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private BuilderService builderService;

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private FileStorageService fileStorageService;

    @Value("${structify.show-dev-reset-link:true}")
    private boolean showDevResetLink;

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerChoice() {
        return "auth/register";
    }

    @GetMapping("/register/user")
    public String registerUserForm(Model model) {
        model.addAttribute("userDto", new UserRegistrationDto());
        return "auth/register-user";
    }

    @PostMapping("/register/user")
    public String registerUser(
            @Valid @ModelAttribute("userDto") UserRegistrationDto userDto,
            BindingResult result,
            Model model) {

        if (result.hasErrors()) {
            return "auth/register-user";
        }

        if (!userDto.passwordsMatch()) {
            result.rejectValue("confirmPassword", "error.userDto", "Passwords do not match.");
            return "auth/register-user";
        }

        try {
            userService.registerUser(userDto);
        } catch (IllegalArgumentException e) {
            result.rejectValue("email", "error.userDto", e.getMessage());
            return "auth/register-user";
        }

        return "redirect:/login?registered=true";
    }

    @GetMapping("/register/builder")
    public String registerBuilderForm(Model model) {
        model.addAttribute("builderDto", new BuilderRegistrationDto());
        return "auth/register-builder";
    }

    @PostMapping("/register/builder")
    public String registerBuilder(
            @Valid @ModelAttribute("builderDto") BuilderRegistrationDto builderDto,
            BindingResult result,
            @RequestParam(value = "licenseDocument", required = false) MultipartFile licenseDocument,
            Model model) {

        if (result.hasErrors()) {
            String firstError = result.getAllErrors().get(0).getDefaultMessage();
            model.addAttribute("errorMsg", firstError);
            return "auth/register-builder";
        }

        if (!builderDto.passwordsMatch()) {
            result.rejectValue("confirmPassword", "error.builderDto", "Passwords do not match.");
            model.addAttribute("errorMsg", "Passwords do not match.");
            return "auth/register-builder";
        }

        try {
            String licenseDocUrl = null;
            if (licenseDocument != null && !licenseDocument.isEmpty()) {
                licenseDocUrl = fileStorageService.storeDocument(licenseDocument, "licenses");
            }
            builderService.registerBuilder(builderDto, licenseDocUrl);
        } catch (IllegalArgumentException e) {
            String errorMsg = e.getMessage();
            model.addAttribute("errorMsg", errorMsg);
            if (errorMsg != null && errorMsg.toLowerCase().contains("license")) {
                result.rejectValue("licenseNumber", "error.builderDto", errorMsg);
            } else {
                result.rejectValue("email", "error.builderDto", errorMsg);
            }
            return "auth/register-builder";
        }

        return "redirect:/login?registered=true";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordForm() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String processForgotPassword(
            @RequestParam("email") String email,
            HttpServletRequest request,
            Model model) {
        if (email == null || email.trim().isEmpty()) {
            model.addAttribute("errorMessage", "Email address cannot be empty.");
            return "auth/forgot-password";
        }

        String origin = request.getScheme() + "://" + request.getServerName()
                + ((request.getServerPort() == 80 || request.getServerPort() == 443) ? "" : ":" + request.getServerPort())
                + request.getContextPath();

        PasswordResetService.ResetRequestResult res = passwordResetService.createResetTokenAndNotify(email, origin);
        model.addAttribute("successMessage",
                "If an account exists for " + email.trim() + ", password reset instructions have been processed.");

        if (showDevResetLink && res.devResetLink() != null) {
            model.addAttribute("devResetLink", res.devResetLink());
        }
        return "auth/forgot-password";
    }

    @GetMapping("/reset-password")
    public String showResetPasswordForm(@RequestParam(value = "token", required = false) String token, Model model) {
        boolean valid = passwordResetService.isValidToken(token);
        model.addAttribute("validToken", valid);
        model.addAttribute("token", token);
        if (!valid) {
            model.addAttribute("errorMessage", "This password reset link is invalid or has expired.");
        }
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String processResetPassword(
            @RequestParam("token") String token,
            @RequestParam("newPassword") String newPassword,
            @RequestParam("confirmPassword") String confirmPassword,
            Model model) {
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            model.addAttribute("validToken", passwordResetService.isValidToken(token));
            model.addAttribute("token", token);
            model.addAttribute("errorMessage", "Passwords do not match.");
            return "auth/reset-password";
        }
        try {
            passwordResetService.resetPassword(token, newPassword);
            return "redirect:/login?reset=true";
        } catch (IllegalArgumentException e) {
            model.addAttribute("validToken", false);
            model.addAttribute("errorMessage", e.getMessage());
            return "auth/reset-password";
        }
    }
}
