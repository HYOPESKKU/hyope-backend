package com.hyope.hyopeserver.security;

import com.hyope.hyopeserver.config.OldTranscriptRemover;
import com.hyope.hyopeserver.scheduler.EvidenceCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 1-14: 대화 전체는 저장하지 않고, 근거 문장은 가족용 응답에 넣지 않으며, 보관 기간이 지나면 지운다. */
class EvidenceSentenceTest extends ApiTestBase {

    static final String[] KEY = {"X-API-KEY", "test-internal-key"};
    static final String TALK = "손주가 왔다 갔어", GENERAL = "무릎이 아파", CRISIS = "살기 싫어", ABUSE = "아들이 때려";

    @Autowired EvidenceCleaner cleaner;
    @Autowired OldTranscriptRemover remover;
    User family;
    long recipient, callLog;

    @BeforeEach
    void setUp() throws Exception {
        family = newGuardian();
        recipient = insert("INSERT INTO recipient (guardian_id, first_name, last_name, phone_number) VALUES (?, '순자', '김', '010')", family.id());
        Map<String, Object> body = new HashMap<>(Map.of(
                "recipient_id", recipient,
                "call_log", Map.of("started_at", "2026-12-29T10:00:00", "ended_at", "2026-12-29T10:05:00", "status", "COMPLETED"),
                "call_log_entries", List.of(Map.of("sequence", 1, "question", "q", "answer", TALK)),
                "assessment", Map.of("measured_at", "2026-12-29T10:05:00", "risk_level", "OBSERVE", "summary", "건강: 통증 호소"),
                "adherence_records", List.of(),
                "profile_updates", List.of()));
        body.put("evidence_sentences", List.of(sentence("GENERAL", GENERAL), sentence("CRISIS", CRISIS), sentence("ABUSE", ABUSE)));
        assertThat(send("POST", "/internal/call-results", null, body, KEY).statusCode()).isEqualTo(200);
        callLog = jdbc.queryForObject("SELECT MAX(id) FROM call_log", Long.class);
    }

    Map<String, Object> sentence(String kind, String text) {
        return Map.of("kind", kind, "category", "health", "sentence", text, "said_at", "2026-12-29T10:01:00");
    }

    List<String> stored() {
        return jdbc.queryForList("SELECT sentence FROM evidence_sentence WHERE call_log_id = ? ORDER BY id", String.class, callLog);
    }

    @Test
    void familyResponsesContainNoSentence() throws Exception {
        assertThat(stored()).containsExactly(GENERAL, CRISIS, ABUSE);
        long assessment = jdbc.queryForObject("SELECT id FROM assessment WHERE call_log_id = ?", Long.class, callLog);
        for (String path : List.of("/recipients/" + recipient, "/recipients/" + recipient + "/call-logs", "/call-logs/" + callLog,
                "/recipients/" + recipient + "/assessments", "/assessments/" + assessment, "/guardians/" + family.id() + "/notifications")) {
            assertThat(send("GET", path, family.token(), null).body()).as(path).doesNotContain(TALK, GENERAL, CRISIS, ABUSE);
        }
        assertThat(send("GET", "/call-logs/" + callLog + "/call-log-entries", family.token(), null).statusCode()).isGreaterThanOrEqualTo(400);
    }

    @Test
    void onlyInternalKeyCanReadAndEveryViewIsRecorded() throws Exception {
        String path = "/internal/evidence-sentences?call_log_id=" + callLog;
        String who = "&viewer=tester&reason=check";
        assertThat(send("GET", path + who, family.token(), null).statusCode()).isIn(401, 403);
        assertThat(send("GET", path, null, null, KEY).statusCode()).isEqualTo(400);
        assertThat(send("GET", path + "&viewer=%20&reason=check", null, null, KEY).statusCode()).isEqualTo(400);
        assertThat(send("GET", path + who, null, null, KEY).body()).contains(GENERAL, ABUSE);
        assertThat(jdbc.queryForList("SELECT viewer FROM evidence_view WHERE call_log_id = ?", String.class, callLog)).containsExactly("tester");
    }

    @Test
    void sentencesAreDeletedAfterRetentionPeriod() {
        age(29);
        assertThat(stored()).hasSize(3);
        age(31);
        assertThat(stored()).containsExactly(CRISIS, ABUSE);
        age(91);
        assertThat(stored()).isEmpty();
    }

    void age(int days) {
        jdbc.update("UPDATE evidence_sentence SET created_at = ? WHERE call_log_id = ?", java.time.LocalDateTime.now().minusDays(days), callLog);
        cleaner.deleteExpired();
    }

    @Test
    void deletingRecipientDeletesSentences() throws Exception {
        assertThat(send("DELETE", "/recipients/" + recipient, family.token(), null).statusCode()).isEqualTo(200);
        assertThat(stored()).isEmpty();
    }

    @Test
    void deletingGuardianAccountDeletesEverything() throws Exception {
        insert("INSERT INTO hobby (recipient_id, text, created_at) VALUES (?, '산책', NOW())", recipient);
        assertThat(send("DELETE", "/guardians/" + family.id(), family.token(), null).statusCode()).isEqualTo(204);
        assertThat(stored()).isEmpty();
    }

    @Test
    void storedConversationsAreRemovedAtStartup() {
        jdbc.execute("CREATE TABLE call_log_entry (id BIGINT PRIMARY KEY, answer VARCHAR(255))");
        remover.run(null);
        remover.run(null); // 다시 켜져도 오류가 없다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE LOWER(table_name) = 'call_log_entry'", Integer.class)).isZero();
    }
}
