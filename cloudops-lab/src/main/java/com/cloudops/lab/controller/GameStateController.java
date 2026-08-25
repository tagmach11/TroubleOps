package com.cloudops.lab.controller;

import com.cloudops.lab.security.GameSessionSecurityService;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import com.cloudops.lab.service.ScenarioPresentationService;
import com.cloudops.lab.simulation.observability.CloudWatchAlarmService;
import com.cloudops.lab.simulation.observability.CloudWatchDashboardService;
import com.cloudops.lab.simulation.observability.CloudWatchLogsService;
import com.cloudops.lab.simulation.observability.LogsInsightsService;
import com.cloudops.lab.simulation.observability.MetricFilterService;
import com.cloudops.lab.simulation.observability.MetricTimeSeriesService;
import com.cloudops.lab.simulation.reasoning.ReasoningAssessmentService;
import com.cloudops.lab.simulation.timeline.IncidentTimelineService;
import com.cloudops.lab.simulation.timeline.RecentChangesService;
import com.cloudops.lab.simulation.decision.DecisionLogService;
import com.cloudops.lab.simulation.decision.EvidencePresentationService;
import com.cloudops.lab.simulation.decision.PathComparisonService;
import com.cloudops.lab.simulation.reasoning.HypothesisWorkbenchService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import com.cloudops.lab.service.ScoreService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameStateController {

    private final MonitoringService monitoringService;
    private final MetricTimeSeriesService metricTimeSeriesService;
    private final CloudWatchAlarmService cloudWatchAlarmService;
    private final CloudWatchLogsService cloudWatchLogsService;
    private final LogsInsightsService logsInsightsService;
    private final MetricFilterService metricFilterService;
    private final CloudWatchDashboardService cloudWatchDashboardService;
    private final ScenarioPresentationService scenarioPresentationService;
    private final GameSessionSecurityService gameSessionSecurity;
    private final ReasoningAssessmentService reasoningAssessmentService;
    private final IncidentTimelineService incidentTimelineService;
    private final ScoreService scoreService;
    private final RecentChangesService recentChangesService;
    private final DecisionLogService decisionLogService;
    private final HypothesisWorkbenchService hypothesisWorkbenchService;
    private final EvidencePresentationService evidencePresentationService;
    private final PathComparisonService pathComparisonService;

    public GameStateController(MonitoringService monitoringService,
                               MetricTimeSeriesService metricTimeSeriesService,
                               CloudWatchAlarmService cloudWatchAlarmService,
                               CloudWatchLogsService cloudWatchLogsService,
                               LogsInsightsService logsInsightsService,
                               MetricFilterService metricFilterService,
                               CloudWatchDashboardService cloudWatchDashboardService,
                               ScenarioPresentationService scenarioPresentationService,
                               GameSessionSecurityService gameSessionSecurity,
                               ReasoningAssessmentService reasoningAssessmentService,
                               IncidentTimelineService incidentTimelineService,
                               ScoreService scoreService,
                               RecentChangesService recentChangesService,
                               DecisionLogService decisionLogService,
                               HypothesisWorkbenchService hypothesisWorkbenchService,
                               EvidencePresentationService evidencePresentationService,
                               PathComparisonService pathComparisonService) {
        this.monitoringService = monitoringService;
        this.metricTimeSeriesService = metricTimeSeriesService;
        this.cloudWatchAlarmService = cloudWatchAlarmService;
        this.cloudWatchLogsService = cloudWatchLogsService;
        this.logsInsightsService = logsInsightsService;
        this.metricFilterService = metricFilterService;
        this.cloudWatchDashboardService = cloudWatchDashboardService;
        this.scenarioPresentationService = scenarioPresentationService;
        this.gameSessionSecurity = gameSessionSecurity;
        this.reasoningAssessmentService = reasoningAssessmentService;
        this.incidentTimelineService = incidentTimelineService;
        this.scoreService = scoreService;
        this.recentChangesService = recentChangesService;
        this.decisionLogService = decisionLogService;
        this.hypothesisWorkbenchService = hypothesisWorkbenchService;
        this.evidencePresentationService = evidencePresentationService;
        this.pathComparisonService = pathComparisonService;
    }

    @PostMapping("/hint")
    public ResponseEntity<Map<String, Object>> useHint(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam int level) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        int clamped = Math.max(1, Math.min(3, level));
        session.hintsUsed = Math.max(session.hintsUsed, clamped);
        decisionLogService.recordHint(session, clamped);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hintsUsed", session.hintsUsed);
        body.put("reasoning", reasoningAssessmentService.buildSnapshot(session));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> state(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam(defaultValue = "1") int period,
            @RequestParam(defaultValue = "15") int range,
            @RequestParam(defaultValue = "Average") String statistic) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(buildStateBody(session, period, range, statistic));
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> metrics(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam(required = false) String namespace,
            @RequestParam(required = false) String metric,
            @RequestParam(defaultValue = "1") int period,
            @RequestParam(defaultValue = "15") int range,
            @RequestParam(defaultValue = "Average") String statistic) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        if (namespace != null && !namespace.isBlank() && metric != null && !metric.isBlank()) {
            return ResponseEntity.ok(metricTimeSeriesService.getMetricData(
                    session, namespace, metric, period, range, statistic));
        }
        return ResponseEntity.ok(metricTimeSeriesService.buildObservabilitySnapshot(
                session, period, range, statistic));
    }

    @GetMapping("/alarms")
    public ResponseEntity<Map<String, Object>> alarms(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(cloudWatchAlarmService.buildAlarmSnapshot(session));
    }

    @GetMapping("/logs/groups")
    public ResponseEntity<Map<String, Object>> logGroups(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(cloudWatchLogsService.listGroups(session));
    }

    @GetMapping("/logs/events")
    public ResponseEntity<Map<String, Object>> logEvents(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam(required = false) String logGroup,
            @RequestParam(required = false) String logStream,
            @RequestParam(required = false) String filter,
            @RequestParam(defaultValue = "100") int limit) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        Map<String, Object> result = cloudWatchLogsService.filterEvents(
                session, logGroup, logStream, filter, limit);
        if (Boolean.TRUE.equals(result.get("hasErrorEvents"))) {
            scoreService.recordTag(session, "app-log");
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/logs/insights/query")
    public ResponseEntity<Map<String, Object>> insightsQuery(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam(required = false) String logGroup,
            @RequestParam String query,
            @RequestParam(required = false) Long startTime,
            @RequestParam(required = false) Long endTime) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(logsInsightsService.runQuery(
                session, logGroup, query, startTime, endTime));
    }

    @GetMapping("/logs/insights/start-query")
    public ResponseEntity<Map<String, Object>> insightsStartQuery(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam(required = false) String logGroup,
            @RequestParam String query,
            @RequestParam(required = false) Long startTime,
            @RequestParam(required = false) Long endTime) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(logsInsightsService.startQuery(
                session, logGroup, query, startTime, endTime));
    }

    @GetMapping("/logs/insights/query-results")
    public ResponseEntity<Map<String, Object>> insightsQueryResults(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId,
            @RequestParam String queryId) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(logsInsightsService.getQueryResults(session, queryId));
    }

    @GetMapping("/logs/metric-filters")
    public ResponseEntity<Map<String, Object>> metricFilters(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        return ResponseEntity.ok(metricFilterService.listMetricFilters(session));
    }

    private Map<String, Object> buildStateBody(GameStateService.SessionState session,
                                               int period,
                                               int range,
                                               String statistic) {
        int engineId = session.engineId;
        Map<String, Object> alarmSnap = cloudWatchAlarmService.buildAlarmSnapshot(session);
        Map<String, Object> metricSnap = metricTimeSeriesService.buildObservabilitySnapshot(
                session, period, range, statistic);
        @SuppressWarnings("unchecked")
        Map<String, List<Number>> series = (Map<String, List<Number>>) metricSnap.get("series");
        @SuppressWarnings("unchecked")
        Map<String, Object> metrics = (Map<String, Object>) metricSnap.get("metrics");
        Map<String, Object> body = new HashMap<>(metricSnap);
        body.putAll(monitoringService.buildMonitoringMeta(engineId, session.serverState));
        body.putAll(alarmSnap);
        body.put("cloudWatchLogs", cloudWatchLogsService.listGroups(session));
        body.put("metricFilters", metricFilterService.listMetricFilters(session));
        body.put("dashboard", cloudWatchDashboardService.buildDashboard(session, alarmSnap, metrics, series));
        body.put("logs", cloudWatchLogsService.legacyAppLogText(session));
        body.put("score", session.score);
        body.put("catalogScenarioId", session.scenarioId);
        body.put("ui", scenarioPresentationService.buildUiState(session, alarmSnap, metrics));
        body.put("reasoning", reasoningAssessmentService.buildSnapshot(session));
        body.put("timeline", incidentTimelineService.snapshot(session));
        body.put("recentChanges", recentChangesService.snapshot(session));
        body.put("verification", Map.of(
                "awaitingVerification", session.awaitingVerification,
                "fixStepsApplied", session.fixStepsApplied,
                "verificationsPerformed", session.verificationsPerformed));
        body.put("hintsUsed", session.hintsUsed);
        body.put("decisionLog", decisionLogService.liveSnapshot(session));
        body.put("hypothesisWorkbench", hypothesisWorkbenchService.buildSnapshot(session));
        body.put("evidence", evidencePresentationService.buildSnapshot(session));
        body.put("resolved", session.serverState.isResolved());
        if (session.serverState.isResolved()) {
            body.put("debrief", buildDebrief(session, alarmSnap));
        }
        return body;
    }

    private Map<String, Object> buildDebrief(GameStateService.SessionState session,
                                             Map<String, Object> alarmSnap) {
        Map<String, Object> debrief = new LinkedHashMap<>();
        Map<String, Object> reasoning = reasoningAssessmentService.buildSnapshot(session);
        debrief.put("reasoning", reasoning);
        debrief.put("alarmHistory", alarmSnap.getOrDefault("alarmHistory", List.of()));
        List<Map<String, Object>> queries = new ArrayList<>();
        if (session.insightQueries != null) {
            session.insightQueries.values().forEach(job -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("queryId", job.queryId());
                row.put("logGroup", job.logGroup());
                row.put("query", job.queryString());
                row.put("status", job.status());
                row.put("recordsMatched", job.statisticsRecordsMatched());
                queries.add(row);
            });
        }
        debrief.put("insightsQueries", queries);
        debrief.put("timeline", incidentTimelineService.snapshot(session));
        int pct = (Integer) reasoning.getOrDefault("completenessPercent", 0);
        debrief.put("rcaComplete", pct >= 75);
        debrief.put("rcaMessage", pct >= 75
                ? "Diagnostic chain sufficient for production debrief."
                : "RCA incomplete — review missed inference steps.");
        debrief.put("decisionLog", decisionLogService.fullSnapshot(session));
        debrief.put("hypothesisSummary", hypothesisWorkbenchService.buildDebriefSummary(session));
        debrief.put("pathComparison", pathComparisonService.buildComparison(session));
        return debrief;
    }
}
