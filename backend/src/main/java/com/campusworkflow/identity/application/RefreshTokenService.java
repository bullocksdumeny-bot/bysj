package com.campusworkflow.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campusworkflow.common.api.ErrorCode;
import com.campusworkflow.common.exception.BusinessException;
import com.campusworkflow.identity.domain.RefreshToken;
import com.campusworkflow.identity.infrastructure.RefreshTokenMapper;
import com.campusworkflow.identity.security.JwtProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private final RefreshTokenMapper mapper;
    private final JwtProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenMapper mapper, JwtProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    @Transactional
    public IssuedRefreshToken issue(Long userId, String ipAddress) {
        return create(userId, UUID.randomUUID().toString(), ipAddress);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public Rotation rotate(String rawToken, String ipAddress) {
        String oldHash = hash(rawToken);
        RefreshToken existing = mapper.selectOne(
                new LambdaQueryWrapper<RefreshToken>().eq(RefreshToken::getTokenHash, oldHash));
        if (existing == null || existing.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN, ErrorCode.INVALID_TOKEN.message());
        }
        if (existing.getRevokedAt() != null) {
            revokeFamily(existing.getFamilyId());
            throw new BusinessException(ErrorCode.INVALID_TOKEN, "Refresh token reuse detected");
        }

        IssuedRefreshToken replacement = create(existing.getUserId(), existing.getFamilyId(), ipAddress);
        int updated = mapper.update(null, new LambdaUpdateWrapper<RefreshToken>()
                .eq(RefreshToken::getId, existing.getId())
                .isNull(RefreshToken::getRevokedAt)
                .set(RefreshToken::getRevokedAt, LocalDateTime.now())
                .set(RefreshToken::getReplacedByHash, hash(replacement.rawToken())));
        if (updated != 1) {
            revokeFamily(existing.getFamilyId());
            throw new BusinessException(ErrorCode.INVALID_TOKEN, "Refresh token was already used");
        }
        return new Rotation(existing.getUserId(), replacement);
    }

    @Transactional
    public void revoke(String rawToken) {
        mapper.update(null, new LambdaUpdateWrapper<RefreshToken>()
                .eq(RefreshToken::getTokenHash, hash(rawToken))
                .isNull(RefreshToken::getRevokedAt)
                .set(RefreshToken::getRevokedAt, LocalDateTime.now()));
    }

    private IssuedRefreshToken create(Long userId, String familyId, String ipAddress) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(hash(rawToken));
        token.setFamilyId(familyId);
        token.setExpiresAt(LocalDateTime.now().plus(properties.refreshTokenTtl()));
        token.setCreatedAt(LocalDateTime.now());
        token.setCreatedIp(ipAddress);
        mapper.insert(token);
        return new IssuedRefreshToken(rawToken, token.getExpiresAt());
    }

    private void revokeFamily(String familyId) {
        mapper.update(null, new LambdaUpdateWrapper<RefreshToken>()
                .eq(RefreshToken::getFamilyId, familyId)
                .isNull(RefreshToken::getRevokedAt)
                .set(RefreshToken::getRevokedAt, LocalDateTime.now()));
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record IssuedRefreshToken(String rawToken, LocalDateTime expiresAt) {
    }

    public record Rotation(Long userId, IssuedRefreshToken token) {
    }
}
