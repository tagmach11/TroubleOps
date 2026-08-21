package com.cloudops.lab.simulation.reasoning;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class HypothesisWorkbenchService {

    private final ScenarioReasoningLibrary reasoningLibrary;

    public HypothesisWorkbenchService(ScenarioReasoningLibrary reasoningLibrary) {
        this.reasoningLibrary = reasoningLibrary;
    }

    public void ensureInitialized(GameStateService.SessionState session) {
        if (session.hypothesisStates == null) {
            session.hypothesisStates = new LinkedHashMap<>();
        }
        if (session.hypothesisRuleOutReasons == null) {
            session.hypothesisRuleOutReasons = new LinkedHashMap<>();
        }
        if (session.customHypothesisLabels == null) {
            session.customHypothesisLabels = new LinkedHashMap<>();
        }
        forCatalog(session).forEach(h -> session.hypothesisStates.putIfAbsent(h.id(), HypothesisState.OPEN));
    }

    public void refreshFromTags(GameStateService.SessionState session) {
        ensureInitialized(session);
        Set<String> tags = session.investigationTags != null ? session.investigationTags : Set.of();
        boolean resolved = session.serverState != null && session.serverState.isResolved();

        for (CompetingHypothesis h : forCatalog(session)) {
            HypothesisState current = session.hypothesisStates.getOrDefault(h.id(), HypothesisState.OPEN);
            if (current == HypothesisState.RULED_OUT) {
                continue;
            }
            if (hasAnyTag(tags, h.refuteTags())) {
                session.hypothesisStates.put(h.id(), HypothesisState.RULED_OUT);
                session.hypothesisRuleOutReasons.putIfAbsent(h.id(), "Evidence refutes this hypothesis");
                continue;
            }
            if (hasAllTags(tags, h.supportTags())) {
                if (h.rootCause() && resolved) {
                    session.hypothesisStates.put(h.id(), HypothesisState.CONFIRMED);
                } else if (!h.supportTags().isEmpty()) {
                    session.hypothesisStates.put(h.id(), HypothesisState.SUPPORTED);
                }
            } else if (hasAnyTag(tags, h.supportTags())
                    && current == HypothesisState.OPEN) {
                session.hypothesisStates.put(h.id(), HypothesisState.SUPPORTED);
            }
        }

        if (resolved) {
            for (CompetingHypothesis h : forCatalog(session)) {
                if (h.rootCause()
                        && session.hypothesisStates.getOrDefault(h.id(), HypothesisState.OPEN)
                        == HypothesisState.SUPPORTED) {
                    session.hypothesisStates.put(h.id(), HypothesisState.CONFIRMED);
                }
            }
        }
    }

    public String formatList(GameStateService.SessionState session) {
        ensureInitialized(session);
        refreshFromTags(session);
        StringBuilder sb = new StringBuilder("Hypothesis workbench — ");
        sb.append(session.scenarioId).append(" (engine ").append(session.engineId).append(")\n");
        sb.append(String.format(Locale.ROOT, "%-14s %-10s %s%n", "ID", "STATE", "LABEL"));
        for (CompetingHypothesis h : forCatalog(session)) {
            appendRow(sb, h.id(), stateOf(session, h.id()).name(), h.label(), h.id().equals(session.focusedHypothesisId));
        }
        for (Map.Entry<String, String> custom : session.customHypothesisLabels.entrySet()) {
            appendRow(sb, custom.getKey(),
                    stateOf(session, custom.getKey()).name(),
                    custom.getValue(),
                    custom.getKey().equals(session.focusedHypothesisId));
        }
        sb.append("\nCommands: hypothesis focus <id> | hypothesis rule-out <id> [--reason …] | hypothesis add …");
        return sb.toString();
    }

    public String focus(GameStateService.SessionState session, String id) {
        ensureInitialized(session);
        if (!isKnownId(session, id)) {
            return "Unknown hypothesis id: " + id + ". Run hypothesis list.";
        }
        session.focusedHypothesisId = id;
        return "Focused hypothesis: " + id + " — " + labelFor(session, id);
    }

    public String ruleOut(GameStateService.SessionState session, String id, String reason) {
        ensureInitialized(session);
        if (!isKnownId(session, id)) {
            return "Unknown hypothesis id: " + id + ". Run hypothesis list.";
        }
        CompetingHypothesis template = findTemplate(session, id);
        if (template != null && template.rootCause()) {
            return "Cannot rule out root-cause hypothesis `" + id + "` before resolving — gather evidence instead.";
        }
        session.hypothesisStates.put(id, HypothesisState.RULED_OUT);
        session.hypothesisRuleOutReasons.put(id, reason != null && !reason.isBlank()
                ? reason
                : "Manually ruled out by operator");
        return "Ruled out: " + id + " — " + labelFor(session, id);
    }

    public String addCustom(GameStateService.SessionState session, String text) {
        ensureInitialized(session);
        session.customHypothesisCounter++;
        String id = "custom-" + session.customHypothesisCounter;
        session.customHypothesisLabels.put(id, text);
        session.hypothesisStates.put(id, HypothesisState.OPEN);
        session.playerHypotheses.add(text);
        return "Custom hypothesis recorded: [" + id + "] " + text;
    }

    public int hypothesisBonus(GameStateService.SessionState session) {
        ensureInitialized(session);
        refreshFromTags(session);
        int wrongTotal = 0;
        int wrongRuledOut = 0;
        for (CompetingHypothesis h : forCatalog(session)) {
            if (h.rootCause()) {
                continue;
            }
            wrongTotal++;
            if (session.hypothesisStates.getOrDefault(h.id(), HypothesisState.OPEN)
                    == HypothesisState.RULED_OUT) {
                wrongRuledOut++;
            }
        }
        if (wrongTotal == 0) {
            return 0;
        }
        if (wrongRuledOut >= wrongTotal) {
            return 15;
        }
        if (wrongRuledOut >= 1) {
            return 10;
        }
        return 0;
    }

    public Map<String, Object> buildSnapshot(GameStateService.SessionState session) {
        ensureInitialized(session);
        refreshFromTags(session);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("available", !forCatalog(session).isEmpty());
        out.put("focusedId", session.focusedHypothesisId);
        out.put("disciplineBonus", hypothesisBonus(session));
        List<Map<String, Object>> items = new ArrayList<>();
        for (CompetingHypothesis h : forCatalog(session)) {
            items.add(hypothesisRow(session, h.id(), h.label(), h.rootCause()));
        }
        for (Map.Entry<String, String> custom : session.customHypothesisLabels.entrySet()) {
            items.add(hypothesisRow(session, custom.getKey(), custom.getValue(), false));
        }
        out.put("items", items);
        out.put("ruledOutCount", countState(session, HypothesisState.RULED_OUT));
        out.put("supportedCount", countState(session, HypothesisState.SUPPORTED));
        out.put("confirmedCount", countState(session, HypothesisState.CONFIRMED));
        return out;
    }

    public Map<String, Object> buildDebriefSummary(GameStateService.SessionState session) {
        ensureInitialized(session);
        refreshFromTags(session);
        Map<String, Object> summary = new LinkedHashMap<>();
        List<String> ruledOutCorrectly = new ArrayList<>();
        List<String> missedToRuleOut = new ArrayList<>();
        String confirmedRoot = null;

        for (CompetingHypothesis h : forCatalog(session)) {
            HypothesisState st = session.hypothesisStates.getOrDefault(h.id(), HypothesisState.OPEN);
            if (h.rootCause()) {
                if (st == HypothesisState.CONFIRMED || st == HypothesisState.SUPPORTED) {
                    confirmedRoot = h.label();
                }
            } else if (st == HypothesisState.RULED_OUT) {
                ruledOutCorrectly.add(h.label());
            } else if (st == HypothesisState.OPEN || st == HypothesisState.SUPPORTED) {
                missedToRuleOut.add(h.label());
            }
        }

        summary.put("ruledOutCorrectly", ruledOutCorrectly);
        summary.put("missedToRuleOut", missedToRuleOut);
        summary.put("confirmedRoot", confirmedRoot);
        summary.put("disciplineBonus", hypothesisBonus(session));
        if (session.focusedHypothesisId != null) {
            summary.put("focusedHypothesis", labelFor(session, session.focusedHypothesisId));
        }
        int wrong = missedToRuleOut.size() + ruledOutCorrectly.size();
        if (ruledOutCorrectly.isEmpty() && wrong > 0) {
            summary.put("message", "No wrong hypotheses ruled out — narrow causes with evidence before fixing.");
        } else if (!ruledOutCorrectly.isEmpty() && missedToRuleOut.isEmpty()) {
            summary.put("message", "Strong hypothesis discipline — eliminated alternatives systematically.");
        } else {
            summary.put("message", "Partial hypothesis narrowing — review missed alternatives in debrief.");
        }
        return summary;
    }

    private Map<String, Object> hypothesisRow(GameStateService.SessionState session,
                                              String id, String label, boolean rootCause) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("label", label);
        row.put("rootCause", rootCause);
        row.put("state", session.hypothesisStates.getOrDefault(id, HypothesisState.OPEN).name());
        row.put("focused", id.equals(session.focusedHypothesisId));
        String reason = session.hypothesisRuleOutReasons.get(id);
        if (reason != null) {
            row.put("ruleOutReason", reason);
        }
        return row;
    }

    private List<CompetingHypothesis> forCatalog(GameStateService.SessionState session) {
        return reasoningLibrary.forCatalogScenario(session.scenarioId)
                .map(ReasoningBlueprint::competingHypotheses)
                .orElse(List.of());
    }

    private CompetingHypothesis findTemplate(GameStateService.SessionState session, String id) {
        return forCatalog(session).stream().filter(h -> h.id().equals(id)).findFirst().orElse(null);
    }

    private boolean isKnownId(GameStateService.SessionState session, String id) {
        if (session.customHypothesisLabels.containsKey(id)) {
            return true;
        }
        return findTemplate(session, id) != null;
    }

    private String labelFor(GameStateService.SessionState session, String id) {
        CompetingHypothesis t = findTemplate(session, id);
        if (t != null) {
            return t.label();
        }
        return session.customHypothesisLabels.getOrDefault(id, id);
    }

    private HypothesisState stateOf(GameStateService.SessionState session, String id) {
        return session.hypothesisStates.getOrDefault(id, HypothesisState.OPEN);
    }

    private static void appendRow(StringBuilder sb, String id, String state, String label, boolean focused) {
        String mark = focused ? " ◀ focus" : "";
        sb.append(String.format(Locale.ROOT, "%-14s %-10s %s%s%n", id, state, label, mark));
    }

    private static int countState(GameStateService.SessionState session, HypothesisState target) {
        int n = 0;
        for (HypothesisState st : session.hypothesisStates.values()) {
            if (st == target) {
                n++;
            }
        }
        return n;
    }

    private static boolean hasAnyTag(Set<String> collected, Set<String> required) {
        if (required == null || required.isEmpty()) {
            return false;
        }
        for (String t : required) {
            if (collected.contains(t)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAllTags(Set<String> collected, Set<String> required) {
        if (required == null || required.isEmpty()) {
            return false;
        }
        return collected.containsAll(required);
    }
}
