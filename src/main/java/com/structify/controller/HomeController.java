package com.structify.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import java.security.Principal;

/**
 * Controller to handle requests to the root domain and display the landing page.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index";
    }

    @GetMapping("/demo")
    public String demo() {
        return "demo";
    }

    /**
     * Dispatches authenticated users to their corresponding dashboard page based on roles.
     */
    @GetMapping("/dashboard")
    public String dashboard(Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean isBuilder = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_BUILDER"));
        
        if (isAdmin) {
            return "redirect:/admin/dashboard";
        } else if (isBuilder) {
            return "redirect:/builder/dashboard";
        } else {
            return "redirect:/user/dashboard";
        }
    }

}
