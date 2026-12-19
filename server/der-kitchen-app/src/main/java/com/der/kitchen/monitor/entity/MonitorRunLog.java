package com.der.kitchen.monitor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.der.kitchen.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_monitor_run_log")
public class MonitorRunLog extends BaseEntity {
    private Long taskId;
    private String triggerMode;
    private String status;
    private Integer detectedCount;
    private LocalDateTime startedTime;
    private LocalDateTime finishedTime;
    private String errorMessage;
}
