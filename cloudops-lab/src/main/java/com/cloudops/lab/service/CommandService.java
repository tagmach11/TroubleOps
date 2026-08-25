package com.cloudops.lab.service;

import com.cloudops.lab.config.CloudOpsSecurityProperties;
import com.cloudops.lab.model.Scenario;
import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.simulation.observability.CloudWatchLogsService;
import com.cloudops.lab.simulation.reasoning.ReasoningAssessmentService;
import com.cloudops.lab.simulation.timeline.IncidentTimelineService;
import com.cloudops.lab.simulation.decision.DecisionLogService;
import com.cloudops.lab.simulation.decision.EvidencePresentationService;
import com.cloudops.lab.simulation.reasoning.HypothesisWorkbenchService;
import com.cloudops.lab.training.VerificationGateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class CommandService {

    private final GameStateService gameStateService;
    private final CommandParserService commandParserService;
    private final VirtualCommandExecutor virtualCommandExecutor;
    private final ScoreService scoreService;
    private final ProgressService progressService;
    private final MonitoringService monitoringService;
    private final ScenarioService scenarioService;
    private final CloudOpsSecurityProperties securityProperties;
    private final ReasoningAssessmentService reasoningAssessmentService;
    private final IncidentTimelineService incidentTimelineService;
    private final CloudWatchLogsService cloudWatchLogsService;
    private final VerificationGateService verificationGateService;
    private final DecisionLogService decisionLogService;
    private final HypothesisWorkbenchService hypothesisWorkbenchService;
    private final EvidencePresentationService evidencePresentationService;

    public CommandService(GameStateService gameStateService,
                          CommandParserService commandParserService,
                          VirtualCommandExecutor virtualCommandExecutor,
                          ScoreService scoreService,
                          ProgressService progressService,
                          MonitoringService monitoringService,
                          ScenarioService scenarioService,
                          CloudOpsSecurityProperties securityProperties,
                          ReasoningAssessmentService reasoningAssessmentService,
                          IncidentTimelineService incidentTimelineService,
                          CloudWatchLogsService cloudWatchLogsService,
                          VerificationGateService verificationGateService,
                          DecisionLogService decisionLogService,
                          HypothesisWorkbenchService hypothesisWorkbenchService,
                          EvidencePresentationService evidencePresentationService) {
        this.gameStateService = gameStateService;
        this.commandParserService = commandParserService;
        this.virtualCommandExecutor = virtualCommandExecutor;
        this.scoreService = scoreService;
        this.progressService = progressService;
        this.monitoringService = monitoringService;
        this.scenarioService = scenarioService;
        this.securityProperties = securityProperties;
        this.reasoningAssessmentService = reasoningAssessmentService;
        this.incidentTimelineService = incidentTimelineService;
        this.cloudWatchLogsService = cloudWatchLogsService;
        this.verificationGateService = verificationGateService;
        this.decisionLogService = decisionLogService;
        this.hypothesisWorkbenchService = hypothesisWorkbenchService;
        this.evidencePresentationService = evidencePresentationService;
    }

    /** Tests and internal callers after session is already validated. */
    public TerminalExecuteResponse execute(String sessionId, int scenarioId, String rawCommand) {
        GameStateService.SessionState session = gameStateService.getSession(sessionId);
        if (session == null || session.scenarioId != scenarioId) {
            throw new IllegalArgumentException("Unknown session");
        }
        return execute(session, rawCommand);
    }

    public TerminalExecuteResponse execute(GameStateService.SessionState session, String rawCommand) {
        if (rawCommand != null && rawCommand.length() > securityProperties.getMaxCommandLength()) {
            return attachSession(TerminalExecuteResponse.fail("명령이 너무 깁니다 (최대 "
                    + securityProperties.getMaxCommandLength() + "자)."), session);
        }
        List<String> chain = splitCommandChain(rawCommand);
        if (chain.size() > securityProperties.getMaxCommandChainLength()) {
            return attachSession(TerminalExecuteResponse.fail("한 번에 연결할 수 있는 명령은 "
                    + securityProperties.getMaxCommandChainLength() + "개까지입니다."), session);
        }
        if (chain.size() <= 1) {
            return executeOnce(session, rawCommand);
        }
        StringBuilder combined = new StringBuilder();
        int totalScoreDelta = 0;
        TerminalExecuteResponse last = null;
        for (String segment : chain) {
            if (segment.isBlank()) {
                continue;
            }
            last = executeOnce(session, segment);
            if (combined.length() > 0) {
                combined.append('\n');
            }
            combined.append(last.getOutput() != null ? last.getOutput() : "");
            totalScoreDelta += last.getScoreDelta();
            if (last.getOutput() != null && last.getOutput().contains("원인 파악 없이 변경")) {
                break;
            }
        }
        if (last != null) {
            last.setOutput(combined.toString());
            last.setScoreDelta(totalScoreDelta);
        }
        return last != null ? last : attachSession(TerminalExecuteResponse.ok(""), session);
    }

    private TerminalExecuteResponse executeOnce(GameStateService.SessionState session, String rawCommand) {
        ParsedCommand parsed = commandParserService.parse(rawCommand);

        if (parsed.isEmpty()) {
            return attachSession(TerminalExecuteResponse.ok(""), session);
        }

        session.commandCount++;
        incidentTimelineService.tick(session);

        Set<String> tagsBefore = session.investigationTags != null
                ? new LinkedHashSet<>(session.investigationTags)
                : new LinkedHashSet<>();

        boolean wasResolved = session.serverState.isResolved();

        CommandResult result = executeMetaOrVirtual(parsed, session);
        int scoreDelta = result.getScoreDelta();
        scoreDelta += scoreService.penalizeRepeat(session, parsed.canonicalKey());
        if (result.getKind() == CommandResult.CommandKind.UNKNOWN) {
            scoreDelta += scoreService.penalizeUnknown(session);
        } else if (result.getKind() == CommandResult.CommandKind.DANGEROUS) {
            scoreDelta += scoreService.penalizeDangerous(session);
        } else {
            scoreService.recordInvestigation(session, result);
            if ("logs filter-log-events".equals(parsed.awsServiceOperationKey())) {
                scoreService.recordTag(session, "app-log");
            }
            verificationGateService.onCommandExecuted(session, parsed, result);
            hypothesisWorkbenchService.refreshFromTags(session);
            evidencePresentationService.onTagsCollected(session, diffTags(tagsBefore, session.investigationTags));
        }

        session.lastCommandMisleading = evidencePresentationService.isMisleadingInvestigation(session, parsed, result);

        boolean stateChanged = result.isStateChanged();
        if (stateChanged) {
            gameStateService.afterStateChange(session);
            if (result.getKind() == CommandResult.CommandKind.RESOLUTION) {
                verificationGateService.afterFixApplied(session, true);
            }
            if (session.serverState.isResolved() && !wasResolved) {
                session.resolvedAtSimulationMinute = session.simulationMinute;
                String title = scenarioService.findById(session.scenarioId)
                        .map(Scenario::getTitle)
                        .orElse("Incident #" + session.scenarioId);
                progressService.markCompleted(session.scenarioId, session.score, title);
                scoreDelta += scoreService.applyDelta(session, 100);
            }
        }

        boolean newlyResolved = session.serverState.isResolved() && !wasResolved;

        cloudWatchLogsService.onAfterCommand(session, parsed, result);

        TerminalExecuteResponse response = new TerminalExecuteResponse();
        response.setSuccess(true);
        String output = result.getOutput();
        output = (output != null ? output : "") + evidencePresentationService.enrichOutput(session, parsed, result);
        if (result.getKind() == CommandResult.CommandKind.RESOLUTION
                && stateChanged
                && !session.serverState.isResolved()
                && session.awaitingVerification) {
            output = (output != null ? output : "") + verificationGateService.partialFixSuffix();
        }
        response.setOutput(output);
        response.setStateChanged(stateChanged);
        response.setScoreDelta(scoreDelta);
        response.setResolved(session.serverState.isResolved());
        if (newlyResolved) {
            response.setMessage("INCIDENT RESOLVED");
            String debrief = reasoningAssessmentService.debriefOnResolve(session);
            if (debrief != null && !debrief.isBlank()) {
                response.setOutput((response.getOutput() != null ? response.getOutput() : "") + debrief);
            }
        }
        response.setNewlyResolved(newlyResolved);
        decisionLogService.recordAfterCommand(session, rawCommand, parsed, result, scoreDelta, tagsBefore);
        return attachSession(response, session);
    }

    /** Splits on {@code &&} outside single/double quotes (limited shell-style chaining). */
    static List<String> splitCommandChain(String raw) {
        if (raw == null || !raw.contains("&&")) {
            return List.of(raw != null ? raw : "");
        }
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\'' && !inDouble) {
                inSingle = !inSingle;
                cur.append(c);
            } else if (c == '"' && !inSingle) {
                inDouble = !inDouble;
                cur.append(c);
            } else if (!inSingle && !inDouble && c == '&' && i + 1 < raw.length() && raw.charAt(i + 1) == '&') {
                parts.add(cur.toString().trim());
                cur.setLength(0);
                i++;
            } else {
                cur.append(c);
            }
        }
        if (!cur.isEmpty()) {
            parts.add(cur.toString().trim());
        }
        return parts.isEmpty() ? List.of(raw.trim()) : parts;
    }

    private CommandResult executeMetaOrVirtual(ParsedCommand parsed, GameStateService.SessionState session) {
        String lower = parsed.getRaw().toLowerCase();

        if ("help".equals(parsed.getRoot())) {
            String rest = parsed.joinedFrom(1).toLowerCase(Locale.ROOT);
            if (rest.contains("scenario")) {
                return CommandResult.meta(scenarioHelpText(session.scenarioId));
            }
            return CommandResult.meta(buildHelpText());
        }
        if ("reasoning".equals(parsed.getRoot())) {
            return CommandResult.meta(reasoningAssessmentService.formatTerminalReport(session));
        }
        if ("hypothesis".equals(parsed.getRoot())) {
            String rest = parsed.joinedFrom(1).trim();
            String lowerRest = rest.toLowerCase(Locale.ROOT);
            if (lowerRest.isEmpty() || "list".equals(lowerRest)) {
                return CommandResult.meta(hypothesisWorkbenchService.formatList(session));
            }
            if (lowerRest.startsWith("add ")) {
                String text = rest.substring(4).trim();
                if (!text.isEmpty()) {
                    return CommandResult.meta(hypothesisWorkbenchService.addCustom(session, text));
                }
            }
            if (lowerRest.startsWith("focus ")) {
                String id = rest.substring(6).trim();
                if (!id.isEmpty()) {
                    return CommandResult.meta(hypothesisWorkbenchService.focus(session, id));
                }
            }
            if (lowerRest.startsWith("rule-out ")) {
                return CommandResult.meta(parseRuleOut(session, rest.substring(9).trim()));
            }
            return CommandResult.meta(
                    "Usage: hypothesis list | add <text> | focus <id> | rule-out <id> [--reason …]");
        }
        if (parsed.getRoot().equals("echo")) {
            return CommandResult.meta(parsed.joinedFrom(1));
        }
        if ("whoami".equals(parsed.getRoot())) {
            return CommandResult.meta("cloudops");
        }
        if ("hostname".equals(parsed.getRoot())) {
            return CommandResult.meta("web-server");
        }
        if ("date".equals(parsed.getRoot())) {
            return CommandResult.meta("Fri Aug  7 14:03:11 KST 2026");
        }

        if (!virtualCommandExecutor.isWhitelisted(parsed)) {
            return CommandResult.unknown("bash: " + parsed.getRoot() + ": command not found", 0);
        }

        return virtualCommandExecutor.executeVirtualCommand(parsed, session);
    }

    private TerminalExecuteResponse attachSession(TerminalExecuteResponse response, GameStateService.SessionState session) {
        ServerState st = session.serverState;
        response.setBrowserStatus(st.getBrowserStatus());
        Map<String, Object> metrics = monitoringService.computeMetrics(session.engineId, st);
        response.setMetrics(metrics);
        response.setResolved(st.isResolved());
        response.setCurrentScore(session.score);
        return response;
    }

    private String buildHelpText() {
        return """
                CloudOps Lab Terminal (simulated — no real shell)
                ─────────────────────────────────────────────────
                Type: help scenario   — current incident minimum commands
                Docs: docs/SCENARIO_CATALOG.md (50 missions · Basic 30 + 대규모 인프라 20)

                Linux: ping, curl, ps, top, df, du, ss, netstat→ss, ip route→network
                       systemctl, tail, cat, ls, printenv, nslookup, dig, nc, truncate

                AWS:   aws ec2|rds|elbv2|iam|s3|sts|cloudwatch|logs (virtual JSON — CLI v2 shape)
                       cloudwatch: describe-alarms, get-metric-data, list-metrics
                       logs: describe-log-groups, filter-log-events, start-query, get-query-results

                Game:  sg, rds, dns, config, nginx, alb, iam, s3, route, docker,
                       deployment, network, db, mysql-connect-test

                Meta:  help, help scenario, reasoning, hypothesis list|add|focus|rule-out, whoami, hostname, echo, clear (browser-side)
                """;
    }

    private String parseRuleOut(GameStateService.SessionState session, String args) {
        if (args.isBlank()) {
            return "Usage: hypothesis rule-out <id> [--reason …]";
        }
        String id;
        String reason = null;
        int reasonIdx = args.indexOf("--reason");
        if (reasonIdx >= 0) {
            id = args.substring(0, reasonIdx).trim();
            reason = args.substring(reasonIdx + 8).trim();
        } else {
            id = args.trim();
        }
        if (id.isEmpty()) {
            return "Usage: hypothesis rule-out <id> [--reason …]";
        }
        return hypothesisWorkbenchService.ruleOut(session, id, reason);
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

    private String scenarioHelpText(int scenarioId) {
        String fix = ScenarioCatalog.fixHint(scenarioId);
        if (fix == null) {
            return "No playbook for scenario " + scenarioId + ". See docs/SCENARIO_CATALOG.md";
        }
        String tier = ScenarioCatalog.find(scenarioId).map(e -> e.tier().label() + " · ").orElse("");
        return "Scenario #" + scenarioId + " (" + tier + ")\n  " + fix
                + "\n\nInvestigate: COMMAND HELP sidebar or docs/SCENARIO_CATALOG.md";
    }
}
