package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudWatchLogsServiceTest {

    private CloudWatchLogsService logsService;
    private ScenarioStateEngine scenarioStateEngine;

    @BeforeEach
    void setUp() {
        logsService = new CloudWatchLogsService();
        scenarioStateEngine = new ScenarioStateEngine();
    }

    @Test
    void engine16HasTenPlusAppEvents() {
        GameStateService.SessionState session = session(16);
        logsService.ensureInitialized(session);
        List<LogEventRecord> events = session.logStore
                .get(LogSeedLibrary.GROUP_APP)
                .get(LogSeedLibrary.STREAM_APP);
        assertTrue(events.size() >= 10);
    }

    @Test
    void tailMatchesLogGroupContent() {
        GameStateService.SessionState session = session(2);
        String tail = logsService.tailForPath(session, "/var/log/application.log", 10);
        String legacy = logsService.legacyAppLogText(session);
        assertTrue(legacy.contains("Application process terminated"));
        assertTrue(tail.contains("Application process terminated"));
        assertTrue(tail.contains("Retry scheduler backing off"));
    }

    @Test
    void appendOnSystemctlRestart() {
        GameStateService.SessionState session = session(19);
        int before = session.logStore.getOrDefault(LogSeedLibrary.GROUP_APP, Map.of())
                .getOrDefault(LogSeedLibrary.STREAM_APP, List.of()).size();
        logsService.onAfterCommand(session, parse("systemctl restart app"), CommandResult.output("ok"));
        int after = session.logStore.get(LogSeedLibrary.GROUP_APP).get(LogSeedLibrary.STREAM_APP).size();
        assertEquals(before + 1, after);
        String last = session.logStore.get(LogSeedLibrary.GROUP_APP).get(LogSeedLibrary.STREAM_APP).get(after - 1).message();
        assertTrue(last.contains("Started app.service"));
    }

    @Test
    void filterEventsByPattern() {
        GameStateService.SessionState session = session(3);
        Map<String, Object> filtered = logsService.filterEvents(
                session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP, "No space", 50);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> events = (List<Map<String, Object>>) filtered.get("events");
        assertTrue(events.stream().anyMatch(e -> ((String) e.get("message")).contains("No space")));
    }

    @Test
    void listGroupsIncludesNginxAndApp() {
        GameStateService.SessionState session = session(9);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups = (List<Map<String, Object>>) logsService.listGroups(session).get("logGroups");
        assertTrue(groups.size() >= 3);
    }

    private GameStateService.SessionState session(int engineId) {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = engineId;
        session.scenarioId = engineId;
        session.serverState = scenarioStateEngine.createInitialState(engineId);
        logsService.ensureInitialized(session);
        return session;
    }

    private static ParsedCommand parse(String raw) {
        return new ParsedCommand(raw, List.of(raw.split(" ")), raw.split(" ")[0], false);
    }
}
