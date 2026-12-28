package com.hyope.hyopeserver.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 1-12: 로그인한 사람이 자신과 연결되지 않은 어르신의 정보를 보거나 바꾸거나 전화를 걸 수 없다. */
class OtherPeoplesDataTest extends ApiTestBase {

    User family, stranger;
    long recipient, callLog, entry, assessment, adherence, schedule, strangersRecipient, strangersSchedule;

    @BeforeEach
    void setUp() throws Exception {
        family = newGuardian();
        stranger = newGuardian();
        recipient = newRecipient(family.id());
        callLog = insert("INSERT INTO call_log (recipient_id, started_at, ended_at, duration_sec, status) VALUES (?, NOW(), NOW(), 1, 'COMPLETED')", recipient);
        entry = insert("INSERT INTO call_log_entry (call_log_id, sequence, question, answer) VALUES (?, 1, 'q', '비밀 이야기')", callLog);
        assessment = insert("INSERT INTO assessment (call_log_id, measured_at, depression_score, emotional_stability, health_risk, cognitive_score, overall_risk, risk_level) VALUES (?, NOW(), 1, 1, 1, 1, 1, 'OBSERVE')", callLog);
        adherence = insert("INSERT INTO adherence_record (assessment_id, adherence_type, slot, is_needed, is_done) VALUES (?, 'MEAL', 'BREAKFAST', TRUE, TRUE)", assessment);
        schedule = newSchedule(recipient);
        strangersRecipient = newRecipient(stranger.id());
        strangersSchedule = newSchedule(strangersRecipient);
    }

    long newRecipient(long guardianId) {
        return insert("INSERT INTO recipient (guardian_id, first_name, last_name, phone_number) VALUES (?, '순자', '김', '01012345678')", guardianId);
    }

    long newSchedule(long recipientId) {
        return insert("INSERT INTO call_schedule (recipient_id, scheduled_time, interval_days, is_active) VALUES (?, '03:00:00', 1, FALSE)", recipientId);
    }

    record Call(String method, String path, Object body) {}

    /** 어르신 한 명과 관련된 모든 API. 읽기 -> 쓰기 -> 삭제 순서라 정상 사용자로도 차례로 성공해야 한다. */
    List<Call> everyCall() {
        Map<String, Object> move = new LinkedHashMap<>();
        move.put("isActive", false);
        return List.of(
                new Call("GET", "/guardians/" + family.id(), null),
                new Call("GET", "/guardians/" + family.id() + "/recipients", null),
                new Call("GET", "/recipients/" + recipient, null),
                new Call("GET", "/recipients/" + recipient + "/call-logs", null),
                new Call("GET", "/call-logs/" + callLog, null),
                new Call("GET", "/call-logs/" + callLog + "/call-log-entries", null),
                new Call("GET", "/call-log-entries/" + entry, null),
                new Call("GET", "/recipients/" + recipient + "/assessments", null),
                new Call("GET", "/assessments/" + assessment, null),
                new Call("GET", "/assessments/" + assessment + "/adherence-records", null),
                new Call("GET", "/adherence-records/" + adherence, null),
                new Call("GET", "/recipients/" + recipient + "/call-schedules", null),
                new Call("GET", "/call-schedules/" + schedule, null),
                new Call("PATCH", "/guardians/" + family.id(), Map.of("firstName", "바뀜")),
                new Call("PATCH", "/recipients/" + recipient, Map.of("firstName", "바뀜")),
                new Call("PATCH", "/call-schedules/" + schedule, move),
                new Call("PATCH", "/adherence-records/" + adherence, Map.of("isDone", true)),
                new Call("POST", "/guardians/" + family.id() + "/recipients", Map.of("guardian_id", family.id(), "firstName", "새")),
                new Call("POST", "/recipients/" + recipient + "/call-schedules", Map.of("recipient_id", recipient, "scheduledTime", "03:00:00", "isActive", false)),
                new Call("POST", "/recipients/" + recipient + "/call-now", null),
                new Call("DELETE", "/adherence-records/" + adherence, null),
                new Call("DELETE", "/assessments/" + assessment, null),
                new Call("DELETE", "/call-log-entries/" + entry, null),
                new Call("DELETE", "/call-logs/" + callLog, null),
                new Call("DELETE", "/call-schedules/" + schedule, null),
                new Call("DELETE", "/recipients/" + recipient, null),
                new Call("DELETE", "/guardians/" + family.id(), null));
    }

    @TestFactory
    Stream<DynamicTest> strangerIsRefused() {
        // 뒤 요청이 앞 요청의 결과에 영향받지 않게, 거절되지 않으면 그 자리에서 실패로 남는다.
        return everyCall().stream().map(c -> DynamicTest.dynamicTest(c.method() + " " + c.path().replaceAll("\\d+", "{id}"),
                () -> assertThat(send(c.method(), c.path(), stranger.token(), c.body()).statusCode()).isEqualTo(403)));
    }

