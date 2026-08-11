package com.cloudops.lab.service;

import com.cloudops.lab.model.Scenario;
import com.cloudops.lab.scenario.ScenarioCatalog;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ScenarioService {

    private final List<Scenario> scenarios;

    public ScenarioService() {
        scenarios = ScenarioCatalog.all().stream().map(ScenarioCatalog.Entry::toScenario).toList();
    }

    public List<Scenario> findAll() {
        return scenarios;
    }

    public Optional<Scenario> findById(int id) {
        return scenarios.stream().filter(s -> s.getId() == id).findFirst();
    }

    public List<Scenario> findByTier(ScenarioCatalog.Tier tier) {
        return ScenarioCatalog.byTier(tier).stream().map(ScenarioCatalog.Entry::toScenario).toList();
    }
}
