package com.hireflow.copilot;

import com.hireflow.application.Application;
import com.hireflow.application.ApplicationStatus;
import com.hireflow.application.EligibilityStatus;
import com.hireflow.candidate.CandidateEducation;
import com.hireflow.candidate.CandidateExperience;
import com.hireflow.candidate.CandidateSkill;
import com.hireflow.interview.InterviewFeedback;
import com.hireflow.job.Job;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Grounded deterministic synthesis engine producing rubric-calibrated scores, gap diagnostics,
 * and interview probes when operating in offline mode or as a resilient fallback.
 */
@Component
public class DeterministicSynthesisEngine {

    public record ToolGroundingContext(
            Application application,
            Job job,
            List<String> targetCompetencies,
            List<String> matchedCompetencies,
            List<String> missingCompetencies,
            double totalExperienceYears,
            List<CandidateEducation> educations,
            List<CandidateSkill> candidateSkills,
            List<CandidateExperience> experiences,
            List<InterviewFeedback> interviewFeedbacks
    ) {}

    public StructuredEvaluationOutput synthesize(ToolGroundingContext ctx) {
        EligibilityStatus eligibility = ctx.application().getEligibilityStatus();
        int score = computeWeightedFitScore(ctx, eligibility);
        double confidence = computeConfidence(ctx);
        String recommendation = inferStageRecommendation(ctx.application().getApplicationStatus(), eligibility, score, ctx.interviewFeedbacks());

        List<String> strengths = buildMatchedStrengths(ctx, eligibility);
        List<String> gaps = buildIdentifiedGaps(ctx, eligibility);
        List<InterviewProbeQuestion> probes = buildInterviewProbes(ctx, eligibility);
        String summary = buildExecutiveSummary(ctx, eligibility, score, recommendation);

        return new StructuredEvaluationOutput(
                score,
                confidence,
                recommendation,
                summary,
                strengths,
                gaps,
                probes,
                ExecutionMode.DETERMINISTIC_AGENT,
                "hireflow-rubric-agent-v1"
        );
    }

    private int computeWeightedFitScore(ToolGroundingContext ctx, EligibilityStatus eligibility) {
        double score = switch (eligibility) {
            case ELIGIBLE -> 50.0;
            case REVIEW_REQUIRED -> 38.0;
            case INELIGIBLE -> 20.0;
        };

        // Competency coverage contributes up to +25 points
        if (!ctx.targetCompetencies().isEmpty()) {
            double ratio = (double) ctx.matchedCompetencies().size() / ctx.targetCompetencies().size();
            score += ratio * 25.0;
        } else if (!ctx.candidateSkills().isEmpty()) {
            score += Math.min(20.0, ctx.candidateSkills().size() * 4.0);
        }

        // Experience alignment contributes up to +15 points
        Integer reqExp = ctx.job().getExperienceMin();
        if (reqExp != null && reqExp > 0) {
            double ratio = Math.min(1.25, ctx.totalExperienceYears() / reqExp);
            score += ratio * 12.0;
        } else {
            score += Math.min(12.0, ctx.totalExperienceYears() * 4.0);
        }

        // Profile & cover letter depth contributes up to +10 points
        if (ctx.application().getCoverLetter() != null && ctx.application().getCoverLetter().length() >= 40) {
            score += 5.0;
        }
        if (ctx.application().getCandidate().getProfileCompletionPercentage() >= 80) {
            score += 5.0;
        }

        // Completed interview calibration bonus/adjustment (+/- 10)
        if (!ctx.interviewFeedbacks().isEmpty()) {
            double avgOverall = ctx.interviewFeedbacks().stream()
                    .mapToInt(InterviewFeedback::getOverallRating)
                    .average()
                    .orElse(3.0);
            score += (avgOverall - 3.0) * 5.0;
        }

        return (int) Math.round(Math.max(0.0, Math.min(100.0, score)));
    }

    private double computeConfidence(ToolGroundingContext ctx) {
        double conf = 0.55;
        if (!ctx.educations().isEmpty()) conf += 0.12;
        if (!ctx.candidateSkills().isEmpty()) conf += 0.12;
        if (!ctx.experiences().isEmpty()) conf += 0.08;
        if (!ctx.interviewFeedbacks().isEmpty()) conf += 0.10;
        return Math.min(0.96, conf);
    }

    private String inferStageRecommendation(
            ApplicationStatus current,
            EligibilityStatus eligibility,
            int score,
            List<InterviewFeedback> feedbacks
    ) {
        if (eligibility == EligibilityStatus.INELIGIBLE) {
            return current == ApplicationStatus.UNDER_REVIEW
                    ? ApplicationStatus.REJECTED.name()
                    : ApplicationStatus.UNDER_REVIEW.name();
        }
        if (!feedbacks.isEmpty()) {
            double avg = feedbacks.stream().mapToInt(InterviewFeedback::getOverallRating).average().orElse(3.0);
            if (avg >= 4.0 && current == ApplicationStatus.INTERVIEW) {
                return ApplicationStatus.OFFERED.name();
            }
            if (avg < 2.5) {
                return ApplicationStatus.REJECTED.name();
            }
        }
        if (score >= 78 && current != ApplicationStatus.SHORTLISTED && current != ApplicationStatus.INTERVIEW) {
            return ApplicationStatus.SHORTLISTED.name();
        }
        if (score >= 75 && current == ApplicationStatus.SHORTLISTED) {
            return ApplicationStatus.INTERVIEW.name();
        }
        if (current == ApplicationStatus.SUBMITTED) {
            return ApplicationStatus.UNDER_REVIEW.name();
        }
        return current.name();
    }