    @TestFactory
    Stream<DynamicTest> strangerCannotAddRecords() {
        return Stream.of(
                new Call("POST", "/recipients/" + recipient + "/call-logs", Map.of("recipient_id", recipient)),
                new Call("POST", "/call-logs/" + callLog + "/call-log-entries", List.of()),
                new Call("POST", "/call-logs/" + callLog + "/assessments", Map.of("call_log_id", callLog)),
                new Call("POST", "/assessments/" + assessment + "/adherence-records", Map.of("assessment_id", assessment))
        ).map(c -> DynamicTest.dynamicTest(c.method() + " " + c.path().replaceAll("\\d+", "{id}"),
                () -> assertThat(send(c.method(), c.path(), stranger.token(), c.body()).statusCode()).isEqualTo(403)));
    }

    @Test
    void strangerCannotPlaceCall() throws Exception {
        send("POST", "/recipients/" + recipient + "/call-now", stranger.token(), null);
        verify(aiClientService, never()).requestCall(any(com.hyope.hyopeserver.entity.Recipient.class));
    }

    @Test
    void ownScheduleCannotBeMovedToSomeoneElsesRecipient() throws Exception {
        int status = send("PATCH", "/call-schedules/" + strangersSchedule, stranger.token(), Map.of("recipient_id", recipient)).statusCode();
        assertThat(status).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT recipient_id FROM call_schedule WHERE id = ?", Long.class, strangersSchedule))
                .isEqualTo(strangersRecipient);
    }

    @Test
    void missingAndForeignRecordsLookTheSame() throws Exception {
        assertThat(send("GET", "/recipients/99999999", stranger.token(), null).statusCode()).isEqualTo(403);
        assertThat(send("GET", "/call-logs/99999999", stranger.token(), null).statusCode()).isEqualTo(403);
    }

    @Test
    void nobodyCanListAllGuardians() throws Exception {
        assertThat(send("GET", "/guardians", stranger.token(), null).statusCode()).isGreaterThanOrEqualTo(400);
    }

    @Test
    void familyCanStillDoEverything() throws Exception {
        for (Call c : everyCall()) {
            var response = send(c.method(), c.path(), family.token(), c.body());
            assertThat(response.statusCode()).as(c.method() + " " + c.path() + " " + response.body()).isBetween(200, 299);
        }
    }

    @Test
    void loginTokenDoesNotOpenInternalApi() throws Exception {
        // 주소를 %69nternal로 적으면 API 키 필터의 문자열 비교는 지나치지만 컨트롤러에는 닿는다.
        for (String path : List.of("/internal/call-results", "/%69nternal/call-results", "/%69nternal/emergency-alerts")) {
            int status = send("POST", path, stranger.token(), Map.of("recipient_id", recipient)).statusCode();
            assertThat(status).as(path).isIn(400, 401, 403);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM guardian_notification WHERE recipient_id = ?", Long.class, recipient)).isZero();
    }

    @Test
    void linkedPersonCanUseButNotDeleteRecipient() throws Exception {
        jdbc.update("INSERT INTO recipient_access (recipient_id, guardian_id) VALUES (?, ?)", recipient, stranger.id());
        for (String path : List.of("/recipients/" + recipient, "/call-logs/" + callLog, "/call-schedules/" + schedule)) {
            assertThat(send("GET", path, stranger.token(), null).statusCode()).as(path).isEqualTo(200);
            assertThat(send("GET", path, family.token(), null).statusCode()).as(path).isEqualTo(200);
        }
        assertThat(send("POST", "/recipients/" + recipient + "/call-now", stranger.token(), null).statusCode()).isEqualTo(202);
        assertThat(send("DELETE", "/recipients/" + recipient, stranger.token(), null).statusCode()).isEqualTo(403);
        // 연결이 남아 있어도 양쪽 삭제가 외래 키에 막히지 않는다.
        assertThat(send("DELETE", "/guardians/" + stranger.id(), stranger.token(), null).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/recipients/" + recipient, family.token(), null).statusCode()).isEqualTo(200);
        assertThat(send("DELETE", "/recipients/" + recipient, family.token(), null).statusCode()).isEqualTo(200);
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    /** 번호를 받는 API를 새로 만들면서 검사를 빠뜨리면 여기서 걸린다. */
    @Test
    void everyApiWithAnIdHasAnAccessCheck() {
        List<String> unchecked = mappings.getHandlerMethods().entrySet().stream()
                .filter(e -> !e.getValue().hasMethodAnnotation(PreAuthorize.class))
                .flatMap(e -> e.getKey().getPatternValues().stream())
                .filter(path -> path.contains("{"))
                .distinct().sorted().toList();
        // 알림은 NotificationService가 본인 것인지 직접 확인한다.
        assertThat(unchecked).containsExactly("/notifications/{id}", "/notifications/{id}/read");
    }

    @Test
    void someoneElsesNotificationIsRefused() throws Exception {
        long id = insert("INSERT INTO guardian_notification (guardian_id, recipient_id, type, message, is_read, created_at) VALUES (?, ?, 'NEW_REPORT', 'm', FALSE, NOW())", family.id(), recipient);
        assertThat(send("PATCH", "/notifications/" + id + "/read", stranger.token(), null).statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(send("DELETE", "/notifications/" + id, stranger.token(), null).statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM guardian_notification WHERE id = ? AND is_read = FALSE", Long.class, id)).isOne();
    }
}
