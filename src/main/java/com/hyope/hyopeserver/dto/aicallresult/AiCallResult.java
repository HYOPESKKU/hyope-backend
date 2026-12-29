package com.hyope.hyopeserver.dto.aicallresult;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyope.hyopeserver.entity.enums.RiskLevel;
import com.hyope.hyopeserver.entity.enums.Status;
import com.hyope.hyopeserver.entity.enums.AdherenceType;
import com.hyope.hyopeserver.entity.enums.EvidenceKind;
import com.hyope.hyopeserver.entity.enums.Slot;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@NoArgsConstructor
public class AiCallResult {

    @JsonProperty("result_id")
    private String resultId;

    @JsonProperty("recipient_id")
    private Long recipientId;

    @JsonProperty("call_log")
    private CallLogData callLog;

    @JsonProperty("evidence_sentences")
    private List<EvidenceSentenceData> evidenceSentences;

    private AssessmentData assessment;

    @JsonProperty("adherence_records")
    private List<AdherenceRecordData> adherenceRecords;

    @JsonProperty("profile_updates")
    private List<ProfileUpdateData> profileUpdates;

    @JsonProperty("incomplete_categories")
    private List<String> incompleteCategories;

    @JsonProperty("not_asked_categories")
    private List<String> notAskedCategories;

    @Getter
    @NoArgsConstructor
    public static class CallLogData {
        @JsonProperty("started_at")
        private LocalDateTime startedAt;
        @JsonProperty("ended_at")
        private LocalDateTime endedAt;
        private Status status;
    }

    @Getter
    @NoArgsConstructor
    public static class EvidenceSentenceData {
        private EvidenceKind kind;
        private String category;
        private String sentence;
        @JsonProperty("said_at")
        private LocalDateTime saidAt;
    }

    @Getter
    @NoArgsConstructor
    public static class AssessmentData {
        @JsonProperty("measured_at")
        private LocalDateTime measuredAt;
        @JsonProperty("depression_score")
        private float depressionScore;
        @JsonProperty("emotional_stability")
        private float emotionalStability;
        @JsonProperty("health_risk")
        private float healthRisk;
        @JsonProperty("cognitive_score")
        private float cognitiveScore;
        @JsonProperty("overall_risk")
        private float overallRisk;
        @JsonProperty("risk_level")
        private RiskLevel riskLevel;
        private String summary;
        private String recommendation;
        private Evidence evidence;
    }

    @Getter
    @NoArgsConstructor
    public static class Evidence {
        private Map<String, String> judgments;
        @JsonProperty("classifier_ratios")
        private Map<String, Double> classifierRatios;
        @JsonProperty("classified_utterances")
        private int classifiedUtterances;
        @JsonProperty("emergency_count")
        private int emergencyCount;
    }

    @Getter
    @NoArgsConstructor
    public static class AdherenceRecordData {
        @JsonProperty("adherence_type")
        private AdherenceType adherenceType;
        private Slot slot;
        @JsonProperty("is_needed")
        private boolean isNeeded;
        @JsonProperty("is_done")
        private boolean isDone;
    }

    @Getter
    @NoArgsConstructor
    public static class ProfileUpdateData {
        private String action;
        private String kind;
        private String text;
        @JsonProperty("event_id")
        private String eventId;
        @JsonProperty("hobby_name")
        private String hobbyName;
        private String reason;
    }
}