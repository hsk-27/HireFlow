package com.hireflow.copilot;

/**
 * Execution backend used to synthesize an evaluation or requisition brief.
 */
public enum ExecutionMode {
    DETERMINISTIC_AGENT,
    GEMINI_REST,
    OPENAI_COMPATIBLE
}
