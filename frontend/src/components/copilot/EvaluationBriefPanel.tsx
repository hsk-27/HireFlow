import React, { useState } from 'react';
import { ApplicationStatus, EvaluationBrief } from '../../types';
import Button from '../common/Button';
import StatusBadge from '../common/StatusBadge';
import {
  Cpu,
  CheckCircle2,
  AlertTriangle,
  HelpCircle,
  ChevronDown,
  ChevronRight,
  ShieldAlert,
  RefreshCw,
  ArrowRight,
  Clock,
} from 'lucide-react';

interface EvaluationBriefPanelProps {
  currentStatus: ApplicationStatus;
  brief: EvaluationBrief | null | undefined;
  isLoading: boolean;
  isEvaluating: boolean;
  error?: string | null;
  onRunEvaluation: () => void;
  onApplyRecommendation?: (status: ApplicationStatus, notes: string) => void;
}

const TERMINAL_STATUSES: ApplicationStatus[] = ['HIRED', 'REJECTED', 'WITHDRAWN', 'OFFER_DECLINED'];

export const EvaluationBriefPanel: React.FC<EvaluationBriefPanelProps> = ({
  currentStatus,
  brief,
  isLoading,
  isEvaluating,
  error,
  onRunEvaluation,
  onApplyRecommendation,
}) => {
  const [traceExpanded, setTraceExpanded] = useState(false);

  const getScoreTone = (score: number) => {
    if (score >= 78) return 'bg-emerald-50 text-emerald-800 border-emerald-200';
    if (score >= 55) return 'bg-primary-50 text-primary-800 border-primary-200';
    return 'bg-amber-50 text-amber-800 border-amber-200';
  };

  const getModeLabel = (mode: EvaluationBrief['executionMode']) => {
    switch (mode) {
      case 'GEMINI_REST':
        return 'Gemini API';
      case 'OPENAI_COMPATIBLE':
        return 'LLM Gateway';
      default:
        return 'Deterministic Agent';
    }
  };

  const canApplyRecommendation =
    Boolean(brief) &&
    Boolean(onApplyRecommendation) &&
    brief!.advisoryRecommendation !== currentStatus &&
    !TERMINAL_STATUSES.includes(currentStatus);

  return (
    <div className="rounded-xl border border-slate-200 bg-white shadow-xs overflow-hidden">
      {/* Header Bar */}
      <div className="bg-obsidian-900 px-4 py-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <div className="w-7 h-7 rounded-md bg-primary-600/20 border border-primary-500/40 flex items-center justify-center text-primary-300">
            <Cpu className="w-4 h-4" />
          </div>
          <div>
            <h4 className="text-xs font-bold uppercase tracking-wider text-white">
              Agentic Triage & Fit Brief
            </h4>
            <p className="text-[11px] text-slate-400">
              Multi-step tool evaluation across requisition specs, dossier, and scorecards
            </p>
          </div>
        </div>

        <Button
          size="sm"
          variant={brief ? 'outline' : 'primary'}
          loading={isEvaluating}
          onClick={onRunEvaluation}
          className={brief ? 'bg-obsidian-800 border-obsidian-700 text-slate-200 hover:bg-obsidian-750 text-xs' : 'text-xs'}
        >
          <RefreshCw className={`w-3.5 h-3.5 mr-1.5 ${isEvaluating ? 'animate-spin' : ''}`} />
          {brief ? 'Re-run Analysis' : 'Run Agentic Evaluation'}
        </Button>
      </div>

      {/* Body */}
      <div className="p-4 space-y-4">
        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-700">
            {error}
          </div>
        )}

        {isLoading ? (
          <div className="py-6 text-center text-xs text-slate-500">
            Checking persisted evaluation briefs...
          </div>
        ) : !brief ? (
          <div className="rounded-lg border border-dashed border-slate-200 bg-slate-50/70 p-4 text-center space-y-2">
            <p className="text-xs font-semibold text-slate-700">
              No evaluation brief synthesized for this application yet.
            </p>
            <p className="text-[11px] text-slate-500 max-w-md mx-auto leading-relaxed">
              Executing the agent runs tenant-scoped dossier tools, maps competency overlap, inspects interview scorecards, and validates recommendations against ATS workflow guardrails.
            </p>
          </div>
        ) : (
          <div className="space-y-4">
            {/* Score & Telemetry Row */}
            <div className="flex flex-wrap items-center justify-between gap-3 pb-3 border-b border-slate-100">
              <div className="flex flex-wrap items-center gap-2.5">
                <div className={`px-3 py-1.5 rounded-lg border text-xs font-extrabold font-mono ${getScoreTone(brief.fitScore)}`}>
                  FIT SCORE: {brief.fitScore}/100
                </div>
                <div className="px-2.5 py-1 rounded-md bg-slate-100 text-slate-700 text-[11px] font-mono font-semibold">
                  Conf: {Number(brief.confidenceScore).toFixed(2)}
                </div>
                <div className="flex items-center gap-1.5 text-xs">
                  <span className="text-[11px] font-semibold text-slate-500">Advisory:</span>
                  <StatusBadge status={brief.advisoryRecommendation} />
                </div>
              </div>

              <div className="flex items-center gap-2 text-[11px] text-slate-500 font-mono">
                <span className="px-2 py-0.5 rounded bg-slate-100 border border-slate-200 text-slate-700 font-semibold">
                  {getModeLabel(brief.executionMode)}
                </span>
                <span className="flex items-center gap-1">
                  <Clock className="w-3 h-3" /> {brief.latencyMs}ms
                </span>
              </div>
            </div>

            {/* Guardrail Notification if Triggered */}
            {brief.guardrailApplied && brief.guardrailNote && (
              <div className="rounded-lg border border-amber-200 bg-amber-50/80 px-3 py-2.5 flex items-start gap-2 text-xs text-amber-900">
                <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                <div>
                  <span className="font-bold block">Governance Guardrail Adjusted Output</span>
                  <span className="text-[11px]">{brief.guardrailNote}</span>
                </div>
              </div>
            )}

            {/* Executive Summary */}
            <div className="rounded-lg bg-slate-50 border border-slate-200/70 p-3 text-xs text-slate-800 leading-relaxed">
              {brief.executiveSummary}
            </div>

            {/* Strengths & Gaps */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              <div className="rounded-lg border border-emerald-200/70 bg-emerald-50/30 p-3 space-y-2">
                <h5 className="text-[11px] font-bold uppercase tracking-wider text-emerald-800 flex items-center gap-1.5">
                  <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" /> Matched Strengths
                </h5>
                <ul className="space-y-1.5">
                  {brief.matchedStrengths.map((s, idx) => (
                    <li key={idx} className="text-[11px] text-slate-700 leading-snug flex items-start gap-1.5">
                      <span className="text-emerald-600 font-bold mt-0.5">•</span>
                      <span>{s}</span>
                    </li>
                  ))}
                </ul>
              </div>

              <div className="rounded-lg border border-amber-200/70 bg-amber-50/30 p-3 space-y-2">
                <h5 className="text-[11px] font-bold uppercase tracking-wider text-amber-800 flex items-center gap-1.5">
                  <AlertTriangle className="w-3.5 h-3.5 text-amber-600" /> Gaps & Verification Notes
                </h5>
                <ul className="space-y-1.5">
                  {brief.identifiedGaps.map((g, idx) => (
                    <li key={idx} className="text-[11px] text-slate-700 leading-snug flex items-start gap-1.5">
                      <span className="text-amber-600 font-bold mt-0.5">•</span>
                      <span>{g}</span>
                    </li>
                  ))}
                </ul>
              </div>
            </div>

            {/* Calibrated Interview Probes */}
            {brief.interviewQuestions.length > 0 && (
              <div className="space-y-2">
                <h5 className="text-[11px] font-bold uppercase tracking-wider text-slate-500 flex items-center gap-1.5">
                  <HelpCircle className="w-3.5 h-3.5 text-primary-600" /> Tailored Interview Probes
                </h5>
                <div className="space-y-2">
                  {brief.interviewQuestions.map((q, idx) => (
                    <div key={idx} className="rounded-lg border border-slate-200 bg-white p-2.5 text-xs space-y-1">
                      <div className="flex items-center justify-between gap-2">
                        <span className="px-2 py-0.5 rounded bg-primary-50 text-primary-700 border border-primary-200/70 text-[10px] font-bold uppercase">
                          {q.category}
                        </span>
                      </div>
                      <p className="font-semibold text-slate-900 leading-snug">{q.question}</p>
                      <p className="text-[11px] text-slate-500 italic">Rationale: {q.rationale}</p>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* Human-in-the-Loop Action Bar & Tool Trace Toggle */}
            <div className="pt-2 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => setTraceExpanded(!traceExpanded)}
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-slate-600 hover:text-slate-900 transition"
              >
                {traceExpanded ? <ChevronDown className="w-3.5 h-3.5" /> : <ChevronRight className="w-3.5 h-3.5" />}
                {traceExpanded ? 'Hide' : 'Inspect'} Agent Tool Trace ({brief.toolTrace.length} steps)
              </button>

              {canApplyRecommendation && (
                <button
                  type="button"
                  onClick={() =>
                    onApplyRecommendation!(
                      brief.advisoryRecommendation,
                      `Human confirmation of advisory brief (Fit Score: ${brief.fitScore}/100, Mode: ${getModeLabel(brief.executionMode)}). ${brief.executiveSummary}`
                    )
                  }
                  className="inline-flex items-center gap-1.5 rounded-md bg-primary-700 hover:bg-primary-800 px-3 py-1.5 text-xs font-bold text-white shadow-xs transition"
                >
                  Apply Advisory Stage ({brief.advisoryRecommendation}) <ArrowRight className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {/* Collapsible Tool Execution Trace */}
            {traceExpanded && (
              <div className="rounded-lg border border-slate-200 bg-slate-950 text-slate-200 p-3 space-y-2 text-[11px] font-mono">
                {brief.toolTrace.map((step) => (
                  <div key={step.stepIndex} className="border-b border-slate-800 last:border-b-0 pb-2 last:pb-0 space-y-0.5">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-bold text-primary-300">
                        [{step.stepIndex}] {step.toolName}
                      </span>
                      <div className="flex items-center gap-2">
                        <span
                          className={`px-1.5 py-0.5 rounded text-[10px] font-bold ${
                            step.status === 'ADJUSTED'
                              ? 'bg-amber-900/60 text-amber-300'
                              : 'bg-emerald-900/60 text-emerald-300'
                          }`}
                        >
                          {step.status}
                        </span>
                        <span className="text-slate-400">{step.latencyMs}ms</span>
                      </div>
                    </div>
                    <div className="text-slate-400 truncate">in: {step.inputSummary}</div>
                    <div className="text-slate-200">out: {step.outputSummary}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};

export default EvaluationBriefPanel;
