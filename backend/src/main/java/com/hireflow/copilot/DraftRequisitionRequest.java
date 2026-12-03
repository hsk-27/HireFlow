package com.hireflow.copilot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Input seed payload for drafting a structured job requisition brief and eligibility baseline.
 */
public record DraftRequisitionRequest(
        @NotBlank(message = "Role title is required to draft requisition")
        @Size(max = 255)
        String title,
        String department,
        String location,
        String workplaceType,
        String employmentType,
        String focusKeywords
) {}
