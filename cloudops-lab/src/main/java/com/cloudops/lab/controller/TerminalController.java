package com.cloudops.lab.controller;

import com.cloudops.lab.dto.TerminalExecuteRequest;
import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.security.GameSessionSecurityService;
import com.cloudops.lab.service.CommandService;
import com.cloudops.lab.service.GameStateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/terminal")
public class TerminalController {

    private final CommandService commandService;
    private final GameSessionSecurityService gameSessionSecurity;

    public TerminalController(CommandService commandService,
                              GameSessionSecurityService gameSessionSecurity) {
        this.commandService = commandService;
        this.gameSessionSecurity = gameSessionSecurity;
    }

    @PostMapping("/execute")
    public ResponseEntity<TerminalExecuteResponse> execute(@Valid @RequestBody TerminalExecuteRequest request,
                                                           HttpServletRequest httpRequest) {
        GameStateService.SessionState session = gameSessionSecurity.authorizeTerminal(
                httpRequest, request.getSessionId(), request.getScenarioId());
        TerminalExecuteResponse response = commandService.execute(session, request.getCommand());
        return ResponseEntity.ok(response);
    }
}
