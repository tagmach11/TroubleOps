package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogsInsightsQueryEngineTest {

    private LogsInsightsQueryEngine engine;
    private CloudWatchLogsService logsService;
    private MetricFilterService metricFilterService;
    private ScenarioStateEngine scenarioStateEngine;

    @BeforeEach
    void setUp() {
        logsService = new CloudWatchLogsService();
        engine = new LogsInsightsQueryEngine(logsService);
        metricFilterService = new MetricFilterService(logsService);
        scenarioStateEngine = new ScenarioStateEngine();
    }

    @Test
    void engine3DiskFullFilterFindsNoSpace() {
        GameStateService.SessionState session = session(3);
        session.simulationMinute = 10;
        String query = "fields @timestamp, @message | filter @message like /No space/ | sort @timestamp desc | limit 20";
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) engine.execute(
                session, LogSeedLibrary.GROUP_APP, query, null, null).get("results");
        assertTrue(rows.stream().anyMatch(r -> ((String) r.get("@message")).contains("No space")));
    }

    @Test
    void engine15StatsCountByMessageGroupsPoolErrors() {
        GameStateService.SessionState session = session(15);
        session.simulationMinute = 10;
        String query = "stats count() by @message | filter @message like /Connection|pool|Timeout/";
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) engine.execute(
                session, LogSeedLibrary.GROUP_APP, query, null, null).get("results");
        assertTrue(rows.size() >= 2);
        assertTrue(rows.stream().anyMatch(r -> ((String) r.get("@message")).contains("Connection pool")));
    }

    @Test
    void metricFilterCountsNginx5xx() {
        GameStateService.SessionState session = session(2);
        session.simulationMinute = 10;
        int count = metricFilterService.current5xxCount(session);
        assertTrue(count >= 4);
    }

    @Test
    void metricFilterAlarmEvaluatesOnEngine3() {
        CloudWatchAlarmService alarmService = new CloudWatchAlarmService(
                new com.cloudops.lab.service.MonitoringService(scenarioStateEngine),
                metricFilterService);
        GameStateService.SessionState session = session(3);
        session.simulationMinute = 10;
        List<Map<String, Object>> alarms = alarmService.evaluateAlarms(session);
        Map<String, Object> filterAlarm = alarms.stream()
                .filter(a -> "prod-metric-filter-5xx".equals(a.get("alarmName")))
                .findFirst()
                .orElseThrow();
        assertEquals("ALARM", filterAlarm.get("state"));
        assertTrue(((Number) filterAlarm.get("currentValue")).intValue() >= 2);
    }

    private GameStateService.SessionState session(int engineId) {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = engineId;
        session.scenarioId = engineId;
        session.serverState = scenarioStateEngine.createInitialState(engineId);
        logsService.ensureInitialized(session);
        return session;
    }
}
