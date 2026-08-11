package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudWatchAlarmServiceTest {

    private CloudWatchAlarmService alarmService;
    private ScenarioStateEngine scenarioStateEngine;

    @BeforeEach
    void setUp() {
        scenarioStateEngine = new ScenarioStateEngine();
        MonitoringService monitoringService = new MonitoringService(scenarioStateEngine);
        MetricFilterService metricFilterService = new MetricFilterService(new CloudWatchLogsService());
        alarmService = new CloudWatchAlarmService(monitoringService, metricFilterService);
    }

    @Test
    void engine2FiresHttp502Alarm() {
        GameStateService.SessionState session = sessionForEngine(2);
        session.simulationMinute = 5;

        List<Map<String, Object>> alarms = alarmService.evaluateAlarms(session);
        Map<String, Object> primary = alarms.stream()
                .filter(a -> "prod-elb-http-502".equals(a.get("alarmName")))
                .findFirst()
                .orElseThrow();

        assertEquals("ALARM", primary.get("state"));
        assertEquals("HTTPCode_ELB_502_Count", primary.get("metricName"));
        assertTrue(((Number) primary.get("currentValue")).intValue() > 10);
    }

    @Test
    void engine10ShowsUnhealthyAndHealthyAlarms() {
        GameStateService.SessionState session = sessionForEngine(10);
        session.simulationMinute = 5;

        List<Map<String, Object>> alarms = alarmService.evaluateAlarms(session);
        assertEquals(2, alarms.size());

        Map<String, Object> unhealthy = find(alarms, "prod-alb-unhealthy-hosts");
        Map<String, Object> healthy = find(alarms, "prod-alb-healthy-hosts");

        assertEquals("ALARM", unhealthy.get("state"));
        assertEquals("UnHealthyHostCount", unhealthy.get("metricName"));
        assertEquals("ALARM", healthy.get("state"));
        assertEquals("HealthyHostCount", healthy.get("metricName"));
    }

    @Test
    void engine4LatencyAlarmInsufficientBeforeThreeMinutes() {
        GameStateService.SessionState session = sessionForEngine(4);
        session.simulationMinute = 1;

        List<Map<String, Object>> alarms = alarmService.evaluateAlarms(session);
        Map<String, Object> latency = find(alarms, "prod-app-latency-p99");

        assertEquals("INSUFFICIENT_DATA", latency.get("state"));
        assertTrue(((String) latency.get("stateReason")).contains("Insufficient data"));

        Map<String, Object> cpu = find(alarms, "prod-ec2-cpu-high");
        assertEquals("ALARM", cpu.get("state"));
    }

    @Test
    void resolvedClearsAlarms() {
        GameStateService.SessionState session = sessionForEngine(2);
        session.simulationMinute = 10;
        session.serverState.setResolved(true);
        scenarioStateEngine.refreshDerivedState(2, session.serverState);

        String banner = alarmService.bannerText(alarmService.evaluateAlarms(session));
        assertTrue(banner.startsWith("OK"));
    }

    @Test
    void recordsStateTransitionHistory() {
        GameStateService.SessionState session = sessionForEngine(2);
        session.simulationMinute = 5;
        alarmService.evaluateAlarms(session);
        session.serverState.setResolved(true);
        scenarioStateEngine.refreshDerivedState(2, session.serverState);
        alarmService.evaluateAlarms(session);

        assertTrue(session.alarmHistory.size() >= 1);
        assertEquals("ALARM", session.alarmHistory.get(0).get("from"));
        assertEquals("OK", session.alarmHistory.get(0).get("to"));
    }

    private GameStateService.SessionState sessionForEngine(int engineId) {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = engineId;
        session.scenarioId = engineId;
        session.serverState = scenarioStateEngine.createInitialState(engineId);
        return session;
    }

    private static Map<String, Object> find(List<Map<String, Object>> alarms, String name) {
        return alarms.stream()
                .filter(a -> name.equals(a.get("alarmName")))
                .findFirst()
                .orElseThrow();
    }
}
