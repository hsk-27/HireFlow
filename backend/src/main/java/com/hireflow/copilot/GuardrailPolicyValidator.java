package com.hireflow.copilot;

import com.hireflow.application.ApplicationStateMachine;
import com.hireflow.application.ApplicationStatus;
import com.hireflow.application.EligibilityStatus;
import com.hireflow.user.Role;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Post-synthesis deterministic guardrail enforcing ATS state-machine legality and
 * hard eligibility invariants before any structured AI recommendation reaches a recruiter.
 */
@Component
public class GuardrailPolicyValidator {

    private final ApplicationStateMachine stateMachine;

    public GuardrailPolicyValidator(ApplicationStateMachine stateMachine) {
        this.stateMachine = stateMachine;
    }

    public record ValidatedOutput(
            int fitScore,
            BigDecimal confidenceScore,
            ApplicationStatus advisoryRecommendation,
            boolean guardrailApplied,
            String guardrailNote
    ) {}

    public ValidatedOutput validateAndClamp(
            StructuredEvaluationOutput raw,
            ApplicationStatus currentStage,
            EligibilityStatus eligibilityStatus
    ) {
        int clampedScore = Math.max(0, Math.min(100, raw.fitScore()));
        double clampedConfidence = Math.max(0.10, Math.min(0.99, raw.confidenceScore()));
        List<String> policyNotes = new ArrayList<>();
        boolean guardrailTriggered = false;

        ApplicationStatus parsedRec = parseRecommendation(raw.advisoryRecommendation(), currentStage);

        // Policy 1: Hard academic/experience ineligibility caps aggressive progression without manual override
        if (eligibilityStatus == EligibilityStatus.INELIGIBLE) {
            if (clampedScore > 45) {
                clampedScore = 45;
                guardrailTriggered = true;
                policyNotes.add("Fit score capped at 45 because deterministic eligibility check returned INELIGIBLE.");
            }
            if (parsedRec == ApplicationStatus.SHORTLISTED || parsedRec == ApplicationStatus.INTERVIEW) {
                parsedRec = ApplicationStatus.UNDER_REVIEW;
                guardrailTriggered = true;
                policyNotes.add("Downgraded recommendation to UNDER_REVIEW pending manual eligibility exception.");
            }
        }

        // Policy 2: Review-required applications should not auto-skip directly to INTERVIEW unless already in INTERVIEW
        if (eligibilityStatus == EligibilityStatus.REVIEW_REQUIRED && parsedRec == ApplicationStatus.INTERVIEW
                && currentStage != ApplicationStatus.SHORTLISTED && currentStage != ApplicationStatus.INTERVIEW) {
            parsedRec = ApplicationStatus.UNDER_REVIEW;
            guardrailTriggered = true;
            policyNotes.add("Held advisory stage at UNDER_REVIEW until grading-scale or education discrepancy is verified.");
        }

        // Policy 3: State-machine legality check (reusing ApplicationStateMachine)
        if (parsedRec != currentStage && !isRecruiterPermittedTransition(currentStage, parsedRec)) {
            ApplicationStatus fallback = resolveSafeLegalTarget(currentStage, eligibilityStatus);
            policyNotes.add(String.format(
                    "Corrected illegal transition (%s -> %s) to workflow-compliant stage %s.",
                    currentStage, parsedRec, fallback
            ));
            parsedRec = fallback;
            guardrailTriggered = true;
        }

        return new ValidatedOutput(
                clampedScore,
                BigDecimal.valueOf(clampedConfidence).setScale(2, RoundingMode.HALF_UP),
                parsedRec,
                guardrailTriggered,
                policyNotes.isEmpty() ? null : String.join(" ", policyNotes)
        );
    }

    private boolean isRecruiterPermittedTransition(ApplicationStatus current, ApplicationStatus target) {
        try {
            stateMachine.validateTransition(current, target, Role.RECRUITER);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private ApplicationStatus resolveSafeLegalTarget(ApplicationStatus current, EligibilityStatus eligibility) {
        if (current == ApplicationStatus.SUBMITTED) {
            return ApplicationStatus.UNDER_REVIEW;
        }
        if (current == ApplicationStatus.UNDER_REVIEW) {
            return eligibility == EligibilityStatus.INELIGIBLE
                    ? ApplicationStatus.REJECTED
                    : ApplicationStatus.SHORTLISTED;
        }
        if (current == ApplicationStatus.SHORTLISTED) {
            return ApplicationStatus.INTERVIEW;
        }
        return current;
    }

    private ApplicationStatus parseRecommendation(String candidate, ApplicationStatus currentStage) {
        if (candidate == null || candidate.isBlank()) {
            return currentStage;
        }
        try {
            return ApplicationStatus.valueOf(candidate.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return currentStage;
        }
    }
}
