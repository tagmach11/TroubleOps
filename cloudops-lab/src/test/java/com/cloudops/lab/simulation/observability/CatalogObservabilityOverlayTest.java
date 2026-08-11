package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogObservabilityOverlayTest {

    @Test
    void infraScaleCatalogHasDistinctDashboard() {
        DashboardDefinitionRegistry.DashboardDefinition base =
                DashboardDefinitionRegistry.forEngine(10);
        DashboardDefinitionRegistry.DashboardDefinition overlay =
                CatalogObservabilityOverlay.applyDashboard(31, base);

        assertEquals("Shop-ALB-Partial", overlay.dashboardName());
        assertTrue(overlay.description().contains("nginx upstream"));
    }

    @Test
    void appendLogsAddsCatalogNarrative() {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 33;
        session.engineId = 15;
        session.serverState = new com.cloudops.lab.model.ServerState();

        CloudWatchLogsService logs = new CloudWatchLogsService();
        logs.ensureInitialized(session);

        List<com.cloudops.lab.simulation.observability.LogEventRecord> appEvents =
                session.logStore.get(LogSeedLibrary.GROUP_APP).get(LogSeedLibrary.STREAM_APP);
        assertTrue(appEvents.stream()
                .anyMatch(e -> e.message().contains("5xx rate 18%")));
    }

    @Test
    void mergeTimelineAddsCatalogEvents() {
        var engine = List.of(new com.cloudops.lab.simulation.timeline.TimelineEventDef(
                0, "pager", "engine default"));
        var merged = CatalogObservabilityOverlay.mergeTimeline(47, 20, engine);
        assertTrue(merged.size() >= 2);
        assertTrue(merged.stream().anyMatch(e -> e.message().contains("14:03 신고")));
    }
}
