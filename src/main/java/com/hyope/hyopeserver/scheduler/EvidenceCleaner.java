package com.hyope.hyopeserver.scheduler;

import com.hyope.hyopeserver.entity.enums.EvidenceKind;
import com.hyope.hyopeserver.repository.EvidenceSentenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 보관 기간이 지난 근거 문장을 지운다. */
@Component
@Slf4j
@RequiredArgsConstructor
public class EvidenceCleaner {

    private final EvidenceSentenceRepository repository;

    @Scheduled(fixedDelay = 60 * 60 * 1000)
    @Transactional
    public void deleteExpired() {
        LocalDateTime now = LocalDateTime.now();
        for (EvidenceKind kind : EvidenceKind.values()) {
            long deleted = repository.deleteByKindAndCreatedAtBefore(kind, now.minusDays(kind.getRetentionDays()));
            if (deleted > 0) log.info("보관 기간이 지난 근거 문장 삭제 - kind={}, count={}", kind, deleted);
        }
    }
}
