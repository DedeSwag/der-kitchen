package com.der.kitchen.notification.controller;

import com.der.kitchen.common.result.R;
import com.der.kitchen.common.util.SecurityUtils;
import com.der.kitchen.notification.service.NotificationService;
import com.der.kitchen.notification.vo.NotificationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "消息-用户端")
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Validated
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "查询当前用户消息；afterId用于增量轮询")
    public R<List<NotificationVO>> list(
            @RequestParam(required = false) @PositiveOrZero Long afterId,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return R.ok(notificationService.list(SecurityUtils.requireUserId(), afterId, limit));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "查询当前用户未读消息数")
    public R<Long> unreadCount() {
        return R.ok(notificationService.unreadCount(SecurityUtils.requireUserId()));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "标记消息已读")
    public R<Void> markRead(@PathVariable @Positive Long id) {
        notificationService.markRead(SecurityUtils.requireUserId(), id);
        return R.ok();
    }

    @PostMapping("/read-all")
    @Operation(summary = "标记全部消息已读")
    public R<Void> markAllRead() {
        notificationService.markAllRead(SecurityUtils.requireUserId());
        return R.ok();
    }
}
