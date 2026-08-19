package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ScenarioPhase3CommandTests {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void scenario02_restartAppFixes502() {
        String sid = gameStateService.createSession(9);
        assertEquals("502", gameStateService.getSession(sid).serverState.getBrowserStatus());
        TrainingTestSupport.investigate(commandService, sid, 9);
        commandService.execute(sid, 9, "systemctl reset-failed app");
        TrainingTestSupport.verify(commandService, sid, 9);
        commandService.execute(sid, 9, "systemctl restart app");
        commandService.execute(sid, 9, "curl localhost");
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
        assertEquals("ok", gameStateService.getSession(sid).serverState.getBrowserStatus());
    }

    @Test
    void scenario03_truncateAndRestart() {
        String sid = gameStateService.createSession(10);
        TrainingTestSupport.investigate(commandService, sid, 10);
        commandService.execute(sid, 10, "truncate -s 0 /var/log/application.log");
        assertTrue(gameStateService.getSession(sid).serverState.getDiskUsagePercent() < 95);
        TrainingTestSupport.verify(commandService, sid, 10);
        commandService.execute(sid, 10, "systemctl restart nginx");
        TrainingTestSupport.verify(commandService, sid, 10);
        commandService.execute(sid, 10, "systemctl restart app");
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario04_restartLowersCpu() {
        String sid = gameStateService.createSession(11);
        TrainingTestSupport.investigate(commandService, sid, 11);
        commandService.execute(sid, 11, "config set max_pool_size 30");
        TrainingTestSupport.verify(commandService, sid, 11);
        commandService.execute(sid, 11, "systemctl restart app");
        assertTrue(gameStateService.getSession(sid).serverState.getCpuUsagePercent() < 80);
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario05_configProductionApi() {
        String sid = gameStateService.createSession(6);
        TrainingTestSupport.investigate(commandService, sid, 6);
        commandService.execute(sid, 6, "config set API_BASE_URL https://api.production.local");
        assertTrue(gameStateService.getSession(sid).serverState.isApiBaseUrlProduction());
        assertFalse(gameStateService.getSession(sid).serverState.isResolved());
        TrainingTestSupport.verify(commandService, sid, 6);
        commandService.execute(sid, 6, "systemctl restart app");
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }
}
