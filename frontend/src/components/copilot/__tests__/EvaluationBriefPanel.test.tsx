import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { EvaluationBriefPanel } from '../EvaluationBriefPanel';
import { EvaluationBrief } from '../../../types';

const mockBrief: EvaluationBrief = {
  id: 'eval-1',
  applicationId: 'app-1',
  jobId: 'job-1',
  jobTitle: 'Senior Backend Engineer',
  candidateName: 'Jane Candidate',
  executionMode: 'DETERMINISTIC_AGENT',
  modelIdentifier: 'hireflow-rubric-agent-v1',
  fitScore: 86,
  confidenceScore: 0.91,
  advisoryRecommendation: 'SHORTLISTED',
  guardrailApplied: true,
  guardrailNote: 'Verified compliance with ATS progression rules.',
  executiveSummary: 'Jane scored 86/100 matching Java, Spring Boot, and PostgreSQL requirements.',
  matchedStrengths: ['Verified alignment across Java and Spring Boot.'],
  identifiedGaps: ['No explicit Docker listing in profile.'],
  interviewQuestions: [
    {
      category: 'Technical Depth',
      question: 'Describe how you resolved a PostgreSQL lock contention bottleneck.',
      rationale: 'Validates backend database scalability proficiency.',
    },
  ],
  toolTrace: [
    {
      stepIndex: 1,
      toolName: 'load_job_specification',
      status: 'SUCCESS',
      latencyMs: 3,
      inputSummary: 'jobId=job-1',
      outputSummary: 'Loaded role requirements',
    },
    {
      stepIndex: 2,
      toolName: 'validate_governance_guardrails',
      status: 'ADJUSTED',
      latencyMs: 2,
      inputSummary: 'stage=UNDER_REVIEW',
      outputSummary: 'Applied policy verification',
    },
  ],
  latencyMs: 14,
  createdAt: new Date().toISOString(),
};

describe('EvaluationBriefPanel Component', () => {
  it('renders empty state and triggers evaluation on click', () => {
    const onRun = vi.fn();
    render(
      <EvaluationBriefPanel
        currentStatus="SUBMITTED"
        brief={null}
        isLoading={false}
        isEvaluating={false}
        onRunEvaluation={onRun}
      />
    );

    expect(screen.getByText(/No evaluation brief synthesized/i)).toBeInTheDocument();
    const button = screen.getByRole('button', { name: /Run Agentic Evaluation/i });
    fireEvent.click(button);
    expect(onRun).toHaveBeenCalledTimes(1);
  });

  it('displays fit score, guardrail note, interview probes, and expands tool trace', () => {
    render(
      <EvaluationBriefPanel
        currentStatus="UNDER_REVIEW"
        brief={mockBrief}
        isLoading={false}
        isEvaluating={false}
        onRunEvaluation={() => {}}
      />
    );

    expect(screen.getByText('FIT SCORE: 86/100')).toBeInTheDocument();
    expect(screen.getByText('Governance Guardrail Adjusted Output')).toBeInTheDocument();
    expect(screen.getByText(/PostgreSQL lock contention/i)).toBeInTheDocument();

    const traceBtn = screen.getByRole('button', { name: /Inspect Agent Tool Trace \(2 steps\)/i });
    fireEvent.click(traceBtn);

    expect(screen.getByText('[1] load_job_specification')).toBeInTheDocument();
    expect(screen.getByText('[2] validate_governance_guardrails')).toBeInTheDocument();
  });

  it('invokes human-in-the-loop transition callback when advisory recommendation differs from current stage', () => {
    const onApply = vi.fn();
    render(
      <EvaluationBriefPanel
        currentStatus="UNDER_REVIEW"
        brief={mockBrief}
        isLoading={false}
        isEvaluating={false}
        onRunEvaluation={() => {}}
        onApplyRecommendation={onApply}
      />
    );

    const applyBtn = screen.getByRole('button', { name: /Apply Advisory Stage \(SHORTLISTED\)/i });
    fireEvent.click(applyBtn);
    expect(onApply).toHaveBeenCalledTimes(1);
    expect(onApply.mock.calls[0][0]).toBe('SHORTLISTED');
  });
});
