package com.der.kitchen.monitor.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.der.kitchen.common.entity.BaseEntity;
import com.der.kitchen.monitor.handler.JsonbStringTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "sys_monitor_event", autoResultMap = true)
public class MonitorEvent extends BaseEntity {
    private Long taskId;
    private String eventKey;
    private String title;
    private String content;
    private String linkUrl;
    @TableField(value = "payload", typeHandler = JsonbStringTypeHandler.class)
    private String payloadJson;
    private LocalDateTime detectedTime;
}
