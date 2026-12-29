package com.hyope.hyopeserver.entity;

import com.hyope.hyopeserver.entity.enums.EvidenceKind;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 판단 근거가 된 어르신의 말. 가족용 응답에는 절대 넣지 않는다. 로그에 찍히지 않게 toString도 두지 않는다. */
@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
public class EvidenceSentence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "call_log_id")
    private CallLog callLog;

    @Enumerated(EnumType.STRING)
    private EvidenceKind kind;

    private String category;

    @Column(columnDefinition = "TEXT")
    private String sentence;

    private LocalDateTime saidAt;
    private LocalDateTime createdAt;
}
