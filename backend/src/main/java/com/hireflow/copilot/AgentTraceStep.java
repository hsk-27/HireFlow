package com.hireflow.copilot;

/**
 * Immutable telemetry entry capturing a single bounded tool invocation inside an agent run.
 */
public record AgentTraceStep(
        int stepIndex,
        String toolName,
        String status,
        long latencyMs,
        String inputSummary,
        String outputSummary
) {}
