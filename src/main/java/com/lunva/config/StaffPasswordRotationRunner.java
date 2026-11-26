package com.lunva.config;

import com.lunva.entity.User;
import com.lunva.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * One-shot, opt-in rotation of the seeded staff passwords (admin@lunva.lk and cashier@lunva.lk).
 *
 * <p>Active ONLY when the application is started with {@code --lunva.rotate-staff-passwords=true}
 * (see {@code scripts/rotate-local-secrets.ps1}). The new passwords are read from the
 * {@code LUNVA_ADMIN_PASSWORD} / {@code LUNVA_CASHIER_PASSWORD} environment variables, validated against a
 * strength policy, hashed with the application's BCrypt {@link PasswordEncoder}, stored, and the process
 * then exits. Plaintext passwords are never logged, persisted, or committed.</p>
 */
@Component
@ConditionalOnProperty(prefix = "lunva", name = "rotate-staff-passwords", havingValue = "true")
@Order(100)
public class StaffPasswordRotationRunner implements ApplicationRunner {

    public static final String ADMIN_EMAIL = "admin@lunva.lk";
    public static final String CASHIER_EMAIL = "cashier@lunva.lk";

    private static final int MIN_LENGTH = 12;
    private static final int MAX_LENGTH = 72; // BCrypt input limit
    private static final String SYMBOLS = "!@#^*()-_=+[]{}.,:?~";
    private static final Pattern ALLOWED = Pattern.compile("^[A-Za-z0-9!@#^*()\\-_=+\\[\\]{}.,:?~]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationContext applicationContext;
    private final String adminPassword;
    private final String cashierPassword;

    public StaffPasswordRotationRunner(UserRepository userRepository,
                                       PasswordEncoder passwordEncoder,
                                       ApplicationContext applicationContext,
                                       @Value("${lunva.bootstrap.admin-password:}") String adminPassword,
                                       @Value("${lunva.bootstrap.cashier-password:}") String cashierPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.applicationContext = applicationContext;
        this.adminPassword = adminPassword;
        this.cashierPassword = cashierPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        int code = rotateAll();
        System.exit(SpringApplication.exit(applicationContext, () -> code));
    }

    /**
     * Validates and rotates both accounts atomically (nothing is saved unless both pass).
     *
     * @return 0 on success, 2 on any validation or persistence failure
     */
    public int rotateAll() {
        try {
            User admin = userRepository.findByEmail(ADMIN_EMAIL)
                    .orElseThrow(() -> new IllegalArgumentException("Account not found: " + ADMIN_EMAIL));
            User cashier = userRepository.findByEmail(CASHIER_EMAIL)
                    .orElseThrow(() -> new IllegalArgumentException("Account not found: " + CASHIER_EMAIL));

            String newAdmin = adminPassword == null ? null : adminPassword.trim();
            String newCashier = cashierPassword == null ? null : cashierPassword.trim();

            validateStrength(newAdmin, ADMIN_EMAIL);
            validateStrength(newCashier, CASHIER_EMAIL);
            if (newAdmin.equals(newCashier)) {
                throw new IllegalArgumentException("Admin and cashier passwords must be different.");
            }
            if (passwordEncoder.matches(newAdmin, admin.getPassword())) {
                throw new IllegalArgumentException("New password for " + ADMIN_EMAIL + " must differ from the current one.");
            }
            if (passwordEncoder.matches(newCashier, cashier.getPassword())) {
                throw new IllegalArgumentException("New password for " + CASHIER_EMAIL + " must differ from the current one.");
            }

            LocalDateTime now = LocalDateTime.now();
            admin.setPassword(passwordEncoder.encode(newAdmin));
            admin.setUpdatedAt(now);
            cashier.setPassword(passwordEncoder.encode(newCashier));
            cashier.setUpdatedAt(now);
            userRepository.save(admin);
            userRepository.save(cashier);

            System.out.println("[LUNVA SECURITY] Staff passwords rotated and stored as BCrypt hashes for "
                    + ADMIN_EMAIL + " and " + CASHIER_EMAIL + ".");
            return 0;
        } catch (IllegalArgumentException e) {
            System.out.println("[LUNVA SECURITY] Rotation rejected, nothing was changed: " + e.getMessage());
            return 2;
        } catch (Exception e) {
            System.out.println("[LUNVA SECURITY] Rotation failed, nothing was changed: " + e.getClass().getSimpleName());
            return 2;
        }
    }

    /** Strength policy. Messages never include the password itself. */
    public static void validateStrength(String password, String email) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("A new password was not provided for " + email + ".");
        }
        if (password.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("Password for " + email + " must be at least " + MIN_LENGTH + " characters.");
        }
        if (password.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Password for " + email + " must be at most " + MAX_LENGTH + " characters.");
        }
        if (!ALLOWED.matcher(password).matches()) {
            throw new IllegalArgumentException("Password for " + email
                    + " may only contain letters, digits and these symbols: " + SYMBOLS);
        }
        boolean upper = false, lower = false, digit = false, symbol = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) upper = true;
            else if (Character.isLowerCase(c)) lower = true;
            else if (Character.isDigit(c)) digit = true;
            else symbol = true;
        }
        if (!(upper && lower && digit && symbol)) {
            throw new IllegalArgumentException("Password for " + email
                    + " must include upper-case, lower-case, a digit and a symbol.");
        }
        String lowered = password.toLowerCase();
        String localPart = email.contains("@") ? email.substring(0, email.indexOf('@')).toLowerCase() : "";
        if ((!localPart.isEmpty() && lowered.contains(localPart)) || lowered.contains("lunva") || lowered.contains("password")) {
            throw new IllegalArgumentException("Password for " + email
                    + " must not contain the account name, 'lunva' or 'password'.");
        }
    }
}
