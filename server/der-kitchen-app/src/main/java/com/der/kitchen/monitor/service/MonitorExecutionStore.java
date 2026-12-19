package com.der.kitchen.monitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.der.kitchen.monitor.entity.MonitorEvent;
import com.der.kitchen.monitor.entity.MonitorRunLog;
import com.der.kitchen.monitor.entity.MonitorTask;
import com.der.kitchen.monitor.executor.MonitorAlert;
import com.der.kitchen.monitor.executor.MonitorExecutionResult;
import com.der.kitchen.monitor.mapper.MonitorEventMapper;
import com.der.kitchen.monitor.mapper.MonitorRunLogMapper;
import com.der.kitchen.monitor.mapper.MonitorTaskMapper;
import com.der.kitchen.notification.entity.Notification;
import com.der.kitchen.notification.mapper.NotificationMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class MonitorExecutionStore {

    private final MonitorTaskMapper taskMapper;
    private final MonitorRunLogMapper runLogMapper;
    private final MonitorEventMapper eventMapper;
    private final NotificationMapper notificationMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public MonitorRunLog start(MonitorTask task, String triggerMode) {
        LocalDateTime now = LocalDateTime.now();
        MonitorTask patch = new MonitorTask();
        patch.setLastRunTime(now);
        patch.setLastStatus("running");
        patch.setLastError(null);
        int updated = taskMapper.update(patch,
                taskVersion(task).set(MonitorTask::getLastError, null));

        MonitorRunLog log = new MonitorRunLog();
        log.setTaskId(task.getId());
        log.setTriggerMode(triggerMode);
        log.setStatus(updated == 1 ? "running" : "skipped");
        log.setDetectedCount(0);
        log.setStartedTime(now);
        if (updated == 0) {
            log.setFinishedTime(now);
            log.setErrorMessage("任务配置已更新，本次执行已取消");
        }
        runLogMapper.insert(log);
        return log;
    }

    @Transactional
    public void success(MonitorTask task, MonitorRunLog log, MonitorExecutionResult result) {
        LocalDateTime now = LocalDateTime.now();
        MonitorTask patch = new MonitorTask();
        patch.setRuntimeStateJson(writeJson(result.runtimeState()));
        patch.setLastStatus("success");
        patch.setLastSuccessTime(now);
        patch.setLastError(null);
        if (taskMapper.update(patch,
                taskVersion(task).set(MonitorTask::getLastError, null)) == 0) {
            markStale(log, now);
            return;
        }

        int persistedAlerts = 0;
        for (MonitorAlert alert : result.alerts()) {
            long exists = eventMapper.selectCount(new LambdaQueryWrapper<MonitorEvent>()
                    .eq(MonitorEvent::getTaskId, task.getId())
                    .eq(MonitorEvent::getEventKey, alert.eventKey()));
            if (exists > 0) {
                continue;
            }
            MonitorEvent event = new MonitorEvent();
            event.setTaskId(task.getId());
            event.setEventKey(alert.eventKey());
            event.setTitle(alert.title());
            event.setContent(alert.content());
            event.setLinkUrl(alert.linkUrl());
            event.setPayloadJson(writeJson(alert.payload()));
            event.setDetectedTime(now);
            eventMapper.insert(event);

            for (Long recipientId : task.getRecipientIds().stream().distinct().toList()) {
                Notification notification = new Notification();
                notification.setMonitorEventId(event.getId());
                notification.setRecipientId(recipientId);
                notification.setChannel("in_app");
                notification.setNotificationType("monitor_alert");
                notification.setTitle(alert.title());
                notification.setContent(alert.content());
                notification.setLinkUrl(alert.linkUrl());
                notification.setDeliveryStatus("delivered");
                notification.setAttemptCount(0);
                notificationMapper.insert(notification);
            }
            persistedAlerts++;
        }

        log.setStatus("success");
        log.setDetectedCount(persistedAlerts);
        log.setFinishedTime(now);
        log.setErrorMessage(null);
        runLogMapper.updateById(log);
    }

    @Transactional
    public void failed(MonitorTask task, MonitorRunLog log, Throwable throwable) {
        LocalDateTime now = LocalDateTime.now();
        String message = truncate(messageOf(throwable), 500);
        MonitorTask patch = new MonitorTask();
        patch.setLastStatus("failed");
        patch.setLastError(message);
        if (taskMapper.update(patch, taskVersion(task)) == 0) {
            markStale(log, now);
            return;
        }
        log.setStatus("failed");
        log.setFinishedTime(now);
        log.setErrorMessage(message);
        runLogMapper.updateById(log);
    }

    public void skipped(MonitorTask task, String triggerMode) {
        MonitorRunLog log = new MonitorRunLog();
        log.setTaskId(task.getId());
        log.setTriggerMode(triggerMode);
        log.setStatus("skipped");
        log.setDetectedCount(0);
        log.setStartedTime(LocalDateTime.now());
        log.setFinishedTime(log.getStartedTime());
        log.setErrorMessage("上一次执行尚未结束");
        runLogMapper.insert(log);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("监控运行状态无法序列化", exception);
        }
    }

    private LambdaUpdateWrapper<MonitorTask> taskVersion(MonitorTask task) {
        return new LambdaUpdateWrapper<MonitorTask>()
                .eq(MonitorTask::getId, task.getId())
                .eq(MonitorTask::getConfigVersion, task.getConfigVersion());
    }

    private void markStale(MonitorRunLog log, LocalDateTime now) {
        log.setStatus("skipped");
        log.setDetectedCount(0);
        log.setFinishedTime(now);
        log.setErrorMessage("任务配置已更新，旧执行结果已丢弃");
        runLogMapper.updateById(log);
    }

    private String messageOf(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message;
    }

    private String truncate(String value, int length) {
        return value.length() <= length ? value : value.substring(0, length);
    }
}
