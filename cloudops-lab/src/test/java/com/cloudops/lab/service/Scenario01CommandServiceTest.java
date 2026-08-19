package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Scenario01CommandServiceTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void scenario01_blindFixBlockedUntilInvestigation() {
        String sessionId = gameStateService.createSession(16);
        var blocked = commandService.execute(sessionId, 16, "sg allow 80");
        assertFalse(blocked.isResolved());
        assertTrue(blocked.getOutput().contains("원인 파악"));
        assertFalse(gameStateService.getSession(sessionId).serverState.isPort80Open());
    }

    @Test
    void scenario01_compoundNetworkFix() {
        String sessionId = gameStateService.createSession(16);
        TrainingTestSupport.investigate(commandService, sessionId, 16);

        commandService.execute(sessionId, 16, "sg allow 80");
        TrainingTestSupport.verify(commandService, sessionId, 16);
        commandService.execute(sessionId, 16, "nacl allow 80");
        TrainingTestSupport.verify(commandService, sessionId, 16);
        commandService.execute(sessionId, 16, "route add igw-public");
        TrainingTestSupport.verify(commandService, sessionId, 16);
        TerminalExecuteResponse fix = commandService.execute(sessionId, 16, "ec2 assign-public-ip");

        assertTrue(fix.isResolved());
        assertEquals("ok", fix.getBrowserStatus());
        assertTrue(gameStateService.getSession(sessionId).serverState.isExternalHttpPathOpen());
    }
}
