package com.hireflow.copilot;

import com.hireflow.application.ApplicationStateMachine;
import com.hireflow.application.ApplicationStatus;
import com.hireflow.application.EligibilityStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuardrailPolicyValidatorTest {

    private GuardrailPolicyValidator validator;

    @BeforeEach
    void setUp() {
        validator = new GuardrailPolicyValidator(new ApplicationStateMachine());
    }

    @Test
    @DisplayName("INELIGIBLE applicant caps fit score at 45 and prevents INTERVIEW recommendation")
    void testIneligibleGuardrailCapsScoreAndStage() {
        StructuredEvaluationOutput raw = new StructuredEvaluationOutput(
                88,
                0.92,
                "INTERVIEW",
                "Strong coding projects.",
                List.of("Java", "Spring Boot"),
                List.of(),
                List.of(),
                ExecutionMode.GEMINI_REST,
                "gemini-2.5-flash"
        );

        GuardrailPolicyValidator.ValidatedOutput out = validator.validateAndClamp(
                raw, ApplicationStatus.SUBMITTED, EligibilityStatus.INELIGIBLE
        );

        assertEquals(45, out.fitScore());
        assertEquals(ApplicationStatus.UNDER_REVIEW, out.advisoryRecommendation());
        assertTrue(out.guardrailApplied());
        assertNotNull(out.guardrailNote());
    }

    @Test
    @DisplayName("Illegal direct jump (SUBMITTED -> OFFERED) is repaired to legal workflow stage")
    void testIllegalStateJumpRepaired() {
        StructuredEvaluationOutput raw = new StructuredEvaluationOutput(
                95,
                0.95,
                "OFFERED",
                "Exceptional profile.",
                List.of("Java"),
                List.of(),
                List.of(),
                ExecutionMode.OPENAI_COMPATIBLE,
                "gpt-4o-mini"
        );

        GuardrailPolicyValidator.ValidatedOutput out = validator.validateAndClamp(
                raw, ApplicationStatus.SUBMITTED, EligibilityStatus.ELIGIBLE
        );

        assertEquals(ApplicationStatus.UNDER_REVIEW, out.advisoryRecommendation());
        assertTrue(out.guardrailApplied());
        assertTrue(out.guardrailNote().contains("Illegal".toLowerCase()) || out.guardrailNote().contains("illegal"));
    }

    @Test
    @DisplayName("Valid eligible candidate transition passes guardrails unchanged")
    void testValidEligibleRecommendationUnchanged() {
        StructuredEvaluationOutput raw = new StructuredEvaluationOutput(
                86,
                0.88,
                "SHORTLISTED",
                "Meets all criteria and matches core stack.",
                List.of("Java", "PostgreSQL"),
                List.of(),
                List.of(),
                ExecutionMode.DETERMINISTIC_AGENT,
                "hireflow-rubric-agent-v1"
        );

        GuardrailPolicyValidator.ValidatedOutput out = validator.validateAndClamp(
                raw, ApplicationStatus.UNDER_REVIEW, EligibilityStatus.ELIGIBLE
        );

        assertEquals(86, out.fitScore());
        assertEquals(ApplicationStatus.SHORTLISTED, out.advisoryRecommendation());
        assertFalse(out.guardrailApplied());
        assertNull(out.guardrailNote());
    }

    @Test
    @DisplayName("Score and confidence outside bounds are clamped to safe range")
    void testBoundsClamping() {
        StructuredEvaluationOutput raw = new StructuredEvaluationOutput(
                150,
                1.45,
                "UNDER_REVIEW",
                "Out of bounds test.",
                List.of(),
                List.of(),
                List.of(),
                ExecutionMode.DETERMINISTIC_AGENT,
                "hireflow-rubric-agent-v1"
        );

        GuardrailPolicyValidator.ValidatedOutput out = validator.validateAndClamp(
                raw, ApplicationStatus.SUBMITTED, EligibilityStatus.ELIGIBLE
        );

        assertEquals(100, out.fitScore());
        assertEquals("0.99", out.confidenceScore().toPlainString());
    }

    @Test
    @DisplayName("REVIEW_REQUIRED applicant cannot jump directly from SUBMITTED to INTERVIEW")
    void testReviewRequiredHoldsBeforeInterview() {
        StructuredEvaluationOutput raw = new StructuredEvaluationOutput(
                82,
                0.76,
                "INTERVIEW",
                "Needs academic scale confirmation.",
                List.of("React"),
                List.of(),
                List.of(),
                ExecutionMode.GEMINI_REST,
                "gemini-2.5-flash"
        );

        GuardrailPolicyValidator.ValidatedOutput out = validator.validateAndClamp(
                raw, ApplicationStatus.SUBMITTED, EligibilityStatus.REVIEW_REQUIRED
        );

        assertEquals(ApplicationStatus.UNDER_REVIEW, out.advisoryRecommendation());
        assertTrue(out.guardrailApplied());
    }
}
