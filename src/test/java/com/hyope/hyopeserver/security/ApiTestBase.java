package com.hyope.hyopeserver.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyope.hyopeserver.service.AiClientService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** 실제 포트로 띄운 서버에 HTTP로 요청한다(필터와 주소 해석까지 그대로 거친다). AI 서버 호출만 가짜다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class ApiTestBase {

    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean AiClientService aiClientService;

    record User(long id, String token) {}

    HttpResponse<String> send(String method, String path, String token, Object body, String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (headers.length > 0) request.headers(headers);
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    User newGuardian() throws Exception {
        String loginId = "user" + SEQ.incrementAndGet();
        HttpResponse<String> created = send("POST", "/auth/register", null, Map.of(
                "loginId", loginId, "password", "password1", "firstName", "길동", "lastName", "홍",
                "phoneNumber", "010-0000-0000", "role", "GUARDIAN"));
        String token = json.readTree(send("POST", "/auth/login", null,
                Map.of("loginId", loginId, "password", "password1")).body()).get("token").asText();
        return new User(json.readTree(created.body()).get("id").asLong(), token);
    }

    long insert(String sql, Object... args) {
        jdbc.update(sql, args);
        return jdbc.queryForObject("SELECT MAX(id) FROM " + sql.split("\\s+")[2], Long.class);
    }
}
