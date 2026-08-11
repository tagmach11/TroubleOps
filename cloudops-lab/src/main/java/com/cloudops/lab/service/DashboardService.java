package com.cloudops.lab.service;

import com.cloudops.lab.scenario.ScenarioCatalog;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final ProgressService progressService;

    public DashboardService(ProgressService progressService) {
        this.progressService = progressService;
    }

    public static final class TopicPreview {
        private final String code;
        private final String label;
        private final int total;
        private final int completed;
        private final List<String> sampleTitles;

        public TopicPreview(String code, String label, int total, int completed, List<String> sampleTitles) {
            this.code = code;
            this.label = label;
            this.total = total;
            this.completed = completed;
            this.sampleTitles = sampleTitles;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }

        public int getTotal() {
            return total;
        }

        public int getCompleted() {
            return completed;
        }

        public List<String> getSampleTitles() {
            return sampleTitles;
        }
    }

    public record SeverityFilter(String code, String label, int count) {
    }

    public List<TopicPreview> topicPreviews() {
        List<TopicPreview> list = new ArrayList<>();
        for (ScenarioCatalog.Topic topic : ScenarioCatalog.Topic.values()) {
            List<ScenarioCatalog.Entry> entries = ScenarioCatalog.byTopic(topic);
            Set<Integer> ids = entries.stream().map(ScenarioCatalog.Entry::catalogId).collect(Collectors.toSet());
            List<String> samples = entries.stream().limit(3).map(ScenarioCatalog.Entry::title).toList();
            list.add(new TopicPreview(
                    topic.name(),
                    topic.label(),
                    entries.size(),
                    progressService.completedInTopic(ids),
                    samples));
        }
        return list;
    }

    public Map<String, Integer> severityCounts() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("ALL", ScenarioCatalog.totalCount());
        for (String sev : List.of("MEDIUM", "HIGH", "CRITICAL")) {
            int c = (int) ScenarioCatalog.all().stream().filter(e -> sev.equals(e.severity())).count();
            m.put(sev, c);
        }
        return m;
    }
}
