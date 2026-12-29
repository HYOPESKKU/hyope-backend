package com.hyope.hyopeserver.security;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 앱은 500이면 "서버에 문제가 생겼습니다"라고 안내하므로, 사용자 입력 문제는 4xx여야 한다. */
class LoginErrorTest extends ApiTestBase {

    @Test
    void wrongLoginIs401AndDuplicateIdIs409() throws Exception {
        Map<String, String> user = Map.of("loginId", UUID.randomUUID().toString(), "password", "password1");
        assertThat(send("POST", "/auth/register", null, user).statusCode()).isEqualTo(201);
        assertThat(send("POST", "/auth/register", null, user).statusCode()).isEqualTo(409);
        assertThat(send("POST", "/auth/login", null, user).statusCode()).isEqualTo(200);
        assertThat(send("POST", "/auth/login", null, Map.of("loginId", user.get("loginId"), "password", "x")).statusCode()).isEqualTo(401);
        assertThat(send("POST", "/auth/login", null, Map.of("loginId", "nobody", "password", "x")).statusCode()).isEqualTo(401);
    }
}
