package com.salesERP.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salesERP.dto.AuthResponse;
import com.salesERP.dto.LoginRequest;
import com.salesERP.dto.RegisterRequest;
import com.salesERP.entity.RefreshToken;
import com.salesERP.entity.Role;
import com.salesERP.entity.User;
import com.salesERP.exception.DuplicateEmailException;
import com.salesERP.exception.InvalidCredentialsException;
import com.salesERP.repository.RefreshTokenRepository;
import com.salesERP.repository.UserRepository;
import com.salesERP.security.JwtService;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-05-04T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() throws Exception {
        setField(authService, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
        setField(authService, "refreshTokenExpirationMs", 604800000L);
    }

    @Test
    void registerStoresHashedPasswordAndDefaultUserRole() {
        RegisterRequest request = new RegisterRequest("Sneha", "SNEHA@example.com", "secret1");
        when(userRepository.existsByEmail("sneha@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("hashed-password");

        authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo("sneha@example.com");
        assertThat(savedUser.getPassword()).isEqualTo("hashed-password");
        assertThat(savedUser.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Sneha", "sneha@example.com", "secret1");
        when(userRepository.existsByEmail("sneha@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessage("Email is already registered");
    }

    @Test
    void loginReturnsAccessAndRefreshTokens() {
        User user = User.builder()
                .id(1L)
                .name("Sneha")
                .email("sneha@example.com")
                .password("hashed-password")
                .role(Role.USER)
                .createdAt(NOW)
                .build();
        RefreshToken refreshToken = RefreshToken.builder()
                .id(10L)
                .token("refresh-token")
                .user(user)
                .expiresAt(NOW.plusSeconds(604800))
                .revoked(false)
                .build();

        when(userRepository.findByEmail("sneha@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("sneha@example.com")).thenReturn("access-token");
        when(jwtService.getExpirationMs()).thenReturn(900000L);
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(refreshToken);

        AuthResponse response = authService.login(new LoginRequest("sneha@example.com", "secret1"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900L);
    }

    @Test
    void loginRejectsInvalidCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("sneha@example.com", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = AuthService.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
