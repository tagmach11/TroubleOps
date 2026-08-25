package com.cloudops.lab.simulation.decision;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One append-only entry in the session decision log.
 */
public class DecisionEvent {

    public int atSimMinute;
    public long wallMs;
    public long deltaMsSincePrevious;
    public DecisionEventKind kind;
    public String label;
    public String command;
    public List<String> tagsAdded = new ArrayList<>();
    public int scoreDelta;
    public boolean unnecessary;
    public boolean misleading;
    public String evidenceQuality;

    public Map<String, Object> toMap() {
        return toMap(false);
    }

    public Map<String, Object> toMap(boolean revealEvidenceQuality) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("atSimMinute", atSimMinute);
        m.put("wallMs", wallMs);
        m.put("deltaMs", deltaMsSincePrevious);
        m.put("kind", kind.name());
        m.put("label", label);
        if (command != null && !command.isBlank()) {
            m.put("command", command);
        }
        if (!tagsAdded.isEmpty()) {
            m.put("tagsAdded", List.copyOf(tagsAdded));
        }
        if (scoreDelta != 0) {
            m.put("scoreDelta", scoreDelta);
        }
        if (unnecessary) {
            m.put("unnecessary", true);
        }
        if (misleading) {
            m.put("misleading", true);
        }
        if (revealEvidenceQuality && evidenceQuality != null) {
            m.put("evidenceQuality", evidenceQuality);
        }
        return m;
    }
}
