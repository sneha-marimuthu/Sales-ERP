package com.salesERP.service;

import com.salesERP.dto.AuthResponse;
import com.salesERP.dto.LoginRequest;
import com.salesERP.dto.MessageResponse;
import com.salesERP.dto.RefreshTokenRequest;
import com.salesERP.dto.RegisterRequest;
import com.salesERP.dto.UserResponse;
import com.salesERP.entity.RefreshToken;
import com.salesERP.entity.Role;
import com.salesERP.entity.User;
import com.salesERP.exception.DuplicateEmailException;
import com.salesERP.exception.InvalidCredentialsException;
import com.salesERP.exception.RefreshTokenException;
import com.salesERP.exception.UserNotFoundException;
import com.salesERP.repository.RefreshTokenRepository;
import com.salesERP.repository.UserRepository;
import com.salesERP.security.JwtService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final Clock clock;

    @Value("${app.refresh-token.expiration-ms}")
    private long refreshTokenExpirationMs;

    @Autowired
    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public MessageResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        // #region agent log
        debugLog("initial", "H2", "register_attempt", "{\"email\":\"" + sanitize(email) + "\"}");
        // #endregion
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException("Email is already registered");
        }

        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .role(Role.USER)
                .build();

        userRepository.save(user);
        log.info("User registered: email={}, role={}", user.getEmail(), user.getRole());
        return new MessageResponse("User registered successfully");
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        // #region agent log
        debugLog("initial", "H1_H2", "login_request_received", "{\"email\":\"" + sanitize(email) + "\",\"passwordLength\":" + request.password().length() + "}");
        // #endregion
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );
            // #region agent log
            debugLog("initial", "H2", "authentication_manager_success", "{\"email\":\"" + sanitize(email) + "\"}");
            // #endregion
        } catch (BadCredentialsException exception) {
            // #region agent log
            debugLog("initial", "H2_H3", "authentication_manager_bad_credentials", "{\"email\":\"" + sanitize(email) + "\"}");
            // #endregion
            throw new InvalidCredentialsException("Invalid email or password");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        // #region agent log
        debugLog("initial", "H1_H4", "user_loaded_for_login", "{\"email\":\"" + sanitize(user.getEmail()) + "\",\"role\":\"" + user.getRole() + "\",\"passwordPrefix\":\"" + sanitize(user.getPassword().substring(0, Math.min(7, user.getPassword().length()))) + "\"}");
        // #endregion

        refreshTokenRepository.revokeAllByUser(user);
        String accessToken = jwtService.generateToken(user.getEmail());
        String refreshToken = createRefreshToken(user).getToken();
        // #region agent log
        debugLog("initial", "H4", "login_response_tokens_generated", "{\"email\":\"" + sanitize(user.getEmail()) + "\",\"accessTokenLength\":" + accessToken.length() + ",\"refreshTokenLength\":" + refreshToken.length() + "}");
        // #endregion

        log.info("User logged in: email={}", user.getEmail());
        return new AuthResponse(accessToken, refreshToken, "Bearer", jwtService.getExpirationMs() / 1000);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.refreshToken())
                .orElseThrow(() -> new RefreshTokenException("Invalid refresh token"));

        if (refreshToken.isRevoked() || refreshToken.getExpiresAt().isBefore(Instant.now(clock))) {
            throw new RefreshTokenException("Refresh token is expired or revoked");
        }

        User user = refreshToken.getUser();
        String accessToken = jwtService.generateToken(user.getEmail());
        log.info("Access token refreshed: email={}", user.getEmail());
        return new AuthResponse(accessToken, refreshToken.getToken(), "Bearer", jwtService.getExpirationMs() / 1000);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        return toUserResponse(user);
    }

    private RefreshToken createRefreshToken(User user) {
        RefreshToken refreshToken = RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(Instant.now(clock).plusMillis(refreshTokenExpirationMs))
                .revoked(false)
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private void debugLog(String runId, String hypothesisId, String message, String dataJson) {
        try {
            String payload = "{\"sessionId\":\"cb642b\",\"runId\":\"" + sanitize(runId) + "\",\"hypothesisId\":\"" + sanitize(hypothesisId)
                    + "\",\"location\":\"AuthService.java\",\"message\":\"" + sanitize(message) + "\",\"data\":" + dataJson
                    + ",\"timestamp\":" + System.currentTimeMillis() + "}\n";
            Files.writeString(
                    Path.of("debug-cb642b.log"),
                    payload,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (Exception ignored) {
            // ignore debug logging failures
        }
    }

    private String sanitize(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
