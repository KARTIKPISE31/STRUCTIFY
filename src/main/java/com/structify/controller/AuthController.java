package com.structify.controller;

import com.structify.dto.UserRegistrationDto;
import com.structify.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.structify.dto.BuilderRegistrationDto;
import com.structify.service.BuilderService;

@Controller
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private BuilderService builderService;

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
            Model model) {

        if (result.hasErrors()) {
            return "auth/register-builder";
        }

        if (!builderDto.passwordsMatch()) {
            result.rejectValue("confirmPassword", "error.builderDto", "Passwords do not match.");
            return "auth/register-builder";
        }

        try {
            builderService.registerBuilder(builderDto);
        } catch (IllegalArgumentException e) {
            // Check whether email or license number is duplicated
            String errorMsg = e.getMessage();
            if (errorMsg != null && errorMsg.contains("license")) {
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
    public String processForgotPassword(String email, Model model) {
        if (email == null || email.trim().isEmpty()) {
            model.addAttribute("errorMessage", "Email address cannot be empty.");
            return "auth/forgot-password";
        }
        // Mock successful retrieval response
        model.addAttribute("successMessage", "A password reset link has been dispatched to: " + email);
        return "auth/forgot-password";
    }
}
