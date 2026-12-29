package com.hyope.hyopeserver.entity;

import com.hyope.hyopeserver.dto.callschedule.CallScheduleRequest;
import com.hyope.hyopeserver.entity.enums.Status;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@ToString
@Getter

public class CallSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name="recipient_id")
    private Recipient recipient;

    private LocalTime scheduledTime;
    private Integer intervalDays;
    @Column(columnDefinition = "bit(1)")
    private Boolean isActive;

    @Enumerated(EnumType.STRING)
    private Status lastCallStatus;

    @CreationTimestamp
    private LocalDateTime createdAt;

    // 마지막으로 전화를 건 시각과, 그 예정 시각에 대해 건 횟수.
    private LocalDateTime lastAttemptAt;
    private Integer attemptCount;

    // 예약을 만들거나 시간을 바꾸거나 다시 켠 시각. 그보다 앞선 예정 시각은 실행하지 않는다
    // (오후 3시에 "오후 2시 50분"으로 저장했을 때 곧바로 전화가 가지 않게).
    private LocalDateTime effectiveFrom;

    public void patch(CallScheduleRequest reqDto, Recipient recipient) {
        boolean timeChanged = reqDto.getScheduledTime() != null && !reqDto.getScheduledTime().equals(this.scheduledTime);
        boolean turnedOn = Boolean.TRUE.equals(reqDto.getIsActive()) && !Boolean.TRUE.equals(this.isActive);
        if (timeChanged || turnedOn) this.effectiveFrom = LocalDateTime.now();
        if (recipient != null) this.recipient = recipient;
        if (reqDto.getScheduledTime() != null) this.scheduledTime = reqDto.getScheduledTime();
        if (reqDto.getIntervalDays() != null) this.intervalDays = reqDto.getIntervalDays();
        if (reqDto.getIsActive() != null) this.isActive = reqDto.getIsActive();
    }

}
