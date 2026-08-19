package com.cloudops.lab.training;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Phase 8 — require verify between consecutive fix commands (one change at a time).
 */
@Service
public class VerificationGateService {

    private static final Set<String> VERIFY_TAGS = Set.of(
            "curl-ext", "curl-app", "curl-local", "health", "alb");

    public Optional<CommandResult> blockIfAwaitingVerification(GameStateService.SessionState session) {
        if (!session.awaitingVerification) {
            return Optional.empty();
        }
        return Optional.of(new CommandResult(
                """
                ⚠ 이전 변경을 아직 검증하지 않았습니다.
                다음 수정 전에 증상/경로가 개선됐는지 확인하세요:
                  curl-test | curl localhost | curl http://localhost/health
                  aws elbv2 describe-target-health
                (실무: 한 번에 하나 바꾸고, 메트릭·curl로 before/after 확인)""",
                false,
                -10,
                CommandResult.CommandKind.INVESTIGATION,
                null));
    }

    public void afterFixApplied(GameStateService.SessionState session, boolean stateChanged) {
        if (!stateChanged || session.serverState.isResolved()) {
            if (session.serverState.isResolved()) {
                session.awaitingVerification = false;
            }
            return;
        }
        session.awaitingVerification = true;
        session.fixStepsApplied++;
        session.lastFixSimulationMinute = session.simulationMinute;
    }

    public void onCommandExecuted(GameStateService.SessionState session,
                                  ParsedCommand parsed,
                                  CommandResult result) {
        if (isVerifyCommand(parsed, result)) {
            session.awaitingVerification = false;
            session.verificationsPerformed++;
        }
    }

    public boolean isVerifyCommand(ParsedCommand parsed, CommandResult result) {
        if (result.getInvestigationTag() != null && VERIFY_TAGS.contains(result.getInvestigationTag())) {
            return true;
        }
        String root = parsed.getRoot();
        if ("curl-test".equals(root)) {
            return true;
        }
        if ("curl".equals(root)) {
            String args = parsed.joinedFrom(1).toLowerCase(Locale.ROOT);
            return args.contains("localhost") || args.contains("127.0.0.1") || args.contains("/health");
        }
        if ("aws".equals(root)) {
            return parsed.awsServiceOperationKey().equals("elbv2 describe-target-health");
        }
        return false;
    }

    public String partialFixSuffix() {
        return "\n\n[Verify] 부분 복구일 수 있습니다 — curl-test / localhost /health 로 확인 후 다음 변경하세요.";
    }
}
