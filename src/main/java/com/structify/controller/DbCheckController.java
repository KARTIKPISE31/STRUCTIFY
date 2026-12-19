package com.structify.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Health check and admin-only database connectivity endpoints.
 */
@RestController
public class DbCheckController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result != null && result == 1) {
                return ResponseEntity.ok(Map.of("status", "UP"));
            }
        } catch (Exception ignored) {
            // Fall through to unhealthy status
        }
        return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
    }

    @GetMapping("/db-check")
    public Map<String, Object> checkDatabaseConnection() {
        Map<String, Object> response = new HashMap<>();
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result != null && result == 1) {
                response.put("status", "UP");
                response.put("message", "Database connection is healthy.");
            } else {
                response.put("status", "DOWN");
                response.put("message", "Database returned an unexpected value.");
            }
        } catch (Exception e) {
            response.put("status", "DOWN");
            response.put("message", "Failed to connect to the database.");
        }
        return response;
    }
}
