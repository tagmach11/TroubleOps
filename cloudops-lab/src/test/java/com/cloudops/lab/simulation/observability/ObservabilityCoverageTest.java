package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 7 — every catalog mission (1–50) has observability seed data.
 */
class ObservabilityCoverageTest {

    private final ScenarioStateEngine scenarioStateEngine = new ScenarioStateEngine();
    private final CloudWatchLogsService logsService = new CloudWatchLogsService();

    @Test
    void allFiftyCatalogsHaveObservabilityPack() {
        for (int catalogId = 1; catalogId <= ScenarioCatalog.totalCount(); catalogId++) {
            int engineId = ScenarioCatalog.engineId(catalogId);
            assertTrue(engineId >= 1 && engineId <= 20, "catalog " + catalogId + " engine");

            assertFalse(AlarmCatalog.forEngine(engineId).isEmpty(),
                    "alarms for catalog " + catalogId + " engine " + engineId);

            GameStateService.SessionState session = new GameStateService.SessionState();
            session.scenarioId = catalogId;
            session.engineId = engineId;
            session.serverState = scenarioStateEngine.createInitialState(engineId);
            logsService.ensureInitialized(session);

            assertFalse(session.logStore.isEmpty(), "logs for catalog " + catalogId);
            assertTrue(session.logStore.size() >= 3, "≥3 log groups catalog " + catalogId);

            DashboardDefinitionRegistry.DashboardDefinition base =
                    DashboardDefinitionRegistry.forEngine(engineId);
            DashboardDefinitionRegistry.DashboardDefinition dash =
                    CatalogObservabilityOverlay.applyDashboard(catalogId, base);
            assertNotNull(dash.dashboardName());
            assertFalse(dash.widgets().isEmpty(), "widgets catalog " + catalogId);

            if (catalogId >= 31) {
                assertTrue(CatalogObservabilityOverlay.forCatalog(catalogId).isPresent(),
                        "overlay for INFRA_SCALE catalog " + catalogId);
            }
        }
    }
}
