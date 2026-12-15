package com.cart.ecom_proj.service;

import com.cart.ecom_proj.config.AuthProperties;
import com.cart.ecom_proj.config.JwtProperties;
import com.cart.ecom_proj.dto.LoginRequest;
import com.cart.ecom_proj.dto.RegisterRequest;
import com.cart.ecom_proj.exception.ConflictException;
import com.cart.ecom_proj.exception.UnauthorizedException;
import com.cart.ecom_proj.model.RefreshToken;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.RefreshTokenRepo;
import com.cart.ecom_proj.repo.UserRepo;
import com.cart.ecom_proj.security.JwtService;
import com.cart.ecom_proj.security.RefreshTokenService;
import com.cart.ecom_proj.security.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepo userRepo;

    @Mock
    private RefreshTokenRepo refreshTokenRepo;

    @Mock
    private JwtService jwtService;

    private PasswordEncoder passwordEncoder;
    private RefreshTokenService refreshTokenService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        JwtProperties jwtProps = new JwtProperties();
        jwtProps.setRefreshTokenTtlSeconds(3600);
        AuthProperties authProps = new AuthProperties();
        refreshTokenService = new RefreshTokenService(refreshTokenRepo, jwtProps, authProps);
        authService = new AuthService(userRepo, passwordEncoder, jwtService, refreshTokenService);
    }

    @Test
    void registerHashesPasswordAndIssuesRoleUserAndHttpOnlyCookie() {
        when(userRepo.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(userRepo.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });
        when(refreshTokenRepo.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-jwt");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        AuthService.AuthResult result = authService.register(
                new RegisterRequest("Alice Kumar", "Alice@Example.com", "StrongPass123!"));

        assertThat(result.response().accessToken()).isEqualTo("access-jwt");
        assertThat(result.response().user().role()).isEqualTo(Role.USER);
        assertThat(result.response().user().email()).isEqualTo("alice@example.com");
        assertThat(result.refreshCookie().isHttpOnly()).isTrue();
        assertThat(result.refreshCookie().getPath()).isEqualTo("/api/v1/auth");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(userCaptor.capture());
        assertThat(passwordEncoder.matches("StrongPass123!", userCaptor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() {
        when(userRepo.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Bob", "DUP@example.com", "StrongPass123!")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginRejectsWrongPasswordWithGenericUnauthorized() {
        User user = new User(1L, "alice@example.com", passwordEncoder.encode("RightPass123!"),
                "Alice", Role.USER, Instant.now(), Instant.now());
        when(userRepo.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "WrongPass")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void refreshRevokesTokenFamilyOnReuseDetection() {
        User user = new User(1L, "alice@example.com", "hash", "Alice", Role.USER, Instant.now(), Instant.now());
        String raw = "reused-token-value";
        RefreshToken revokedToken = new RefreshToken(
                5L, user, TokenHashUtil.sha256Hex(raw), "fam-123",
                Instant.now().plusSeconds(1000), Instant.now().minusSeconds(30), Instant.now());
        when(refreshTokenRepo.findByTokenHash(TokenHashUtil.sha256Hex(raw)))
                .thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> authService.refresh(raw))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("revoked");

        verify(refreshTokenRepo).revokeActiveByFamilyId(eq("fam-123"), any(Instant.class));
    }
}
