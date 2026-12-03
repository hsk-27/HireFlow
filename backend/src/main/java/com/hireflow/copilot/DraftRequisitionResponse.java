package com.hireflow.copilot;

import java.math.BigDecimal;
import java.util.List;

/**
 * Structured output for requisition drafting, ready for recruiter review before persistence.
 */
public record DraftRequisitionResponse(
        String description,
        String responsibilities,
        String requiredQualifications,
        Integer recommendedExperienceMin,
        BigDecimal recommendedMinCgpa,
        List<String> suggestedSkills,
        ExecutionMode executionMode,
        String modelIdentifier,
        long latencyMs
) {}
