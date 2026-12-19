package com.der.kitchen.monitor.ablesci;

import com.microsoft.playwright.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Real browser regression fixture; all requests are intercepted locally, no account is used. */
@EnabledIfEnvironmentVariable(named = "ABLESCI_LIVE_TEST", matches = "true")
class AbleSciSignInFlowTest {
    @Test void clicksActualDailyButtonAndWaitsForSignInResponse() {
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                     .setChannel(System.getenv().getOrDefault("ABLESCI_BROWSER_CHANNEL", "msedge")))) {
            Page page = browser.newPage();
            AtomicInteger requests = new AtomicInteger();
            page.route(AbleSciBrowser.HOME + "**", route -> {
                if (route.request().url().endsWith("/user/sign")) {
                    requests.incrementAndGet();
                    route.fulfill(new Route.FulfillOptions().setContentType("application/json")
                            .setBody("{\"code\":0,\"data\":{\"signpoint\":10}}"));
                } else {
                    route.fulfill(new Route.FulfillOptions().setContentType("text/html").setBody("""
                            <div class="fly-signin"><div class="sign-no fly-signin-main">
                            <button class="layui-btn layui-btn-danger btn-sign">今日打卡签到</button>
                            <span>可获得<cite>10</cite>积分</span></div></div>
                            <script>document.querySelector('.btn-sign').onclick = () => fetch('/user/sign');</script>
                            """));
                }
            });
            page.navigate(AbleSciBrowser.HOME);
            new AbleSciBrowser(true, "msedge").performSignIn(page);
            assertThat(requests.get()).isEqualTo(1);
            assertThat(page.url()).isEqualTo(AbleSciBrowser.HOME);
        }
    }
}
