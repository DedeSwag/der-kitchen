package com.der.kitchen.monitor.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MonitorExecutorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void recruitmentBuildsBaselineThenReportsOnlyNewAnnouncement() throws Exception {
        AtomicReference<String> body = new AtomicReference<>(html("A岗位", "/jobs/a"));
        String url = serve(body, "text/html; charset=UTF-8");
        RecruitmentMonitorExecutor executor = new RecruitmentMonitorExecutor(
                RestClient.builder(), objectMapper);
        JsonNode config = objectMapper.readTree("""
                {
                  "url": "%s",
                  "itemSelector": ".job",
                  "titleSelector": ".title",
                  "dateSelector": ".date",
                  "notifyOnFirstRun": false
                }
                """.formatted(url));

        MonitorExecutionResult baseline = executor.execute(config, objectMapper.createObjectNode());
        assertThat(baseline.alerts()).isEmpty();

        body.set(html("B岗位", "/jobs/b") + html("A岗位", "/jobs/a"));
        MonitorExecutionResult next = executor.execute(config, baseline.runtimeState());

        assertThat(next.alerts()).hasSize(1);
        assertThat(next.alerts().get(0).title()).contains("B岗位");
        assertThat(next.alerts().get(0).linkUrl()).endsWith("/jobs/b");
    }

    @Test
    void upstreamFailureShowsStatusWithoutResponseBody() throws Exception {
        String url = serve(new AtomicReference<>("<html>unavailable</html>"), "text/html", 503);
        var executor = new RecruitmentMonitorExecutor(RestClient.builder(), objectMapper);
        var config = objectMapper.createObjectNode().put("url", url)
                .put("itemSelector", "li").put("titleSelector", "a");
        assertThatThrownBy(() -> executor.execute(config, objectMapper.createObjectNode()))
                .hasMessage("数据源请求失败（HTTP 503）");
    }

    @Test
    void marketPriceUsesSecondSampleAndPercentageThreshold() throws Exception {
        AtomicReference<String> body = new AtomicReference<>("{\"data\":{\"price\":100}}");
        String url = serve(body, "application/json");
        MarketPriceMonitorExecutor executor = new MarketPriceMonitorExecutor(
                RestClient.builder(), objectMapper);
        JsonNode config = objectMapper.readTree("""
                {
                  "url": "%s",
                  "symbol": "测试股票",
                  "pricePath": "data.price",
                  "condition": "change_up",
                  "threshold": 10,
                  "coolDownMinutes": 30
                }
                """.formatted(url));

        MonitorExecutionResult baseline = executor.execute(config, objectMapper.createObjectNode());
        assertThat(baseline.alerts()).isEmpty();

        body.set("{\"data\":{\"price\":111}}");
        MonitorExecutionResult next = executor.execute(config, baseline.runtimeState());

        assertThat(next.alerts()).hasSize(1);
        assertThat(next.alerts().get(0).content()).contains("上涨", "11.0000%");
    }

    private String serve(AtomicReference<String> body, String contentType) throws IOException {
        return serve(body, contentType, 200);
    }

    private String serve(AtomicReference<String> body, String contentType, int status) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/source", exchange -> {
            byte[] content = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/source";
    }

    private String html(String title, String link) {
        return "<div class='job'><a class='title' href='" + link + "'>" + title
                + "</a><span class='date'>2026-08-31</span></div>";
    }
}
