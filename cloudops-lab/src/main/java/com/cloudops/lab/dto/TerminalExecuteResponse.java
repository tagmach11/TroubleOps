package com.cloudops.lab.dto;

import java.util.Map;

public class TerminalExecuteResponse {

    private boolean success;
    private String output;
    private boolean stateChanged;
    private int scoreDelta;
    private String browserStatus;
    private Map<String, Object> metrics;
    private boolean resolved;
    private boolean newlyResolved;
    private String message;
    private int currentScore;

    public static TerminalExecuteResponse ok(String output) {
        TerminalExecuteResponse r = new TerminalExecuteResponse();
        r.success = true;
        r.output = output;
        r.stateChanged = false;
        r.scoreDelta = 0;
        return r;
    }

    public static TerminalExecuteResponse fail(String output) {
        TerminalExecuteResponse r = new TerminalExecuteResponse();
        r.success = false;
        r.output = output;
        r.stateChanged = false;
        r.scoreDelta = 0;
        return r;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public boolean isStateChanged() {
        return stateChanged;
    }

    public void setStateChanged(boolean stateChanged) {
        this.stateChanged = stateChanged;
    }

    public int getScoreDelta() {
        return scoreDelta;
    }

    public void setScoreDelta(int scoreDelta) {
        this.scoreDelta = scoreDelta;
    }

    public String getBrowserStatus() {
        return browserStatus;
    }

    public void setBrowserStatus(String browserStatus) {
        this.browserStatus = browserStatus;
    }

    public Map<String, Object> getMetrics() {
        return metrics;
    }

    public void setMetrics(Map<String, Object> metrics) {
        this.metrics = metrics;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public boolean isNewlyResolved() {
        return newlyResolved;
    }

    public void setNewlyResolved(boolean newlyResolved) {
        this.newlyResolved = newlyResolved;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getCurrentScore() {
        return currentScore;
    }

    public void setCurrentScore(int currentScore) {
        this.currentScore = currentScore;
    }
}
