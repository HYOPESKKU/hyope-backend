package com.hyope.hyopeserver.repository;

import com.hyope.hyopeserver.entity.OrgInvite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface OrgInviteRepository extends JpaRepository<OrgInvite, Long> {

    // 확인과 사용 처리를 한 문장으로 해서, 두 명이 동시에 같은 코드를 써도 한 명만 성공한다.
    @Modifying
    @Query("UPDATE OrgInvite i SET i.usedAt = :now " +
            "WHERE i.codeHash = :codeHash AND i.usedAt IS NULL AND i.expiresAt > :now")
    int use(@Param("codeHash") String codeHash, @Param("now") LocalDateTime now);
}
