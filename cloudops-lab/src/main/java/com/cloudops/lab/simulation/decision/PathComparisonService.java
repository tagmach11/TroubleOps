package com.cloudops.lab.simulation.decision;

import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.simulation.reasoning.ReasoningBlueprint;
import com.cloudops.lab.simulation.reasoning.ReasoningStep;
import com.cloudops.lab.simulation.reasoning.ScenarioReasoningLibrary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PathComparisonService {

    private final ScenarioReasoningLibrary reasoningLibrary;
    private final EvidenceLayerModel evidenceLayerModel;

    public PathComparisonService(ScenarioReasoningLibrary reasoningLibrary,
                                 EvidenceLayerModel evidenceLayerModel) {
        this.reasoningLibrary = reasoningLibrary;
        this.evidenceLayerModel = evidenceLayerModel;
    }

    public Map<String, Object> buildComparison(GameStateService.SessionState session) {
        Map<String, Object> out = new LinkedHashMap<>();
        ReasoningBlueprint blueprint = reasoningLibrary.forCatalogScenario(session.scenarioId).orElse(null);
        if (blueprint == null) {
            out.put("available", false);
            return out;
        }

        List<Map<String, Object>> idealSteps = new ArrayList<>();
        Set<String> collected = session.investigationTags != null
                ? session.investigationTags
                : Set.of();
        for (ReasoningStep step : blueprint.steps()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", step.id());
            row.put("label", step.label());
            row.put("satisfied", collected.containsAll(step.requiredEvidenceTags()));
            idealSteps.add(row);
        }

        List<String> playerInvestigations = new ArrayList<>();
        boolean earlyFix = false;
        Long firstFixMs = session.firstFixWallMs;
        Long firstInvestigationMs = session.firstInvestigationWallMs;
        if (session.decisionEvents != null) {
            for (DecisionEvent event : session.decisionEvents) {
                if (event.kind == DecisionEventKind.INVESTIGATE && event.command != null) {
                    playerInvestigations.add(event.command);
                }
                if (event.kind == DecisionEventKind.FIX && firstInvestigationMs != null
                        && event.wallMs < firstInvestigationMs + 5000) {
                    earlyFix = true;
                }
            }
        }

        List<String> skipped = new ArrayList<>();
        for (ReasoningStep step : blueprint.steps()) {
            if (!collected.containsAll(step.requiredEvidenceTags())) {
                skipped.add(step.label());
            }
        }

        EvidenceLayer recommended = evidenceLayerModel.recommendedFirstLayer(session.engineId);
        String firstLayer = session.firstLayerExamined;
        boolean wrongLayerFirst = evidenceLayerModel.startedAtWrongLayer(session);

        out.put("available", true);
        out.put("idealSteps", idealSteps);
        out.put("playerInvestigations", playerInvestigations);
        out.put("skippedSteps", skipped);
        out.put("earlyFixAttempt", earlyFix);
        out.put("recommendedFirstLayer", recommended.name());
        out.put("playerFirstLayer", firstLayer);
        out.put("wrongLayerFirst", wrongLayerFirst);
        out.put("layersExamined", session.layersExamined != null
                ? List.copyOf(session.layersExamined)
                : List.of());
        out.put("noiseRatio", evidenceLayerModel.noiseRatio(session));
        out.put("message", buildMessage(wrongLayerFirst, skipped, earlyFix, recommended.name(), firstLayer));
        return out;
    }

    private static String buildMessage(boolean wrongLayerFirst,
                                       List<String> skipped,
                                       boolean earlyFix,
                                       String recommended,
                                       String first) {
        StringBuilder sb = new StringBuilder();
        if (wrongLayerFirst) {
            sb.append("Started at ").append(first != null ? first : "?")
                    .append(" layer; recommended first: ").append(recommended).append(". ");
        }
        if (!skipped.isEmpty()) {
            sb.append("Missed inference steps: ").append(String.join(", ", skipped)).append(". ");
        }
        if (earlyFix) {
            sb.append("Fix attempted before sufficient investigation. ");
        }
        if (sb.isEmpty()) {
            return "Troubleshooting path aligns with recommended engineering approach.";
        }
        return sb.toString().strip();
    }
}
