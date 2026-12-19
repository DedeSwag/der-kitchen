package com.der.kitchen.monitor.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MonitorTaskStatusRequest {
    @NotNull(message = "启用状态不能为空")
    private Boolean enabled;
}
