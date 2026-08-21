package com.cloudops.lab.simulation.reasoning;

import java.util.List;

public record ReasoningBlueprint(
        int engineId,
        String realWorldPattern,
        List<ReasoningStep> steps,
        List<String> commonAntiPatterns,
        List<CompetingHypothesis> competingHypotheses
) {
    public ReasoningBlueprint(int engineId, String realWorldPattern,
                              List<ReasoningStep> steps, List<String> commonAntiPatterns) {
        this(engineId, realWorldPattern, steps, commonAntiPatterns, List.of());
    }
}
