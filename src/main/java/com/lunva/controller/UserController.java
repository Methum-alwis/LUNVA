package com.lunva.controller;

import java.util.ArrayList;
import java.util.List;
import com.lunva.entity.User;
import com.lunva.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/user")
public class UserController {
    
    @Autowired
    private UserService userService;

    @Autowired
    private com.lunva.service.OrderService bookingService;

    @Autowired
    private com.lunva.service.DeliveryService deliveryService;

    @Autowired
    private com.lunva.service.ProductService eventService;

    @Autowired
    private com.lunva.repository.NotificationLogRepository notificationLogRepository;

    @Autowired(required = false)
    private com.lunva.service.PayHereService payHereService;

    @Autowired(required = false)
    private com.lunva.service.SavedPaymentMethodService savedCardService;
    
    /**
     * Show registration form
     */
    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        model.addAttribute("user", new User());
        model.addAttribute("loginUser", new User());
        model.addAttribute("showRegister", true);
        return "login_signup";
    }
    
    /**
     * Process user registration
     */
    @PostMapping("/register")
    public String registerUser(@Valid @ModelAttribute("user") User user, 
                              BindingResult result,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        
        if (result.hasErrors()) {
            model.addAttribute("loginUser", new User());
            model.addAttribute("showRegister", true);
            return "login_signup";
        }
        
        try {
            // Enforce default customer role and starter loyalty tier on self-registration (prevent mass-assignment)
            user.setRole("ROLE_CUSTOMER");
            user.setLoyaltyPoints(250);
            user.setMembershipTier("SILVER");
            user.setIsActive(true);
            userService.registerUser(user);
            redirectAttributes.addFlashAttribute("successMessage", "Registration successful! Please login.");
            return "redirect:/user/login";
        } catch (IllegalArgumentException e) {
            result.rejectValue("email", "error.user", e.getMessage());
            model.addAttribute("loginUser", new User());
            model.addAttribute("showRegister", true);
            return "login_signup";
        }
    }
    
    /**
     * Show login/signup form
     */
    @GetMapping("/login")
    public String showLoginForm(@RequestParam(required = false) String error, Model model) {
        model.addAttribute("user", new User());
        model.addAttribute("loginUser", new User());
        if (error != null && !error.trim().isEmpty()) {
            model.addAttribute("errorMessage", error);
        }
        return "login_signup";
    }
    
    /**
     * Process user login
     */
    @PostMapping("/login")
    public String loginUser(@ModelAttribute("loginUser") User user,
                           HttpSession session,
                           RedirectAttributes redirectAttributes) {
        
        try {
            User authenticatedUser = userService.loginUser(user.getEmail(), user.getPassword());
            
            // Build granted authorities strictly from database user role (ADMIN, CASHIER, CUSTOMER)
            List<GrantedAuthority> authorities = new ArrayList<>();
            String role = authenticatedUser.getRole();
            boolean isAdmin = "ROLE_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
            boolean isCashier = !isAdmin && ("ROLE_CASHIER".equalsIgnoreCase(role) || "CASHIER".equalsIgnoreCase(role));
            if (isAdmin) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                authorities.add(new SimpleGrantedAuthority("ROLE_CASHIER"));
                authorities.add(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
                if (!"ROLE_ADMIN".equals(authenticatedUser.getRole())) {
                    authenticatedUser.setRole("ROLE_ADMIN");
                }
            } else if (isCashier) {
                authorities.add(new SimpleGrantedAuthority("ROLE_CASHIER"));
                authorities.add(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
                if (!"ROLE_CASHIER".equals(authenticatedUser.getRole())) {
                    authenticatedUser.setRole("ROLE_CASHIER");
                }
            } else {
                authorities.add(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
            }

            // Set session attribute
            session.setAttribute("user", authenticatedUser);
            
            // Authenticate with Spring Security and persist context in HttpSession
            Authentication auth = new UsernamePasswordAuthenticationToken(
                authenticatedUser.getEmail(), 
                null, 
                authorities
            );
            SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
            securityContext.setAuthentication(auth);
            SecurityContextHolder.setContext(securityContext);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, securityContext);
            
            redirectAttributes.addFlashAttribute("successMessage", "Welcome back, " + authenticatedUser.getFullName() + "!");
            if (isAdmin) return "redirect:/admin-dashboard";
            if (isCashier) return "redirect:/pos";
            return "redirect:/";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/user/login";
        }
    }
    
    /**
     * Process user logout
     */
    @GetMapping("/logout")
    public String logoutUser(HttpSession session, RedirectAttributes redirectAttributes) {
        // Clear Spring Security context
        SecurityContextHolder.clearContext();
        
        // Invalidate session
        session.invalidate();
        
        redirectAttributes.addFlashAttribute("successMessage", "You have been logged out successfully.");
        return "redirect:/user/login";
    }
    
    /**
     * Show user profile
     */
    @GetMapping("/profile")
    public String showUserProfile(HttpSession session, Model model) {
        User sessionUser = (User) session.getAttribute("user");
        if (sessionUser == null) {
            return "redirect:/user/login";
        }
        
        User user = userService.findById(sessionUser.getId()).orElse(sessionUser);
        session.setAttribute("user", user);
        List<com.lunva.entity.Order> userOrders = bookingService.getBookingsByCustomerEmail(user.getEmail());

        java.util.Map<Long, List<com.lunva.entity.OrderStatusHistory>> orderHistories = new java.util.HashMap<>();
        double totalSpent = 0.0;
        int activeShipments = 0;
        for (com.lunva.entity.Order b : userOrders) {
            if (b.getId() != null) {
                orderHistories.put(b.getId(), deliveryService.getOrderHistory(b.getId()));
            }
            double amt = b.getTotalAmount() != null ? b.getTotalAmount()
                    : (b.getEvent() != null && b.getEvent().getPrice() != null ? b.getEvent().getPrice() * (b.getNumberOfSeats() != null ? b.getNumberOfSeats() : 1) : 0.0);
            String st = b.getDeliveryStatus() != null ? b.getDeliveryStatus().toLowerCase() : "";
            if (!st.contains("cancel") && !st.contains("return")) {
                totalSpent += amt;
            }
            if (!st.contains("deliver") && !st.contains("cancel") && !st.contains("return")) {
                activeShipments++;
            }
        }

        List<com.lunva.entity.Product> recommendedPieces = eventService.getAllEvents().stream()
                .filter(com.lunva.entity.Product::isAvailable)
                .limit(4)
                .toList();

        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", true);
        model.addAttribute("userOrders", userOrders);
        model.addAttribute("orderHistories", orderHistories);
        model.addAttribute("totalOrdersCount", userOrders.size());
        model.addAttribute("activeShipmentsCount", activeShipments);
        model.addAttribute("totalSpent", totalSpent);
        model.addAttribute("recommendedPieces", recommendedPieces);
        model.addAttribute("savedCards", savedCardService != null ? savedCardService.getActiveCardsForUser(user.getId()) : java.util.List.of());
        model.addAttribute("payhereConfigured", payHereService != null && payHereService.isEnabledAndConfigured());
        model.addAttribute("payhereSandbox", payHereService == null || payHereService.isSandbox());
        model.addAttribute("payhereTokenizationAvailable", payHereService != null && payHereService.isTokenizationAvailable());
        model.addAttribute("payhereChargingEnabled", payHereService != null && payHereService.isSavedCardChargingEnabled());
        return "user_edit";
    }
    
    /**
     * Update user profile
     */
    @PostMapping("/profile")
    public String updateUserProfile(@ModelAttribute("user") User user,
                                   @RequestParam(required = false) String newPassword,
                                   HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        
        try {
            User sessionUser = (User) session.getAttribute("user");
            if (sessionUser == null) {
                return "redirect:/user/login";
            }
            
            // Preserve the original ID, immutable email, role, and loyalty status
            user.setId(sessionUser.getId());
            user.setEmail(sessionUser.getEmail());
            user.setRole(sessionUser.getRole());
            user.setLoyaltyPoints(sessionUser.getLoyaltyPoints());
            user.setMembershipTier(sessionUser.getMembershipTier());
            
            // Update password if new password is provided
            if (newPassword != null && !newPassword.trim().isEmpty()) {
                // Validate password length
                if (newPassword.length() < 6) {
                    redirectAttributes.addFlashAttribute("errorMessage", "Password must be at least 6 characters long");
                    return "redirect:/user/profile";
                }
                user.setPassword(newPassword);
            } else {
                // Keep the original password
                user.setPassword(sessionUser.getPassword());
            }
            
            User updatedUser = userService.updateUser(user);
            session.setAttribute("user", updatedUser);
            redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully!");
            return "redirect:/user/profile";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error updating profile: " + e.getMessage());
            return "redirect:/user/profile";
        }
    }
    
    /**
     * Delete user account
     */
    @PostMapping("/delete")
    public String deleteUserAccount(HttpSession session, RedirectAttributes redirectAttributes) {
        try {
            User sessionUser = (User) session.getAttribute("user");
            if (sessionUser == null) {
                return "redirect:/user/login";
            }
            
            // Delete user from database
            userService.deleteUser(sessionUser.getId());
            
            // Clear session and security context
            SecurityContextHolder.clearContext();
            session.invalidate();
            
            redirectAttributes.addFlashAttribute("successMessage", "Your account has been deleted successfully.");
            return "redirect:/user/login";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error deleting account: " + e.getMessage());
            return "redirect:/user/profile";
        }
    }
    
    /**
     * Check if email exists (AJAX endpoint)
     */
    @GetMapping("/check-email")
    @ResponseBody
    public boolean checkEmail(@RequestParam String email) {
        return userService.emailExists(email);
    }

    /**
     * Honest password-reset concierge request endpoint (never leaks whether an email is registered,
     * logs a verifiable recovery ticket in MySQL, and discloses that automated SMTP is not configured).
     */
    @PostMapping("/password-reset-request")
    @ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> requestPasswordReset(
            @RequestBody java.util.Map<String, String> body) {
        String email = body != null && body.get("email") != null ? body.get("email").trim().toLowerCase() : "";
        java.util.Map<String, Object> res = new java.util.HashMap<>();
        if (email.isEmpty() || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            res.put("success", false);
            res.put("message", "Please enter a valid email address.");
            return org.springframework.http.ResponseEntity.badRequest().body(res);
        }

        String ticketRef = "RST-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        boolean registered = userService.emailExists(email);
        com.lunva.entity.NotificationLog log = new com.lunva.entity.NotificationLog(
                0L,
                email,
                "PASSWORD_RESET",
                ticketRef,
                registered
                        ? "Verified client requested password reset (Ticket " + ticketRef + "). Manual concierge assistance required until SMTP is configured."
                        : "Password reset requested for unrecognised email (Ticket " + ticketRef + ").",
                "LOGGED_AWAITING_SMTP"
        );
        notificationLogRepository.save(log);

        res.put("success", true);
        res.put("referenceId", ticketRef);
        res.put("smtpConfigured", false);
        res.put("message", "If an account exists for " + email + ", recovery request " + ticketRef
                + " has been logged with LUNVA Concierge. Automated email dispatch requires SMTP configuration; please quote "
                + ticketRef + " at our Colombo concierge desk (+94 11 268 5500) for verified account recovery.");
        return org.springframework.http.ResponseEntity.ok(res);
    }
}

