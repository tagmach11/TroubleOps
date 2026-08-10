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
        ReasoningAssessmentService svc = new ReasoningAssessmentService(library);

        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 15;
        session.engineId = 10;
        session.investigationTags.add("health");
        session.investigationTags.add("alb");

        var snap = svc.buildSnapshot(session);
        assertTrue((Boolean) snap.get("available"));
        assertEquals(66, snap.get("completenessPercent"));
        assertEquals("C", snap.get("grade"));
    }

    @Test
    void fullChainGradesA() {
        ScenarioReasoningLibrary library = new ScenarioReasoningLibrary();
        ReasoningAssessmentService svc = new ReasoningAssessmentService(library);

        GameStateService.SessionState session = new GameStateService.SessionState();
        session.scenarioId = 15;
        session.engineId = 10;
        session.investigationTags.addAll(Set.of("health", "alb", "nginx-conf"));

        var snap = svc.buildSnapshot(session);
        assertEquals(100, snap.get("completenessPercent"));
        assertEquals("A", snap.get("grade"));
    }
}
