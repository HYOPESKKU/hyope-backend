package com.hyope.hyopeserver.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 근거 문장을 누가 언제 왜 봤는지. */
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
public class EvidenceView {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long callLogId;
    private String viewer;
    private String reason;
    private LocalDateTime viewedAt;
}
