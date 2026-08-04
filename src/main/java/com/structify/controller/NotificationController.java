package com.structify.controller;

import com.structify.model.Notification;
import com.structify.model.User;
import com.structify.repository.UserRepository;
import com.structify.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/notifications")
public class NotificationController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationService notificationService;

    @GetMapping
    public String showNotifications(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        List<Notification> notifications = notificationService.getNotificationsForUser(user.getId());
        long unreadCount = notificationService.getUnreadCountForUser(user.getId());

        model.addAttribute("notifications", notifications);
        model.addAttribute("unreadCount", unreadCount);

        // Determine user dashboard redirection for the back button
        String dashboardUrl = "/";
        if ("ROLE_ADMIN".equals(user.getRole().getName())) {
            dashboardUrl = "/admin/dashboard";
        } else if ("ROLE_BUILDER".equals(user.getRole().getName())) {
            dashboardUrl = "/builder/dashboard";
        } else if ("ROLE_USER".equals(user.getRole().getName())) {
            dashboardUrl = "/user/dashboard";
        }
        model.addAttribute("dashboardUrl", dashboardUrl);

        return "notifications";
    }

    @PostMapping("/{id}/read")
    public String markRead(@PathVariable("id") UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        notificationService.markAsRead(id);
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    public String markAllRead(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user != null) {
            notificationService.markAllAsRead(user.getId());
        }
        return "redirect:/notifications";
    }
}
