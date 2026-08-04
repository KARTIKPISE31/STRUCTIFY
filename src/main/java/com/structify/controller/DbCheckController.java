package com.structify.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller to verify the connection status with the Supabase PostgreSQL database.
 */
@RestController
public class DbCheckController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/db-check")
    public Map<String, Object> checkDatabaseConnection() {
        Map<String, Object> response = new HashMap<>();
        try {
            // Execute a simple query to verify database is alive and accepting connections
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result != null && result == 1) {
                response.put("status", "UP");
                response.put("message", "Connected successfully to Supabase PostgreSQL database!");
            } else {
                response.put("status", "DOWN");
                response.put("message", "Database was reached but returned an unexpected value.");
            }
        } catch (Exception e) {
            response.put("status", "DOWN");
            response.put("message", "Failed to connect to the database!");
            response.put("error", e.getMessage());
        }
        return response;
    }
}
