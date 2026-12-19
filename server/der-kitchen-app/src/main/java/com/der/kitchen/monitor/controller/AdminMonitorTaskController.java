package com.der.kitchen.monitor.controller;

import com.der.kitchen.common.result.R;
import com.der.kitchen.monitor.dto.MonitorTaskSaveRequest;
import com.der.kitchen.monitor.dto.MonitorTaskStatusRequest;
import com.der.kitchen.monitor.service.DynamicMonitorScheduler;
import com.der.kitchen.monitor.service.MonitorTaskService;
import com.der.kitchen.monitor.vo.MonitorRecipientVO;
import com.der.kitchen.monitor.vo.MonitorRunLogVO;
import com.der.kitchen.monitor.vo.MonitorTaskVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "定时监控-管理端")
@RestController
@RequestMapping("/api/v1/admin/monitor-tasks")
@RequiredArgsConstructor
@Validated
public class AdminMonitorTaskController {

    private final MonitorTaskService taskService;
    private final DynamicMonitorScheduler scheduler;

    @GetMapping
    @Operation(summary = "查询监控任务")
    public R<List<MonitorTaskVO>> list() {
        return R.ok(taskService.list());
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询监控任务详情")
    public R<MonitorTaskVO> get(@PathVariable @Positive Long id) {
        return R.ok(taskService.get(id));
    }

    @GetMapping("/recipients")
    @Operation(summary = "查询可接收消息的用户")
    public R<List<MonitorRecipientVO>> recipients() {
        return R.ok(taskService.recipients());
    }

    @PostMapping
    @Operation(summary = "创建监控任务")
    public R<MonitorTaskVO> create(@RequestBody @Valid MonitorTaskSaveRequest request) {
        return R.ok(taskService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新监控任务")
    public R<MonitorTaskVO> update(
            @PathVariable @Positive Long id,
            @RequestBody @Valid MonitorTaskSaveRequest request) {
        return R.ok(taskService.update(id, request));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "启用或停用监控任务")
    public R<Void> status(
            @PathVariable @Positive Long id,
            @RequestBody @Valid MonitorTaskStatusRequest request) {
        taskService.setEnabled(id, request.getEnabled());
        return R.ok();
    }

    @PostMapping("/{id}/run")
    @Operation(summary = "立即执行一次监控任务")
    public R<Void> run(@PathVariable @Positive Long id) {
        taskService.requireTask(id);
        scheduler.runNow(id);
        return R.ok();
    }

    @GetMapping("/{id}/runs")
    @Operation(summary = "查询最近执行记录")
    public R<List<MonitorRunLogVO>> runs(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return R.ok(taskService.runLogs(id, limit));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除监控任务")
    public R<Void> delete(@PathVariable @Positive Long id) {
        taskService.delete(id);
        return R.ok();
    }
}
