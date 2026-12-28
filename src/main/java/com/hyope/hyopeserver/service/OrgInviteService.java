package com.hyope.hyopeserver.service;

import com.hyope.hyopeserver.entity.OrgInvite;
import com.hyope.hyopeserver.repository.OrgInviteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class OrgInviteService {

    private static final int VALID_DAYS = 7;
    private static final int CODE_LENGTH = 12;
    private static final String CODE_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // 헷갈리는 I, L, O, 0, 1 제외
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrgInviteRepository orgInviteRepository;

    /** 새 초대 코드를 돌려준다. 원문은 저장하지 않으므로 이때만 볼 수 있다. */
    @Transactional
    public String issue() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        orgInviteRepository.save(new OrgInvite(hash(code.toString()), LocalDateTime.now().plusDays(VALID_DAYS)));
        return code.toString();
    }

    /** 가입과 같은 트랜잭션에서 부른다. 가입이 실패하면 코드도 다시 쓸 수 있다. */
    @Transactional
    public void use(String code) {
        if (code == null || orgInviteRepository.use(hash(code.strip().toUpperCase()), LocalDateTime.now()) != 1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "기관 초대 코드가 올바르지 않거나 만료되었습니다.");
        }
    }

    private static String hash(String code) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
