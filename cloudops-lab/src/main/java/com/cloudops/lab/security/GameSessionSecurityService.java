package com.cloudops.lab.security;

import com.cloudops.lab.service.GameStateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GameSessionSecurityService {

    private final GameStateService gameStateService;
    private final ApiRateLimitService rateLimitService;
    private final ClientIpResolver clientIpResolver;

    public GameSessionSecurityService(GameStateService gameStateService,
                                      ApiRateLimitService rateLimitService,
                                      ClientIpResolver clientIpResolver) {
        this.gameStateService = gameStateService;
        this.rateLimitService = rateLimitService;
        this.clientIpResolver = clientIpResolver;
    }

    public void bindBrowserSession(HttpServletRequest request, String sessionId, int scenarioId) {
        HttpSession httpSession = request.getSession(true);
        httpSession.setAttribute(GameSessionBinding.SESSION_ATTRIBUTE,
                new GameSessionBinding(sessionId, scenarioId));
    }

    public GameStateService.SessionState authorizeTerminal(HttpServletRequest request,
                                                           String sessionId,
                                                           int scenarioId) {
        rateLimitService.checkTerminal(clientIpResolver.resolve(request));
        return authorizeGameApi(request, sessionId, scenarioId);
    }

    public GameStateService.SessionState authorizeStatePoll(HttpServletRequest request,
                                                            String sessionId,
                                                            int scenarioId) {
        rateLimitService.checkGameState(clientIpResolver.resolve(request));
        return authorizeGameApi(request, sessionId, scenarioId);
    }

    private GameStateService.SessionState authorizeGameApi(HttpServletRequest request,
                                                           String sessionId,
                                                           int scenarioId) {
        GameStateService.SessionState state = gameStateService.requireSession(sessionId, scenarioId);
        HttpSession httpSession = request.getSession(false);
        if (httpSession == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "게임 세션이 없습니다. 미션을 Start로 다시 여세요.");
        }
        Object attr = httpSession.getAttribute(GameSessionBinding.SESSION_ATTRIBUTE);
        if (!(attr instanceof GameSessionBinding binding)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "게임 세션이 유효하지 않습니다.");
        }
        if (!binding.getSessionId().equals(sessionId) || binding.getScenarioId() != scenarioId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "세션 ID가 이 브라우저와 일치하지 않습니다.");
        }
        return state;
    }
}
