package com.der.kitchen.monitor.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.der.kitchen.common.entity.BaseEntity;
import com.der.kitchen.monitor.handler.JsonbStringTypeHandler;
import com.der.kitchen.monitor.handler.JsonbLongListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_monitor_task", autoResultMap = true)
public class MonitorTask extends BaseEntity {
    private String name;
    private String taskType;
    private String cronExpression;
    @TableField(typeHandler = JsonbLongListTypeHandler.class)
    private List<Long> recipientIds;
    private Boolean enabled;
    @TableField(value = "config", typeHandler = JsonbStringTypeHandler.class)
    private String configJson;
    @TableField(value = "runtime_state", typeHandler = JsonbStringTypeHandler.class)
    private String runtimeStateJson;
    private Integer configVersion;
    private LocalDateTime lastRunTime;
    private LocalDateTime lastSuccessTime;
    private String lastStatus;
    private String lastError;

}
