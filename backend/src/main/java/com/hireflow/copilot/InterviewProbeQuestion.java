package com.hireflow.copilot;

/**
 * Calibrated interview probe tailored to candidate strengths, skill gaps, or scorecard signals.
 */
public record InterviewProbeQuestion(
        String category,
        String question,
        String rationale
) {}
