package com.cloudops.lab.simulation.timeline;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RecentChangesService {

    public Map<String, Object> snapshot(GameStateService.SessionState session) {
        List<Map<String, Object>> changes = new ArrayList<>();

        if (session.timelineFeed != null) {
            for (String line : session.timelineFeed) {
                if (line.contains("[change]") || line.contains("DEPLOY:") || line.contains("CHANGE:")
                        || line.contains("NOTE:")) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("label", line);
                    changes.add(row);
                }
            }
        }

        for (Map<String, Object> row : CatalogChangeLibrary.recentChangesFor(
                session.scenarioId, session.simulationMinute)) {
            if (changes.stream().noneMatch(c -> row.get("label").equals(c.get("label")))) {
                changes.add(row);
            }
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("changes", changes);
        body.put("simulationMinute", session.simulationMinute);
        return body;
    }
}
