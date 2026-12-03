package com.hireflow.copilot;

import com.hireflow.common.response.ApiResponse;
import com.hireflow.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/recruiter/copilot")
@Tag(name = "Recruiter Copilot", description = "Agentic applicant triage workflows and structured requisition brief drafting")
@PreAuthorize("hasRole('RECRUITER')")
public class RecruiterCopilotController {

    private final CandidateTriageAgent triageAgent;
    private final RequisitionDraftService draftService;

    public RecruiterCopilotController(CandidateTriageAgent triageAgent, RequisitionDraftService draftService) {
        this.triageAgent = triageAgent;
        this.draftService = draftService;
    }

    @PostMapping("/applications/{applicationId}/evaluate")
    @Operation(summary = "Execute multi-step tool-augmented candidate fit evaluation and persist brief")
    public ResponseEntity<ApiResponse<EvaluationBriefDto>> evaluateApplication(@PathVariable UUID applicationId) {
        UUID recruiterUserId = SecurityUtils.getCurrentUserId();
        EvaluationBriefDto brief = triageAgent.evaluateApplication(applicationId, recruiterUserId);
        return ResponseEntity.ok(ApiResponse.success(brief, "Evaluation brief synthesized"));
    }

    @GetMapping("/applications/{applicationId}")
    @Operation(summary = "Retrieve latest persisted evaluation brief for a company application")
    public ResponseEntity<ApiResponse<EvaluationBriefDto>> getLatestBrief(@PathVariable UUID applicationId) {
        UUID recruiterUserId = SecurityUtils.getCurrentUserId();
        EvaluationBriefDto brief = triageAgent.getLatestBrief(applicationId, recruiterUserId).orElse(null);
        return ResponseEntity.ok(ApiResponse.success(brief));
    }

    @PostMapping("/jobs/draft")
    @Operation(summary = "Generate structured job requisition brief and screening baseline")
    public ResponseEntity<ApiResponse<DraftRequisitionResponse>> draftRequisition(
            @Valid @RequestBody DraftRequisitionRequest request
    ) {
        UUID recruiterUserId = SecurityUtils.getCurrentUserId();
        DraftRequisitionResponse draft = draftService.draftRequisition(recruiterUserId, request);
        return ResponseEntity.ok(ApiResponse.success(draft, "Requisition brief drafted"));
    }
}
