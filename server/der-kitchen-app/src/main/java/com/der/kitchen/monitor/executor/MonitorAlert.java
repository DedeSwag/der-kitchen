package com.der.kitchen.monitor.executor;

import com.fasterxml.jackson.databind.JsonNode;

public record MonitorAlert(
        String eventKey,
        String title,
        String content,
        String linkUrl,
        JsonNode payload
) {
}
