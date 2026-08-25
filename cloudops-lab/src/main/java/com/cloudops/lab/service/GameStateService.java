package com.cloudops.lab.service;

import com.cloudops.lab.config.CloudOpsSecurityProperties;
import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.simulation.reasoning.HypothesisState;
import com.cloudops.lab.simulation.observability.InsightsQueryJob;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class GameStateService {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$");

    private final ScenarioStateEngine scenarioStateEngine;
    private final CloudOpsSecurityProperties securityProperties;
    private final Map<String, SessionState> sessions = new ConcurrentHashMap<>();

    public GameStateService(ScenarioStateEngine scenarioStateEngine,
                            CloudOpsSecurityProperties securityProperties) {
        this.scenarioStateEngine = scenarioStateEngine;
        this.securityProperties = securityProperties;
    }

    public String createSession(int scenarioId) {
        return createSession(scenarioId, "test");
    }

    public String createSession(int scenarioId, String clientIp) {
        validateScenarioId(scenarioId);
        purgeExpiredSessions();
        enforceGlobalSessionCap();
        enforcePerIpCap(clientIp);
        String sessionId = UUID.randomUUID().toString();
        SessionState state = newSession(scenarioId);
        state.clientIp = clientIp != null ? clientIp : "unknown";
        sessions.put(sessionId, state);
        return sessionId;
    }

    public SessionState requireSession(String sessionId, int scenarioId) {
        validateScenarioId(scenarioId);
        if (sessionId == null || sessionId.isBlank() || !isValidSessionId(sessionId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "유효하지 않은 sessionId입니다.");
        }
        SessionState state = sessions.get(sessionId);
        if (state == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "만료되었거나 존재하지 않는 게임 세션입니다.");
        }
        if (state.scenarioId != scenarioId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "시나리오 ID가 세션과 일치하지 않습니다.");
        }
        state.lastAccessAt = System.currentTimeMillis();
        return state;
    }

    public SessionState getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    private SessionState newSession(int scenarioId) {
        SessionState s = new SessionState();
        s.scenarioId = scenarioId;
        s.engineId = ScenarioCatalog.engineId(scenarioId);
        s.score = 1000;
        s.serverState = scenarioStateEngine.createInitialState(s.engineId);
        s.lastAccessAt = System.currentTimeMillis();
        return s;
    }

    public void afterStateChange(SessionState session) {
        scenarioStateEngine.refreshDerivedState(session.engineId, session.serverState);
        if (!session.serverState.isResolved()) {
            scenarioStateEngine.evaluateResolution(session.engineId, session.serverState);
        }
    }

    private static void validateScenarioId(int scenarioId) {
        if (scenarioId < 1 || scenarioId > ScenarioCatalog.totalCount()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "존재하지 않는 시나리오입니다.");
        }
    }

    private static boolean isValidSessionId(String sessionId) {
        return UUID_PATTERN.matcher(sessionId.trim()).matches();
    }

    private void purgeExpiredSessions() {
        long ttlMs = securityProperties.getSessionTtlHours() * 3600_000L;
        long cutoff = System.currentTimeMillis() - ttlMs;
        sessions.entrySet().removeIf(e -> e.getValue().lastAccessAt < cutoff);
    }

    private void enforceGlobalSessionCap() {
        int max = securityProperties.getMaxSessions();
        if (sessions.size() < max) {
            return;
        }
        List<Map.Entry<String, SessionState>> oldest = new ArrayList<>(sessions.entrySet());
        oldest.sort(Comparator.comparingLong(e -> e.getValue().lastAccessAt));
        int remove = sessions.size() - max + 1;
        for (int i = 0; i < remove && i < oldest.size(); i++) {
            sessions.remove(oldest.get(i).getKey());
        }
    }

    private void enforcePerIpCap(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return;
        }
        int max = securityProperties.getMaxSessionsPerIp();
        long count = sessions.values().stream().filter(s -> clientIp.equals(s.clientIp)).count();
        if (count >= max) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "동시에 열 수 있는 게임 세션이 많습니다. 기존 탭을 닫거나 잠시 후 다시 시도하세요.");
        }
    }

    public static class SessionState {
        /** Catalog / UI scenario id (1–50) */
        public int scenarioId;
        /** Simulation engine profile id */
        public int engineId;
        public int score = 1000;
        public int commandCount;
        public int hintsUsed;
        public long startedAt = System.currentTimeMillis();
        public long lastAccessAt = System.currentTimeMillis();
        public String clientIp;
        public ServerState serverState;
        public String lastCommandKey;
        public int repeatCount;
        public Set<String> investigationTags = new LinkedHashSet<>();
        public boolean performedResolution;
        /** Simulated incident clock (minutes). */
        public int simulationMinute;
        public List<String> timelineFeed = new ArrayList<>();
        public List<String> timelineEmitted = new ArrayList<>();
        public List<String> playerHypotheses = new ArrayList<>();
        /** Phase 10: structured hypothesis workbench. */
        public Map<String, HypothesisState> hypothesisStates = new LinkedHashMap<>();
        public Map<String, String> hypothesisRuleOutReasons = new LinkedHashMap<>();
        public Map<String, String> customHypothesisLabels = new LinkedHashMap<>();
        public String focusedHypothesisId;
        public int customHypothesisCounter;
        /** Simulation minute when incident was resolved (-1 = not yet). */
        public int resolvedAtSimulationMinute = -1;
        /** Last evaluated alarm state per alarm name (transition detection). */
        public Map<String, String> lastAlarmStates = new LinkedHashMap<>();
        /** Ring buffer of alarm state transitions (max 20). */
        public List<Map<String, Object>> alarmHistory = new ArrayList<>();
        /** CloudWatch Logs store: group → stream → events. */
        public boolean logsInitialized;
        public Map<String, Map<String, List<com.cloudops.lab.simulation.observability.LogEventRecord>>> logStore =
                new LinkedHashMap<>();
        public long nextLogEventId = 1;
        /** CloudWatch Logs Insights async jobs by queryId. */
        public Map<String, InsightsQueryJob> insightQueries = new LinkedHashMap<>();
        /** Phase 8: verify between consecutive fix commands. */
        public boolean awaitingVerification;
        public int fixStepsApplied;
        public int verificationsPerformed;
        public int lastFixSimulationMinute = -1;
        /** Phase 9: append-only troubleshooting decision log. */
        public List<com.cloudops.lab.simulation.decision.DecisionEvent> decisionEvents = new ArrayList<>();
        public List<String> tagsCollectedOrder = new ArrayList<>();
        public List<String> unnecessaryAssumptions = new ArrayList<>();
        public Long firstInvestigationWallMs;
        public Long firstFixWallMs;
        /** Phase 11: choice-sensitive evidence. */
        public String firstLayerExamined;
        public Set<String> layersExamined = new LinkedHashSet<>();
        public boolean layerEffectsApplied;
        public double evidenceNoiseRatio = 0.25;
        public String lastEvidenceQuality;
        public boolean lastCommandMisleading;
    }
}
