package com.cloudops.lab.controller;

import com.cloudops.lab.config.CloudOpsProperties;
import com.cloudops.lab.model.Scenario;
import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.security.ClientIpResolver;
import com.cloudops.lab.security.GameSessionSecurityService;
import com.cloudops.lab.service.DashboardService;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.ProgressService;
import com.cloudops.lab.service.ScenarioService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class GameController {

    private final ScenarioService scenarioService;
    private final ProgressService progressService;
    private final GameStateService gameStateService;
    private final CloudOpsProperties properties;
    private final DashboardService dashboardService;
    private final ClientIpResolver clientIpResolver;
    private final GameSessionSecurityService gameSessionSecurity;

    public GameController(ScenarioService scenarioService,
                          ProgressService progressService,
                          GameStateService gameStateService,
                          CloudOpsProperties properties,
                          DashboardService dashboardService,
                          ClientIpResolver clientIpResolver,
                          GameSessionSecurityService gameSessionSecurity) {
        this.scenarioService = scenarioService;
        this.progressService = progressService;
        this.gameStateService = gameStateService;
        this.properties = properties;
        this.dashboardService = dashboardService;
        this.clientIpResolver = clientIpResolver;
        this.gameSessionSecurity = gameSessionSecurity;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        int total = ScenarioCatalog.totalCount();
        model.addAttribute("pageTitle", "Dashboard");
        model.addAttribute("totalScenarios", total);
        model.addAttribute("completedCount", progressService.completedCount());
        model.addAttribute("completionPercent", progressService.completionPercent(total));
        model.addAttribute("averageScore", progressService.averageScore());
        model.addAttribute("averageScoreTrend", progressService.averageScoreTrendLabel());
        model.addAttribute("bestScore", progressService.bestScore());
        model.addAttribute("totalTime", progressService.totalResolutionTime());
        model.addAttribute("weeklyGoal", progressService.weeklyGoal());
        model.addAttribute("weeklyCompleted", progressService.weeklyCompletedCount());
        model.addAttribute("topicPreviews", dashboardService.topicPreviews());
        model.addAttribute("basicScenarioCount", ScenarioCatalog.basicTroubleshootingCount());
        model.addAttribute("infraScenarioCount", ScenarioCatalog.infraScaleCount());
        model.addAttribute("devMode", properties.isDevMode());
        return "dashboard";
    }

    @GetMapping("/scenarios")
    public String scenarios(Model model,
                            @RequestParam(required = false) String topic,
                            @RequestParam(required = false) String tier,
                            @RequestParam(required = false) String severity) {
        List<Map<String, Object>> cards = scenarioService.findAll().stream()
                .filter(s -> matchesTopic(s, topic))
                .filter(s -> matchesTier(s, tier))
                .filter(s -> matchesSeverity(s, severity))
                .map(s -> {
            Map<String, Object> m = new HashMap<>();
            m.put("scenario", s);
            m.put("unlocked", progressService.isUnlocked(s.getId()));
            m.put("completed", progressService.isCompleted(s.getId()));
            return m;
        }).collect(Collectors.toList());
        model.addAttribute("pageTitle", "Scenarios");
        model.addAttribute("scenarioCards", cards);
        model.addAttribute("beginnerCards", filterTier(cards, "BEGINNER"));
        model.addAttribute("intermediateCards", filterTier(cards, "INTERMEDIATE"));
        model.addAttribute("advancedCards", filterTier(cards, "ADVANCED"));
        model.addAttribute("infraDistributedCards", filterInfraDifficulty(cards, 4));
        model.addAttribute("infraProductionCards", filterInfraDifficulty(cards, 5));
        model.addAttribute("basicScenarioCount", ScenarioCatalog.basicTroubleshootingCount());
        model.addAttribute("infraScenarioCount", ScenarioCatalog.infraScaleCount());
        model.addAttribute("totalScenarios", scenarioService.findAll().size());
        model.addAttribute("filterTopic", topic != null ? topic : "");
        model.addAttribute("filterTier", tier != null ? tier : "");
        model.addAttribute("filterSeverity", severity != null ? severity : "");
        model.addAttribute("devMode", properties.isDevMode());
        return "scenarios";
    }

    private boolean matchesTopic(Scenario s, String topic) {
        if (topic == null || topic.isBlank()) {
            return true;
        }
        try {
            return ScenarioCatalog.topic(s.getId()).name().equalsIgnoreCase(topic);
        } catch (Exception e) {
            return true;
        }
    }

    private boolean matchesTier(Scenario s, String tier) {
        if (tier == null || tier.isBlank()) {
            return true;
        }
        return tier.equalsIgnoreCase(s.getTierCode());
    }

    private boolean matchesSeverity(Scenario s, String severity) {
        if (severity == null || severity.isBlank() || "ALL".equalsIgnoreCase(severity)) {
            return true;
        }
        return severity.equalsIgnoreCase(s.getSeverity());
    }

    private List<Map<String, Object>> filterTier(List<Map<String, Object>> cards, String tierCode) {
        return cards.stream()
                .filter(m -> tierCode.equals(((Scenario) m.get("scenario")).getTierCode()))
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> filterInfraDifficulty(List<Map<String, Object>> cards, int difficulty) {
        return cards.stream()
                .filter(m -> {
                    Scenario s = (Scenario) m.get("scenario");
                    return "INFRA_SCALE".equals(s.getTierCode()) && s.getDifficulty() == difficulty;
                })
                .collect(Collectors.toList());
    }

    @GetMapping("/game/{id}")
    public String game(@PathVariable int id, Model model, HttpServletRequest request) {
        if (id < 1 || id > ScenarioCatalog.totalCount()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Scenario scenario = scenarioService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!progressService.isUnlocked(id) && !properties.isDevMode()) {
            return "redirect:/scenarios";
        }

        String sessionId = gameStateService.createSession(id, clientIpResolver.resolve(request));
        gameSessionSecurity.bindBrowserSession(request, sessionId, id);
        model.addAttribute("pageTitle", "Incident #" + String.format("%03d", id));
        model.addAttribute("scenario", scenario);
        model.addAttribute("sessionId", sessionId);
        model.addAttribute("initialScore", 1000);
        model.addAttribute("browserSymptom", scenario.getBrowserSymptom());
        return "game";
    }
}
