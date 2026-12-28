package com.hyope.hyopeserver.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 어르신과 사용자를 잇는 표. 한 어르신에 여러 명을 연결한다.
 * 어르신을 등록한 대표 보호자(recipient.guardian)는 여기 없어도 항상 접근할 수 있다.
 */
@Entity
@Table(name = "recipient_access",
        uniqueConstraints = @UniqueConstraint(columnNames = {"recipient_id", "guardian_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class RecipientAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id")
    private Recipient recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guardian_id")
    private Guardian guardian;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
