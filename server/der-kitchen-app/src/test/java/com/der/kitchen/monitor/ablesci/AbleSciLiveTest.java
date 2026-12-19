package com.der.kitchen.monitor.ablesci;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Opt-in only: uses the personal account already saved by the admin UI. Never runs in normal CI. */
@EnabledIfEnvironmentVariable(named = "ABLESCI_LIVE_TEST", matches = "true")
class AbleSciLiveTest {
    @Test void verifiesRealAccountAndReusesSessionAfterBrowserRestart() {
        String dir = System.getenv().getOrDefault("ABLESCI_DATA_DIR",
                System.getProperty("user.home") + "/.der-kitchen/ablesci");
        var accounts = new AbleSciAccountStore(new ObjectMapper(), dir);
        var account = accounts.require(accounts.status().accountId());
        var browser = spy(new AbleSciBrowser(true, System.getenv().getOrDefault("ABLESCI_BROWSER_CHANNEL", "")));
        var first = browser.checkin(account, accounts.profile(account));
        clearInvocations(browser);
        var second = browser.checkin(account, accounts.profile(account));
        assertThat(second).isEqualTo(first);
        verify(browser, never()).login(any(), any());
        System.out.println("AbleSci live check passed: " + first.time() + ", points=" + first.points()
                + "; browser restart reused session without logging in again.");
    }
}
