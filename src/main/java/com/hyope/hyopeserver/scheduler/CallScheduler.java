package com.hyope.hyopeserver.scheduler;

import com.hyope.hyopeserver.entity.CallSchedule;
import com.hyope.hyopeserver.entity.enums.NotificationType;
import com.hyope.hyopeserver.entity.enums.Status;
import com.hyope.hyopeserver.repository.CallLogRepository;
import com.hyope.hyopeserver.repository.CallScheduleRepository;
import com.hyope.hyopeserver.service.AiClientService;
import com.hyope.hyopeserver.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class CallScheduler {

    /** 첫 전화 1회 + 부재중 재발신 2회. 앱의 "무응답 재시도 2회"와 같다. */
    public static final int MAX_ATTEMPTS = 3;
    /** 전화를 건 뒤 이 시간 안에 온 부재중 결과는 예약 전화의 결과로 본다. */
    public static final int RESULT_WAIT_MINUTES = 30;

    private static final int RETRY_GAP_MINUTES = 10;
    private static final int LATE_LIMIT_MINUTES = 60; // 서버가 오래 멈췄다 켜졌을 때 엉뚱한 시각에 걸지 않는다

    private static final List<Status> TALKED = List.of(Status.COMPLETED, Status.ANALYZING);
    private static final List<Status> NOT_TALKED = List.of(Status.MISSED, Status.FAILED);

    private final CallScheduleRepository callScheduleRepository;
    private final CallLogRepository callLogRepository;
    private final AiClientService aiClientService;
    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 60000) // 1분마다 체크
    public void checkAndDispatch() {
        dispatchDue(LocalDateTime.now());
    }

    /** 예정 시각이 지났고 아직 처리되지 않은 예약에 전화를 건다. */
    public void dispatchDue(LocalDateTime time) {
        LocalDateTime now = time.truncatedTo(ChronoUnit.SECONDS); // 통화 결과의 시각이 초 단위라 맞춘다
        for (CallSchedule schedule : callScheduleRepository.findByIsActiveTrue()) {
            try {
                dispatchIfDue(schedule, now);
            } catch (Exception e) { // 하나가 잘못돼도 나머지 예약은 실행한다
                log.error("예약 통화 처리 실패 - scheduleId={}", schedule.getId(), e);
            }
        }
    }

    private void dispatchIfDue(CallSchedule schedule, LocalDateTime now) {
        LocalDateTime dueAt = dueAt(schedule, now);
        if (dueAt == null || now.isBefore(dueAt) || alreadyTalked(schedule, now)) return;

        boolean attempted = schedule.getLastAttemptAt() != null && !schedule.getLastAttemptAt().isBefore(dueAt);
        int attempts = attempted && schedule.getAttemptCount() != null ? schedule.getAttemptCount() : 0;
        if (attempts == 0) {
            if (now.isAfter(dueAt.plusMinutes(LATE_LIMIT_MINUTES))) return;
        } else if (attempts >= MAX_ATTEMPTS || !lastAttemptFailed(schedule)) {
            return;
        }

        if (callScheduleRepository.claim(schedule.getId(), now, attempts + 1, now.minusMinutes(RETRY_GAP_MINUTES)) == 0) {
            return; // 재발신 간격이 안 됐거나 다른 서버가 먼저 걸었다
        }
        log.info("AI 서버에 통화 요청 - scheduleId={}, {}번째", schedule.getId(), attempts + 1);
        aiClientService.requestCall(schedule);
    }

    /** 오늘의 예정 시각. 예약을 만들거나 바꾸기 전의 시각이면 null. */
    private LocalDateTime dueAt(CallSchedule schedule, LocalDateTime now) {
        if (schedule.getScheduledTime() == null) return null;
        LocalDateTime dueAt = now.toLocalDate().atTime(schedule.getScheduledTime());
        boolean beforeSchedule = schedule.getEffectiveFrom() != null && dueAt.isBefore(schedule.getEffectiveFrom());
        return beforeSchedule ? null : dueAt;
    }

    /** 반복 간격 안에 실제로 통화했는지. 부재중과 실패는 통화한 것으로 치지 않는다. */
    private boolean alreadyTalked(CallSchedule schedule, LocalDateTime now) {
        int intervalDays = schedule.getIntervalDays() != null ? schedule.getIntervalDays() : 1;
        return callLogRepository.existsByRecipientIdAndStatusInAndStartedAtGreaterThanEqual(
                schedule.getRecipient().getId(), TALKED, now.toLocalDate().minusDays(intervalDays - 1L).atStartOfDay());
    }

    /** 결과가 아직 없으면 통화 중일 수 있으므로 false. */
    private boolean lastAttemptFailed(CallSchedule schedule) {
        return schedule.getLastCallStatus() == Status.FAILED // 음성 서버에 요청이 닿지 못함
                || callLogRepository.existsByRecipientIdAndStatusInAndStartedAtGreaterThanEqual(
                        schedule.getRecipient().getId(), NOT_TALKED, schedule.getLastAttemptAt());
    }

    // 매일 23:59에, 오늘 예정된 스케줄이었는데 실제 통화 기록이 없는 대상자에게 알림을 보낸다.
    @Scheduled(cron = "0 59 23 * * *")
    public void checkDailyCallMissing() {
        notifyDailyMissing(LocalDateTime.now());
    }

    public void notifyDailyMissing(LocalDateTime now) {
        for (CallSchedule schedule : callScheduleRepository.findByIsActiveTrue()) {
            Long recipientId = schedule.getRecipient().getId();
            // 쉬는 날이거나, 부재중이라 이미 알린 경우는 빼고 알린다.
            if (dueAt(schedule, now) == null || alreadyTalked(schedule, now)
                    || callLogRepository.existsByRecipientIdAndStartedAtAfter(recipientId, now.toLocalDate().atStartOfDay())) {
                continue;
            }
            String recipientName = schedule.getRecipient().getLastName() + schedule.getRecipient().getFirstName();
            notificationService.create(
                    recipientId,
                    NotificationType.DAILY_CALL_MISSING,
                    "오늘 %s님과 예정된 통화가 진행되지 않았습니다.".formatted(recipientName)
            );
            log.info("일일 통화 누락 알림 생성 - recipientId={}", recipientId);
        }
    }
}
