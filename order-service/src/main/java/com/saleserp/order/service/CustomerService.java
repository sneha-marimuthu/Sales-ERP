package com.saleserp.order.service;

import com.saleserp.order.dto.AuthenticatedUser;
import com.saleserp.order.dto.CreateCustomerRequest;
import com.saleserp.order.dto.CustomerResponse;
import com.saleserp.order.exception.CustomerNotFoundException;
import com.saleserp.order.exception.DuplicateCustomerException;
import com.saleserp.order.exception.UnauthorizedOrderAccessException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticatedUserService authenticatedUserService;

    public CustomerService(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            AuthenticatedUserService authenticatedUserService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.authenticatedUserService = authenticatedUserService;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getCustomers() {
        authenticatedUserService.requireAdmin();
        return jdbcTemplate.query(
                """
                        select id, name, email, role
                        from users
                        where upper(role) in ('CUSTOMER', 'USER')
                        order by name asc
                        """,
                (rs, rowNum) -> new CustomerResponse(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        normalizeCustomerRole(rs.getString("role"))
                )
        );
    }

    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        authenticatedUserService.requireAdmin();
        String email = request.email().trim().toLowerCase();
        if (emailExists(email)) {
            throw new DuplicateCustomerException(email);
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    """
                            insert into users (name, email, password, role, created_at)
                            values (?, ?, ?, ?, ?)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setString(1, request.name().trim());
            statement.setString(2, email);
            statement.setString(3, passwordEncoder.encode(request.password()));
            statement.setString(4, "CUSTOMER");
            statement.setTimestamp(5, Timestamp.from(Instant.now()));
            return statement;
        }, keyHolder);

        Number key = keyHolder.getKey();
        Long id = key == null ? null : key.longValue();
        return new CustomerResponse(id, request.name().trim(), email, "CUSTOMER");
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser getCustomer(Long customerId) {
        return findUser(customerId)
                .filter(user -> isCustomerRole(user.role()))
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    private Optional<AuthenticatedUser> findUser(Long userId) {
        List<AuthenticatedUser> users = jdbcTemplate.query(
                """
                        select id, email, name, role
                        from users
                        where id = ?
                        """,
                (rs, rowNum) -> new AuthenticatedUser(
                        rs.getLong("id"),
                        rs.getString("email"),
                        rs.getString("name"),
                        rs.getString("role")
                ),
                userId
        );
        return users.stream().findFirst();
    }

    private boolean emailExists(String email) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from users where lower(email) = lower(?)",
                Integer.class,
                email
        );
        return count != null && count > 0;
    }

    private boolean isCustomerRole(String role) {
        return "CUSTOMER".equalsIgnoreCase(role) || "USER".equalsIgnoreCase(role);
    }

    private String normalizeCustomerRole(String role) {
        return "USER".equalsIgnoreCase(role) ? "CUSTOMER" : role;
    }
}
