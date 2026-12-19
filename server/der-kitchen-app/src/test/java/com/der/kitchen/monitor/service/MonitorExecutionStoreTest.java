package com.der.kitchen.monitor.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MonitorExecutionStoreTest {
    @BeforeAll
    static void initializeLambdaMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MonitorTask.class);
    }

    private final MonitorTaskMapper tasks = mock(MonitorTaskMapper.class);
    private final MonitorRunLogMapper logs = mock(MonitorRunLogMapper.class);
    private final MonitorEventMapper events = mock(MonitorEventMapper.class);
    private final NotificationMapper notifications = mock(NotificationMapper.class);
    private final ObjectMapper json = new ObjectMapper();
    private final MonitorExecutionStore store = new MonitorExecutionStore(tasks, logs, events, notifications, json);

    @Test
    void storesOneEventAndIndependentNotificationForEachDistinctRecipient() {
        when(tasks.update(any(MonitorTask.class), any())).thenReturn(1);
        when(events.selectCount(any())).thenReturn(0L, 1L);
        when(events.insert(any(MonitorEvent.class))).thenAnswer(call -> {
            ((MonitorEvent) call.getArgument(0)).setId(100L);
            return 1;
        });
        MonitorRunLog log = new MonitorRunLog();
        store.success(task(), log, result());
        var messages = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, times(2)).insert(messages.capture());
        assertThat(messages.getAllValues()).extracting(Notification::getRecipientId).containsExactly(1L, 2L);
        assertThat(messages.getAllValues()).allSatisfy(message -> {
            assertThat(message.getMonitorEventId()).isEqualTo(100L);
            assertThat(message.getChannel()).isEqualTo("in_app");
            assertThat(message.getNotificationType()).isEqualTo("monitor_alert");
            assertThat(message.getDeliveryStatus()).isEqualTo("delivered");
        });
        assertThat(log.getDetectedCount()).isEqualTo(1);
        // 重复执行不得再次创建事件或向任何接收人重复投递。
        store.success(task(), new MonitorRunLog(), result());
        verify(events, times(1)).insert(any(MonitorEvent.class));
        verify(notifications, times(2)).insert(any(Notification.class));
    }

    @Test
    void staleRecipientSnapshotDoesNotSendNotifications() {
        when(tasks.update(any(MonitorTask.class), any())).thenReturn(0);
        MonitorRunLog log = new MonitorRunLog();
        store.success(task(), log, result());
        assertThat(log.getStatus()).isEqualTo("skipped");
        verifyNoInteractions(events, notifications);
    }

    private MonitorTask task() {
        MonitorTask task = new MonitorTask();
        task.setId(10L);
        task.setConfigVersion(1);
        task.setRecipientIds(List.of(1L, 2L, 1L));
        return task;
    }

    private MonitorExecutionResult result() {
        return new MonitorExecutionResult(json.createObjectNode(), List.of(new MonitorAlert(
                "new-job", "招聘公告", "新招聘", "https://example.com/jobs/1", json.createObjectNode())));
    }
}
