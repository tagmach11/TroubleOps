package com.cloudops.lab.controller;

import com.cloudops.lab.security.GameSessionSecurityService;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import com.cloudops.lab.service.ScenarioLogService;
import com.cloudops.lab.service.ScenarioPresentationService;
import com.cloudops.lab.simulation.reasoning.ReasoningAssessmentService;
import com.cloudops.lab.simulation.timeline.IncidentTimelineService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameStateController {

    private final MonitoringService monitoringService;
    private final ScenarioLogService scenarioLogService;
    private final ScenarioPresentationService scenarioPresentationService;
    private final GameSessionSecurityService gameSessionSecurity;
    private final ReasoningAssessmentService reasoningAssessmentService;
    private final IncidentTimelineService incidentTimelineService;

    public GameStateController(MonitoringService monitoringService,
                               ScenarioLogService scenarioLogService,
                               ScenarioPresentationService scenarioPresentationService,
                               GameSessionSecurityService gameSessionSecurity,
                               ReasoningAssessmentService reasoningAssessmentService,
                               IncidentTimelineService incidentTimelineService) {
        this.monitoringService = monitoringService;
        this.scenarioLogService = scenarioLogService;
        this.scenarioPresentationService = scenarioPresentationService;
        this.gameSessionSecurity = gameSessionSecurity;
        this.reasoningAssessmentService = reasoningAssessmentService;
        this.incidentTimelineService = incidentTimelineService;
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> state(HttpServletRequest httpRequest,
            @RequestParam String sessionId,
            @RequestParam int scenarioId) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeStatePoll(
                httpRequest, sessionId, scenarioId);
        int engineId = session.engineId;
        Map<String, Object> body = new HashMap<>(monitoringService.buildSnapshot(engineId, session.serverState));
        body.put("logs", String.join("\n", scenarioLogService.linesForScenario(engineId, session.serverState)));
        body.put("score", session.score);
        body.put("catalogScenarioId", session.scenarioId);
        body.put("ui", scenarioPresentationService.buildUiState(engineId, session.serverState));
        body.put("reasoning", reasoningAssessmentService.buildSnapshot(session));
        body.put("timeline", incidentTimelineService.snapshot(session));
        return ResponseEntity.ok(body);
    }
}
