package com.der.kitchen.monitor.executor;

import com.der.kitchen.common.exception.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

abstract class MonitorExecutorSupport {

    protected RestClient monitorClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(10_000);
        requestFactory.setReadTimeout(20_000);
        return builder.clone().requestFactory(requestFactory)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    // 失败信息会展示在任务列表和运行记录中，不保存上游的错误页面。
                    throw new IllegalStateException("数据源请求失败（HTTP " + response.getStatusCode().value() + "）");
                })
                .build();
    }

    protected String requiredText(JsonNode config, String field, String label) {
        String value = config.path(field).asText("").trim();
        if (value.isEmpty()) {
            throw new BizException(label + "不能为空");
        }
        return value;
    }

    protected String requireHttpUrl(JsonNode config) {
        String value = requiredText(config, "url", "监控地址");
        try {
            URI uri = URI.create(value);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new BizException("监控地址必须是有效的 HTTP/HTTPS URL");
        }
    }

    protected String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", exception);
        }
    }

    protected String truncate(String value, int length) {
        if (value == null || value.length() <= length) {
            return value;
        }
        return value.substring(0, length);
    }
}
