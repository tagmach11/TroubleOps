package com.cloudops.lab.simulation.reasoning;

import java.util.Set;

/**
 * One legitimate diagnostic step in a real incident — not a fix command.
 */
public record ReasoningStep(
        String id,
        String label,
        String rationale,
        Set<String> requiredEvidenceTags
) {
}
