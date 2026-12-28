package com.hyope.hyopeserver.repository;

import com.hyope.hyopeserver.entity.RecipientAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipientAccessRepository extends JpaRepository<RecipientAccess, Long> {

    @Query("SELECT COUNT(r) > 0 FROM Recipient r LEFT JOIN r.guardian g WHERE r.id = :recipientId " +
            "AND (g.loginId = :loginId OR EXISTS (" +
            "SELECT a.id FROM RecipientAccess a WHERE a.recipient = r AND a.guardian.loginId = :loginId))")
    boolean canAccess(@Param("recipientId") Long recipientId, @Param("loginId") String loginId);

    void deleteByRecipientId(Long recipientId);

    void deleteByGuardianId(Long guardianId);
}
