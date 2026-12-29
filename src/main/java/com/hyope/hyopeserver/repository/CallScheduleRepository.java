package com.hyope.hyopeserver.repository;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import com.hyope.hyopeserver.entity.CallSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CallScheduleRepository extends JpaRepository<CallSchedule, Long> {
    List<CallSchedule> findByRecipientId(Long recipientId);
    void deleteByRecipientId(Long recipientId);
    List<CallSchedule> findByIsActiveTrue();

    // 전화를 걸기 전에 먼저 차지한다. 배포 중 서버 두 대가 잠깐 함께 떠 있어도 한쪽만 1을 받는다.
    @Transactional
    @Modifying
    @Query("UPDATE CallSchedule s SET s.lastAttemptAt = :now, s.attemptCount = :count, s.lastCallStatus = NULL " +
            "WHERE s.id = :id AND s.isActive = TRUE AND (s.lastAttemptAt IS NULL OR s.lastAttemptAt <= :claimableBefore)")
    int claim(@Param("id") Long id, @Param("now") LocalDateTime now, @Param("count") int count,
              @Param("claimableBefore") LocalDateTime claimableBefore);

    @Transactional
    @Modifying
    @Query("UPDATE CallSchedule s SET s.lastCallStatus = com.hyope.hyopeserver.entity.enums.Status.FAILED WHERE s.id = :id")
    void markFailed(@Param("id") Long id);

    @Query("SELECT COUNT(s) > 0 FROM CallSchedule s WHERE s.recipient.id = :recipientId AND s.isActive = TRUE " +
            "AND s.attemptCount < :maxAttempts AND s.lastAttemptAt >= :since")
    boolean isRedialPending(@Param("recipientId") Long recipientId, @Param("maxAttempts") int maxAttempts,
                            @Param("since") LocalDateTime since);
}