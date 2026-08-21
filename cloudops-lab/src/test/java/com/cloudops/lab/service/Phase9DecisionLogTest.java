package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.simulation.decision.DecisionEventKind;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase9DecisionLogTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void blindFixRecordedAsBlocked() {
        String sid = gameStateService.createSession(16);
        commandService.execute(sid, 16, "sg allow 80");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertFalse(session.decisionEvents.isEmpty());
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.kind == DecisionEventKind.BLOCKED));
        assertFalse(session.unnecessaryAssumptions.isEmpty());
    }

    @Test
    void investigateAndFixPathMetrics() {
        String sid = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sid, 16);

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertNotNull(session.firstInvestigationWallMs);
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.kind == DecisionEventKind.INVESTIGATE));
        assertFalse(session.tagsCollectedOrder.isEmpty());

        commandService.execute(sid, 16, "sg allow 80");
        TrainingTestSupport.verify(commandService, sid, 16);
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.kind == DecisionEventKind.FIX));
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.kind == DecisionEventKind.VERIFY));
    }

    @Test
    void compoundFixRecordsEachCommand() {
        String sid = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sid, 16);

        commandService.execute(sid, 16, "sg allow 80");
        TrainingTestSupport.verify(commandService, sid, 16);
        commandService.execute(sid, 16, "nacl allow 80");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        long fixCount = session.decisionEvents.stream()
                .filter(e -> e.kind == DecisionEventKind.FIX)
                .count();
        assertEquals(2, fixCount);
        assertNotNull(session.firstFixWallMs);
    }

    @Test
    void hypothesisRecordedAsHypothesisKind() {
        String sid = gameStateService.createSession(9);
        commandService.execute(sid, 9, "hypothesis add nginx upstream misconfigured");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertTrue(session.decisionEvents.stream().anyMatch(e -> e.kind == DecisionEventKind.HYPOTHESIS));
        assertTrue(session.playerHypotheses.stream().anyMatch(h -> h.contains("nginx")));
    }
}
