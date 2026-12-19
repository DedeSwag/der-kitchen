package com.der.kitchen.monitor.executor;

import com.der.kitchen.monitor.ablesci.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AbleSciCheckinExecutorTest {
    @TempDir Path directory;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void verifiesEveryRunAndUsesStableDailyEventKey() {
        var store = new AbleSciAccountStore(mapper, directory.toString());
        var account = store.save("user@example.com", "test-password");
        var browser = mock(AbleSciBrowser.class);
        when(browser.checkin(any(), any())).thenReturn(new AbleSciBrowser.Checkin(
                LocalDate.of(2026, 10, 4), "2026-10-04 09:00:02", 10));
        var executor = new AbleSciCheckinExecutor(store, browser);
        var config = mapper.createObjectNode().put("accountId", account.accountId());
        var first = executor.execute(config, mapper.createObjectNode());
        var again = executor.execute(config, first.runtimeState());
        assertThat(first.alerts().get(0).eventKey()).isEqualTo(again.alerts().get(0).eventKey());
        assertThat(first.runtimeState().path("summary").asText()).contains("10 积分");
        verify(browser, times(2)).checkin(any(), any());
        config.put("notifyOnSuccess", false);
        assertThat(executor.execute(config, first.runtimeState()).alerts()).isEmpty();
        config.put("password", "must-not-save");
        assertThatThrownBy(() -> executor.validate(config)).hasMessageContaining("账号设置");
    }

    @Test void doesNotReportSuccessWhenBrowserFails() {
        var store = new AbleSciAccountStore(mapper, directory.toString());
        var account = store.save("user@example.com", "test-password");
        var browser = mock(AbleSciBrowser.class);
        when(browser.checkin(any(), any())).thenThrow(new IllegalStateException("登录未完成"));
        var executor = new AbleSciCheckinExecutor(store, browser);
        var config = mapper.createObjectNode().put("accountId", account.accountId());
        assertThatThrownBy(() -> executor.execute(config, mapper.createObjectNode())).hasMessage("登录未完成");
    }
}
