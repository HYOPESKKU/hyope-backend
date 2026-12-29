package com.hyope.hyopeserver.dto.assessment;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyope.hyopeserver.entity.Assessment;
import com.hyope.hyopeserver.entity.enums.RiskLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@AllArgsConstructor
@NoArgsConstructor
@ToString
@Getter
public class AssessmentResponse {

    private Long id;

    @JsonProperty("call_log_id")
    private Long callLogId;

    private LocalDateTime measuredAt;
    private float depressionScore;
    private float emotionalStability;
    private float healthRisk;
    private float cognitiveScore;
    private float overallRisk;
    private RiskLevel riskLevel;
    private String summary;
    private String recommendation;
    private Map<String, Object> evidence;
    private List<String> incompleteCategories;
    private List<String> notAskedCategories;

    public static AssessmentResponse from(Assessment assessment){
        return new AssessmentResponse(
                assessment.getId(),
                assessment.getCallLog().getId(),
                assessment.getMeasuredAt(),
                assessment.getDepressionScore(),
                assessment.getEmotionalStability(),
                assessment.getHealthRisk(),
                assessment.getCognitiveScore(),
                assessment.getOverallRisk(),
                assessment.getRiskLevel(),
                assessment.getSummary(),
                assessment.getRecommendation(),
                assessment.getEvidence(),
                // 지연 로딩 목록을 그대로 넘기면 삭제 응답을 만들 때 500이 난다.
                assessment.getIncompleteCategories() == null ? null : new ArrayList<>(assessment.getIncompleteCategories()),
                assessment.getNotAskedCategories() == null ? null : new ArrayList<>(assessment.getNotAskedCategories())
        );
    }
}