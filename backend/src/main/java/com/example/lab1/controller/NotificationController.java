package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.NotificationVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.NotificationService;

import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.ArrayList;

/**
 * 站内通知接口（Lab4 新增）。
 *
 * <pre>
 * GET  /api/notifications?unreadOnly=&amp;limit=  — 拉取当前用户的通知（倒序分页）
 * GET  /api/notifications/unread-count          — 未读数量
 * POST /api/notifications/{id}/read             — 标记单条已读
 * POST /api/notifications/read-all              — 全部标记已读
 * </pre>
 *
 * <p>收件人一律取自 {@link CurrentUserIdProvider}，不接受前端传入的 userId。
 */
@RestController
@Validated
@RequestMapping("/api/notifications")
public class NotificationController {

    private static final int DEFAULT_LIMIT = 20;

    private final NotificationService notificationService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public NotificationController(
            NotificationService notificationService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.notificationService = notificationService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @GetMapping
    public Result<ArrayList<NotificationVO>> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "" + DEFAULT_LIMIT) int limit) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(
                new ArrayList<>(notificationService.listForUser(userId, unreadOnly, limit)));
    }

    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(notificationService.countUnread(userId));
    }

    @PostMapping("/{id}/read")
    public Result<Serializable> markRead(
            @PathVariable @Positive(message = "通知 ID 必须为正整数") long id) {
        long userId = currentUserIdProvider.currentUserId();
        notificationService.markRead(userId, id);
        return Result.successWithoutData("已读");
    }

    @PostMapping("/read-all")
    public Result<Serializable> markAllRead() {
        long userId = currentUserIdProvider.currentUserId();
        notificationService.markAllRead(userId);
        return Result.successWithoutData("全部已读");
    }
}
