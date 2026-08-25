package com.cloudops.lab.service;

import com.cloudops.lab.simulation.decision.EvidencePresentationService;
import com.cloudops.lab.simulation.decision.PathComparisonService;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase11PathComparisonTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Autowired
    EvidencePresentationService evidencePresentationService;

    @Autowired
    PathComparisonService pathComparisonService;

    /** Catalog #9 → engine 2 (502). Recommended first layer: EDGE. */
    @Test
    void engine2_networkFirstRaisesNoiseAndWrongLayerFlag() {
        String sid = gameStateService.createSession(9);
        var result = commandService.execute(sid, 9, "curl-test");
        assertTrue(result.getOutput().contains("[Evidence]"));

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertEquals("NETWORK", session.firstLayerExamined);
        assertTrue(session.evidenceNoiseRatio >= 0.6);
        assertTrue((Boolean) evidencePresentationService.buildSnapshot(session).get("wrongLayerFirst"));
    }

    @Test
    void engine2_edgeFirstAlignsWithRecommendedLayer() {
        String sid = gameStateService.createSession(9);
        commandService.execute(sid, 9, "aws elbv2 describe-target-health");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertEquals("EDGE", session.firstLayerExamined);
        assertEquals(0.25, session.evidenceNoiseRatio, 0.01);
        assertFalse((Boolean) evidencePresentationService.buildSnapshot(session).get("wrongLayerFirst"));
    }

    @Test
    void topCommandMarkedMisleadingForNonCpuEngine() {
        String sid = gameStateService.createSession(9);
        var result = commandService.execute(sid, 9, "top");
        assertTrue(result.getOutput().contains("dead-end"));

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertTrue(session.lastCommandMisleading);
        assertEquals("misleading", session.lastEvidenceQuality);
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.misleading));
    }

    @Test
    void pathComparisonSnapshotAfterInvestigation() {
        String sid = gameStateService.createSession(9);
        commandService.execute(sid, 9, "curl-test");
        TrainingTestSupport.investigate(commandService, sid, 9);

        Map<String, Object> comparison = pathComparisonService.buildComparison(gameStateService.getSession(sid));
        assertEquals(Boolean.TRUE, comparison.get("available"));
        assertEquals("EDGE", comparison.get("recommendedFirstLayer"));
        assertEquals("NETWORK", comparison.get("playerFirstLayer"));
        assertEquals(Boolean.TRUE, comparison.get("wrongLayerFirst"));
        assertNotNull(comparison.get("idealSteps"));
        assertNotNull(comparison.get("playerInvestigations"));
    }

    @Test
    void pathComparisonIncludedAfterResolve() {
        String sid = gameStateService.createSession(9);
        commandService.execute(sid, 9, "aws elbv2 describe-target-health");
        TrainingTestSupport.investigate(commandService, sid, 9);
        commandService.execute(sid, 9, "systemctl reset-failed app");
        TrainingTestSupport.verify(commandService, sid, 9);
        commandService.execute(sid, 9, "systemctl restart app");
        commandService.execute(sid, 9, "curl localhost");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertTrue(session.serverState.isResolved());

        Map<String, Object> comparison = pathComparisonService.buildComparison(session);
        assertEquals(Boolean.TRUE, comparison.get("available"));
        assertFalse((Boolean) comparison.get("wrongLayerFirst"));
        assertTrue(comparison.get("message").toString().contains("aligns")
                || ((Boolean) comparison.get("earlyFixAttempt")) == false);
    }
}
