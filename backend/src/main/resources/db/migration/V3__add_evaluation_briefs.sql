-- HireFlow V3 Schema: Agentic Candidate Evaluation Briefs

CREATE TABLE IF NOT EXISTS candidate_evaluation_briefs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    requested_by UUID NOT NULL REFERENCES users(id),
    execution_mode VARCHAR(50) NOT NULL,
    model_identifier VARCHAR(120) NOT NULL,
    fit_score INT NOT NULL CHECK (fit_score BETWEEN 0 AND 100),
    confidence_score NUMERIC(4,2) NOT NULL,
    advisory_recommendation VARCHAR(50) NOT NULL,
    guardrail_applied BOOLEAN NOT NULL DEFAULT FALSE,
    guardrail_note TEXT,
    executive_summary TEXT NOT NULL,
    strengths_json TEXT NOT NULL,
    gaps_json TEXT NOT NULL,
    interview_questions_json TEXT NOT NULL,
    tool_trace_json TEXT NOT NULL,
    latency_ms BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_eval_briefs_app_created ON candidate_evaluation_briefs(application_id, created_at DESC);
CREATE INDEX idx_eval_briefs_company ON candidate_evaluation_briefs(company_id);
