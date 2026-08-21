package com.cloudops.lab.simulation.reasoning;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ReasoningAssessmentService {

    private final ScenarioReasoningLibrary library;
    private final HypothesisWorkbenchService hypothesisWorkbench;

    public ReasoningAssessmentService(ScenarioReasoningLibrary library,
                                        HypothesisWorkbenchService hypothesisWorkbench) {
        this.library = library;
        this.hypothesisWorkbench = hypothesisWorkbench;
    }

    public Map<String, Object> buildSnapshot(GameStateService.SessionState session) {
        Map<String, Object> out = new LinkedHashMap<>();
        var blueprint = library.forCatalogScenario(session.scenarioId).orElse(null);
        if (blueprint == null) {
            out.put("available", false);
            return out;
        }
        Set<String> collected = session.investigationTags != null
                ? session.investigationTags
                : Set.of();
        List<Map<String, Object>> steps = new ArrayList<>();
        int satisfied = 0;
        for (ReasoningStep rs : blueprint.steps()) {
            boolean ok = collected.containsAll(rs.requiredEvidenceTags());
            if (ok) {
                satisfied++;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.id());
            row.put("label", rs.label());
            row.put("rationale", rs.rationale());
            row.put("satisfied", ok);
            row.put("requiredTags", rs.requiredEvidenceTags());
            steps.add(row);
        }
        int total = blueprint.steps().size();
        int stepPct = total == 0 ? 100 : (satisfied * 100 / total);
        int bonus = hypothesisWorkbench.hypothesisBonus(session);
        int percent = Math.min(100, stepPct + bonus);
        boolean patternRevealed = session.hintsUsed >= 2
                || (session.serverState != null && session.serverState.isResolved());
        out.put("available", true);
        if (patternRevealed) {
            out.put("realWorldPattern", blueprint.realWorldPattern());
        }
        out.put("realWorldPatternRevealed", patternRevealed);
        out.put("steps", steps);
        out.put("stepCompletenessPercent", stepPct);
        out.put("hypothesisDisciplineBonus", bonus);
        out.put("completenessPercent", percent);
        out.put("grade", grade(percent));
        out.put("antiPatterns", blueprint.commonAntiPatterns());
        out.put("hypothesisWorkbench", hypothesisWorkbench.buildSnapshot(session));
        return out;
    }

    public String formatTerminalReport(GameStateService.SessionState session) {
        var blueprint = library.forCatalogScenario(session.scenarioId).orElse(null);
        if (blueprint == null) {
            return "No reasoning blueprint for this mission.";
        }
        Map<String, Object> snap = buildSnapshot(session);
        StringBuilder sb = new StringBuilder();
        sb.append("TroubleOps — Inference checklist (real-world: ")
                .append(blueprint.realWorldPattern())
                .append(")\n");
        sb.append("Completeness: ").append(snap.get("completenessPercent")).append("% · Grade ")
                .append(snap.get("grade")).append("\n\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) snap.get("steps");
        for (Map<String, Object> row : steps) {
            String mark = Boolean.TRUE.equals(row.get("satisfied")) ? "[x]" : "[ ]";
            sb.append(mark).append(' ').append(row.get("label")).append('\n');
            sb.append("    Why: ").append(row.get("rationale")).append('\n');
        }
        if (!blueprint.commonAntiPatterns().isEmpty()) {
            sb.append("\nAvoid in production:\n");
            for (String anti : blueprint.commonAntiPatterns()) {
                sb.append("  - ").append(anti).append('\n');
            }
        }
        if (session.playerHypotheses != null && !session.playerHypotheses.isEmpty()) {
            sb.append("\nYour hypotheses:\n");
            for (String h : session.playerHypotheses) {
                sb.append("  • ").append(h).append('\n');
            }
        }
        return sb.toString();
    }

    public String debriefOnResolve(GameStateService.SessionState session) {
        Map<String, Object> snap = buildSnapshot(session);
        if (!Boolean.TRUE.equals(snap.get("available"))) {
            return "";
        }
        int pct = (Integer) snap.get("completenessPercent");
        StringBuilder sb = new StringBuilder();
        if (pct >= 100) {
            sb.append("\n\n[Inference] Full diagnostic chain documented before fix — production-grade response.");
        } else if (pct >= 75) {
            sb.append("\n\n[Inference] Resolved with ").append(pct)
                    .append("% diagnostic chain — acceptable RCA for debrief.");
        } else {
            sb.append("\n\n[Inference] Resolved with ").append(pct)
                    .append("% diagnostic chain. RCA incomplete — review `reasoning` and missed steps.");
        }
        if (session.fixStepsApplied > 0 && session.verificationsPerformed < session.fixStepsApplied) {
            sb.append("\n[Verify] Some fix steps were not verified with curl/health between changes.");
        }
        int bonus = hypothesisWorkbench.hypothesisBonus(session);
        if (bonus >= 10) {
            sb.append("\n[Hypothesis] Ruled out alternative causes (+").append(bonus).append("% discipline bonus).");
        } else {
            sb.append("\n[Hypothesis] Consider ruling out wrong causes with `hypothesis list` / evidence.");
        }
        return sb.toString();
    }

    private static String grade(int percent) {
        if (percent >= 100) {
            return "A";
        }
        if (percent >= 75) {
            return "B";
        }
        if (percent >= 50) {
            return "C";
        }
        if (percent >= 25) {
            return "D";
        }
        return "F";
    }
}
