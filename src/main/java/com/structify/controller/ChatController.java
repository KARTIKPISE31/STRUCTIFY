package com.structify.controller;

import com.structify.model.ChatHistory;
import com.structify.model.ChatSession;
import com.structify.model.User;
import com.structify.repository.ChatHistoryRepository;
import com.structify.repository.ChatSessionRepository;
import com.structify.repository.UserRepository;
import com.structify.service.GeminiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

        ChatResult result = processMessage(user, message.trim(), sessionId);
        return "redirect:/user/chat?sessionId=" + result.session().getId();
    }

    @PostMapping("/send-ajax")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sendMessageAjax(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam("message") String message,
            @RequestParam(value = "sessionId", required = false) UUID sessionId) {

        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Please sign in again."));
        }
        User user = userRepository.findByEmail(userDetails.getUsername()).orElse(null);
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Account not found."));
        }
        if (message == null || message.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
        }

        ChatResult result = processMessage(user, message.trim(), sessionId);

        Map<String, Object> payload = new HashMap<>();
        payload.put("sessionId", result.session().getId().toString());
        payload.put("sessionTitle", result.session().getTitle());
        payload.put("isNewSession", result.isNewSession());
        payload.put("aiResponse", result.aiResponse());
        return ResponseEntity.ok(payload);
    }

    private record ChatResult(ChatSession session, String aiResponse, boolean isNewSession) {}

    private ChatResult processMessage(User user, String trimmedMessage, UUID sessionId) {
        ChatSession session = null;
        boolean isNew = false;
        if (sessionId != null) {
            session = chatSessionRepository.findById(sessionId).orElse(null);
        }

        if (session == null) {
            String title = trimmedMessage.length() > 30
                    ? trimmedMessage.substring(0, 27) + "..."
                    : trimmedMessage;
            session = chatSessionRepository.save(new ChatSession(user, title));
            isNew = true;
        }

        ChatHistory userMsg = new ChatHistory(user, session, trimmedMessage, "USER");
        chatHistoryRepository.save(userMsg);

        List<ChatHistory> history = chatHistoryRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
        String aiResponse = geminiService.generateChatResponse(history, trimmedMessage);

        ChatHistory aiMsg = new ChatHistory(user, session, aiResponse, "AI");
        chatHistoryRepository.save(aiMsg);

        return new ChatResult(session, aiResponse, isNew);
    }
}
