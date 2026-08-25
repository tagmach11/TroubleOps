package com.cloudops.lab.simulation.decision;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.simulation.reasoning.ReasoningBlueprint;
import com.cloudops.lab.simulation.reasoning.ReasoningStep;
import com.cloudops.lab.simulation.reasoning.ScenarioReasoningLibrary;
import com.cloudops.lab.training.VerificationGateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DecisionLogService {

    private static final int LIVE_TAIL = 40;

    private final VerificationGateService verificationGateService;
    private final ScenarioReasoningLibrary reasoningLibrary;

    public DecisionLogService(VerificationGateService verificationGateService,
                              ScenarioReasoningLibrary reasoningLibrary) {
        this.verificationGateService = verificationGateService;
        this.reasoningLibrary = reasoningLibrary;
    }

    public void recordAfterCommand(GameStateService.SessionState session,
                                   String rawCommand,
                                   ParsedCommand parsed,
                                   CommandResult result,
                                   int scoreDelta,
                                   Set<String> tagsBefore) {
        if (session.decisionEvents == null) {
            session.decisionEvents = new ArrayList<>();
        }
        DecisionEventKind kind = classify(parsed, result);
        boolean unnecessary = isUnnecessary(kind, result, scoreDelta, session);

        DecisionEvent event = new DecisionEvent();
        event.atSimMinute = session.simulationMinute;
        event.wallMs = System.currentTimeMillis() - session.startedAt;
        event.kind = kind;
        event.command = truncate(rawCommand, 200);
        event.label = buildLabel(kind, parsed, result);
        event.scoreDelta = scoreDelta;
        event.unnecessary = unnecessary;
        event.misleading = session.lastCommandMisleading;
        event.evidenceQuality = session.lastEvidenceQuality;
        event.tagsAdded = diffTags(tagsBefore, session.investigationTags);
        event.deltaMsSincePrevious = deltaSincePrevious(session, event.wallMs);

        session.decisionEvents.add(event);
        for (String tag : event.tagsAdded) {
            if (session.tagsCollectedOrder == null) {
                session.tagsCollectedOrder = new ArrayList<>();
            }
            if (!session.tagsCollectedOrder.contains(tag)) {
                session.tagsCollectedOrder.add(tag);
            }
        }

        updatePathMarkers(session, kind, event.wallMs, unnecessary, event.label);
    }

    public void recordHint(GameStateService.SessionState session, int level) {
        appendMetaEvent(session, DecisionEventKind.HINT,
                "Hint L" + level + " used",
                null,
                level >= 3);
    }

    public void recordHypothesis(GameStateService.SessionState session, String text) {
        appendMetaEvent(session, DecisionEventKind.HYPOTHESIS,
                "Hypothesis: " + truncate(text, 120),
                "hypothesis add " + truncate(text, 80),
                false);
    }

    public Map<String, Object> liveSnapshot(GameStateService.SessionState session) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("events", tailEvents(session, LIVE_TAIL));
        body.put("totalEvents", eventCount(session));
        body.put("pathMetrics", pathMetrics(session));
        return body;
    }

    public Map<String, Object> fullSnapshot(GameStateService.SessionState session) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("events", allEvents(session));
        body.put("pathMetrics", pathMetrics(session));
        body.put("idealPathSummary", idealPathSummary(session));
        body.put("unnecessaryAssumptions", List.copyOf(session.unnecessaryAssumptions != null
                ? session.unnecessaryAssumptions
                : List.of()));
        return body;
    }

    public Map<String, Object> pathMetrics(GameStateService.SessionState session) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timeToFirstInvestigationMs", session.firstInvestigationWallMs);
        m.put("timeToFirstFixMs", session.firstFixWallMs);
        m.put("investigationCommandCount", countKind(session, DecisionEventKind.INVESTIGATE));
        m.put("verifyCommandCount", countKind(session, DecisionEventKind.VERIFY));
        m.put("fixCommandCount", countKind(session, DecisionEventKind.FIX));
        m.put("blockedAttemptCount", countKind(session, DecisionEventKind.BLOCKED));
        m.put("tagsCollectedOrder", session.tagsCollectedOrder != null
                ? List.copyOf(session.tagsCollectedOrder)
                : List.of());
        m.put("elapsedWallMs", System.currentTimeMillis() - session.startedAt);
        if (session.resolvedAtSimulationMinute >= 0) {
            m.put("resolvedAtSimMinute", session.resolvedAtSimulationMinute);
        }
        return m;
    }

    public List<Map<String, Object>> idealPathSummary(GameStateService.SessionState session) {
        ReasoningBlueprint blueprint = reasoningLibrary.forCatalogScenario(session.scenarioId).orElse(null);
        if (blueprint == null) {
            return List.of();
        }
        Set<String> collected = session.investigationTags != null
                ? session.investigationTags
                : Set.of();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ReasoningStep step : blueprint.steps()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", step.id());
            row.put("label", step.label());
            row.put("rationale", step.rationale());
            row.put("satisfied", collected.containsAll(step.requiredEvidenceTags()));
            rows.add(row);
        }
        return rows;
    }

    private DecisionEventKind classify(ParsedCommand parsed, CommandResult result) {
        if (result.getKind() == CommandResult.CommandKind.DANGEROUS) {
            return DecisionEventKind.DANGEROUS;
        }
        if ("hypothesis".equals(parsed.getRoot())) {
            return DecisionEventKind.HYPOTHESIS;
        }
        if (result.getKind() == CommandResult.CommandKind.META) {
            return DecisionEventKind.META;
        }
        String output = result.getOutput() != null ? result.getOutput() : "";
        if (isBlockedOutput(output)) {
            return DecisionEventKind.BLOCKED;
        }
        if (result.getKind() == CommandResult.CommandKind.RESOLUTION) {
            return result.isStateChanged() ? DecisionEventKind.FIX : DecisionEventKind.BLOCKED;
        }
        if (verificationGateService.isVerifyCommand(parsed, result)) {
            return DecisionEventKind.VERIFY;
        }
        if (result.getKind() == CommandResult.CommandKind.INVESTIGATION) {
            return DecisionEventKind.INVESTIGATE;
        }
        return DecisionEventKind.META;
    }

    private static boolean isBlockedOutput(String output) {
        return output.contains("원인 파악 없이") || output.contains("검증하지 않았");
    }

    private static String buildLabel(DecisionEventKind kind, ParsedCommand parsed, CommandResult result) {
        return switch (kind) {
            case FIX -> "Applied fix: " + parsed.getRoot();
            case VERIFY -> "Verified path after change";
            case BLOCKED -> result.getOutput() != null && result.getOutput().contains("검증")
                    ? "Fix blocked — verify previous change first"
                    : "Fix blocked — investigation incomplete";
            case DANGEROUS -> "Dangerous command rejected";
            case INVESTIGATE -> "Investigated: " + truncate(parsed.getRaw(), 80);
            case HYPOTHESIS -> "Recorded hypothesis";
            case HINT -> "Used hint";
            case META -> "Meta: " + parsed.getRoot();
        };
    }

    private static boolean isUnnecessary(DecisionEventKind kind,
                                         CommandResult result,
                                         int scoreDelta,
                                         GameStateService.SessionState session) {
        if (kind == DecisionEventKind.BLOCKED || kind == DecisionEventKind.DANGEROUS) {
            return true;
        }
        if (kind == DecisionEventKind.HINT && session.hintsUsed >= 3) {
            return true;
        }
        return scoreDelta <= -10 && kind == DecisionEventKind.INVESTIGATE;
    }

    private void updatePathMarkers(GameStateService.SessionState session,
                                   DecisionEventKind kind,
                                   long wallMs,
                                   boolean unnecessary,
                                   String label) {
        if (kind == DecisionEventKind.INVESTIGATE || kind == DecisionEventKind.VERIFY) {
            if (session.firstInvestigationWallMs == null) {
                session.firstInvestigationWallMs = wallMs;
            }
        }
        if (kind == DecisionEventKind.FIX && session.firstFixWallMs == null) {
            session.firstFixWallMs = wallMs;
        }
        if (unnecessary) {
            if (session.unnecessaryAssumptions == null) {
                session.unnecessaryAssumptions = new ArrayList<>();
            }
            session.unnecessaryAssumptions.add(label);
        }
    }

    private void appendMetaEvent(GameStateService.SessionState session,
                                 DecisionEventKind kind,
                                 String label,
                                 String command,
                                 boolean unnecessary) {
        if (session.decisionEvents == null) {
            session.decisionEvents = new ArrayList<>();
        }
        DecisionEvent event = new DecisionEvent();
        event.atSimMinute = session.simulationMinute;
        event.wallMs = System.currentTimeMillis() - session.startedAt;
        event.kind = kind;
        event.label = label;
        event.command = command;
        event.unnecessary = unnecessary;
        event.deltaMsSincePrevious = deltaSincePrevious(session, event.wallMs);
        session.decisionEvents.add(event);
        updatePathMarkers(session, kind, event.wallMs, unnecessary, label);
    }

    private static long deltaSincePrevious(GameStateService.SessionState session, long wallMs) {
        if (session.decisionEvents == null || session.decisionEvents.isEmpty()) {
            return wallMs;
        }
        long prev = session.decisionEvents.get(session.decisionEvents.size() - 1).wallMs;
        return Math.max(0, wallMs - prev);
    }

    private static List<String> diffTags(Set<String> before, Set<String> after) {
        Set<String> prev = before != null ? before : Set.of();
        Set<String> now = after != null ? after : Set.of();
        List<String> added = new ArrayList<>();
        for (String tag : now) {
            if (!prev.contains(tag)) {
                added.add(tag);
            }
        }
        return added;
    }

    private static List<Map<String, Object>> tailEvents(GameStateService.SessionState session, int limit) {
        List<DecisionEvent> all = session.decisionEvents != null ? session.decisionEvents : List.of();
        int from = Math.max(0, all.size() - limit);
        boolean reveal = session.serverState != null && session.serverState.isResolved();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = from; i < all.size(); i++) {
            rows.add(all.get(i).toMap(reveal));
        }
        return rows;
    }

    private static List<Map<String, Object>> allEvents(GameStateService.SessionState session) {
        boolean reveal = session.serverState != null && session.serverState.isResolved();
        List<Map<String, Object>> rows = new ArrayList<>();
        if (session.decisionEvents != null) {
            for (DecisionEvent e : session.decisionEvents) {
                rows.add(e.toMap(reveal));
            }
        }
        return rows;
    }

    private static int eventCount(GameStateService.SessionState session) {
        return session.decisionEvents != null ? session.decisionEvents.size() : 0;
    }

    private static int countKind(GameStateService.SessionState session, DecisionEventKind kind) {
        if (session.decisionEvents == null) {
            return 0;
        }
        int n = 0;
        for (DecisionEvent e : session.decisionEvents) {
            if (e.kind == kind) {
                n++;
            }
        }
        return n;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
