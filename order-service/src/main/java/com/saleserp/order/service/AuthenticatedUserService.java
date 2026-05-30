package com.saleserp.order.service;

import com.saleserp.order.dto.AuthenticatedUser;
import com.saleserp.order.exception.UnauthorizedOrderAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AuthenticatedUserService {

    private final JdbcTemplate jdbcTemplate;

    public AuthenticatedUserService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser currentUser() {
        String email = currentUserEmail();
        try {
            return jdbcTemplate.queryForObject(
                    """
                            select id, email, name, role
                            from users
                            where lower(email) = lower(?)
                            """,
                    (rs, rowNum) -> new AuthenticatedUser(
                            rs.getLong("id"),
                            rs.getString("email"),
                            rs.getString("name"),
                            rs.getString("role")
                    ),
                    email
            );
        } catch (EmptyResultDataAccessException ex) {
            throw new UnauthorizedOrderAccessException("Authenticated user not found: " + email);
        }
    }

    public String currentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedOrderAccessException("Authentication is required");
        }

        String email = authentication.getName();
        if (!StringUtils.hasText(email) || "anonymousUser".equals(email)) {
            throw new UnauthorizedOrderAccessException("Authenticated user email is missing");
        }
        return email;
    }

    public boolean isAdmin(AuthenticatedUser user) {
        return "ADMIN".equalsIgnoreCase(user.role());
    }

    public void requireAdmin() {
        AuthenticatedUser user = currentUser();
        if (!isAdmin(user)) {
            throw new UnauthorizedOrderAccessException("Admin access is required");
        }
    }
}