    private List<String> buildMatchedStrengths(ToolGroundingContext ctx, EligibilityStatus eligibility) {
        List<String> strengths = new ArrayList<>();
        if (eligibility == EligibilityStatus.ELIGIBLE) {
            strengths.add("Meets all deterministic academic and minimum experience thresholds configured for the role.");
        }
        if (!ctx.matchedCompetencies().isEmpty()) {
            strengths.add("Verified alignment across core requisition competencies: "
                    + String.join(", ", ctx.matchedCompetencies()) + ".");
        }
        if (ctx.totalExperienceYears() > 0) {
            int reqMin = ctx.job().getExperienceMin() != null ? ctx.job().getExperienceMin() : 0;
            strengths.add(String.format(Locale.US,
                    "Demonstrated %.1f years of industry experience (role minimum: %d years).",
                    ctx.totalExperienceYears(), reqMin));
        }
        if (!ctx.educations().isEmpty()) {
            CandidateEducation primary = ctx.educations().get(0);
            strengths.add(String.format("%s in %s (%s, score %s/%s).",
                    primary.getDegree(), primary.getBranch(), primary.getInstitution(),
                    primary.getScore(), primary.getScoreScale()));
        }
        if (!ctx.interviewFeedbacks().isEmpty()) {
            double avg = ctx.interviewFeedbacks().stream().mapToInt(InterviewFeedback::getOverallRating).average().orElse(0);
            strengths.add(String.format(Locale.US,
                    "Completed %d interview round(s) with average overall scorecard rating of %.1f/5.0.",
                    ctx.interviewFeedbacks().size(), avg));
        }
        return strengths.isEmpty()
                ? List.of("Application submitted with attached resume document ready for manual evaluation.")
                : strengths;
    }

    private List<String> buildIdentifiedGaps(ToolGroundingContext ctx, EligibilityStatus eligibility) {
        List<String> gaps = new ArrayList<>();
        if (eligibility == EligibilityStatus.INELIGIBLE) {
            gaps.add("Hard eligibility threshold flagged INELIGIBLE by rule engine; requires explicit justification before advancing.");
        } else if (eligibility == EligibilityStatus.REVIEW_REQUIRED) {
            gaps.add("Grading scale or academic history requires manual recruiter verification.");
        }
        if (!ctx.missingCompetencies().isEmpty()) {
            gaps.add("No explicit profile evidence found for requisition competencies: "
                    + String.join(", ", ctx.missingCompetencies()) + ".");
        }
        Integer minExp = ctx.job().getExperienceMin();
        if (minExp != null && ctx.totalExperienceYears() < minExp) {
            gaps.add(String.format(Locale.US,
                    "Experience duration (%.1f yrs) is below stated minimum of %d yrs.",
                    ctx.totalExperienceYears(), minExp));
        }
        if (ctx.application().getCoverLetter() == null || ctx.application().getCoverLetter().isBlank()) {
            gaps.add("Candidate omitted a role-specific cover letter summarizing motivation.");
        }
        return gaps.isEmpty()
                ? List.of("No critical technical or eligibility gaps detected in structured dossier.")
                : gaps;
    }

    private List<InterviewProbeQuestion> buildInterviewProbes(ToolGroundingContext ctx, EligibilityStatus eligibility) {
        List<InterviewProbeQuestion> probes = new ArrayList<>();

        if (!ctx.matchedCompetencies().isEmpty()) {
            String topSkill = ctx.matchedCompetencies().get(0);
            probes.add(new InterviewProbeQuestion(
                    "Technical Depth",
                    String.format("Walk through a production bottleneck or failure mode you resolved using %s, including how you verified correctness.", topSkill),
                    "Validates hands-on depth in a primary overlapping requisition skill."
            ));
        }

        if (!ctx.missingCompetencies().isEmpty()) {
            String gapSkill = ctx.missingCompetencies().get(0);
            probes.add(new InterviewProbeQuestion(
                    "Gap Probe",
                    String.format("This role requires familiarity with %s, which is not explicitly listed in your profile. How would you design an integration using it?", gapSkill),
                    "Tests transferability and readiness to ramp up on an unverified competency."
            ));
        } else {
            probes.add(new InterviewProbeQuestion(
                    "Architecture & Tradeoffs",
                    String.format("For %s (%s), how would you partition data and enforce strict tenant boundaries under peak load?",
                            ctx.job().getTitle(), ctx.job().getWorkplaceType()),
                    "Assesses systems engineering design judgment aligned to role scope."
            ));
        }

        if (eligibility == EligibilityStatus.REVIEW_REQUIRED) {
            probes.add(new InterviewProbeQuestion(
                    "Credential Calibration",
                    "Can you clarify the grading scale and key technical projects from your primary degree coursework?",
                    "Resolves REVIEW_REQUIRED flag raised by the deterministic screening engine."
            ));
        } else {
            probes.add(new InterviewProbeQuestion(
                    "Execution & Ownership",
                    "Describe a time an ambiguous requirement forced you to revise a live schema or API contract cleanly without breaking downstream consumers.",
                    "Probes engineering maturity and cross-functional communication."
            ));
        }

        return probes;
    }

    private String buildExecutiveSummary(
            ToolGroundingContext ctx,
            EligibilityStatus eligibility,
            int score,
            String recommendation
    ) {
        String name = ctx.application().getCandidate().getUser().getFullName();
        String role = ctx.job().getTitle();
        return String.format(Locale.US,
                "%s scored %d/100 for %s (%s eligibility, %.1f yrs verified experience, %d/%d target competencies matched). Advisory next stage: %s.",
                name,
                score,
                role,
                eligibility.name(),
                ctx.totalExperienceYears(),
                ctx.matchedCompetencies().size(),
                Math.max(ctx.targetCompetencies().size(), ctx.matchedCompetencies().size()),
                recommendation);
    }
}
