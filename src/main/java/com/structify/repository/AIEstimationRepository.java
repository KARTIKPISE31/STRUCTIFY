package com.structify.repository;

import com.structify.model.AIEstimation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AIEstimationRepository extends JpaRepository<AIEstimation, UUID> {
    Optional<AIEstimation> findByUserId(UUID userId);
}
