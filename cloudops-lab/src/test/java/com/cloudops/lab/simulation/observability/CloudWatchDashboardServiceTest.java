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

class CloudWatchDashboardServiceTest {

    private CloudWatchDashboardService dashboardService;
    private CloudWatchAlarmService alarmService;
    private ScenarioStateEngine scenarioStateEngine;
    private MonitoringService monitoringService;

    @BeforeEach
    void setUp() {
        scenarioStateEngine = new ScenarioStateEngine();
        monitoringService = new MonitoringService(scenarioStateEngine);
        MetricFilterService metricFilterService = new MetricFilterService(new CloudWatchLogsService());
        alarmService = new CloudWatchAlarmService(monitoringService, metricFilterService);
        dashboardService = new CloudWatchDashboardService();
    }

    @Test
    void allEnginesHaveSixWidgets() {
        for (int e = 1; e <= 20; e++) {
            DashboardDefinitionRegistry.DashboardDefinition def = DashboardDefinitionRegistry.forEngine(e);
            assertEquals("Operations", def.dashboardName());
            assertEquals(6, def.widgets().size(), "engine " + e);
        }
    }

    @Test
    void engine10CrossGraphWidget() {
        DashboardDefinitionRegistry.DashboardDefinition def = DashboardDefinitionRegistry.forEngine(10);
        assertTrue(def.widgets().stream().anyMatch(w -> "crossgraph".equals(w.type())));
        assertTrue(def.widgets().stream().anyMatch(w -> "UnHealthyHostCount".equals(w.metricName())));
    }

    @Test
    void engine15PoolDashboardIncludesDbMetrics() {
        DashboardDefinitionRegistry.DashboardDefinition def = DashboardDefinitionRegistry.forEngine(15);
        assertTrue(def.widgets().stream().anyMatch(w -> "dbConnections".equals(w.internalKey())));
    }

    @Test
    void buildDashboardResolvesAlarmWidgetState() {
        GameStateService.SessionState session = session(2);
        session.simulationMinute = 5;
        Map<String, Object> alarmSnap = alarmService.buildAlarmSnapshot(session);
        Map<String, Object> metrics = monitoringService.computeMetrics(2, session.serverState);
        @SuppressWarnings("unchecked")
        Map<String, Object> dash = dashboardService.buildDashboard(session, alarmSnap, metrics, Map.of());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> widgets = (List<Map<String, Object>>) dash.get("widgets");
        Map<String, Object> alarmWidget = widgets.stream()
                .filter(w -> "alarm".equals(w.get("type")))
                .findFirst()
                .orElseThrow();
        assertEquals("ALARM", alarmWidget.get("state"));
    }

    private GameStateService.SessionState session(int engineId) {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = engineId;
        session.scenarioId = engineId;
        session.serverState = scenarioStateEngine.createInitialState(engineId);
        return session;
    }
}
