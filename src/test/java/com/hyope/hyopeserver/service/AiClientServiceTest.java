package com.hyope.hyopeserver.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyope.hyopeserver.dto.profile.ProfileDto;
import com.hyope.hyopeserver.entity.Recipient;
import com.hyope.hyopeserver.repository.CallScheduleRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** 1-7: 재시도해도 같은 요청 번호를 보내야 음성 서버가 중복 발신을 막을 수 있다. */
class AiClientServiceTest {

    @Test
    void retriesKeepRequestIdAndNewCallsGetNewOne() throws Exception {
        List<String> ids = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/call", exchange -> {
            ids.add(new ObjectMapper().readTree(exchange.getRequestBody()).path("request_id").asText());
            exchange.sendResponseHeaders(ids.size() == 1 ? 503 : 200, -1); // 첫 요청만 실패
            exchange.close();
        });
        server.start();
        try {
            RecipientProfileService profiles = Mockito.mock(RecipientProfileService.class);
            AiClientService client = new AiClientService(Mockito.mock(CallScheduleRepository.class), profiles, "k",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            client.requestCall(Mockito.mock(Recipient.class));
            waitFor(ids, 2);
            client.requestCall(Mockito.mock(Recipient.class));
            waitFor(ids, 3);
        } finally {
            server.stop(0);
        }
        assertThat(ids.get(0)).isNotBlank().isEqualTo(ids.get(1)).isNotEqualTo(ids.get(2));
    }

    private static void waitFor(List<String> ids, int size) throws InterruptedException {
        for (int i = 0; i < 150 && ids.size() < size; i++) Thread.sleep(100);
        assertThat(ids).hasSize(size);
    }
}
