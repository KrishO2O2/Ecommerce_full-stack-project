package com.cart.ecom_proj.controller;

import com.cart.ecom_proj.config.AuthProperties;
import com.cart.ecom_proj.config.SecurityConfig;
import com.cart.ecom_proj.dto.AuthResponse;
import com.cart.ecom_proj.dto.LoginRequest;
import com.cart.ecom_proj.dto.RegisterRequest;
import com.cart.ecom_proj.dto.UserResponse;
import com.cart.ecom_proj.exception.GlobalExceptionHandler;
import com.cart.ecom_proj.model.Role;
import com.cart.ecom_proj.security.LoginRateLimiter;
import com.cart.ecom_proj.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, LoginRateLimiter.class, AuthControllerTest.PropsConfig.class})
@TestPropertySource(properties = "app.auth.login-rate-limit-per-minute=3")
class AuthControllerTest {

    @EnableConfigurationProperties(AuthProperties.class)
    static class PropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void registerReturns201AndSetsHttpOnlyCookie() throws Exception {
        UserResponse user = new UserResponse(1L, "alice@example.com", "Alice", Role.USER);
        AuthResponse body = new AuthResponse("jwt-token", "Bearer", 900L, user);
        ResponseCookie cookie = ResponseCookie.from("refresh_token", "raw-refresh")
                .httpOnly(true).path("/api/v1/auth").maxAge(3600).build();
        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(new AuthService.AuthResult(body, cookie));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Alice\",\"email\":\"alice@example.com\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("HttpOnly")))
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    void loginRateLimiterReturns429WithRetryAfterWhenExhausted() throws Exception {
        UserResponse user = new UserResponse(1L, "alice@example.com", "Alice", Role.USER);
        AuthResponse body = new AuthResponse("jwt-token", "Bearer", 900L, user);
        ResponseCookie cookie = ResponseCookie.from("refresh_token", "raw-refresh")
                .httpOnly(true).path("/api/v1/auth").maxAge(3600).build();
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthService.AuthResult(body, cookie));

        String payload = "{\"email\":\"alice@example.com\",\"password\":\"StrongPass123!\"}";
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.0.77");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.0.77");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.title").value("Too Many Requests"));
    }

    @Test
    void refreshRotatesCookie() throws Exception {
        UserResponse user = new UserResponse(1L, "alice@example.com", "Alice", Role.USER);
        AuthResponse body = new AuthResponse("new-jwt", "Bearer", 900L, user);
        ResponseCookie cookie = ResponseCookie.from("refresh_token", "next-refresh")
                .httpOnly(true).path("/api/v1/auth").maxAge(3600).build();
        when(authService.refresh("old-refresh"))
                .thenReturn(new AuthService.AuthResult(body, cookie));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("refresh_token", "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("next-refresh")))
                .andExpect(jsonPath("$.accessToken").value("new-jwt"));
    }

    @Test
    void meRequiresAuthAndReturnsCurrentUserWhenAuthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());

        when(authService.getCurrentUser(7L))
                .thenReturn(new UserResponse(7L, "admin@example.com", "Admin", Role.ADMIN));

        mockMvc.perform(get("/api/v1/auth/me")
                        .with(jwt().jwt(builder -> builder.subject("7"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
