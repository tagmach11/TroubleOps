package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricTimeSeriesServiceTest {

    private MetricTimeSeriesService timeSeriesService;
    private ScenarioStateEngine scenarioStateEngine;

    @BeforeEach
    void setUp() {
        scenarioStateEngine = new ScenarioStateEngine();
        MonitoringService monitoringService = new MonitoringService(scenarioStateEngine);
        MetricFilterService metricFilterService = new MetricFilterService(new CloudWatchLogsService());
        timeSeriesService = new MetricTimeSeriesService(monitoringService, metricFilterService);
    }

    @Test
    void severityIsZeroBeforeDeployOffset() {
        assertEquals(0.0, MetricTimeSeriesService.severityAt(-6, 0, -5, -1, false), 0.001);
    }

    @Test
    void severityRampsAfterDeploy() {
        double mid = MetricTimeSeriesService.severityAt(-2, 0, -5, -1, false);
        assertTrue(mid > 0.3 && mid < 0.7);
    }

    @Test
    void seriesShowsSpikeAtCurrentMinuteForEngine3() {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = 3;
        session.simulationMinute = 10;
        session.serverState = scenarioStateEngine.createInitialState(3);

        Map<String, Object> snap = timeSeriesService.buildObservabilitySnapshot(session, 1, 15, "Average");
        @SuppressWarnings("unchecked")
        Map<String, List<Number>> series = (Map<String, List<Number>>) snap.get("series");

        assertNotNull(series);
        List<Number> disk = series.get("disk");
        assertNotNull(disk);
        assertTrue(disk.size() >= 10);
        assertTrue(disk.get(disk.size() - 1).doubleValue() >= 95);
        assertTrue(disk.get(0).doubleValue() < disk.get(disk.size() - 1).doubleValue());
    }

    @Test
    void engine19HasDistinctHttp5xxProfile() {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = 19;
        session.simulationMinute = 8;
        session.serverState = scenarioStateEngine.createInitialState(19);

        Map<String, Object> metrics = new MonitoringService(scenarioStateEngine).computeMetrics(19, session.serverState);
        assertTrue(((Number) metrics.get("http5xx")).intValue() >= 80);
    }

    @Test
    void resolvedSessionMetricsAtBaseline() {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = 2;
        session.simulationMinute = 20;
        session.resolvedAtSimulationMinute = 18;
        session.serverState = scenarioStateEngine.createInitialState(2);
        session.serverState.setResolved(true);
        scenarioStateEngine.refreshDerivedState(2, session.serverState);

        Map<String, Object> snap = timeSeriesService.buildObservabilitySnapshot(session, 1, 15, "Average");
        @SuppressWarnings("unchecked")
        Map<String, Object> metrics = (Map<String, Object>) snap.get("metrics");
        assertEquals(0, ((Number) metrics.get("http5xx")).intValue());
        @SuppressWarnings("unchecked")
        Map<String, String> timeRange = (Map<String, String>) ((Map<?, ?>) snap.get("observability")).get("timeRange");
        assertNotNull(timeRange.get("startIso"));
    }

    @Test
    void getMetricDataReturnsCloudWatchShape() {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = 4;
        session.simulationMinute = 6;
        session.serverState = scenarioStateEngine.createInitialState(4);

        Map<String, Object> data = timeSeriesService.getMetricData(
                session, "AWS/EC2", "CPUUtilization", 1, 15, "Average");

        assertNotNull(data.get("MetricDataResults"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) data.get("MetricDataResults");
        assertEquals(1, results.size());
        assertEquals("CPUUtilization", results.get(0).get("Label"));
        assertNotNull(results.get(0).get("Timestamps"));
        assertNotNull(results.get(0).get("Values"));
    }
}
