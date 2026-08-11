package com.cloudops.lab.service;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.ServerState;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

@Service
public class ScoreService {

    public int applyDelta(GameStateService.SessionState session, int delta) {
        if (delta == 0) {
            return 0;
        }
        session.score = Math.max(0, session.score + delta);
        return delta;
    }

    public int penalizeUnknown(GameStateService.SessionState session) {
        return applyDelta(session, -5);
    }

    public int penalizeRepeat(GameStateService.SessionState session, String commandKey) {
        if (commandKey.equals(session.lastCommandKey)) {
            session.repeatCount++;
            if (session.repeatCount >= 3) {
                return applyDelta(session, -10);
            }
            return 0;
        }
        session.lastCommandKey = commandKey;
        session.repeatCount = 1;
        return 0;
    }

    public int penalizeDangerous(GameStateService.SessionState session) {
        return applyDelta(session, -30);
    }

    public void recordInvestigation(GameStateService.SessionState session, CommandResult result) {
        if (result.getInvestigationTag() != null && !result.getInvestigationTag().isBlank()) {
            recordTag(session, result.getInvestigationTag());
        }
        if (result.getKind() == CommandResult.CommandKind.RESOLUTION) {
            session.performedResolution = true;
        }
    }

    public void recordTag(GameStateService.SessionState session, String tag) {
        if (tag == null || tag.isBlank()) {
            return;
        }
        if (session.investigationTags == null) {
            session.investigationTags = new LinkedHashSet<>();
        }
        session.investigationTags.add(tag);
    }
}
