package com.cloudops.lab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cloudops.security")
public class CloudOpsSecurityProperties {

    /** Max terminal API calls per client IP per minute. */
    private int terminalRateLimitPerMinute = 120;

    /** Max game state polls per client IP per minute. */
    private int stateRateLimitPerMinute = 240;

    /** Max simulated game sessions stored in memory. */
    private int maxSessions = 4000;

    /** Max concurrent sessions per IP. */
    private int maxSessionsPerIp = 25;

    /** Discard idle sessions after this many hours. */
    private int sessionTtlHours = 8;

    /** Max characters in one terminal command (before chaining split). */
    private int maxCommandLength = 512;

    /** Max segments in one {@code &&} chain. */
    private int maxCommandChainLength = 8;

    public int getTerminalRateLimitPerMinute() {
        return terminalRateLimitPerMinute;
    }

    public void setTerminalRateLimitPerMinute(int terminalRateLimitPerMinute) {
        this.terminalRateLimitPerMinute = terminalRateLimitPerMinute;
    }

    public int getStateRateLimitPerMinute() {
        return stateRateLimitPerMinute;
    }

    public void setStateRateLimitPerMinute(int stateRateLimitPerMinute) {
        this.stateRateLimitPerMinute = stateRateLimitPerMinute;
    }

    public int getMaxSessions() {
        return maxSessions;
    }

    public void setMaxSessions(int maxSessions) {
        this.maxSessions = maxSessions;
    }

    public int getMaxSessionsPerIp() {
        return maxSessionsPerIp;
    }

    public void setMaxSessionsPerIp(int maxSessionsPerIp) {
        this.maxSessionsPerIp = maxSessionsPerIp;
    }

    public int getSessionTtlHours() {
        return sessionTtlHours;
    }

    public void setSessionTtlHours(int sessionTtlHours) {
        this.sessionTtlHours = sessionTtlHours;
    }

    public int getMaxCommandLength() {
        return maxCommandLength;
    }

    public void setMaxCommandLength(int maxCommandLength) {
        this.maxCommandLength = maxCommandLength;
    }

    public int getMaxCommandChainLength() {
        return maxCommandChainLength;
    }

    public void setMaxCommandChainLength(int maxCommandChainLength) {
        this.maxCommandChainLength = maxCommandChainLength;
    }
}
