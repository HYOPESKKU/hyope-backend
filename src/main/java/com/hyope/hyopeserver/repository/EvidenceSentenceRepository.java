package com.hyope.hyopeserver.repository;

import com.hyope.hyopeserver.entity.EvidenceSentence;
import com.hyope.hyopeserver.entity.enums.EvidenceKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface EvidenceSentenceRepository extends JpaRepository<EvidenceSentence, Long> {
    List<EvidenceSentence> findByCallLogIdOrderById(Long callLogId);
    void deleteByCallLogId(Long callLogId);
    long deleteByKindAndCreatedAtBefore(EvidenceKind kind, LocalDateTime before);
}
