package com.cloudops.lab.simulation.reasoning;

import java.util.Set;

/**
 * A competing root-cause hypothesis for an incident engine profile.
 */
public record CompetingHypothesis(
        String id,
        String label,
        Set<String> supportTags,
        Set<String> refuteTags,
        boolean rootCause
) {
}
