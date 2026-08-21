package com.cloudops.lab.simulation.decision;

/**
 * Phase 9 — kinds of player decisions recorded in the incident decision log.
 */
public enum DecisionEventKind {
    INVESTIGATE,
    FIX,
    VERIFY,
    HINT,
    HYPOTHESIS,
    DANGEROUS,
    BLOCKED,
    META
}
