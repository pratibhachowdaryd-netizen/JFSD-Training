
package com.approvalflow.service;

import com.approvalflow.entity.User;
import com.approvalflow.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Find user by email.
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found: " + email));
    }

    // Find user by ID.
    public User getUserById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));
    }

    // Get all users.
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // Check whether an email already exists.
    public boolean userExists(String email) {
        return userRepository.existsByEmail(email);
    }

    // Save a new user.
    public User saveUser(User user) {
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        user.setActive(true);

        return userRepository.save(user);
    }

    // Activate or deactivate a user.
    public User updateUserActiveStatus(String id, boolean active) {

        User user = getUserById(id);

        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        user.setVersion(user.getVersion() + 1);

        return userRepository.save(user);
    }
}
