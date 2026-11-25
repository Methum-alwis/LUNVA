package com.lunva.repository;

import com.lunva.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    /**
     * Find user by email
     * @param email the email to search for
     * @return Optional<User> containing the user if found
     */
    Optional<User> findByEmail(String email);
    
    /**
     * Check if user exists by email
     * @param email the email to check
     * @return true if user exists, false otherwise
     */
    boolean existsByEmail(String email);
    
    /**
     * Find user by email and active status
     * @param email the email to search for
     * @param isActive the active status
     * @return Optional<User> containing the user if found and active
     */
    Optional<User> findByEmailAndIsActive(String email, Boolean isActive);
    
    /**
     * Find user by email and password (for login validation)
     * @param email the email to search for
     * @param password the password to validate
     * @return Optional<User> containing the user if credentials match
     */
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.password = :password AND u.isActive = true")
    Optional<User> findByEmailAndPassword(@Param("email") String email, @Param("password") String password);
    
    /**
     * Count active users
     * @return number of active users
     */
    long countByIsActiveTrue();
    
    @Query("SELECT COUNT(u) FROM User u")
    Long countAllUsers();
}
