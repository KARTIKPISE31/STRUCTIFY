package com.structify.service;

import com.structify.dto.BuilderRegistrationDto;
import com.structify.model.Builder;
import com.structify.model.Role;
import com.structify.model.User;
import com.structify.repository.BuilderRepository;
import com.structify.repository.RoleRepository;
import com.structify.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class BuilderService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * Registers a new Builder: creates user account and saves builder profile with PENDING status.
     */
    @Transactional
    public Builder registerBuilder(BuilderRegistrationDto dto) {
        String cleanEmail = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        if (builderRepository.existsByLicenseNumber(dto.getLicenseNumber())) {
            throw new IllegalArgumentException("A contractor license number with this ID is already registered.");
        }

        // Fetch ROLE_BUILDER role
        Role builderRole = roleRepository.findByName("ROLE_BUILDER")
                .orElseThrow(() -> new IllegalStateException("ROLE_BUILDER was not found in the database. Please run schema.sql seeding first."));

        // 1. Create and save User credentials
        User user = new User(
                cleanEmail,
                passwordEncoder.encode(dto.getPassword()),
                builderRole,
                "ACTIVE"
        );
        user = userRepository.save(user);

        // 2. Create and save Builder registration profile
        Builder builder = new Builder(
                user,
                dto.getBusinessName(),
                dto.getLicenseNumber(),
                dto.getExperienceYears(),
                dto.getSpecialization(),
                dto.getPhone(),
                dto.getAddress(),
                "PENDING"
        );

        return builderRepository.save(builder);
    }

    /**
     * Lists all builders awaiting administrator verification.
     */
    public List<Builder> getPendingBuilders() {
        return builderRepository.findByVerificationStatus("PENDING");
    }

    /**
     * Approves a builder registration request.
     */
    @Transactional
    public void approveBuilder(UUID builderId) {
        Builder builder = builderRepository.findById(builderId)
                .orElseThrow(() -> new IllegalArgumentException("Builder profile not found with ID: " + builderId));
        builder.setVerificationStatus("APPROVED");
        builderRepository.save(builder);
    }

    /**
     * Rejects a builder registration request.
     */
    @Transactional
    public void rejectBuilder(UUID builderId) {
        Builder builder = builderRepository.findById(builderId)
                .orElseThrow(() -> new IllegalArgumentException("Builder profile not found with ID: " + builderId));
        builder.setVerificationStatus("REJECTED");
        builderRepository.save(builder);
    }

    /**
     * Retrieves a builder profile associated with a user ID.
     */
    public Optional<Builder> findByUserId(UUID userId) {
        return builderRepository.findByUserId(userId);
    }

    /**
     * Updates an existing builder profile.
     */
    @Transactional
    public Builder updateProfile(UUID builderId, Builder profileData) {
        Builder builder = builderRepository.findById(builderId)
                .orElseThrow(() -> new IllegalArgumentException("Builder profile not found with ID: " + builderId));

        builder.setCompanyName(profileData.getCompanyName());
        builder.setSpecialization(profileData.getSpecialization());
        builder.setLocation(profileData.getLocation());
        builder.setContactNumber(profileData.getContactNumber());
        builder.setExperienceYears(profileData.getExperienceYears());
        builder.setBudgetRangeMin(profileData.getBudgetRangeMin());
        builder.setBudgetRangeMax(profileData.getBudgetRangeMax());
        builder.setBio(profileData.getBio());
        builder.setProfilePictureUrl(profileData.getProfilePictureUrl());

        return builderRepository.save(builder);
    }

    /**
     * Finds a builder by ID.
     */
    public Optional<Builder> getBuilderById(UUID id) {
        return builderRepository.findById(id);
    }

    /**
     * Gets all distinct specializations of approved builders.
     */
    public List<String> getDistinctSpecializations() {
        return builderRepository.findDistinctSpecializations();
    }

    /**
     * Gets all distinct locations of approved builders.
     */
    public List<String> getDistinctLocations() {
        return builderRepository.findDistinctLocations();
    }

    /**
     * Searches approved builders based on filters.
     */
    public List<Builder> searchVettedBuilders(
            String keyword,
            String specialization,
            String location,
            java.math.BigDecimal minBudget,
            java.math.BigDecimal maxBudget,
            Integer minExperience,
            java.math.BigDecimal minRating
    ) {
        return builderRepository.searchVettedBuilders(
                keyword,
                specialization,
                location,
                minBudget,
                maxBudget,
                minExperience,
                minRating
        );
    }
}
