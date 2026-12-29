package com.hyope.hyopeserver.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** 1-6: 음성 서버가 응답을 못 받아 같은 결과를 다시 보내도 한 번만 저장한다. */
class DuplicateResultTest extends ApiTestBase {

    User guardian;
    long recipient;

    @BeforeEach
    void setUp() throws Exception {
        guardian = newGuardian();
        recipient = insert("INSERT INTO recipient (guardian_id, first_name, last_name, phone_number) VALUES (?, '순자', '김', '010')", guardian.id());
    }

    Map<String, Object> completed(String resultId) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "recipient_id", recipient,
                "call_log", Map.of("started_at", "2026-12-29T10:00:00", "ended_at", "2026-12-29T10:05:00", "status", "COMPLETED"),
                "call_log_entries", List.of(Map.of("sequence", 1, "question", "q", "answer", "a")),
                "assessment", Map.of("measured_at", "2026-12-29T10:05:00", "risk_level", "OBSERVE", "summary", "s"),
                "adherence_records", List.of(),
                "profile_updates", List.of()));
        if (resultId != null) body.put("result_id", resultId);
        return body;
    }

    int post(String path, Object body) throws Exception {
        return send("POST", path, null, body, "X-API-KEY", "test-internal-key").statusCode();
    }

    int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE recipient_id = ?", Integer.class, recipient);
    }

    @Test
    void sameResultTwiceIsStoredOnceAndAnswered200() throws Exception {
        Map<String, Object> body = completed("CR-" + UUID.randomUUID());
        assertThat(post("/internal/call-results", body)).isEqualTo(200);
        assertThat(post("/internal/call-results", body)).isEqualTo(200);
        assertThat(count("call_log")).isEqualTo(1);
        assertThat(count("guardian_notification")).isEqualTo(1);
    }

    @Test
    void simultaneousDuplicatesAreStoredOnce() {
        Map<String, Object> body = completed("CR-" + UUID.randomUUID());
        IntStream.range(0, 5).mapToObj(i -> CompletableFuture.runAsync(() -> {
            try {
                post("/internal/call-results", body);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        })).toList().forEach(CompletableFuture::join);
        assertThat(count("call_log")).isEqualTo(1);
    }

    @Test
    void differentResultsAndOldFormatWithoutIdAreAllStored() throws Exception {
        for (String id : new String[]{"CR-" + UUID.randomUUID(), "CR-" + UUID.randomUUID(), null, null}) {
            assertThat(post("/internal/call-results", completed(id))).isEqualTo(200);
        }
        assertThat(count("call_log")).isEqualTo(4);
    }

    /** 1-4: 묻지 않은 영역은 저장해서 앱에 보내지만, '분석 미완료' 알림은 보내지 않는다. */
    @Test
    void notAskedAreasAreStoredWithoutNotification() throws Exception {
        Map<String, Object> body = completed("CR-" + UUID.randomUUID());
        body.put("incomplete_categories", List.of());
        body.put("not_asked_categories", List.of("불안", "인지기능"));
        assertThat(post("/internal/call-results", body)).isEqualTo(200);
        assertThat(count("guardian_notification")).isEqualTo(1);
        var response = send("GET", "/recipients/" + recipient + "/assessments", guardian.token(), null);
        assertThat(json.readTree(response.body()).get(0).get("notAskedCategories").toString())
                .contains("불안", "인지기능");
    }

    @Test
    void sameCrisisAlertTwiceNotifiesOnceButStillReturnsPhone() throws Exception {
        Map<String, Object> alert = Map.of("alert_id", "CA-" + UUID.randomUUID(), "recipient_id", recipient, "signal", "자살 위기 신호", "severity", "high");
        for (int i = 0; i < 2; i++) {
            var response = send("POST", "/internal/emergency-alerts", null, alert, "X-API-KEY", "test-internal-key");
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(json.readTree(response.body()).get("guardian_phone_number").asText()).isEqualTo("010-0000-0000");
        }
        assertThat(count("guardian_notification")).isEqualTo(1);
    }
}
