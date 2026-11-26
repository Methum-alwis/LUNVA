package com.lunva.service;

import com.lunva.entity.Order;
import com.lunva.entity.User;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Object-level authorization for customer orders (prevents IDOR on /payment/*, /booking/* and order tracking).
 * An order is visible to: administrators, the signed-in customer whose email matches the order,
 * or the guest browser session that created it.
 */
@Service
public class OrderAccessService {

    private static final String OWNED_ORDERS_KEY = "lunvaOwnedBookingIds";

    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated()
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @SuppressWarnings("unchecked")
    public void grant(HttpSession session, Collection<Long> bookingIds) {
        if (session == null || bookingIds == null) return;
        Set<Long> owned = (Set<Long>) session.getAttribute(OWNED_ORDERS_KEY);
        if (owned == null) owned = new LinkedHashSet<>();
        owned.addAll(bookingIds);
        session.setAttribute(OWNED_ORDERS_KEY, owned);
    }

    public void grant(HttpSession session, Long bookingId) {
        if (bookingId != null) grant(session, java.util.List.of(bookingId));
    }

    @SuppressWarnings("unchecked")
    public boolean canAccess(HttpSession session, Order booking) {
        if (booking == null) return false;
        if (isAdmin()) return true;
        if (session == null) return false;
        Set<Long> owned = (Set<Long>) session.getAttribute(OWNED_ORDERS_KEY);
        if (owned != null && owned.contains(booking.getId())) return true;
        User user = (User) session.getAttribute("user");
        return user != null && user.getEmail() != null && booking.getCustomerEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(booking.getCustomerEmail().trim());
    }
}
