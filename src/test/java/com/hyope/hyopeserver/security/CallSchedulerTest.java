package com.hyope.hyopeserver.security;

import com.hyope.hyopeserver.entity.CallSchedule;
import com.hyope.hyopeserver.scheduler.CallScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 1-8: 예약이 누락되지 않고, 부재중이면 간격을 두고 다시 건 뒤 알린다. */
class CallSchedulerTest extends ApiTestBase {

    @Autowired CallScheduler scheduler;

    // CallResultService는 실제 시각을 쓰므로 자정 근처만 아니면 되는 고정 시각 대신 오늘 날짜를 쓴다.
    final LocalDateTime due = LocalDate.now().atTime(10, 0);
    long recipient, schedule;
    User family;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM call_schedule");
        family = newGuardian();
        recipient = insert("INSERT INTO recipient (guardian_id, first_name, last_name, phone_number) VALUES (?, '순자', '김', '010')", family.id());
        schedule = insert("INSERT INTO call_schedule (recipient_id, scheduled_time, interval_days, is_active) VALUES (?, '10:00:00', 1, TRUE)", recipient);
    }

    /** 그 시각에 검사를 돌렸을 때 새로 건 전화 수. */
    long callsAt(LocalDateTime now) {
        Mockito.clearInvocations(aiClientService);
        scheduler.dispatchDue(now);
        return Mockito.mockingDetails(aiClientService).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("requestCall")).count();
    }

    void log(String status, LocalDateTime at) {
        jdbc.update("INSERT INTO call_log (recipient_id, started_at, ended_at, duration_sec, status) VALUES (?, ?, ?, 0, ?)", recipient, at, at, status);
    }

    @Test
    void runsOnceAtScheduledTime() {
        assertThat(callsAt(due.minusMinutes(1))).isZero();
        assertThat(callsAt(due.plusSeconds(20))).isOne();
        assertThat(callsAt(due.plusSeconds(80))).isZero();
        assertThat(callsAt(due.plusMinutes(30))).as("결과가 아직 없으면 통화 중일 수 있어 다시 걸지 않는다").isZero();
    }

    @Test
    void runsAfterServerWasDownForFiveMinutes() {
        assertThat(callsAt(due.plusMinutes(5))).isOne();
    }

    @Test
    void doesNotCallHoursLate() {
        assertThat(callsAt(due.plusHours(5))).isZero();
    }

    @Test
    void missedCallIsRetriedTwiceWithGap() {
        LocalDateTime t = due;
        for (int attempt = 1; attempt <= 3; attempt++) {
            assertThat(callsAt(t)).as("시도 " + attempt).isOne();
            log("MISSED", t.plusSeconds(40));
            assertThat(callsAt(t.plusMinutes(5))).as("간격 전").isZero();
            t = t.plusMinutes(10);
        }
        assertThat(callsAt(t)).isZero();
        assertThat(callsAt(t.plusMinutes(10))).isZero();
    }

    @Test
    void answeredRetryStopsFurtherCalls() {
        callsAt(due);
        log("MISSED", due.plusSeconds(40));
        assertThat(callsAt(due.plusMinutes(10))).isOne();
        log("COMPLETED", due.plusMinutes(11));
        assertThat(callsAt(due.plusMinutes(20))).isZero();
    }

    @Test
    void unreachableVoiceServerIsRetried() {
        callsAt(due);
        jdbc.update("UPDATE call_schedule SET last_call_status = 'FAILED' WHERE id = ?", schedule);
        assertThat(callsAt(due.plusMinutes(10))).isOne();
    }

    @Test
    void completedCallTodayAndIntervalAreRespected() {
        jdbc.update("UPDATE call_schedule SET interval_days = 2 WHERE id = ?", schedule);
        log("COMPLETED", due.minusDays(1));
        assertThat(callsAt(due)).isZero();
        jdbc.update("UPDATE call_schedule SET interval_days = 1 WHERE id = ?", schedule);
        assertThat(callsAt(due)).isOne();
    }

    @Test
    void nextDayStartsFresh() {
        callsAt(due);
        assertThat(callsAt(due.plusDays(1))).isOne();
    }

    @Test
    void creatingOrMovingScheduleToPastTimeDoesNotCallImmediately() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        String past = now.minusMinutes(3).toLocalTime().withNano(0).toString();
        if (now.minusMinutes(3).toLocalDate().isBefore(now.toLocalDate())) return; // 자정 직후
        send("PATCH", "/call-schedules/" + schedule, family.token(), Map.of("scheduledTime", past));
        send("POST", "/recipients/" + recipient + "/call-schedules", family.token(), Map.of("recipient_id", recipient, "scheduledTime", past));
        assertThat(callsAt(LocalDateTime.now())).isZero();
    }

    @Test
    void guardianIsToldOnlyAfterLastRetry() throws Exception {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        for (int attempt = 1; attempt <= 3; attempt++) {
            jdbc.update("UPDATE call_schedule SET attempt_count = ?, last_attempt_at = ? WHERE id = ?", attempt, now, schedule);
            send("POST", "/internal/call-results", null, Map.of("result_id", "CR-" + recipient + "-" + attempt, "recipient_id", recipient,
                    "call_log", Map.of("started_at", now.toString(), "ended_at", now.toString(), "status", "MISSED")), "X-API-KEY", "test-internal-key");
            assertThat(notifications("CALL_MISSED")).isEqualTo(attempt == 3 ? 1 : 0);
        }
    }

    @Test
    void missedManualCallIsToldImmediately() throws Exception {
        String now = LocalDateTime.now().withNano(0).toString();
        send("POST", "/internal/call-results", null, Map.of("recipient_id", recipient,
                "call_log", Map.of("started_at", now, "ended_at", now, "status", "MISSED")), "X-API-KEY", "test-internal-key");
        assertThat(notifications("CALL_MISSED")).isEqualTo(1);
    }

    @Test
    void dailyMissingAlertSkipsOffDays() {
        LocalDateTime night = due.withHour(23).withMinute(59);
        jdbc.update("UPDATE call_schedule SET interval_days = 2 WHERE id = ?", schedule);
        log("COMPLETED", due.minusDays(1));
        scheduler.notifyDailyMissing(night);
        assertThat(notifications("DAILY_CALL_MISSING")).isZero();
        jdbc.update("UPDATE call_schedule SET interval_days = 1 WHERE id = ?", schedule);
        scheduler.notifyDailyMissing(night);
        assertThat(notifications("DAILY_CALL_MISSING")).isEqualTo(1);
    }

    int notifications(String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM guardian_notification WHERE recipient_id = ? AND type = ?", Integer.class, recipient, type);
    }
}
