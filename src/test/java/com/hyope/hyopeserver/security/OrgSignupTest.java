package com.hyope.hyopeserver.security;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** 1-13: 초대 없이 기관(복지사) 계정을 만들 수 없다. */
class OrgSignupTest extends ApiTestBase {

    HttpResponse<String> register(String role, String code) throws Exception {
        return register(UUID.randomUUID().toString(), role, code);
    }

    HttpResponse<String> register(String loginId, String role, String code) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("loginId", loginId, "password", "password1"));
        if (role != null) body.put("role", role);
        if (code != null) body.put("inviteCode", code);
        return send("POST", "/auth/register", null, body);
    }

    String invite() throws Exception {
        HttpResponse<String> response = send("POST", "/internal/org-invites", null, null, "X-API-KEY", "test-internal-key");
        assertThat(response.statusCode()).isEqualTo(201);
        return json.readTree(response.body()).get("code").asText();
    }

    @Test
    void orgAccountNeedsInvite() throws Exception {
        assertThat(register("ORG_ADMIN", null).statusCode()).isEqualTo(403);
        assertThat(register("ORG_ADMIN", "WRONGCODE234").statusCode()).isEqualTo(403);
    }

    @Test
    void inviteWorksOnce() throws Exception {
        String code = invite();
        HttpResponse<String> first = register("ORG_ADMIN", " " + code.toLowerCase() + " ");
        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(json.readTree(first.body()).get("role").asText()).isEqualTo("ORG_ADMIN");
        assertThat(register("ORG_ADMIN", code).statusCode()).isEqualTo(403);
    }

    @Test
    void onlyOneOfSimultaneousSignupsSucceeds() throws Exception {
        String code = invite();
        List<CompletableFuture<Integer>> tries = IntStream.range(0, 6).mapToObj(i -> CompletableFuture.supplyAsync(() -> {
            try {
                return register("ORG_ADMIN", code).statusCode();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        })).toList();
        assertThat(tries.stream().map(CompletableFuture::join).filter(s -> s == 201)).hasSize(1);
    }

    @Test
    void expiredInviteIsRefused() throws Exception {
        String code = invite();
        jdbc.update("UPDATE org_invite SET expires_at = '2020-01-01 00:00:00' WHERE used_at IS NULL");
        assertThat(register("ORG_ADMIN", code).statusCode()).isEqualTo(403);
    }

    @Test
    void failedSignupDoesNotUseUpInvite() throws Exception {
        String taken = UUID.randomUUID().toString();
        register(taken, "GUARDIAN", null);
        String code = invite();
        assertThat(register(taken, "ORG_ADMIN", code).statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(register("ORG_ADMIN", code).statusCode()).isEqualTo(201);
    }

    @Test
    void codeIsNotStoredInPlainText() throws Exception {
        String code = invite();
        assertThat(jdbc.queryForList("SELECT code_hash FROM org_invite", String.class)).doesNotContain(code);
    }

    @Test
    void guardianSignupStillWorksWithAndWithoutRole() throws Exception {
        for (String role : new String[]{"GUARDIAN", null}) {
            HttpResponse<String> response = register(role, null);
            assertThat(response.statusCode()).isEqualTo(201);
            assertThat(json.readTree(response.body()).get("role").asText()).isEqualTo("GUARDIAN");
        }
    }

    @Test
    void loggedInUserCannotIssueInvite() throws Exception {
        String token = newGuardian().token();
        for (String path : List.of("/internal/org-invites", "/%69nternal/org-invites")) {
            assertThat(send("POST", path, token, null).statusCode()).as(path).isIn(400, 401, 403);
        }
    }
}
