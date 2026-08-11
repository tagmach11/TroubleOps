package com.cloudops.lab.scenario;

/**
 * In-game hint: recommended action plus why it matters in real troubleshooting.
 */
public final class ScenarioHint {

    private final String action;
    private final String rationale;

    public ScenarioHint(String action, String rationale) {
        this.action = action;
        this.rationale = rationale;
    }

    public String getAction() {
        return action;
    }

    public String getRationale() {
        return rationale;
    }
}
