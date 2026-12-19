package com.der.kitchen.monitor.service;

import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.monitor.entity.MonitorRunLog;
import com.der.kitchen.monitor.entity.MonitorTask;
import com.der.kitchen.monitor.executor.MonitorExecutionResult;
import com.der.kitchen.monitor.executor.MonitorExecutor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class MonitorTaskRunner {

    private final MonitorTaskService taskService;
    private final MonitorExecutionStore executionStore;
    private final ObjectMapper objectMapper;
    private final List<MonitorExecutor> executorList;
    private final Set<Long> runningTaskIds = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public void run(Long taskId, boolean manual) {
        MonitorTask task;
        try {
            task = taskService.requireTask(taskId);
        } catch (BizException exception) {
            if (exception.getCode() == 404) {
                log.debug("忽略已删除的监控任务: taskId={}", taskId);
                return;
            }
            throw exception;
        }
        String triggerMode = manual ? "manual" : "scheduled";
        if (!manual && !Boolean.TRUE.equals(task.getEnabled())) {
            return;
        }
        if (!runningTaskIds.add(taskId)) {
            executionStore.skipped(task, triggerMode);
            return;
        }

        MonitorRunLog runLog = null;
        try {
            runLog = executionStore.start(task, triggerMode);
            if (!"running".equals(runLog.getStatus())) {
                return;
            }
            Map<String, MonitorExecutor> executors = executorList.stream()
                    .collect(Collectors.toMap(MonitorExecutor::taskType, Function.identity()));
            MonitorExecutor executor = executors.get(task.getTaskType());
            if (executor == null) {
                throw new IllegalStateException("没有可执行该类型任务的监控器: " + task.getTaskType());
            }
            JsonNode config = objectMapper.readTree(task.getConfigJson());
            JsonNode state = objectMapper.readTree(
                    task.getRuntimeStateJson() == null ? "{}" : task.getRuntimeStateJson());
            MonitorExecutionResult result = executor.execute(config, state);
            executionStore.success(task, runLog, result);
        } catch (Exception exception) {
            log.warn("监控任务执行失败: taskId={}, type={}", taskId, task.getTaskType(), exception);
            if (runLog != null) {
                executionStore.failed(task, runLog, exception);
            }
        } finally {
            runningTaskIds.remove(taskId);
        }
    }
}
