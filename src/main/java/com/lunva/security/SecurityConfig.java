package com.lunva.security;

import com.lunva.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${lunva.cors.allowed-origins:http://localhost:8080}")
    private String allowedOriginsRaw;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return username -> userRepository.findByEmailAndIsActive(username, true)
                .map(u -> {
                    String role = (u.getRole() != null && !u.getRole().isBlank()) ? u.getRole().trim() : "ROLE_CUSTOMER";
                    if (!role.startsWith("ROLE_")) role = "ROLE_" + role;
                    return new org.springframework.security.core.userdetails.User(
                            u.getEmail(),
                            u.getPassword(),
                            List.of(new SimpleGrantedAuthority(role))
                    );
                })
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOriginsRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty() && !"*".equals(s))
                .toList();
        config.setAllowedOrigins(origins.isEmpty() ? List.of("http://localhost:8080") : origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Accept", "Origin"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        requestHandler.setCsrfRequestAttributeName("_csrf");

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(authz -> authz
                // Public storefront, SEO, healthcheck, static assets, and customer shopping endpoints
                .requestMatchers(
                    "/", "/about", "/contact", "/track", "/order/**", "/error",
                    "/robots.txt", "/sitemap.xml", "/actuator/health",
                    "/events", "/events/**", "/products", "/products/**", "/collections",
                    "/cart", "/book", "/book/**", "/checkout", "/search",
                    "/payment/select", "/payment/card/**", "/payment/process", "/payment/success/**", "/payment/booking/**",
                    "/payment/payhere/return", "/payment/payhere/cancel", "/payment/status/**", "/payment/pending/**", "/payment/failed/**",
                    "/user/register", "/user/login", "/user/logout", "/user/check-email", "/user/password-reset-request",
                    "/css/**", "/js/**", "/images/**", "/static/**", "/uploads/products/**", "/favicon.ico", "/favicon.svg", "/manifest.json"
                ).permitAll()
                // Public JSON APIs for storefront shopping, search, coupons, cart, order tracking, and PayHere IPN callbacks
                .requestMatchers(
                    "/api/categories", "/api/coupons/**", "/api/search/**",
                    "/api/checkout/**", "/api/orders/**", "/api/delivery/**",
                    "/api/cart/**", "/api/recommendations",
                    "/api/newsletter/**", "/api/concierge/**",
                    "/api/payments/payhere/notify", "/api/payments/payhere/preapprove/notify",
                    "/api/payments/status/**", "/api/payments/upload-receipt", "/api/payments/receipts/**"
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/variants/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products/*/images").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/events", "/api/events/**").permitAll()
                // Cashier POS routes & APIs (accessible strictly by CASHIER and ADMIN)
                .requestMatchers(
                    "/pos", "/pos/**",
                    "/api/pos/**"
                ).hasAnyRole("CASHIER", "ADMIN")
                // Admin-only routes and destructive API operations
                .requestMatchers(
                    "/admin", "/admin/**",
                    "/admin-dashboard", "/admin-dashboard/**",
                    "/admin-events", "/admin-events/**",
                    "/admin-catalog", "/admin-catalog/**",
                    "/admin-discounts", "/admin-discounts/**",
                    "/admin-images", "/admin-images/**",
                    "/admin-user", "/admin-user/**",
                    "/admin-book", "/admin-book/**",
                    "/admin-pay", "/admin-pay/**",
                    "/admin-banners", "/admin-banners/**",
                    "/admin-settings", "/admin-settings/**",
                    "/admin-report", "/admin-report/**", "/admin-report.html",
                    "/api/admin/**", "/api/reports/**", "/api/users/**"
                ).hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/variants/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/variants/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/events/**").hasRole("ADMIN")
                // Authenticated customer profile & saved payment method routes
                .requestMatchers(
                    "/user/profile", "/user/delete",
                    "/api/saved-cards", "/api/saved-cards/**",
                    "/payment/payhere/preapprove/**"
                ).authenticated()
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/user/login")
                .permitAll()
                .disable()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    String uri = request.getRequestURI();
                    if (uri != null && uri.startsWith("/api/")) {
                        response.setStatus(401);
                        response.setContentType("application/json");
                        response.getWriter().write("{\"error\":\"Authentication required\"}");
                    } else {
                        response.sendRedirect("/user/login?error=Please+sign+in+to+continue");
                    }
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    String uri = request.getRequestURI();
                    boolean isCsrf = accessDeniedException instanceof CsrfException;
                    if (uri != null && uri.startsWith("/api/")) {
                        response.setStatus(403);
                        response.setContentType("application/json");
                        response.getWriter().write(isCsrf
                                ? "{\"error\":\"Session verification expired. Please refresh and retry.\"}"
                                : "{\"error\":\"Admin privileges required\"}");
                    } else if (isCsrf) {
                        response.sendRedirect("/user/login?error=Your+session+expired.+Please+try+again.");
                    } else {
                        response.sendRedirect("/user/login?error=Admin+privileges+required");
                    }
                })
            )
            .logout(logout -> logout
                .logoutUrl("/user/logout")
                .logoutSuccessUrl("/user/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                .permitAll()
            )
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(requestHandler)
                // Only external server-to-server PayHere IPN webhooks are exempt from browser CSRF tokens
                .ignoringRequestMatchers(
                    "/api/payments/payhere/notify",
                    "/api/payments/payhere/preapprove/notify"
                )
            )
            // Materialize deferred CSRF token BEFORE Thymeleaf flushes the response buffer so XSRF-TOKEN cookie is always sent
            .addFilterAfter((request, response, chain) -> {
                CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
                if (token != null) {
                    token.getToken();
                }
                chain.doFilter(request, response);
            }, CsrfFilter.class)
            .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin())
                .contentTypeOptions(contentType -> {})
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            )
            .sessionManagement(session -> session
                .maximumSessions(2)
                .maxSessionsPreventsLogin(false)
            );

        return http.build();
    }
}
