package com.cloudops.lab.simulation.timeline;

import com.cloudops.lab.simulation.observability.CatalogObservabilityOverlay;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ScenarioTimelineLibrary {

    private final Map<Integer, List<TimelineEventDef>> byEngine;

    public ScenarioTimelineLibrary() {
        byEngine = new LinkedHashMap<>();
        byEngine.put(1, List.of(
                ev(0, "pager", "ALERT: ELB TargetConnectionErrorCount > 0"),
                ev(2, "slack", "#incidents: customer reports site timeout"),
                ev(5, "change", "NOTE: No deploy in last 2h — likely config/network")));
        byEngine.put(10, List.of(
                ev(0, "pager", "ALERT: UnHealthyHostCount >= 1"),
                ev(1, "slack", "#incidents: intermittent 502 on /checkout"),
                ev(4, "change", "NOTE: nginx config touched in last deploy")));
        byEngine.put(15, List.of(
                ev(0, "pager", "ALERT: HTTP 5xx rate elevated"),
                ev(3, "slack", "#incidents: checkout API slow"),
                ev(6, "change", "DEPLOY: api-service v2.4.1 ~6m ago")));
        byEngine.put(19, List.of(
                ev(0, "pager", "ALERT: HTTPCode_ELB_502_Count"),
                ev(1, "slack", "#incidents: main page 502")));
        for (int e : new int[] {2, 3, 4, 5, 6, 7, 8, 9, 11, 12, 13, 14, 16, 17, 18, 20}) {
            byEngine.putIfAbsent(e, defaultOps(e));
        }
    }

    public List<TimelineEventDef> forEngine(int engineId) {
        return byEngine.getOrDefault(engineId, defaultOps(engineId));
    }

    public List<TimelineEventDef> forCatalog(int catalogId, int engineId) {
        List<TimelineEventDef> merged = CatalogObservabilityOverlay.mergeTimeline(catalogId, engineId, forEngine(engineId));
        return CatalogChangeLibrary.merge(catalogId, merged);
    }

    private static List<TimelineEventDef> defaultOps(int engineId) {
        return List.of(
                ev(0, "pager", "ALERT: Service degradation (engine " + engineId + ")"),
                ev(2, "slack", "#incidents: on-call acknowledged"),
                ev(5, "change", "NOTE: correlate metrics, logs, and recent changes"));
    }

    private static TimelineEventDef ev(int min, String ch, String msg) {
        return new TimelineEventDef(min, ch, msg);
    }
}
