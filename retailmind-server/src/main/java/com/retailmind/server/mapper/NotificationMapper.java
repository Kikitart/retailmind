package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.notification.NotificationResponse;
import com.retailmind.server.entity.Notification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

    IPage<NotificationResponse> selectNotificationPage(
            Page<NotificationResponse> page,
            @Param("userId") Long userId,
            @Param("unreadOnly") Boolean unreadOnly,
            @Param("eventType") String eventType,
            @Param("level") String level
    );

    long countUnread(@Param("userId") Long userId);

    int markRead(
            @Param("notificationId") Long notificationId,
            @Param("userId") Long userId,
            @Param("readAt") LocalDateTime readAt
    );

    int markAllRead(
            @Param("userId") Long userId,
            @Param("readAt") LocalDateTime readAt
    );

    int insertIgnore(Notification notification);
}
