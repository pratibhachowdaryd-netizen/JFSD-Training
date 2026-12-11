
package com.approvalflow.controller;

import com.approvalflow.entity.User;
import com.approvalflow.service.UserService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // Register a new user.
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody User user) {

        if (user.getName() == null || user.getName().isBlank()
                || user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()
                || user.getRole() == null || user.getRole().isBlank()) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "All fields are required"));
        }

        if (userService.userExists(user.getEmail())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Email already registered"));
        }

        String role = user.getRole().toUpperCase();

        if (!role.equals("USER")
                && !role.equals("REVIEWER")
                && !role.equals("ADMIN")) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid role"));
        }

        user.setRole(role);
        user.setPasswordHash(null);
        user.setActive(true);

        User savedUser = userService.saveUser(user);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toSafeResponse(savedUser));
    }

    // Get all users.
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllUsers() {

        List<Map<String, Object>> users =
                userService.getAllUsers()
                        .stream()
                        .map(this::toSafeResponse)
                        .toList();

        return ResponseEntity.ok(users);
    }

    // Get one user by ID.
    @GetMapping("/{id}")
    public ResponseEntity<?> getUserById(@PathVariable String id) {

        try {
            return ResponseEntity.ok(
                    toSafeResponse(userService.getUserById(id)));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Activate or deactivate a user.
    @PatchMapping("/{id}/active")
    public ResponseEntity<?> updateActiveStatus(
            @PathVariable String id,
            @RequestBody Map<String, Boolean> body) {

        Boolean active = body.get("active");

        if (active == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Active field is required"));
        }

        try {
            User updatedUser =
                    userService.updateUserActiveStatus(id, active);

            return ResponseEntity.ok(toSafeResponse(updatedUser));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Return safe user details without password information.
    private Map<String, Object> toSafeResponse(User user) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", user.getId());
        response.put("name", user.getName());
        response.put("email", user.getEmail());
        response.put("role", user.getRole());
        response.put("active", user.getActive());
        response.put("activeRequestCount", user.getActiveRequestCount());
        response.put("createdAt", user.getCreatedAt());
        response.put("updatedAt", user.getUpdatedAt());

        return response;
    }
}
