package com.der.kitchen.monitor.vo;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class MonitorTaskVO {
    private Long id;
    private String name;
    private String taskType;
    private String cronExpression;
    private List<Long> recipientIds;
    private List<String> recipientNames;
    private Boolean enabled;
    private JsonNode config;
    private LocalDateTime lastRunTime;
    private LocalDateTime lastSuccessTime;
    private LocalDateTime nextRunTime;
    private String lastStatus;
    private String lastError;
    private String resultSummary;
    private LocalDateTime createTime;
}
