package com.hyope.hyopeserver.controller;

import com.hyope.hyopeserver.entity.EvidenceView;
import com.hyope.hyopeserver.entity.enums.EvidenceKind;
import com.hyope.hyopeserver.repository.EvidenceSentenceRepository;
import com.hyope.hyopeserver.repository.EvidenceViewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/** 판정 오류를 확인하는 담당자용. 내부 키가 있어야 하고, 볼 때마다 누가 왜 봤는지 남긴다. */
@RestController
@RequiredArgsConstructor
public class EvidenceSentenceController {

    private final EvidenceSentenceRepository sentenceRepository;
    private final EvidenceViewRepository viewRepository;

    public record SentenceResponse(EvidenceKind kind, String category, String sentence, LocalDateTime saidAt) {}

    @GetMapping("/internal/evidence-sentences")
    public List<SentenceResponse> read(@RequestParam("call_log_id") Long callLogId,
                                       @RequestParam String viewer, @RequestParam String reason) {
        if (viewer.isBlank() || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        viewRepository.save(EvidenceView.builder().callLogId(callLogId).viewer(viewer).reason(reason)
                .viewedAt(LocalDateTime.now()).build());
        return sentenceRepository.findByCallLogIdOrderById(callLogId).stream()
                .map(s -> new SentenceResponse(s.getKind(), s.getCategory(), s.getSentence(), s.getSaidAt()))
                .toList();
    }
}
