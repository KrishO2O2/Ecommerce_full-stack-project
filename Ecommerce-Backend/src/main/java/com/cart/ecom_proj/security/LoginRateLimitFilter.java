package com.cart.ecom_proj.security;

import com.cart.ecom_proj.exception.RateLimitExceededException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/v1/auth/login";

    private final LoginRateLimiter rateLimiter;
    private final HandlerExceptionResolver exceptionResolver;

    public LoginRateLimitFilter(LoginRateLimiter rateLimiter, HandlerExceptionResolver exceptionResolver) {
        this.rateLimiter = rateLimiter;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (HttpMethod.POST.matches(request.getMethod()) && LOGIN_PATH.equals(request.getRequestURI())) {
            String clientIp = request.getRemoteAddr();
            LoginRateLimiter.RateLimitResult result = rateLimiter.tryConsume(clientIp);
            if (!result.allowed()) {
                response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(result.retryAfterSeconds()));
                exceptionResolver.resolveException(
                        request,
                        response,
                        null,
                        new RateLimitExceededException(
                                "Too many login attempts. Please wait " + result.retryAfterSeconds() + " seconds and try again.",
                                result.retryAfterSeconds()));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
