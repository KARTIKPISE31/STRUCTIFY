package com.structify.controller;

import com.structify.model.DirectMessage;
import com.structify.model.User;
import com.structify.service.BuilderService;
import com.structify.service.DirectMessageService;
import com.structify.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/messages")
public class DirectMessageController {

    @Autowired
    private DirectMessageService directMessageService;

    @Autowired
    private UserService userService;

    @Autowired
    private BuilderService builderService;

    @GetMapping
    public String inbox(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User currentUser = userService.findByEmail(principal.getName());
        if (currentUser == null) {
            return "redirect:/login";
        }

        List<DirectMessageService.ConversationSummary> conversations = directMessageService.getConversations(currentUser);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("activePartner", null);
        model.addAttribute("messages", Collections.emptyList());
        model.addAttribute("approvedBuilders", builderService.getAllApprovedBuilders());
        model.addAttribute("dashboardUrl", resolveDashboardUrl(currentUser));
        return "messages";
    }

    @GetMapping("/{partnerId}")
    public String thread(@PathVariable("partnerId") UUID partnerId, Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User currentUser = userService.findByEmail(principal.getName());
        if (currentUser == null) {
            return "redirect:/login";
        }

        User partner = directMessageService.findUserById(partnerId).orElse(null);
        if (partner == null || partner.getId().equals(currentUser.getId())) {
            return "redirect:/messages";
        }

        List<DirectMessage> messages = directMessageService.getConversationAndMarkRead(currentUser, partner);
        List<DirectMessageService.ConversationSummary> conversations = directMessageService.getConversations(currentUser);

        String partnerLabel = builderService.findByUserId(partner.getId())
                .map(b -> b.getCompanyName() + " (" + b.getSpecialization() + ")")
                .orElse(partner.getDisplayName());

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("conversations", conversations);
        model.addAttribute("activePartner", partner);
        model.addAttribute("activePartnerLabel", partnerLabel);
        model.addAttribute("messages", messages);
        model.addAttribute("approvedBuilders", builderService.getAllApprovedBuilders());
        model.addAttribute("dashboardUrl", resolveDashboardUrl(currentUser));
        return "messages";
    }

    @PostMapping("/{partnerId}/send")
    public String send(
            @PathVariable("partnerId") UUID partnerId,
            @RequestParam("content") String content,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }
        User currentUser = userService.findByEmail(principal.getName());
        if (currentUser == null) {
            return "redirect:/login";
        }
        User partner = directMessageService.findUserById(partnerId).orElse(null);
        if (partner == null) {
            return "redirect:/messages";
        }

        try {
            directMessageService.sendMessage(currentUser, partner, content);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/messages/" + partnerId;
    }

    private String resolveDashboardUrl(User user) {
        String role = user.getRole() != null ? user.getRole().getName() : "";
        if ("ROLE_ADMIN".equals(role)) return "/admin/dashboard";
        if ("ROLE_BUILDER".equals(role)) return "/builder/dashboard";
        return "/user/dashboard";
    }
}
