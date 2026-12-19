package com.der.kitchen.monitor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.der.kitchen.monitor.entity.MonitorTask;
import com.der.kitchen.monitor.event.MonitorTaskChangedEvent;
import com.der.kitchen.monitor.mapper.MonitorTaskMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZoneId;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Component
@Slf4j
public class DynamicMonitorScheduler {

    private final ThreadPoolTaskScheduler scheduler;
    private final MonitorTaskMapper taskMapper;
    private final MonitorTaskRunner taskRunner;
    private final JdbcTemplate jdbcTemplate;
    private final Map<Long, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>();

    public DynamicMonitorScheduler(
            @Qualifier("monitorTaskScheduler") ThreadPoolTaskScheduler scheduler,
            MonitorTaskMapper taskMapper,
            MonitorTaskRunner taskRunner,
            JdbcTemplate jdbcTemplate) {
        this.scheduler = scheduler;
        this.taskMapper = taskMapper;
        this.taskRunner = taskRunner;
        this.jdbcTemplate = jdbcTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void reload() {
        recoverInterruptedRuns();
        taskMapper.selectList(new LambdaQueryWrapper<MonitorTask>()
                        .eq(MonitorTask::getEnabled, true))
                .forEach(this::schedule);
        log.info("已加载 {} 个定时监控任务", scheduledTasks.size());
    }

    private void recoverInterruptedRuns() {
        int logs = jdbcTemplate.update("""
                UPDATE sys_monitor_run_log
                SET status = 'failed', finished_time = clock_timestamp(),
                    error_message = '服务重启，执行被中断', update_time = clock_timestamp(), update_by = 'system'
                WHERE status = 'running' AND deleted = FALSE
                """);
        int tasks = jdbcTemplate.update("""
                UPDATE sys_monitor_task
                SET last_status = 'failed', last_error = '服务重启，执行被中断',
                    update_time = clock_timestamp(), update_by = 'system'
                WHERE last_status = 'running' AND deleted = FALSE
                """);
        if (logs > 0 || tasks > 0) {
            log.warn("已恢复服务重启前的中断任务: tasks={}, logs={}", tasks, logs);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTaskChanged(MonitorTaskChangedEvent event) {
        cancel(event.taskId());
        MonitorTask task = taskMapper.selectById(event.taskId());
        if (task != null && Boolean.TRUE.equals(task.getEnabled())) {
            schedule(task);
        }
    }

    public void runNow(Long taskId) {
        scheduler.execute(() -> taskRunner.run(taskId, true));
    }

    private void schedule(MonitorTask task) {
        try {
            CronTrigger trigger = new CronTrigger(
                    task.getCronExpression(), TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")));
            ScheduledFuture<?> future = scheduler.schedule(
                    () -> taskRunner.run(task.getId(), false), trigger);
            if (future != null) {
                scheduledTasks.put(task.getId(), future);
            }
        } catch (RuntimeException exception) {
            log.error("注册监控任务失败: taskId={}, cron={}",
                    task.getId(), task.getCronExpression(), exception);
        }
    }

    private void cancel(Long taskId) {
        ScheduledFuture<?> future = scheduledTasks.remove(taskId);
        if (future != null) {
            future.cancel(false);
        }
    }
}
