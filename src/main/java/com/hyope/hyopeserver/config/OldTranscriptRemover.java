package com.hyope.hyopeserver.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 예전에 저장한 대화 전체를 표째로 지운다. 운영 서버에 한 번 배포된 뒤에는 이 클래스를 없애도 된다. */
@Component
@RequiredArgsConstructor
public class OldTranscriptRemover implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("DROP TABLE IF EXISTS call_log_entry");
    }
}
