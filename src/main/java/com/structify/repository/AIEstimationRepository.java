package com.structify.repository;

import com.structify.model.AIEstimation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AIEstimationRepository extends JpaRepository<AIEstimation, UUID> {
    List<AIEstimation> findByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<AIEstimation> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<AIEstimation> findByIdAndUserId(UUID id, UUID userId);
}
