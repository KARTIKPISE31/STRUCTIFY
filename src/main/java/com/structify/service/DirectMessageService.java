package com.structify.service;

import com.structify.model.DirectMessage;
import com.structify.model.User;
import com.structify.repository.DirectMessageRepository;
import com.structify.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class DirectMessageService {

    public record ConversationSummary(User partner, String lastMessage, OffsetDateTime lastTime, long unreadCount) {}

    @Autowired
    private DirectMessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private EmailService emailService;

    @Transactional
    public DirectMessage sendMessage(User sender, User recipient, String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Message cannot be empty.");
        }
        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException("You cannot send a message to yourself.");
        }

        DirectMessage msg = new DirectMessage(sender, recipient, content.trim());
        DirectMessage saved = messageRepository.save(msg);

        String preview = content.trim().length() > 80 ? content.trim().substring(0, 77) + "..." : content.trim();
        notificationService.sendNotification(
                recipient,
                "New Direct Message",
                sender.getDisplayName() + ": " + preview,
                "MESSAGE"
        );
        emailService.sendEmailAsync(
                recipient.getEmail(),
                "Structify — New Message from " + sender.getDisplayName(),
                "Hello,\n\nYou received a new message from " + sender.getDisplayName() + ":\n\n\"" + preview + "\"\n\nLog in to Structify to reply."
        );

        return saved;
    }

    @Transactional
    public List<DirectMessage> getConversationAndMarkRead(User currentUser, User partner) {
        List<DirectMessage> unread = messageRepository.findBySenderIdAndRecipientIdAndIsReadFalse(partner.getId(), currentUser.getId());
        if (!unread.isEmpty()) {
            for (DirectMessage m : unread) {
                m.setRead(true);
            }
            messageRepository.saveAll(unread);
        }
        return messageRepository.findConversation(currentUser.getId(), partner.getId());
    }

    public List<ConversationSummary> getConversations(User currentUser) {
        List<DirectMessage> all = messageRepository.findAllForUser(currentUser.getId());
        Map<UUID, DirectMessage> latestByPartner = new LinkedHashMap<>();
        Map<UUID, User> partners = new LinkedHashMap<>();

        for (DirectMessage m : all) {
            User partner = m.getSender().getId().equals(currentUser.getId()) ? m.getRecipient() : m.getSender();
            if (!latestByPartner.containsKey(partner.getId())) {
                latestByPartner.put(partner.getId(), m);
                partners.put(partner.getId(), partner);
            }
        }

        List<ConversationSummary> summaries = new ArrayList<>();
        for (Map.Entry<UUID, DirectMessage> entry : latestByPartner.entrySet()) {
            UUID partnerId = entry.getKey();
            DirectMessage last = entry.getValue();
            long unread = messageRepository.countBySenderIdAndRecipientIdAndIsReadFalse(partnerId, currentUser.getId());
            summaries.add(new ConversationSummary(partners.get(partnerId), last.getContent(), last.getCreatedAt(), unread));
        }
        return summaries;
    }

    public long getUnreadCount(UUID userId) {
        return messageRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    public Optional<User> findUserById(UUID id) {
        return userRepository.findById(id);
    }
}
