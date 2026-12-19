package com.der.kitchen.monitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.monitor.dto.MonitorTaskSaveRequest;
import com.der.kitchen.monitor.entity.MonitorRunLog;
import com.der.kitchen.monitor.entity.MonitorTask;
import com.der.kitchen.monitor.event.MonitorTaskChangedEvent;
import com.der.kitchen.monitor.executor.MonitorExecutor;
import com.der.kitchen.monitor.mapper.MonitorRunLogMapper;
import com.der.kitchen.monitor.mapper.MonitorTaskMapper;
import com.der.kitchen.monitor.vo.MonitorRecipientVO;
import com.der.kitchen.monitor.vo.MonitorRunLogVO;
import com.der.kitchen.monitor.vo.MonitorTaskVO;
import com.der.kitchen.user.entity.User;
import com.der.kitchen.user.mapper.UserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MonitorTaskService {

    private final MonitorTaskMapper taskMapper;
    private final MonitorRunLogMapper runLogMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final List<MonitorExecutor> executors;
    private final ApplicationEventPublisher eventPublisher;

    public List<MonitorTaskVO> list() {
        List<MonitorTask> tasks = taskMapper.selectList(
                new LambdaQueryWrapper<MonitorTask>().orderByDesc(MonitorTask::getId));
        Map<Long, String> recipients = userMapper.selectList(
                        new LambdaQueryWrapper<User>().select(User::getId, User::getNickname))
                .stream().collect(Collectors.toMap(User::getId, this::displayName));
        return tasks.stream().map(task -> toVO(task, recipients)).toList();
    }

    public MonitorTaskVO get(Long id) {
        MonitorTask task = requireTask(id);
        Map<Long, String> recipients = task.getRecipientIds().stream()
                .map(userMapper::selectById).filter(java.util.Objects::nonNull)
                .collect(Collectors.toMap(User::getId, this::displayName));
        return toVO(task, recipients);
    }

    public List<MonitorRecipientVO> recipients() {
        return userMapper.selectList(new LambdaQueryWrapper<User>()
                        .eq(User::getStatus, "active")
                        .orderByAsc(User::getId))
                .stream()
                .map(user -> new MonitorRecipientVO(user.getId(), displayName(user), user.getRole()))
                .toList();
    }

    @Transactional
    public MonitorTaskVO create(MonitorTaskSaveRequest request) {
        ValidatedTask validated = validate(request);
        MonitorTask task = new MonitorTask();
        apply(task, request, validated);
        task.setRuntimeStateJson("{}");
        task.setConfigVersion(1);
        task.setLastStatus("never");
        taskMapper.insert(task);
        eventPublisher.publishEvent(new MonitorTaskChangedEvent(task.getId()));
        return get(task.getId());
    }

    @Transactional
    public MonitorTaskVO update(Long id, MonitorTaskSaveRequest request) {
        MonitorTask task = requireTask(id);
        ValidatedTask validated = validate(request);
        boolean resetState = !task.getTaskType().equals(request.getTaskType())
                || !jsonEquals(task.getConfigJson(), validated.configJson());
        boolean recipientsChanged = !new HashSet<>(task.getRecipientIds())
                .equals(new HashSet<>(validated.recipientIds()));
        MonitorTask patch = new MonitorTask();
        patch.setId(task.getId());
        apply(patch, request, validated);
        // 改接收人使正在执行的旧快照失效，但不重建公告/行情基线。
        patch.setConfigVersion(resetState || recipientsChanged
                ? task.getConfigVersion() + 1 : task.getConfigVersion());
        if (recipientsChanged && "running".equals(task.getLastStatus())) {
            patch.setLastStatus("never");
        }
        if (resetState) {
            patch.setRuntimeStateJson("{}");
            patch.setLastStatus("never");
            patch.setLastError(null);
        }
        taskMapper.updateById(patch);
        if (resetState) {
            taskMapper.update(null, new LambdaUpdateWrapper<MonitorTask>()
                    .eq(MonitorTask::getId, id)
                    .set(MonitorTask::getLastError, null));
        }
        eventPublisher.publishEvent(new MonitorTaskChangedEvent(task.getId()));
        return get(task.getId());
    }

    @Transactional
    public void setEnabled(Long id, boolean enabled) {
        MonitorTask task = requireTask(id);
        MonitorTask patch = new MonitorTask();
        patch.setId(id);
        patch.setEnabled(enabled);
        taskMapper.updateById(patch);
        eventPublisher.publishEvent(new MonitorTaskChangedEvent(id));
    }

    @Transactional
    public void delete(Long id) {
        requireTask(id);
        taskMapper.deleteById(id);
        eventPublisher.publishEvent(new MonitorTaskChangedEvent(id));
    }

    public List<MonitorRunLogVO> runLogs(Long id, int limit) {
        requireTask(id);
        return runLogMapper.selectList(new LambdaQueryWrapper<MonitorRunLog>()
                        .eq(MonitorRunLog::getTaskId, id)
                        .orderByDesc(MonitorRunLog::getId)
                        .last("LIMIT " + limit))
                .stream().map(MonitorRunLogVO::from).toList();
    }

    public MonitorTask requireTask(Long id) {
        MonitorTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BizException(404, "监控任务不存在");
        }
        return task;
    }

    private ValidatedTask validate(MonitorTaskSaveRequest request) {
        try {
            CronExpression.parse(request.getCronExpression().trim());
        } catch (IllegalArgumentException exception) {
            throw new BizException("Cron表达式无效，Spring Cron需要6段（秒 分 时 日 月 周）");
        }
        List<Long> recipientIds = request.getRecipientIds();
        if (recipientIds == null || recipientIds.isEmpty()) {
            throw new BizException("请至少选择一位消息接收人");
        }
        if (recipientIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BizException("消息接收用户 ID 无效");
        }
        recipientIds = recipientIds.stream().distinct().toList();
        for (Long recipientId : recipientIds) {
            User recipient = userMapper.selectById(recipientId);
            if (recipient == null || !"active".equals(recipient.getStatus())) {
                throw new BizException("消息接收用户不存在或已禁用：" + recipientId);
            }
        }
        Map<String, MonitorExecutor> executorMap = executors.stream()
                .collect(Collectors.toMap(MonitorExecutor::taskType, Function.identity()));
        MonitorExecutor executor = executorMap.get(request.getTaskType());
        if (executor == null) {
            throw new BizException("不支持的监控任务类型");
        }
        JsonNode config = objectMapper.valueToTree(request.getConfig());
        executor.validate(config);
        try {
            return new ValidatedTask(objectMapper.writeValueAsString(config), recipientIds);
        } catch (JsonProcessingException exception) {
            throw new BizException("任务配置无法序列化", exception);
        }
    }

    private void apply(MonitorTask task, MonitorTaskSaveRequest request, ValidatedTask validated) {
        task.setName(request.getName().trim());
        task.setTaskType(request.getTaskType());
        task.setCronExpression(request.getCronExpression().trim());
        task.setRecipientIds(validated.recipientIds());
        task.setEnabled(Boolean.TRUE.equals(request.getEnabled()));
        task.setConfigJson(validated.configJson());
    }

    private MonitorTaskVO toVO(MonitorTask task, Map<Long, String> recipients) {
        MonitorTaskVO vo = new MonitorTaskVO();
        vo.setId(task.getId());
        vo.setName(task.getName());
        vo.setTaskType(task.getTaskType());
        vo.setCronExpression(task.getCronExpression());
        vo.setRecipientIds(task.getRecipientIds());
        vo.setRecipientNames(task.getRecipientIds().stream()
                .map(id -> recipients.getOrDefault(id, "用户#" + id)).toList());
        vo.setEnabled(task.getEnabled());
        vo.setConfig(readJson(task.getConfigJson()));
        vo.setLastRunTime(task.getLastRunTime());
        vo.setLastSuccessTime(task.getLastSuccessTime());
        vo.setLastStatus(task.getLastStatus());
        vo.setLastError(task.getLastError());
        if ("ablesci_checkin".equals(task.getTaskType())) {
            vo.setResultSummary(readJson(task.getRuntimeStateJson()).path("summary").asText(""));
        }
        vo.setCreateTime(task.getCreateTime());
        if (Boolean.TRUE.equals(task.getEnabled())) {
            vo.setNextRunTime(CronExpression.parse(task.getCronExpression()).next(
                    LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))));
        }
        return vo;
    }

    private JsonNode readJson(String json) {
        try {
            return objectMapper.readTree(json == null ? "{}" : json);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("数据库中的监控任务配置不是合法JSON", exception);
        }
    }

    private boolean jsonEquals(String left, String right) {
        return readJson(left).equals(readJson(right));
    }

    private String displayName(User user) {
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return "用户#" + user.getId();
    }

    private record ValidatedTask(String configJson, List<Long> recipientIds) {
    }
}
