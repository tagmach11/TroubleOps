package com.cloudops.lab.security;

import com.cloudops.lab.config.CloudOpsSecurityProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ApiRateLimitService {

    private final CloudOpsSecurityProperties properties;
    private final Map<String, Deque<Long>> terminalHits = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> stateHits = new ConcurrentHashMap<>();

    public ApiRateLimitService(CloudOpsSecurityProperties properties) {
        this.properties = properties;
    }

    public void checkTerminal(String clientIp) {
        check(clientIp, terminalHits, properties.getTerminalRateLimitPerMinute());
    }

    public void checkGameState(String clientIp) {
        check(clientIp, stateHits, properties.getStateRateLimitPerMinute());
    }

    private void check(String clientIp, Map<String, Deque<Long>> store, int limitPerMinute) {
        if (limitPerMinute <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        long windowStart = now - 60_000L;
        Deque<Long> q = store.computeIfAbsent(clientIp, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < windowStart) {
                q.pollFirst();
            }
            if (q.size() >= limitPerMinute) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "요청이 너무 많습니다. 잠시 후 다시 시도하세요.");
            }
            q.addLast(now);
        }
    }
}
