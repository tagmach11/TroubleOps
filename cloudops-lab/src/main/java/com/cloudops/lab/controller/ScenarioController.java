package com.cloudops.lab.controller;

import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.model.Scenario;
import com.cloudops.lab.service.ProgressService;
import com.cloudops.lab.service.ScenarioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/scenarios")
public class ScenarioController {

    private final ScenarioService scenarioService;
    private final ProgressService progressService;

    public ScenarioController(ScenarioService scenarioService, ProgressService progressService) {
        this.scenarioService = scenarioService;
        this.progressService = progressService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getScenario(@PathVariable int id) {
        if (id < 1 || id > ScenarioCatalog.totalCount()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Scenario s = scenarioService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Map<String, Object> body = new HashMap<>();
        body.put("id", s.getId());
        body.put("title", s.getTitle());
        body.put("severity", s.getSeverity());
        body.put("customerReport", s.getCustomerReport());
        body.put("serviceName", s.getServiceName());
        body.put("browserSymptom", s.getBrowserSymptom());
        body.put("difficultyStars", s.difficultyStars());
        body.put("unlocked", progressService.isUnlocked(id));
        body.put("completed", progressService.isCompleted(id));
        return ResponseEntity.ok(body);
    }
}
