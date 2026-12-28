package com.hyope.hyopeserver.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 기관(복지사) 가입 초대. 코드는 한 번만 쓸 수 있고, 원문 대신 해시만 저장한다. */
@Entity
@Table(name = "org_invite")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class OrgInvite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String codeHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private LocalDateTime usedAt;

    public OrgInvite(String codeHash, LocalDateTime expiresAt) {
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }
}
