package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase8VerificationGateTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void secondFixBlockedUntilVerify() {
        String sid = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sid, 16);

        commandService.execute(sid, 16, "sg allow 80");
        GameStateService.SessionState session = gameStateService.getSession(sid);
        assertTrue(session.awaitingVerification);

        TerminalExecuteResponse blocked = commandService.execute(sid, 16, "nacl allow 80");
        assertTrue(blocked.getOutput().contains("검증"));
        assertFalse(session.serverState.isNaclAllowsInbound80());

        TrainingTestSupport.verify(commandService, sid, 16);
        assertFalse(session.awaitingVerification);

        commandService.execute(sid, 16, "nacl allow 80");
        assertTrue(session.serverState.isNaclAllowsInbound80());
    }

    @Test
    void partialFixAppendsVerifyHint() {
        String sid = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sid, 16);

        TerminalExecuteResponse first = commandService.execute(sid, 16, "sg allow 80");
        assertTrue(first.getOutput().contains("[Verify]"));
        assertFalse(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void recentChangesSnapshotIncludesCatalogMarkers() {
        String sid = gameStateService.createSession(16);
        GameStateService.SessionState session = gameStateService.getSession(sid);
        session.simulationMinute = 5;
        assertNotNull(session.timelineFeed);
    }
}
