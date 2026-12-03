package com.hireflow.copilot;

import com.hireflow.audit.AuditService;
import com.hireflow.candidate.Skill;
import com.hireflow.candidate.SkillRepository;
import com.hireflow.company.Company;
import com.hireflow.company.CompanyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Generates structured job requisition descriptions, responsibilities, qualifications,
 * and baseline screening thresholds grounded in the organization's skills catalog.
 */
@Service
public class RequisitionDraftService {

    private static final String DRAFT_SYSTEM_PROMPT = """
            You are an enterprise technical recruiting architect.
            Given a role title, department, location, workplace mode, and optional focus keywords,
            return ONLY valid JSON with keys:
            {
              "description": string (concise 2-3 sentence role mission),
              "responsibilities": string (bullet lines separated by \\n),
              "requiredQualifications": string (bullet lines separated by \\n),
              "recommendedExperienceMin": integer (0-12),
              "recommendedMinCgpa": number (0.0-10.0),
              "suggestedSkills": array of 4-6 skill strings
            }
            """;

    private final CompanyService companyService;
    private final SkillRepository skillRepository;
    private final GenerativeReasoningClient reasoningClient;
    private final AuditService auditService;

    public RequisitionDraftService(
            CompanyService companyService,
            SkillRepository skillRepository,
            GenerativeReasoningClient reasoningClient,
            AuditService auditService
    ) {
        this.companyService = companyService;
        this.skillRepository = skillRepository;
        this.reasoningClient = reasoningClient;
        this.auditService = auditService;
    }

    @Transactional
    public DraftRequisitionResponse draftRequisition(UUID recruiterUserId, DraftRequisitionRequest req) {
        long start = System.currentTimeMillis();
        Company company = companyService.getCompanyForRecruiter(recruiterUserId);

        String seedContext = buildSeedContext(company.getName(), req);
        DraftRequisitionResponse response = reasoningClient.draftRequisition(DRAFT_SYSTEM_PROMPT, seedContext, start)
                .orElseGet(() -> buildDeterministicDraft(company.getName(), req, start));

        auditService.logEvent(
                recruiterUserId,
                company.getId(),
                "AI_REQUISITION_DRAFTED",
                "Job",
                null,
                String.format("Drafted requisition brief for '%s' via %s", req.title(), response.executionMode())
        );

        return response;
    }

    private String buildSeedContext(String companyName, DraftRequisitionRequest req) {
        List<String> catalog = skillRepository.findAll().stream().map(Skill::getName).toList();
        return String.format(
                "COMPANY: %s\nROLE_TITLE: %s\nDEPARTMENT: %s\nLOCATION: %s\nWORKPLACE: %s\nEMPLOYMENT: %s\nFOCUS_KEYWORDS: %s\nKNOWN_SKILLS_CATALOG: %s",
                companyName,
                req.title(),
                safe(req.department(), "Engineering"),
                safe(req.location(), "Hybrid"),
                safe(req.workplaceType(), "HYBRID"),
                safe(req.employmentType(), "FULL_TIME"),
                safe(req.focusKeywords(), "General core engineering practices"),
                catalog
        );
    }

    private DraftRequisitionResponse buildDeterministicDraft(String companyName, DraftRequisitionRequest req, long startMs) {
        String title = req.title().trim();
        String lowerTitle = title.toLowerCase(Locale.ROOT);
        String dept = safe(req.department(), "Engineering");
        String keywords = safe(req.focusKeywords(), "");
        int minExp = inferExperienceYears(lowerTitle);
        BigDecimal minCgpa = lowerTitle.contains("intern") || lowerTitle.contains("graduate")
                ? new BigDecimal("7.50")
                : new BigDecimal("7.00");

        List<String> suggestedSkills = resolveRelevantSkills(lowerTitle, keywords);
        String skillSummary = String.join(", ", suggestedSkills);

        String description = String.format(
                "%s is seeking a %s to join our %s organization (%s). In this role, you will architect, deliver, and operate production-grade software systems utilizing %s with high reliability and measurable engineering rigor.",
                companyName, title, dept, safe(req.workplaceType(), "HYBRID"), skillSummary
        );

        String responsibilities = String.join("\n",
                "• Design, implement, and maintain resilient services, APIs, and data workflows within " + dept + ".",
                "• Collaborate across product and engineering teams to translate ambiguous specifications into tested deliverables using " + skillSummary + ".",
                "• Enforce security invariants, observability telemetry, code review quality standards, and automated test coverage.",
                "• Diagnose production bottlenecks and optimize database queries, latency, and operational reliability."
        );

        String qualifications = String.join("\n",
                String.format("• %d+ years of relevant software engineering or systems development experience.", minExp),
                "• Strong practical command of " + skillSummary + " and relational data modeling.",
                "• Proven track record with automated testing (unit and integration), version control, and containerized deployments."
        );

        return new DraftRequisitionResponse(
                description,
                responsibilities,
                qualifications,
                minExp,
                minCgpa,
                suggestedSkills,
                ExecutionMode.DETERMINISTIC_AGENT,
                "hireflow-requisition-synthesizer-v1",
                Math.max(1L, System.currentTimeMillis() - startMs)
        );
    }

    private int inferExperienceYears(String lowerTitle) {
        if (lowerTitle.contains("principal") || lowerTitle.contains("staff") || lowerTitle.contains("architect")) {
            return 6;
        }
        if (lowerTitle.contains("senior") || lowerTitle.contains("lead") || lowerTitle.contains("sr.")) {
            return 4;
        }
        if (lowerTitle.contains("intern") || lowerTitle.contains("junior") || lowerTitle.contains("associate") || lowerTitle.contains("entry")) {
            return 0;
        }
        return 2;
    }

    private List<String> resolveRelevantSkills(String lowerTitle, String keywords) {
        LinkedHashSet<String> matched = new LinkedHashSet<>();
        String combined = (lowerTitle + " " + keywords).toLowerCase(Locale.ROOT);

        for (Skill skill : skillRepository.findAll()) {
            if (combined.contains(skill.getName().toLowerCase(Locale.ROOT))) {
                matched.add(skill.getName());
            }
        }

        if (!keywords.isBlank()) {
            Arrays.stream(keywords.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .forEach(matched::add);
        }

        if (matched.isEmpty()) {
            if (lowerTitle.contains("frontend") || lowerTitle.contains("react") || lowerTitle.contains("ui")) {
                matched.addAll(List.of("React", "TypeScript", "Tailwind CSS", "REST APIs", "Git"));
            } else if (lowerTitle.contains("data") || lowerTitle.contains("ai") || lowerTitle.contains("ml") || lowerTitle.contains("python")) {
                matched.addAll(List.of("Python", "PostgreSQL", "REST APIs", "Docker", "CI/CD"));
            } else {
                matched.addAll(List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Docker"));
            }
        }
        return matched.stream().limit(6).toList();
    }

    private String safe(String val, String fallback) {
        return val != null && !val.isBlank() ? val.trim() : fallback;
    }
}
