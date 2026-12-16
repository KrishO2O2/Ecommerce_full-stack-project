package com.cart.ecom_proj.security;

import com.cart.ecom_proj.config.AuthProperties;
import com.cart.ecom_proj.config.JwtProperties;
import com.cart.ecom_proj.exception.UnauthorizedException;
import com.cart.ecom_proj.model.RefreshToken;
import com.cart.ecom_proj.model.User;
import com.cart.ecom_proj.repo.RefreshTokenRepo;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class RefreshTokenService {

    public static final String REFRESH_COOKIE_NAME = "refresh_token";
    public static final String REFRESH_COOKIE_PATH = "/api/v1/auth";

    private final RefreshTokenRepo refreshTokenRepo;
    private final JwtProperties jwtProperties;
    private final AuthProperties authProperties;

    public RefreshTokenService(
            RefreshTokenRepo refreshTokenRepo,
            JwtProperties jwtProperties,
            AuthProperties authProperties) {
        this.refreshTokenRepo = refreshTokenRepo;
        this.jwtProperties = jwtProperties;
        this.authProperties = authProperties;
    }

    public record IssuedRefreshToken(String rawToken, RefreshToken entity, ResponseCookie cookie) {
    }

    public record RotatedRefreshToken(User user, ResponseCookie nextCookie) {
    }

    @Transactional
    public IssuedRefreshToken issueNewFamily(User user) {
        return issueToken(user, TokenHashUtil.generateFamilyId());
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public RotatedRefreshToken verifyAndRotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token");
        }

        String hash = TokenHashUtil.sha256Hex(rawToken);
        RefreshToken existing = refreshTokenRepo.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Reuse of an already-rotated token indicates possible theft; revoke the entire family.
            revokeFamilyInNewTx(existing.getFamilyId(), now);
            throw new UnauthorizedException("Refresh token has been revoked");
        }
        if (existing.isExpired(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepo.save(existing);
            throw new UnauthorizedException("Refresh token expired");
        }

        existing.setRevokedAt(now);
        refreshTokenRepo.save(existing);

        IssuedRefreshToken replacement = issueToken(existing.getUser(), existing.getFamilyId());
        return new RotatedRefreshToken(existing.getUser(), replacement.cookie());
    }

    @Transactional
    public void revokeByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        String hash = TokenHashUtil.sha256Hex(rawToken);
        refreshTokenRepo.findByTokenHash(hash).ifPresent(token ->
                refreshTokenRepo.revokeActiveByFamilyId(token.getFamilyId(), Instant.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamilyInNewTx(String familyId, Instant revokedAt) {
        refreshTokenRepo.revokeActiveByFamilyId(familyId, revokedAt);
    }

    public ResponseCookie clearCookie() {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(authProperties.isCookieSecure())
                .sameSite(authProperties.getCookieSameSite())
                .path(REFRESH_COOKIE_PATH)
                .maxAge(0)
                .build();
    }

    private IssuedRefreshToken issueToken(User user, String familyId) {
        String rawToken = TokenHashUtil.generateOpaqueToken();
        long ttlSeconds = jwtProperties.getRefreshTokenTtlSeconds();

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        entity.setFamilyId(familyId);
        entity.setExpiresAt(Instant.now().plusSeconds(ttlSeconds));
        refreshTokenRepo.save(entity);

        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, rawToken)
                .httpOnly(true)
                .secure(authProperties.isCookieSecure())
                .sameSite(authProperties.getCookieSameSite())
                .path(REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofSeconds(ttlSeconds))
                .build();

        return new IssuedRefreshToken(rawToken, entity, cookie);
    }
}
