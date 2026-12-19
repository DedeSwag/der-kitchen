package com.der.kitchen.monitor.executor;

import com.der.kitchen.common.exception.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class MarketPriceMonitorExecutor extends MonitorExecutorSupport implements MonitorExecutor {

    private static final Set<String> CONDITIONS = Set.of(
            "above", "below", "change_up", "change_down", "change_absolute");

    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    @Override
    public String taskType() {
        return "market_price";
    }

    @Override
    public void validate(JsonNode config) {
        requireHttpUrl(config);
        requiredText(config, "symbol", "标的名称");
        requiredText(config, "pricePath", "价格字段路径");
        String condition = requiredText(config, "condition", "触发条件");
        if (!CONDITIONS.contains(condition)) {
            throw new BizException("不支持的价格触发条件");
        }
        decimal(config, "threshold", "阈值");
    }

    @Override
    public MonitorExecutionResult execute(JsonNode config, JsonNode runtimeState) {
        validate(config);
        String url = requireHttpUrl(config);
        JsonNode response = monitorClient(restClientBuilder).get()
                .uri(url)
                .retrieve()
                .body(JsonNode.class);
        if (response == null) {
            throw new IllegalStateException("行情接口返回了空内容");
        }
        String pricePath = requiredText(config, "pricePath", "价格字段路径");
        JsonNode priceNode = resolve(response, pricePath);
        if (priceNode == null || (!priceNode.isNumber() && !priceNode.isTextual())) {
            throw new IllegalStateException("价格字段不存在或不是数字：" + pricePath);
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceNode.asText());
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("价格字段无法转换为数字：" + priceNode.asText());
        }
        if (price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("行情价格必须大于0");
        }

        String condition = config.path("condition").asText();
        BigDecimal threshold = decimal(config, "threshold", "阈值");
        BigDecimal previousPrice = readDecimal(runtimeState, "lastPrice");
        BigDecimal changePercent = previousPrice == null ? null
                : price.subtract(previousPrice)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(previousPrice, 4, RoundingMode.HALF_UP);
        boolean matched = matches(condition, price, threshold, changePercent);
        boolean previouslyMatched = runtimeState.path("conditionMatched").asBoolean(false);
        long now = Instant.now().getEpochSecond();
        long lastNotification = runtimeState.path("lastNotificationEpoch").asLong(0);
        long cooldownSeconds = Math.max(0, config.path("coolDownMinutes").asLong(30)) * 60;
        boolean levelCondition = "above".equals(condition) || "below".equals(condition);
        boolean shouldNotify = previousPrice != null && matched
                && (levelCondition ? !previouslyMatched : now - lastNotification >= cooldownSeconds);

        String symbol = requiredText(config, "symbol", "标的名称");
        List<MonitorAlert> alerts = List.of();
        if (shouldNotify) {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("symbol", symbol);
            payload.put("price", price.toPlainString());
            payload.put("previousPrice", previousPrice.toPlainString());
            payload.put("condition", condition);
            payload.put("threshold", threshold.toPlainString());
            if (changePercent != null) {
                payload.put("changePercent", changePercent.toPlainString());
            }
            String description = describe(condition, price, threshold, changePercent);
            alerts = List.of(new MonitorAlert(
                    hash(symbol + "|" + condition + "|" + price.toPlainString() + "|" + now),
                    truncate(symbol + "价格提醒", 100),
                    truncate(description, 500),
                    url,
                    payload));
        }

        ObjectNode nextState = objectMapper.createObjectNode();
        nextState.put("lastPrice", price.toPlainString());
        // 首次采样只建立基准；即使首次已越过固定价格阈值，也在第二次采样才提醒。
        nextState.put("conditionMatched", previousPrice == null ? false : matched);
        nextState.put("lastSampleEpoch", now);
        nextState.put("lastNotificationEpoch", shouldNotify ? now : lastNotification);
        return new MonitorExecutionResult(nextState, alerts);
    }

    private boolean matches(
            String condition, BigDecimal price, BigDecimal threshold, BigDecimal changePercent) {
        return switch (condition) {
            case "above" -> price.compareTo(threshold) >= 0;
            case "below" -> price.compareTo(threshold) <= 0;
            case "change_up" -> changePercent != null && changePercent.compareTo(threshold) >= 0;
            case "change_down" -> changePercent != null
                    && changePercent.compareTo(threshold.negate()) <= 0;
            case "change_absolute" -> changePercent != null
                    && changePercent.abs().compareTo(threshold) >= 0;
            default -> false;
        };
    }

    private String describe(
            String condition, BigDecimal price, BigDecimal threshold, BigDecimal changePercent) {
        return switch (condition) {
            case "above" -> "当前价格 " + price + "，已达到或高于 " + threshold;
            case "below" -> "当前价格 " + price + "，已达到或低于 " + threshold;
            case "change_up" -> "当前价格 " + price + "，较上次上涨 " + changePercent + "%";
            case "change_down" -> "当前价格 " + price + "，较上次下跌 " + changePercent.abs() + "%";
            case "change_absolute" -> "当前价格 " + price + "，较上次变动 " + changePercent + "%";
            default -> "当前价格 " + price;
        };
    }

    private JsonNode resolve(JsonNode root, String path) {
        String normalized = path.trim().replaceFirst("^\\$\\.?", "")
                .replaceAll("\\[(\\d+)]", ".$1");
        JsonNode current = root;
        for (String segment : normalized.split("\\.")) {
            if (segment.isEmpty()) {
                continue;
            }
            if (current == null) {
                return null;
            }
            if (segment.chars().allMatch(Character::isDigit) && current.isArray()) {
                current = current.path(Integer.parseInt(segment));
            } else {
                current = current.path(segment);
            }
            if (current.isMissingNode() || current.isNull()) {
                return null;
            }
        }
        return current;
    }

    private BigDecimal decimal(JsonNode node, String field, String label) {
        String text = node.path(field).asText("").trim();
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new BizException(label + "必须是大于0的数字");
        }
    }

    private BigDecimal readDecimal(JsonNode node, String field) {
        String text = node.path(field).asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
