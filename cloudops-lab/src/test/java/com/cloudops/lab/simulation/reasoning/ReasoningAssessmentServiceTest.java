package com.cloudops.lab.simulation.reasoning;

import com.cloudops.lab.service.GameStateService;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReasoningAssessmentServiceTest {

    @Test
    void completenessReflectsInvestigationTags() {
        ScenarioReasoningLibrary library = new ScenarioReasoningLibrary();
        HypothesisWorkbenchService workbench = new HypothesisWorkbenchService(library);
        ReasoningAssessmentService svc = new ReasoningAssessmentService(library, workbench);

        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 15;
        session.engineId = 10;
        session.serverState = new com.cloudops.lab.model.ServerState();
        session.investigationTags.add("health");
        session.investigationTags.add("alb");

        var snap = svc.buildSnapshot(session);
        assertTrue((Boolean) snap.get("available"));
        assertEquals(66, snap.get("stepCompletenessPercent"));
        assertEquals(15, snap.get("hypothesisDisciplineBonus"));
        assertEquals(81, snap.get("completenessPercent"));
        assertEquals("B", snap.get("grade"));
    }

    @Test
    void fullChainGradesA() {
        ScenarioReasoningLibrary library = new ScenarioReasoningLibrary();
        HypothesisWorkbenchService workbench = new HypothesisWorkbenchService(library);
        ReasoningAssessmentService svc = new ReasoningAssessmentService(library, workbench);

        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 15;
        session.engineId = 10;
        session.serverState = new com.cloudops.lab.model.ServerState();
        session.investigationTags.addAll(Set.of("health", "alb", "nginx-conf"));

        var snap = svc.buildSnapshot(session);
        assertEquals(100, snap.get("completenessPercent"));
        assertEquals("A", snap.get("grade"));
    }

    @Test
    void realWorldPatternHiddenUntilHintL2() {
        ScenarioReasoningLibrary library = new ScenarioReasoningLibrary();
        HypothesisWorkbenchService workbench = new HypothesisWorkbenchService(library);
        ReasoningAssessmentService svc = new ReasoningAssessmentService(library, workbench);

        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 15;
        session.engineId = 10;
        session.serverState = new com.cloudops.lab.model.ServerState();
        session.hintsUsed = 1;

        var snap = svc.buildSnapshot(session);
        assertEquals(false, snap.get("realWorldPatternRevealed"));
        assertTrue(!snap.containsKey("realWorldPattern"));

        session.hintsUsed = 2;
        snap = svc.buildSnapshot(session);
        assertEquals(true, snap.get("realWorldPatternRevealed"));
        assertTrue(snap.containsKey("realWorldPattern"));
    }
}
