package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ResultCode {

    SUCCESS(0, "success"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录状态已失效"),
    FORBIDDEN(403, "无权访问该资源"),
    NOT_FOUND(404, "请求的资源不存在"),
    USERNAME_OR_PASSWORD_ERROR(40101, "用户名或密码错误"),
    USER_DISABLED(40102, "用户已被禁用"),
    TOKEN_INVALID(40103, "访问令牌无效"),
    TOKEN_EXPIRED(40104, "访问令牌已过期"),
    BUSINESS_ERROR(40900, "业务处理失败"),
    INTERNAL_SERVER_ERROR(500, "服务器内部错误");

    private final int code;
    private final String message;
}
