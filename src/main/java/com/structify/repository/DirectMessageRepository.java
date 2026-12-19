package com.structify.repository;

import com.structify.model.DirectMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DirectMessageRepository extends JpaRepository<DirectMessage, UUID> {

    @Query("SELECT m FROM DirectMessage m WHERE (m.sender.id = :userA AND m.recipient.id = :userB) OR (m.sender.id = :userB AND m.recipient.id = :userA) ORDER BY m.createdAt ASC")
    List<DirectMessage> findConversation(@Param("userA") UUID userA, @Param("userB") UUID userB);

    @Query("SELECT m FROM DirectMessage m WHERE m.sender.id = :userId OR m.recipient.id = :userId ORDER BY m.createdAt DESC")
    List<DirectMessage> findAllForUser(@Param("userId") UUID userId);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    long countBySenderIdAndRecipientIdAndIsReadFalse(UUID senderId, UUID recipientId);

    List<DirectMessage> findBySenderIdAndRecipientIdAndIsReadFalse(UUID senderId, UUID recipientId);
}
