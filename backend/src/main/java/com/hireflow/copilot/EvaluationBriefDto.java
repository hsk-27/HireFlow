package com.hireflow.copilot;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.application.ApplicationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * External API representation of an agentic applicant triage evaluation brief.
 */
public record EvaluationBriefDto(
        UUID id,
        UUID applicationId,
        UUID jobId,
        String jobTitle,
        String candidateName,
        ExecutionMode executionMode,
        String modelIdentifier,
        int fitScore,
        BigDecimal confidenceScore,
        ApplicationStatus advisoryRecommendation,
        boolean guardrailApplied,
        String guardrailNote,
        String executiveSummary,
        List<String> matchedStrengths,
        List<String> identifiedGaps,
        List<InterviewProbeQuestion> interviewQuestions,
        List<AgentTraceStep> toolTrace,
        long latencyMs,
        Instant createdAt
) {
    public static EvaluationBriefDto from(EvaluationBriefEntity entity, ObjectMapper objectMapper) {
        return new EvaluationBriefDto(
                entity.getId(),
                entity.getApplication().getId(),
                entity.getApplication().getJob().getId(),
                entity.getApplication().getJob().getTitle(),
                entity.getApplication().getCandidate().getUser().getFullName(),
                entity.getExecutionMode(),
                entity.getModelIdentifier(),
                entity.getFitScore(),
                entity.getConfidenceScore(),
                entity.getAdvisoryRecommendation(),
                entity.isGuardrailApplied(),
                entity.getGuardrailNote(),
                entity.getExecutiveSummary(),
                readList(objectMapper, entity.getStrengthsJson(), new TypeReference<>() {}),
                readList(objectMapper, entity.getGapsJson(), new TypeReference<>() {}),
                readList(objectMapper, entity.getInterviewQuestionsJson(), new TypeReference<>() {}),
                readList(objectMapper, entity.getToolTraceJson(), new TypeReference<>() {}),
                entity.getLatencyMs(),
                entity.getCreatedAt()
        );
    }

    private static <T> List<T> readList(ObjectMapper mapper, String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return mapper.readValue(json, typeRef);
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }
}
