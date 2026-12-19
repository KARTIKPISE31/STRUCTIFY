package com.structify.service;

import com.structify.dto.UserRegistrationDto;
import com.structify.model.Role;
import com.structify.model.User;
import com.structify.repository.RoleRepository;
import com.structify.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /**
     * Registers a new standard client (User) with ROLE_USER.
     */
    @Transactional
    public User registerUser(UserRegistrationDto registrationDto) {
        String cleanEmail = registrationDto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        // Fetch standard client role
        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> new IllegalStateException("ROLE_USER was not found in the database. Please run schema.sql seeding first."));

        // Build user details and hash password
        User user = new User(
                cleanEmail,
                passwordEncoder.encode(registrationDto.getPassword()),
                userRole,
                "ACTIVE"
        );

        return userRepository.save(user);
    }

    /**
     * Checks if email is already in use.
     */
    public boolean emailExists(String email) {
        return email != null && userRepository.existsByEmailIgnoreCase(email.trim());
    }

    /**
     * Retrieves all registered user accounts.
     */
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Toggles a user's status between ACTIVE and BLOCKED.
     */
    @Transactional
    public void toggleUserStatus(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + userId));
        if ("ACTIVE".equals(user.getStatus())) {
            user.setStatus("BLOCKED");
        } else {
            user.setStatus("ACTIVE");
        }
        userRepository.save(user);
    }

    /**
     * Count total users in the system.
     */
    public long countTotalUsers() {
        return userRepository.count();
    }

    /**
     * Count users by role name.
     */
    public long countUsersByRoleName(String roleName) {
        return userRepository.countByRoleName(roleName);
    }

    public User findByEmail(String email) {
        if (email == null) return null;
        return userRepository.findByEmailIgnoreCase(email.trim()).orElse(null);
    }

    public User findById(UUID id) {
        if (id == null) return null;
        return userRepository.findById(id).orElse(null);
    }

    @Transactional
    public User updateAccountProfile(User user, String fullName, String phone, String city, String bio, String profilePictureUrl) {
        user.setFullName(fullName != null ? fullName.trim() : null);
        user.setPhone(phone != null ? phone.trim() : null);
        user.setCity(city != null ? city.trim() : null);
        user.setBio(bio != null ? bio.trim() : null);
        if (profilePictureUrl != null && !profilePictureUrl.trim().isEmpty()) {
            user.setProfilePictureUrl(profilePictureUrl.trim());
        }
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(User user, String currentPassword, String newPassword) {
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters long.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}

