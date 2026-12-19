package com.der.kitchen.monitor.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class RecruitmentMonitorExecutor extends MonitorExecutorSupport implements MonitorExecutor {

    private static final int MAX_SEEN_KEYS = 300;
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; DerKitchenMonitor/1.0)";

    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    @Override
    public String taskType() {
        return "recruitment";
    }

    @Override
    public void validate(JsonNode config) {
        requireHttpUrl(config);
        requiredText(config, "itemSelector", "公告列表选择器");
        requiredText(config, "titleSelector", "标题选择器");
    }

    @Override
    public MonitorExecutionResult execute(JsonNode config, JsonNode runtimeState) {
        validate(config);
        String url = requireHttpUrl(config);
        String html = monitorClient(restClientBuilder).get()
                .uri(url)
                .header("User-Agent", USER_AGENT)
                .retrieve()
                .body(String.class);
        if (html == null || html.isBlank()) {
            throw new IllegalStateException("招聘网站返回了空内容");
        }
        if (html.length() > 5_000_000) {
            throw new IllegalStateException("招聘网页内容超过5MB，已停止解析");
        }

        Document document = Jsoup.parse(html, url);
        Elements items = document.select(requiredText(config, "itemSelector", "公告列表选择器"));
        String titleSelector = requiredText(config, "titleSelector", "标题选择器");
        String linkSelector = config.path("linkSelector").asText(titleSelector).trim();
        String dateSelector = config.path("dateSelector").asText("").trim();
        String keyword = config.path("keyword").asText("").trim().toLowerCase();
        boolean initialized = runtimeState.path("initialized").asBoolean(false);
        boolean notifyOnFirstRun = config.path("notifyOnFirstRun").asBoolean(false);
        Set<String> previouslySeen = readSeenKeys(runtimeState);
        LinkedHashSet<String> nextSeen = new LinkedHashSet<>();
        List<MonitorAlert> alerts = new ArrayList<>();

        for (Element item : items) {
            Element titleElement = item.selectFirst(titleSelector);
            if (titleElement == null) {
                continue;
            }
            String title = titleElement.text().trim();
            if (title.isEmpty() || (!keyword.isEmpty() && !title.toLowerCase().contains(keyword))) {
                continue;
            }
            Element linkElement = linkSelector.isEmpty() ? titleElement : item.selectFirst(linkSelector);
            String link = linkElement == null ? "" : linkElement.absUrl("href");
            String publishedAt = dateSelector.isEmpty() ? "" : textOf(item, dateSelector);
            String eventKey = hash(title + "|" + link);
            nextSeen.add(eventKey);
            if (!previouslySeen.contains(eventKey) && (initialized || notifyOnFirstRun)) {
                ObjectNode payload = objectMapper.createObjectNode();
                payload.put("sourceUrl", url);
                payload.put("publishedAt", publishedAt);
                payload.put("sourceTitle", title);
                String content = publishedAt.isEmpty()
                        ? "发现新的招聘公告：" + title
                        : "发现新的招聘公告：" + title + "（" + publishedAt + "）";
                alerts.add(new MonitorAlert(
                        eventKey,
                        truncate("招聘公告 · " + title, 100),
                        truncate(content, 500),
                        link.isEmpty() ? url : link,
                        payload));
            }
        }

        previouslySeen.forEach(nextSeen::add);
        ObjectNode nextState = objectMapper.createObjectNode();
        nextState.put("initialized", true);
        ArrayNode seenArray = nextState.putArray("seenKeys");
        nextSeen.stream().limit(MAX_SEEN_KEYS).forEach(seenArray::add);
        return new MonitorExecutionResult(nextState, alerts);
    }

    private Set<String> readSeenKeys(JsonNode runtimeState) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        runtimeState.path("seenKeys").forEach(node -> {
            if (node.isTextual()) {
                result.add(node.asText());
            }
        });
        return result;
    }

    private String textOf(Element parent, String selector) {
        Element element = parent.selectFirst(selector);
        return element == null ? "" : element.text().trim();
    }
}
