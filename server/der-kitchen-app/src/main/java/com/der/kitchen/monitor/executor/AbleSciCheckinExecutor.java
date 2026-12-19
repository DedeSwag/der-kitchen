package com.der.kitchen.monitor.executor;

import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.monitor.ablesci.AbleSciAccountStore;
import com.der.kitchen.monitor.ablesci.AbleSciBrowser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class AbleSciCheckinExecutor implements MonitorExecutor {
    private final AbleSciAccountStore accounts;
    private final AbleSciBrowser browser;

    @Override public String taskType() { return "ablesci_checkin"; }

    @Override public void validate(JsonNode config) {
        if (!config.isObject()) throw new BizException("科研通签到配置无效");
        config.fieldNames().forEachRemaining(field -> {
            if (!Set.of("accountId", "notifyOnSuccess").contains(field)) {
                throw new BizException("科研通任务只保存账号引用与通知选项，请通过账号设置保存密码");
            }
        });
        accounts.require(config.path("accountId").asText(""));
    }

    // One personal account; serialize all tasks sharing its persistent browser directory.
    @Override public synchronized MonitorExecutionResult execute(JsonNode config, JsonNode runtimeState) {
        validate(config);
        var account = accounts.require(config.path("accountId").asText());
        var result = browser.checkin(account, accounts.profile(account));
        String summary = result.date() + " 签到已确认，获得 " + result.points() + " 积分（" + result.time() + "）";
        var state = JsonNodeFactory.instance.objectNode()
                .put("accountId", account.id).put("lastVerifiedDate", result.date().toString())
                .put("points", result.points()).put("summary", summary);
        var alerts = config.path("notifyOnSuccess").asBoolean(true)
                ? List.of(new MonitorAlert("ablesci:" + account.id + ":" + result.date(),
                    "科研通签到已确认", summary, AbleSciBrowser.POINTS, state))
                : List.<MonitorAlert>of();
        return new MonitorExecutionResult(state, alerts);
    }
}
