package com.retailmind.server.service;

import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.auth.LoginRequest;
import com.retailmind.server.dto.auth.LoginResponse;
import com.retailmind.server.dto.auth.UserInfoResponse;
import com.retailmind.server.entity.SysUser;
import com.retailmind.server.mapper.SysUserMapper;
import com.retailmind.server.security.JwtTokenProvider;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.security.TokenBlacklistService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final SysUserMapper sysUserMapper;

    public LoginResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.username().trim(),
                            request.password()
                    )
            );

            LoginUser loginUser = (LoginUser) authentication.getPrincipal();
            updateLastLoginTime(loginUser.getUserId());

            String accessToken = jwtTokenProvider.createToken(loginUser);
            return new LoginResponse(
                    accessToken,
                    "Bearer",
                    jwtTokenProvider.getExpirationSeconds(),
                    UserInfoResponse.from(loginUser)
            );
        } catch (DisabledException exception) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        } catch (BadCredentialsException exception) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }
    }

    public void logout(String authorizationHeader) {
        String token = resolveBearerToken(authorizationHeader);
        Claims claims = jwtTokenProvider.parseClaims(token);
        tokenBlacklistService.blacklist(
                claims.getId(),
                jwtTokenProvider.getRemainingValidity(claims)
        );
    }

    private void updateLastLoginTime(Long userId) {
        SysUser user = new SysUser();
        user.setId(userId);
        user.setLastLoginAt(LocalDateTime.now());
        sysUserMapper.updateById(user);
    }

    private String resolveBearerToken(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader)
                || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new BusinessException(ResultCode.TOKEN_INVALID);
        }

        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (!StringUtils.hasText(token)) {
            throw new BusinessException(ResultCode.TOKEN_INVALID);
        }
        return token;
    }
}
