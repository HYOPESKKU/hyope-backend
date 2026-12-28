package com.hyope.hyopeserver.config;

import com.hyope.hyopeserver.entity.*;
import com.hyope.hyopeserver.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 요청한 사람이 그 어르신과 연결된 사람인지 검사한다. 컨트롤러에서
 * {@code @PreAuthorize("@access.recipient(#id)")}처럼 쓴다.
 * 없는 번호도 똑같이 거절(403)해서, 번호를 바꿔 가며 존재 여부를 알아낼 수 없게 한다.
 */
@Component("access")
@RequiredArgsConstructor
public class AccessGuard {

    private final GuardianRepository guardianRepository;
    private final RecipientRepository recipientRepository;
    private final RecipientAccessRepository recipientAccessRepository;
    private final CallLogRepository callLogRepository;
    private final CallLogEntryRepository callLogEntryRepository;
    private final AssessmentRepository assessmentRepository;
    private final AdherenceRecordRepository adherenceRecordRepository;
    private final CallScheduleRepository callScheduleRepository;

    /** 본인 계정인지. */
    public boolean self(Long guardianId) {
        return guardianRepository.findByLoginId(loginId())
                .filter(guardian -> guardian.getId().equals(guardianId))
                .isPresent();
    }

    /** 대표 보호자인지. 어르신과 기록 전체를 지우는 일은 연결된 다른 사람이 할 수 없다. */
    public boolean owner(Long recipientId) {
        return recipientRepository.findById(recipientId)
                .map(Recipient::getGuardian)
                .filter(guardian -> guardian.getLoginId().equals(loginId()))
                .isPresent();
    }

    public boolean recipient(Long recipientId) {
        return recipientAccessRepository.canAccess(recipientId, loginId());
    }

    public boolean callLog(Long id) {
        return allowed(callLogRepository.findById(id).map(CallLog::getRecipient));
    }

    public boolean callLogEntry(Long id) {
        return allowed(callLogEntryRepository.findById(id).map(CallLogEntry::getCallLog).map(CallLog::getRecipient));
    }

    public boolean assessment(Long id) {
        return allowed(assessmentRepository.findById(id).map(Assessment::getCallLog).map(CallLog::getRecipient));
    }

    public boolean adherenceRecord(Long id) {
        return allowed(adherenceRecordRepository.findById(id)
                .map(AdherenceRecord::getAssessment).map(Assessment::getCallLog).map(CallLog::getRecipient));
    }

    public boolean callSchedule(Long id) {
        return allowed(callScheduleRepository.findById(id).map(CallSchedule::getRecipient));
    }

    private boolean allowed(Optional<Recipient> recipient) {
        return recipient.map(r -> recipient(r.getId())).orElse(false);
    }

    private String loginId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "" : authentication.getName();
    }
}
