package com.retailmind.server.security;

import com.retailmind.server.common.enums.ResultCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final JwtProperties properties;
    private SecretKey signingKey;

    @PostConstruct
    void initializeSigningKey() {
        try {
            byte[] keyBytes = Decoders.BASE64.decode(properties.getSecret());
            signingKey = Keys.hmacShaKeyFor(keyBytes);
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "security.jwt.secret 必须是合法且足够长的Base64密钥，建议使用64个随机字节生成。",
                    exception
            );
        }
    }

    public String createToken(LoginUser loginUser) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.getExpiration());

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(loginUser.getUsername())
                .claim("userId", loginUser.getUserId())
                .claim("roleCode", loginUser.getRoleCode())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();
    }

    public Claims parseClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException exception) {
            throw new JwtAuthenticationException(ResultCode.TOKEN_EXPIRED, exception);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new JwtAuthenticationException(ResultCode.TOKEN_INVALID, exception);
        }
    }

    public Duration getRemainingValidity(Claims claims) {
        Instant expiration = claims.getExpiration().toInstant();
        Duration duration = Duration.between(Instant.now(), expiration);
        return duration.isNegative() ? Duration.ZERO : duration;
    }

    public long getExpirationSeconds() {
        return properties.getExpiration().toSeconds();
    }
}
