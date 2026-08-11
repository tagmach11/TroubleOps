package com.cloudops.lab.model;

/**
 * Internal result from virtual command execution.
 */
public class CommandResult {

    private final String output;
    private final boolean stateChanged;
    private final int scoreDelta;
    private final CommandKind kind;
    private final String investigationTag;

    public CommandResult(String output, boolean stateChanged, int scoreDelta, CommandKind kind) {
        this(output, stateChanged, scoreDelta, kind, null);
    }

    public CommandResult(String output, boolean stateChanged, int scoreDelta, CommandKind kind,
                         String investigationTag) {
        this.output = output;
        this.stateChanged = stateChanged;
        this.scoreDelta = scoreDelta;
        this.kind = kind;
        this.investigationTag = investigationTag;
    }

    public static CommandResult output(String text) {
        return new CommandResult(text, false, 0, CommandKind.INVESTIGATION);
    }

    public static CommandResult meta(String text) {
        return new CommandResult(text, false, 0, CommandKind.META);
    }

    public static CommandResult unknown(String text, int scoreDelta) {
        return new CommandResult(text, false, scoreDelta, CommandKind.UNKNOWN);
    }

    public String getOutput() {
        return output;
    }

    public boolean isStateChanged() {
        return stateChanged;
    }

    public int getScoreDelta() {
        return scoreDelta;
    }

    public CommandKind getKind() {
        return kind;
    }

    public String getInvestigationTag() {
        return investigationTag;
    }

    public enum CommandKind {
        META, INVESTIGATION, RESOLUTION, UNKNOWN, DANGEROUS
    }
}
