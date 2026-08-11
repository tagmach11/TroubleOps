package com.cloudops.lab.simulation.timeline;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class IncidentTimelineService {

    private final ScenarioTimelineLibrary library;

    public IncidentTimelineService(ScenarioTimelineLibrary library) {
        this.library = library;
    }

    /** Advance simulated incident clock and emit due events (idempotent per event). */
    public void tick(GameStateService.SessionState session) {
        if (session.timelineEmitted == null) {
            session.timelineEmitted = new ArrayList<>();
        }
        if (session.timelineFeed == null) {
            session.timelineFeed = new ArrayList<>();
        }
        session.simulationMinute += 1;
        List<TimelineEventDef> defs = library.forCatalog(session.scenarioId, session.engineId);
        for (TimelineEventDef def : defs) {
            if (def.atMinute() > session.simulationMinute) {
                continue;
            }
            String key = def.atMinute() + "|" + def.channel() + "|" + def.message();
            if (session.timelineEmitted.contains(key)) {
                continue;
            }
            session.timelineEmitted.add(key);
            session.timelineFeed.add(format(def));
        }
    }

    public Map<String, Object> snapshot(GameStateService.SessionState session) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("simulationMinute", session.simulationMinute);
        m.put("events", session.timelineFeed != null ? List.copyOf(session.timelineFeed) : List.of());
        return m;
    }

    private static String format(TimelineEventDef def) {
        return "T+" + def.atMinute() + "m [" + def.channel() + "] " + def.message();
    }
}
