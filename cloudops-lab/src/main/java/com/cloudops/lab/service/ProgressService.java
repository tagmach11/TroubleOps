package com.cloudops.lab.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProgressService {

    public static final class CompletionRecord {
        private final int scenarioId;
        private final String title;
        private final int score;
        private final Instant completedAt;

        public CompletionRecord(int scenarioId, String title, int score, Instant completedAt) {
            this.scenarioId = scenarioId;
            this.title = title;
            this.score = score;
            this.completedAt = completedAt;
        }

        public int getScenarioId() {
            return scenarioId;
        }

        public String getTitle() {
            return title;
        }

        public int getScore() {
            return score;
        }

        public Instant getCompletedAt() {
            return completedAt;
        }
    }

    private static final int WEEKLY_GOAL = 5;

    private final Set<Integer> completedScenarioIds = new HashSet<>();
    private final Map<Integer, Integer> scoreByScenario = new HashMap<>();
    private final Deque<CompletionRecord> recentCompletions = new ArrayDeque<>();

    public ProgressService() {
    }

    public boolean isUnlocked(int scenarioId) {
        return true;
    }

    public boolean isCompleted(int scenarioId) {
        return completedScenarioIds.contains(scenarioId);
    }

    public void markCompleted(int scenarioId, int finalScore, String title) {
        if (!completedScenarioIds.add(scenarioId)) {
            return;
        }
        scoreByScenario.put(scenarioId, finalScore);
        recentCompletions.addFirst(new CompletionRecord(scenarioId, title, finalScore, Instant.now()));
        while (recentCompletions.size() > 8) {
            recentCompletions.removeLast();
        }
    }

    public int completedCount() {
        return completedScenarioIds.size();
    }

    public int completionPercent(int totalScenarios) {
        if (totalScenarios <= 0) {
            return 0;
        }
        return Math.min(100, (completedCount() * 100) / totalScenarios);
    }

    public int averageScore() {
        if (scoreByScenario.isEmpty()) {
            return 0;
        }
        int sum = scoreByScenario.values().stream().mapToInt(Integer::intValue).sum();
        return sum / scoreByScenario.size();
    }

    /** Display hint for stat card when user has completions. */
    public String averageScoreTrendLabel() {
        if (scoreByScenario.isEmpty()) {
            return "첫 미션을 완료하면 표시됩니다";
        }
        int avg = averageScore();
        if (avg >= 1000) {
            return "↑ 목표 점수대 유지";
        }
        if (avg >= 900) {
            return "↑ 양호";
        }
        return "↑ 조사·명령 정확도를 높여보세요";
    }

    public int bestScore() {
        return scoreByScenario.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    public String totalResolutionTime() {
        if (completedScenarioIds.isEmpty()) {
            return "00:00";
        }
        long minutes = Math.min(99, completedCount() * 4L);
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    public int weeklyGoal() {
        return WEEKLY_GOAL;
    }

    public int weeklyCompletedCount() {
        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        return (int) recentCompletions.stream().filter(r -> r.getCompletedAt().isAfter(weekAgo)).count();
    }

    public List<CompletionRecord> recentCompletions(int limit) {
        return recentCompletions.stream().limit(limit).toList();
    }

    public int completedInTopic(Set<Integer> scenarioIdsInTopic) {
        int n = 0;
        for (int id : completedScenarioIds) {
            if (scenarioIdsInTopic.contains(id)) {
                n++;
            }
        }
        return n;
    }
}
