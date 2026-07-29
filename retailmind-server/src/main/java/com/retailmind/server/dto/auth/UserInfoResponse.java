package com.retailmind.server.dto.auth;

import com.retailmind.server.security.LoginUser;

public record UserInfoResponse(
        Long id,
        String username,
        String realName,
        String roleCode,
        String roleName
) {
    public static UserInfoResponse from(LoginUser loginUser) {
        return new UserInfoResponse(
                loginUser.getUserId(),
                loginUser.getUsername(),
                loginUser.getRealName(),
                loginUser.getRoleCode(),
                loginUser.getRoleName()
        );
    }
}
