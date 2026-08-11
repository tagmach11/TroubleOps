package com.cloudops.lab.service;

import com.cloudops.lab.service.GameStateService.SessionState;
import com.cloudops.lab.simulation.observability.CloudWatchLogsService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Legacy flat log lines — delegates to {@link CloudWatchLogsService} (Phase 3).
 */
@Service
public class ScenarioLogService {

    private final CloudWatchLogsService cloudWatchLogsService;

    public ScenarioLogService(CloudWatchLogsService cloudWatchLogsService) {
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public List<String> linesForScenario(int scenarioId, SessionState session) {
        return List.of(cloudWatchLogsService.legacyAppLogText(session).split("\n"));
    }
}
