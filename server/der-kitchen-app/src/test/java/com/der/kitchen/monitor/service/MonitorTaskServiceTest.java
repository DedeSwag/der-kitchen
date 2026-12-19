package com.der.kitchen.monitor.service;

import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.monitor.dto.MonitorTaskSaveRequest;
import com.der.kitchen.monitor.entity.MonitorTask;
import com.der.kitchen.monitor.executor.MonitorExecutor;
import com.der.kitchen.monitor.mapper.MonitorRunLogMapper;
import com.der.kitchen.monitor.mapper.MonitorTaskMapper;
import com.der.kitchen.user.entity.User;
import com.der.kitchen.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MonitorTaskServiceTest {
    private final MonitorTaskMapper tasks = mock(MonitorTaskMapper.class);
    private final UserMapper users = mock(UserMapper.class);
    private final MonitorExecutor executor = mock(MonitorExecutor.class);
    private final MonitorTaskService service = new MonitorTaskService(tasks,
            mock(MonitorRunLogMapper.class), users, new ObjectMapper(), List.of(executor),
            mock(ApplicationEventPublisher.class));

    @BeforeEach
    void setUp() {
        when(executor.taskType()).thenReturn("recruitment");
        when(users.selectById(anyLong())).thenAnswer(call -> {
            User user = new User();
            user.setId(call.getArgument(0));
            user.setNickname("用户" + user.getId());
            user.setStatus("active");
            return user;
        });
    }

    @Test
    void createsMultipleRecipientsAndDeduplicatesIds() {
        when(tasks.insert(any(MonitorTask.class))).thenAnswer(call -> {
            MonitorTask task = call.getArgument(0);
            task.setId(10L);
            when(tasks.selectById(10L)).thenReturn(task);
            return 1;
        });
        var result = service.create(request(List.of(1L, 2L, 1L)));
        assertThat(result.getRecipientIds()).containsExactly(1L, 2L);
        assertThat(result.getRecipientNames()).containsExactly("用户1", "用户2");
        var saved = ArgumentCaptor.forClass(MonitorTask.class);
        verify(tasks).insert(saved.capture());
        assertThat(saved.getValue().getRecipientIds()).containsExactly(1L, 2L);
    }

    @Test
    void rejectsEmptyOrInvalidRecipients() {
        assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.create(request(List.of()))).hasMessageContaining("至少选择");
        assertThatThrownBy(() -> service.create(request(Arrays.asList(1L, null))))
                .hasMessageContaining("ID 无效");
        assertThatThrownBy(() -> service.create(request(List.of(-1L))))
                .hasMessageContaining("ID 无效");
        verify(tasks, never()).insert(any(MonitorTask.class));
    }

    @Test
    void rejectsMissingOrDisabledRecipientEvenWhenOthersAreValid() {
        when(users.selectById(2L)).thenReturn(null);
        assertThatThrownBy(() -> service.create(request(List.of(1L, 2L))))
                .hasMessageContaining("不存在或已禁用");
        User disabled = new User();
        disabled.setId(2L);
        disabled.setStatus("disabled");
        when(users.selectById(2L)).thenReturn(disabled);
        assertThatThrownBy(() -> service.create(request(List.of(1L, 2L))))
                .hasMessageContaining("不存在或已禁用");
        verify(tasks, never()).insert(any(MonitorTask.class));
    }

    @Test
    void changingRecipientsInvalidatesOldRunButKeepsBaseline() {
        MonitorTask task = existingTask(List.of(1L));
        when(tasks.selectById(10L)).thenReturn(task);
        service.update(10L, request(List.of(1L, 2L)));
        var patch = ArgumentCaptor.forClass(MonitorTask.class);
        verify(tasks).updateById(patch.capture());
        assertThat(patch.getValue().getRecipientIds()).containsExactly(1L, 2L);
        assertThat(patch.getValue().getConfigVersion()).isEqualTo(4);
        assertThat(patch.getValue().getRuntimeStateJson()).isNull();
        assertThat(task.getRuntimeStateJson()).contains("initialized");
    }

    @Test
    void reorderingRecipientsDoesNotChangeVersionOrBaseline() {
        when(tasks.selectById(10L)).thenReturn(existingTask(List.of(1L, 2L)));
        service.update(10L, request(List.of(2L, 1L)));
        var patch = ArgumentCaptor.forClass(MonitorTask.class);
        verify(tasks).updateById(patch.capture());
        assertThat(patch.getValue().getConfigVersion()).isEqualTo(3);
        assertThat(patch.getValue().getRuntimeStateJson()).isNull();
    }

    private MonitorTask existingTask(List<Long> ids) {
        MonitorTask task = new MonitorTask();
        task.setId(10L);
        task.setTaskType("recruitment");
        task.setRecipientIds(ids);
        task.setConfigJson("{}");
        task.setConfigVersion(3);
        task.setRuntimeStateJson("{\"initialized\":true}");
        return task;
    }

    private MonitorTaskSaveRequest request(List<Long> ids) {
        MonitorTaskSaveRequest request = new MonitorTaskSaveRequest();
        request.setName("招聘监控");
        request.setTaskType("recruitment");
        request.setCronExpression("0 */10 * * * *");
        request.setRecipientIds(ids);
        request.setConfig(Map.of());
        return request;
    }
}
