package com.der.kitchen.monitor.ablesci;

import com.der.kitchen.common.exception.BizException;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitUntilState;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class AbleSciBrowser {
    public static final String HOME = "https://www.ablesci.com/";
    public static final String POINTS = HOME + "my/point";
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final boolean headless;
    private final String channel;

    public AbleSciBrowser(@Value("${ablesci.headless:true}") boolean headless,
                          @Value("${ablesci.browser-channel:}") String channel) {
        this.headless = headless;
        String edgeDirectory = System.getenv("ProgramFiles(x86)");
        this.channel = channel.isBlank() && edgeDirectory != null
                && Files.isRegularFile(Path.of(edgeDirectory, "Microsoft", "Edge", "Application", "msedge.exe"))
                ? "msedge" : channel;
    }

    public record Checkin(LocalDate date, String time, int points) {}

    public Checkin checkin(AbleSciAccountStore.Account account, Path profile) {
        // Playwright and all its objects stay on this execution thread.
        try (Playwright playwright = Playwright.create()) {
            var options = new BrowserType.LaunchPersistentContextOptions()
                    .setHeadless(headless).setTimeout(30_000)
                    .setLocale("zh-CN").setTimezoneId(ZONE.getId())
                    .setViewportSize(1440, 1000);
            if (!channel.isBlank()) options.setChannel(channel);
            try (BrowserContext context = playwright.chromium().launchPersistentContext(profile, options)) {
                context.setDefaultTimeout(15_000);
                context.setDefaultNavigationTimeout(30_000);
                Page page = context.pages().isEmpty() ? context.newPage() : context.pages().get(0);
                navigate(page, POINTS);
                if (page.url().contains("/site/login")) login(page, account);

                Optional<Checkin> existing = readHistory(page);
                if (existing.isPresent()) return existing.get();

                navigate(page, HOME);
                page.locator(".fly-signin").waitFor();
                page.waitForTimeout(1500);
                performSignIn(page);
                // The history, not public activity text or a click, is authoritative.
                for (int attempt = 0; attempt < 3; attempt++) {
                    if (attempt > 0) page.waitForTimeout(2000);
                    Optional<Checkin> result = readHistory(page);
                    if (result.isPresent()) return result.get();
                }
                throw new BizException("未找到今天的签到记录；请检查科研通页面是否需要验证或签到入口已变化");
            }
        } catch (PlaywrightException e) {
            // Browser exceptions can contain form values / DOM; never expose the original cause.
            throw new BizException("科研通浏览器执行失败：请检查网络和浏览器安装；如需验证码，请人工登录后重试");
        }
    }

    void performSignIn(Page page) {
        // The actual label is "今日打卡签到"; use the site's dedicated button class.
        Locator button = page.locator(".fly-signin button.btn-sign");
        if (button.count() == 0 || !button.isVisible()) return;
        if (!button.isEnabled()) throw new BizException("科研通签到按钮不可用，请检查网站提示");
        try {
            Response response = page.waitForResponse(
                    value -> value.url().equals(HOME + "user/sign")
                            && "GET".equals(value.request().method()),
                    new Page.WaitForResponseOptions().setTimeout(30_000),
                    button::click);
            if (!response.ok()) throw new BizException("科研通签到请求失败，请稍后重试");
            response.finished();
        } catch (TimeoutError e) {
            throw new BizException("点击签到后网站未响应，请检查网络或页面验证提示后重试");
        }
    }

    void login(Page page, AbleSciAccountStore.Account account) {
        if (!page.url().startsWith(HOME)) throw new BizException("科研通登录地址异常，已停止提交账号");
        page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName("登录邮箱（必填）")).fill(account.email);
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("登录密码（必填）")).fill(account.password);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("登录").setExact(true)).click();
        try {
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("继续访问").setExact(true))
                    .click(new Locator.ClickOptions().setTimeout(headless ? 15_000 : 120_000));
        } catch (TimeoutError e) {
            if (page.url().contains("/site/login")) {
                throw new BizException("科研通登录未完成：请检查账号密码，或人工处理验证码后重试");
            }
        }
    }

    private Optional<Checkin> readHistory(Page page) {
        navigate(page, POINTS);
        if (!page.url().startsWith(POINTS)) throw new BizException("科研通登录状态失效，请重新登录后执行");
        page.getByRole(AriaRole.COLUMNHEADER, new Page.GetByRoleOptions().setName("说明").setExact(true)).waitFor();
        return findToday(page.content(), LocalDate.now(ZONE));
    }

    private void navigate(Page page, String url) {
        page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
    }

    static Optional<Checkin> findToday(String html, LocalDate today) {
        for (Element row : Jsoup.parse(html).select("table tr")) {
            var cells = row.select("td");
            if (cells.size() != 3 || !cells.get(2).text().trim().equals("签到")) continue;
            String time = cells.get(0).text().trim();
            if (!time.matches(Pattern.quote(today.toString()) + " \\d{2}:\\d{2}:\\d{2}")) continue;
            String points = cells.get(1).text().trim();
            if (!points.matches("\\+?\\d{1,6}")) continue;
            return Optional.of(new Checkin(today, time, Integer.parseInt(points.replace("+", ""))));
        }
        return Optional.empty();
    }
}
