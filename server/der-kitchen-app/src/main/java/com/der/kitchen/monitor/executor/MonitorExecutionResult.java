package com.der.kitchen.monitor.executor;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public record MonitorExecutionResult(JsonNode runtimeState, List<MonitorAlert> alerts) {
}
