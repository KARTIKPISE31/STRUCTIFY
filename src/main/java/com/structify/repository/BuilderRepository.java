package com.structify.repository;

import com.structify.model.Builder;
import com.structify.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BuilderRepository extends JpaRepository<Builder, UUID> {
    Optional<Builder> findByUser(User user);
    Optional<Builder> findByUserId(UUID userId);
    List<Builder> findByVerificationStatus(String verificationStatus);
    boolean existsByLicenseNumber(String licenseNumber);

    @org.springframework.data.jpa.repository.Query("SELECT b FROM Builder b WHERE b.verificationStatus = 'APPROVED' " +
            "AND (:keyword IS NULL OR :keyword = '' OR LOWER(b.companyName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(b.specialization) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(b.location) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(b.bio) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:specialization IS NULL OR :specialization = '' OR b.specialization = :specialization) " +
            "AND (:location IS NULL OR :location = '' OR b.location = :location) " +
            "AND (:minBudget IS NULL OR b.budgetRangeMin >= :minBudget) " +
            "AND (:maxBudget IS NULL OR b.budgetRangeMax <= :maxBudget) " +
            "AND (:minExperience IS NULL OR b.experienceYears >= :minExperience) " +
            "AND (:minRating IS NULL OR b.rating >= :minRating)")
    List<Builder> searchVettedBuilders(
            @org.springframework.data.repository.query.Param("keyword") String keyword,
            @org.springframework.data.repository.query.Param("specialization") String specialization,
            @org.springframework.data.repository.query.Param("location") String location,
            @org.springframework.data.repository.query.Param("minBudget") java.math.BigDecimal minBudget,
            @org.springframework.data.repository.query.Param("maxBudget") java.math.BigDecimal maxBudget,
            @org.springframework.data.repository.query.Param("minExperience") Integer minExperience,
            @org.springframework.data.repository.query.Param("minRating") java.math.BigDecimal minRating
    );

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT b.specialization FROM Builder b WHERE b.verificationStatus = 'APPROVED' AND b.specialization IS NOT NULL AND b.specialization <> ''")
    List<String> findDistinctSpecializations();

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT b.location FROM Builder b WHERE b.verificationStatus = 'APPROVED' AND b.location IS NOT NULL AND b.location <> ''")
    List<String> findDistinctLocations();
}
