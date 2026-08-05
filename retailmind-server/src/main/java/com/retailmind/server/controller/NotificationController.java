package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.notification.NotificationQuery;
import com.retailmind.server.dto.notification.NotificationResponse;
import com.retailmind.server.dto.notification.ReadAllResponse;
import com.retailmind.server.dto.notification.UnreadCountResponse;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.NotificationService;
import com.retailmind.server.service.SseNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class NotificationController {

    private final NotificationService notificationService;
    private final SseNotificationService sseNotificationService;

    @GetMapping
    public ApiResponse<PageResponse<NotificationResponse>> query(
            @Valid @ModelAttribute NotificationQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                notificationService.query(query, loginUser.getUserId())
        );
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountResponse> unreadCount(
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                notificationService.unreadCount(loginUser.getUserId())
        );
    }

    @PostMapping("/{notificationId}/read")
    public ApiResponse<NotificationResponse> markRead(
            @PathVariable Long notificationId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                notificationService.markRead(notificationId, loginUser.getUserId())
        );
    }

    @PostMapping("/read-all")
    public ApiResponse<ReadAllResponse> markAllRead(
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                notificationService.markAllRead(loginUser.getUserId())
        );
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal LoginUser loginUser) {
        return sseNotificationService.subscribe(loginUser.getUserId());
    }
}
