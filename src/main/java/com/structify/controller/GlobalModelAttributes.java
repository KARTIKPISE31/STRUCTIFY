package com.structify.controller;

import com.structify.model.User;
import com.structify.repository.UserRepository;
import com.structify.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

@ControllerAdvice
public class GlobalModelAttributes {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private com.structify.service.DirectMessageService directMessageService;

    @ModelAttribute("unreadNotificationsCount")
    public long addUnreadNotificationsCount(Principal principal) {
        if (principal == null) {
            return 0;
        }

        try {
            User user = userRepository.findByEmail(principal.getName()).orElse(null);
            if (user != null) {
                return notificationService.getUnreadCountForUser(user.getId());
            }
        } catch (Exception e) {
            // Safe fallback if context is not fully loaded
        }
        return 0;
    }

    @ModelAttribute("unreadMessagesCount")
    public long addUnreadMessagesCount(Principal principal) {
        if (principal == null) {
            return 0;
        }
        try {
            User user = userRepository.findByEmail(principal.getName()).orElse(null);
            if (user != null) {
                return directMessageService.getUnreadCount(user.getId());
            }
        } catch (Exception e) {
            // Safe fallback
        }
        return 0;
    }
}
