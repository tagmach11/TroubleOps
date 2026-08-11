package com.cloudops.lab.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Normalized virtual command (never executed on a real shell).
 */
public class ParsedCommand {

    private final String raw;
    private final List<String> tokens;
    private final String root;
    private final boolean aliasApplied;

    public ParsedCommand(String raw, List<String> tokens, String root, boolean aliasApplied) {
        this.raw = raw;
        this.tokens = List.copyOf(tokens);
        this.root = root;
        this.aliasApplied = aliasApplied;
    }

    public static ParsedCommand empty() {
        return new ParsedCommand("", List.of(), "", false);
    }

    public boolean isEmpty() {
        return tokens.isEmpty();
    }

    public String getRaw() {
        return raw;
    }

    public List<String> getTokens() {
        return tokens;
    }

    public String getRoot() {
        return root;
    }

    public boolean isAliasApplied() {
        return aliasApplied;
    }

    public Optional<String> arg(int index) {
        int ti = index + 1;
        if (ti >= tokens.size()) {
            return Optional.empty();
        }
        return Optional.of(tokens.get(ti));
    }

    public String joinedFrom(int tokenIndex) {
        if (tokenIndex >= tokens.size()) {
            return "";
        }
        return String.join(" ", tokens.subList(tokenIndex, tokens.size()));
    }

    public boolean hasTokenIgnoreCase(String value) {
        for (String t : tokens) {
            if (t.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    /** e.g. aws ec2 describe-security-groups → [ec2, describe-security-groups] */
    public List<String> awsTail() {
        if (!"aws".equals(root) || tokens.size() < 2) {
            return List.of();
        }
        return new ArrayList<>(tokens.subList(1, tokens.size()));
    }

    public String awsPathKey() {
        return String.join(" ", awsTail()).toLowerCase(Locale.ROOT);
    }

    /** Service + operation only, e.g. {@code cloudwatch get-metric-data}. */
    public String awsServiceOperationKey() {
        List<String> tail = awsTail();
        if (tail.isEmpty()) {
            return "";
        }
        if (tail.size() == 1) {
            return tail.get(0).toLowerCase(Locale.ROOT);
        }
        return (tail.get(0) + " " + tail.get(1)).toLowerCase(Locale.ROOT);
    }

    public String canonicalKey() {
        if ("aws".equals(root)) {
            return "aws " + awsPathKey();
        }
        return String.join(" ", tokens).toLowerCase(Locale.ROOT);
    }

    public boolean rootIs(String name) {
        return root.equalsIgnoreCase(name);
    }

    public List<String> tail() {
        if (tokens.size() <= 1) {
            return Collections.emptyList();
        }
        return tokens.subList(1, tokens.size());
    }
}
