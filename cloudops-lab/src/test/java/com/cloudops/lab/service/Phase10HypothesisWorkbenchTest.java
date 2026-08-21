package com.cloudops.lab.service;

import com.cloudops.lab.simulation.reasoning.CompetingHypothesisTemplates;
import com.cloudops.lab.simulation.reasoning.HypothesisState;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase10HypothesisWorkbenchTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void allEnginesHaveAtLeastThreeHypotheses() {
        for (int engine = 1; engine <= 20; engine++) {
            assertTrue(CompetingHypothesisTemplates.forEngine(engine).size() >= 3,
                    "engine " + engine + " needs ≥3 hypotheses");
        }
    }

    @Test
    void catalog13_dbAuthTagRulesOutNetworkHypothesis() {
        String sid = gameStateService.createSession(13);
        commandService.execute(sid, 13, "mysql-connect-test");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertEquals(HypothesisState.RULED_OUT,
                session.hypothesisStates.get("network-db"));
    }

    @Test
    void catalog10_diskTagRulesOutAppOnlyHypothesis() {
        String sid = gameStateService.createSession(10);
        commandService.execute(sid, 10, "df -h");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertEquals(HypothesisState.RULED_OUT,
                session.hypothesisStates.get("app-only"));
    }

    @Test
    void catalog16_sgTagRulesOutAppDownHypothesis() {
        String sid = gameStateService.createSession(16);
        commandService.execute(sid, 16, "check-sg");

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertEquals(HypothesisState.RULED_OUT,
                session.hypothesisStates.get("app-down"));
    }

    @Test
    void hypothesisListFocusAndManualRuleOut() {
        String sid = gameStateService.createSession(7);
        var list = commandService.execute(sid, 7, "hypothesis list");
        assertTrue(list.getOutput().contains("nginx-upstream"));

        var focus = commandService.execute(sid, 7, "hypothesis focus app-down");
        assertTrue(focus.getOutput().contains("Focused hypothesis"));
        assertEquals("app-down", gameStateService.getSession(sid).focusedHypothesisId);

        var ruleOut = commandService.execute(sid, 7, "hypothesis rule-out app-down --reason app responds on 8080");
        assertTrue(ruleOut.getOutput().contains("Ruled out"));
        assertEquals(HypothesisState.RULED_OUT,
                gameStateService.getSession(sid).hypothesisStates.get("app-down"));
    }

    @Test
    void hypothesisDisciplineBonusWhenRulingOutWrongCauses() {
        String sid = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sid, 16);

        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertTrue(session.hypothesisStates.get("app-down") == HypothesisState.RULED_OUT);
        assertTrue(session.hypothesisStates.get("dns-stale") == HypothesisState.RULED_OUT
                || session.hypothesisStates.get("network") == HypothesisState.SUPPORTED);
    }
}
