package com.der.kitchen.monitor.ablesci;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.assertThat;

class AbleSciBrowserTest {
    private final LocalDate today = LocalDate.of(2026, 10, 4);

    @Test void acceptsTodaysSignInIncludingZeroPoints() {
        var result = AbleSciBrowser.findToday(table("2026-10-04 09:01:23", "+10", "签到"), today).orElseThrow();
        assertThat(result.points()).isEqualTo(10);
        assertThat(result.time()).isEqualTo("2026-10-04 09:01:23");
        assertThat(AbleSciBrowser.findToday(table("2026-10-04 09:01:23", "0", "签到"), today)).isPresent();
    }

    @Test void rejectsOtherDatesOtherEventsAndPublicFeed() {
        assertThat(AbleSciBrowser.findToday(table("2026-10-03 23:59:59", "+10", "签到"), today)).isEmpty();
        assertThat(AbleSciBrowser.findToday(table("2026-10-04 09:01:23", "+10", "应助奖励"), today)).isEmpty();
        assertThat(AbleSciBrowser.findToday("<div>已连续签到1天 其他用户完成签到 获得10积分</div>", today)).isEmpty();
        assertThat(AbleSciBrowser.findToday(table("2026-10-04 09:01:23", "未知", "签到"), today)).isEmpty();
    }

    @Test void findsSignInAmongUnrelatedRowsAndChecksMidnight() {
        String html = table("2026-10-04 09:01:24", "-20", "发布求助")
                + table("2026-10-04 00:00:00", "+20", "签到");
        assertThat(AbleSciBrowser.findToday(html, today).orElseThrow().points()).isEqualTo(20);
        assertThat(AbleSciBrowser.findToday(html, today.plusDays(1))).isEmpty();
    }

    private String table(String date, String points, String description) {
        return "<table><thead><tr><th>时间</th><th>积分</th><th>说明</th></tr></thead><tbody><tr><td>"
                + date + "</td><td>" + points + "</td><td>" + description + "</td></tr></tbody></table>";
    }
}
