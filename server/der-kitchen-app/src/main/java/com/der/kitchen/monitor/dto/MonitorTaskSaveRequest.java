package com.der.kitchen.monitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;
import java.util.List;

@Data
public class MonitorTaskSaveRequest {
    @NotBlank(message = "任务名称不能为空")
    @Size(max = 100, message = "任务名称最多100个字符")
    private String name;
    @NotBlank(message = "任务类型不能为空")
    private String taskType;
    @NotBlank(message = "Cron表达式不能为空")
    @Size(max = 64, message = "Cron表达式最多64个字符")
    private String cronExpression;
    @NotEmpty(message = "请至少选择一位消息接收人")
    private List<@NotNull @Positive Long> recipientIds;
    @NotNull(message = "任务配置不能为空")
    private Map<String, Object> config;
    private Boolean enabled = true;
}
