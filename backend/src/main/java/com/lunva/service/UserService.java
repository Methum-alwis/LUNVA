package com.lunva.service;

import com.lunva.entity.User;
import com.lunva.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    /**
     * Register a new user
     * @param user the user to register
     * @return the saved user
     * @throws IllegalArgumentException if email already exists
     */
    public User registerUser(User user) {
        // Check if email already exists
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("Email already exists: " + user.getEmail());
        }
        
        // Encode password before saving
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        
        return userRepository.save(user);
    }
    
    /**
     * Authenticate user login
     * @param email the user's email
     * @param password the user's password
     * @return the user if authentication successful
     * @throws IllegalArgumentException if credentials are invalid
     */
    public User loginUser(String email, String password) {
        Optional<User> userOptional = userRepository.findByEmailAndIsActive(email, true);
        
        if (userOptional.isEmpty()) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        
        User user = userOptional.get();
        
        // Check password
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        
        return user;
    }
    
    /**
     * Find user by email
     * @param email the email to search for
     * @return the user if found
     */
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    
    /**
     * Find user by ID
     * @param id the user ID
     * @return the user if found
     */
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }
    
    /**
     * Get all users
     * @return list of all users
     */
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
    
    /**
     * Get all active users
     * @return list of active users
     */
    public List<User> getActiveUsers() {
        return userRepository.findAll().stream()
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .toList();
    }
    
    /**
     * Update user information
     * @param user the user to update
     * @return the updated user
     */
    public User updateUser(User user) {
        if (user.getId() == null) {
            throw new IllegalArgumentException("User ID cannot be null for update");
        }
        
        Optional<User> existingUser = userRepository.findById(user.getId());
        if (existingUser.isEmpty()) {
            throw new IllegalArgumentException("User not found with ID: " + user.getId());
        }
        
        User existing = existingUser.get();
        if (user.getFirstName() != null && !user.getFirstName().trim().isEmpty()) {
            existing.setFirstName(user.getFirstName());
        }
        if (user.getLastName() != null && !user.getLastName().trim().isEmpty()) {
            existing.setLastName(user.getLastName());
        }
        if (user.getEmail() != null && !user.getEmail().trim().isEmpty()) {
            existing.setEmail(user.getEmail());
        }
        if (user.getPhoneNumber() != null) {
            existing.setPhoneNumber(user.getPhoneNumber());
        }
        if (user.getAddress() != null) {
            existing.setAddress(user.getAddress().trim());
        }
        if (user.getCity() != null) {
            existing.setCity(user.getCity().trim());
        }
        if (user.getDistrict() != null) {
            existing.setDistrict(user.getDistrict().trim());
        }
        if (user.getPostalCode() != null) {
            existing.setPostalCode(user.getPostalCode().trim());
        }
        if (user.getRole() != null && !user.getRole().trim().isEmpty()) {
            existing.setRole(user.getRole().trim());
        }
        if (user.getLoyaltyPoints() != null) {
            existing.setLoyaltyPoints(user.getLoyaltyPoints());
        }
        if (user.getMembershipTier() != null && !user.getMembershipTier().trim().isEmpty()) {
            existing.setMembershipTier(user.getMembershipTier().trim());
        }
        if (user.getIsActive() != null) {
            existing.setIsActive(user.getIsActive());
        }

        String newPassword = user.getPassword();
        if (newPassword != null && !newPassword.trim().isEmpty()
                && !newPassword.equals(existing.getPassword())
                && !newPassword.startsWith("$2a$")) {
            existing.setPassword(passwordEncoder.encode(newPassword));
        }
        
        return userRepository.save(existing);
    }
    
    /**
     * Deactivate user account
     * @param id the user ID to deactivate
     */
    public void deactivateUser(Long id) {
        Optional<User> userOptional = userRepository.findById(id);
        if (userOptional.isPresent()) {
            User user = userOptional.get();
            user.setIsActive(false);
            userRepository.save(user);
        }
    }
    
    /**
     * Check if email exists
     * @param email the email to check
     * @return true if email exists, false otherwise
     */
    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email);
    }
    
    /**
     * Get user count
     * @return total number of users
     */
    public long getUserCount() {
        return userRepository.count();
    }
    
    /**
     * Get active user count
     * @return number of active users
     */
    public long getActiveUserCount() {
        return userRepository.countByIsActiveTrue();
    }
    
    /**
     * Delete user account
     * @param id the user ID to delete
     */
    public void deleteUser(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        
        if (!userRepository.existsById(id)) {
            throw new IllegalArgumentException("User not found with ID: " + id);
        }
        
        userRepository.deleteById(id);
    }
}

