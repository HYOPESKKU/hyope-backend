package com.hyope.hyopeserver.entity;

import com.hyope.hyopeserver.entity.enums.Status;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@ToString
@Getter
public class CallLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name="recipient_id")
    private Recipient recipient;

    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private int durationSec;

    @Enumerated(EnumType.STRING)
    private Status status;

    // 음성 서버가 붙인 결과 번호(CR-…). 같은 결과를 다시 받아도 한 번만 저장하기 위한 값이다.
    @Column(unique = true, length = 64)
    private String resultId;
}