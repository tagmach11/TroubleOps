package com.cloudops.lab.security;

import java.io.Serializable;

/** Binds a server-issued game session to the browser HttpSession (anonymous, no login). */
public final class GameSessionBinding implements Serializable {

    public static final String SESSION_ATTRIBUTE = "cloudops.gameBinding";

    private final String sessionId;
    private final int scenarioId;

    public GameSessionBinding(String sessionId, int scenarioId) {
        this.sessionId = sessionId;
        this.scenarioId = scenarioId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public int getScenarioId() {
        return scenarioId;
    }
}
