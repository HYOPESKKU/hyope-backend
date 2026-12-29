package com.hyope.hyopeserver.service;

import com.hyope.hyopeserver.dto.profile.ProfileDto;
import com.hyope.hyopeserver.dto.profile.RecentEventDto;
import com.hyope.hyopeserver.dto.recipient.RecipientRequest;
import com.hyope.hyopeserver.dto.recipient.RecipientResponse;
import com.hyope.hyopeserver.entity.Guardian;
import com.hyope.hyopeserver.entity.Recipient;
import com.hyope.hyopeserver.repository.GuardianNotificationRepository;
import com.hyope.hyopeserver.repository.GuardianRepository;
import com.hyope.hyopeserver.repository.RecipientAccessRepository;
import com.hyope.hyopeserver.repository.RecipientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class RecipientService {
    private final GuardianRepository guardianRepository;
    private final RecipientRepository recipientRepository;
    private final RecipientAccessRepository recipientAccessRepository;
    private final GuardianNotificationRepository notificationRepository;
    private final CallLogService callLogService;
    private final CallScheduleService callScheduleService;
    private final AssessmentService assessmentService;
    private final RecipientProfileService recipientProfileService;
    private final AiClientService aiClientService;

    @Transactional
    public RecipientResponse create(Long guardianId, RecipientRequest reqDto){
        Guardian guardian = guardianRepository.findById(guardianId)
                .orElseThrow(() -> new IllegalArgumentException("돌봄 대상자 정보 생성 실패: 대상 보호자가 없습니다."));
        Recipient recipient = reqDto.toEntity(guardian);
        Recipient created = recipientRepository.save(recipient);
        return RecipientResponse.from(created);
    }

    public RecipientResponse read(Long id){
        Recipient recipient = recipientRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("돌봄 대상자 조회 실패: 해당 돌봄 대상자가 없습니다."));

        ProfileDto profile = recipientProfileService.readProfile(id);
        List<String> eventTexts = profile.recentEvents().stream()
                .map(RecentEventDto::text)
                .toList();

        return RecipientResponse.from(recipient, profile.hobbies(), eventTexts);
    }

    public List<RecipientResponse> readAll(Long guardianId){
        if (!guardianRepository.existsById(guardianId)) {
            throw new IllegalArgumentException("돌봄 대상자 목록 조회 실패: 대상 보호자가 없습니다.");
        }
        return recipientRepository.findByGuardianId(guardianId)
                .stream()
                .map(RecipientResponse::from)
                .toList();
    }

    @Transactional
    public RecipientResponse update(Long id, RecipientRequest reqDto){
        Recipient target = recipientRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("돌봄 대상자 정보 수정 실패: 해당 돌봄 대상자가 없습니다."));
        target.patch(reqDto); // 보호자 변경은 이 엔드포인트에서 허용하지 않음 (항상 null 전달)
        Recipient updated = recipientRepository.save(target);
        return RecipientResponse.from(updated);
    }

    @Transactional
    public RecipientResponse delete(Long id){
        Recipient target = recipientRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("돌봄 대상자 정보 삭제 실패: 해당 돌봄 대상자가 없습니다."));

        callLogService.deleteAllByRecipientId(id);
        callScheduleService.deleteAllByRecipientId(id);
        assessmentService.deleteAllByRecipientId(id);
        recipientProfileService.deleteAllByRecipientId(id);
        recipientAccessRepository.deleteByRecipientId(id);
        notificationRepository.deleteByRecipientId(id);

        recipientRepository.delete(target);
        return RecipientResponse.from(target);
    }

    // * "지금 바로 통화걸기" — 예약(CallSchedule) 없이 즉시 AiClientService.requestCall을 태운다.
    // * CallScheduler(scheduler/CallScheduler.java)가 매분 스케줄을 폴링해 도는 것과 같은 전송
    // * 로직을 그대로 재사용하되(AiClientService.requestCall(Recipient) 참고), 실패해도 존재하지
    // * 않는 스케줄의 lastCallStatus를 갱신하려 들지 않는다.
    public void callNow(Long id){
        Recipient recipient = recipientRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("즉시 통화 요청 실패: 해당 돌봄 대상자가 없습니다."));
        aiClientService.requestCall(recipient);
    }

    @Transactional
    public void deleteAllByGuardianId(Long guardianId){
        List<Recipient> recipients = recipientRepository.findByGuardianId(guardianId);
        for (Recipient recipient : recipients) {
            callLogService.deleteAllByRecipientId(recipient.getId());
            callScheduleService.deleteAllByRecipientId(recipient.getId());
            assessmentService.deleteAllByRecipientId(recipient.getId());
            recipientProfileService.deleteAllByRecipientId(recipient.getId());
            recipientAccessRepository.deleteByRecipientId(recipient.getId());
            notificationRepository.deleteByRecipientId(recipient.getId());
        }
        recipientRepository.deleteByGuardianId(guardianId);
    }
}