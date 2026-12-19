package com.der.kitchen.monitor.executor;

import com.fasterxml.jackson.databind.JsonNode;

public interface MonitorExecutor {
    String taskType();
    void validate(JsonNode config);
    MonitorExecutionResult execute(JsonNode config, JsonNode runtimeState);
}
