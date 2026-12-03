package com.hireflow.copilot;

import java.util.List;

/**
 * Intermediate structured schema produced by either an external LLM provider or the deterministic engine.
 */
public record StructuredEvaluationOutput(
        int fitScore,
        double confidenceScore,
        String advisoryRecommendation,
        String executiveSummary,
        List<String> matchedStrengths,
        List<String> identifiedGaps,
        List<InterviewProbeQuestion> interviewQuestions,
        ExecutionMode executionMode,
        String modelIdentifier
) {}
