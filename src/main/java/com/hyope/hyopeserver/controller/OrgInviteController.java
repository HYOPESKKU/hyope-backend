package com.hyope.hyopeserver.controller;

import com.hyope.hyopeserver.service.OrgInviteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 운영자가 내부 API 키로 기관 초대 코드를 발급한다. */
@RestController
@RequiredArgsConstructor
public class OrgInviteController {

    private final OrgInviteService orgInviteService;

    @PostMapping("/internal/org-invites")
    public ResponseEntity<Map<String, String>> issue() {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("code", orgInviteService.issue()));
    }
}
