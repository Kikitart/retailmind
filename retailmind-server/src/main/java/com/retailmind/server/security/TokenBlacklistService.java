package com.retailmind.server.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final StringRedisTemplate stringRedisTemplate;
    private final JwtProperties properties;

    public boolean isBlacklisted(String jwtId) {
        return Boolean.TRUE.equals(
                stringRedisTemplate.hasKey(properties.getBlacklistPrefix() + jwtId)
        );
    }

    public void blacklist(String jwtId, Duration remainingValidity) {
        if (remainingValidity.isZero() || remainingValidity.isNegative()) {
            return;
        }

        stringRedisTemplate.opsForValue().set(
                properties.getBlacklistPrefix() + jwtId,
                "1",
                remainingValidity
        );
    }
}
