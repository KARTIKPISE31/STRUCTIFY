package com.structify.controller;

import com.structify.model.ChatHistory;
import com.structify.model.ChatSession;
import com.structify.model.User;
import com.structify.repository.ChatHistoryRepository;
import com.structify.repository.ChatSessionRepository;
import com.structify.repository.UserRepository;
import com.structify.service.GeminiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Controller
@RequestMapping("/user/chat")
public class ChatController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ChatHistoryRepository chatHistoryRepository;

    @Autowired
    private ChatSessionRepository chatSessionRepository;

    @Autowired
    private GeminiService geminiService;

    @GetMapping
    public String showChat(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(value = "sessionId", required = false) UUID sessionId,
            Model model) {
        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        // Fetch all previous sessions for the sidebar list
        List<ChatSession> sessions = chatSessionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        model.addAttribute("sessions", sessions);

        if (sessionId != null) {
            List<ChatHistory> history = chatHistoryRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
            model.addAttribute("chatHistory", history);
            model.addAttribute("currentSessionId", sessionId);
        } else {
            model.addAttribute("chatHistory", Collections.emptyList());
            model.addAttribute("currentSessionId", null);
        }

        return "user/chat";
    }

    @PostMapping("/send")
    public String sendMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("message") String message,
            @RequestParam(value = "sessionId", required = false) UUID sessionId,
            Model model) {

        if (userDetails == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        if (message == null || message.trim().isEmpty()) {
            return "redirect:/user/chat" + (sessionId != null ? "?sessionId=" + sessionId : "");
        }

        ChatSession session = null;
        if (sessionId != null) {
            session = chatSessionRepository.findById(sessionId).orElse(null);
        }

        // If no session exists, create a new one
        if (session == null) {
            String title = message.trim();
            if (title.length() > 30) {
                title = title.substring(0, 27) + "...";
            }
            session = new ChatSession(user, title);
            session = chatSessionRepository.save(session);
        }

        // Save USER message
        ChatHistory userMsg = new ChatHistory(user, session, message.trim(), "USER");
        chatHistoryRepository.save(userMsg);

        // Fetch complete chat history for Gemini context (only for this session!)
        List<ChatHistory> history = chatHistoryRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());

        // Generate response
        String aiResponse = geminiService.generateChatResponse(history, message.trim());

        // Save AI response
        ChatHistory aiMsg = new ChatHistory(user, session, aiResponse, "AI");
        chatHistoryRepository.save(aiMsg);

        return "redirect:/user/chat?sessionId=" + session.getId();
    }
}
