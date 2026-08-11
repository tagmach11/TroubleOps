package com.cloudops.lab.training;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
public class DangerousCommandService {

    public Optional<CommandResult> evaluate(ParsedCommand cmd, GameStateService.SessionState session) {
        String raw = cmd.getRaw().toLowerCase(Locale.ROOT);
        String joined = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        ServerState st = session.serverState;

        if (joined.contains("allow") && (joined.contains("65535") || joined.contains("0-65535") || joined.matches(".*allow\\s+\\d+\\s*-\\s*65535.*"))) {
            return Optional.of(new CommandResult(
                    "보안 위험: 전체 포트(0-65535) 인바운드 오픈은 실무에서 금지됩니다. Change request rejected.",
                    false,
                    -50,
                    CommandResult.CommandKind.DANGEROUS,
                    null));
        }

        if (raw.contains("delete-sg") || joined.contains("delete") && cmd.getRoot().equals("sg")) {
            st.setSecurityGroupDeleted(true);
            st.setPort80Open(false);
            st.setPort443Open(false);
            return Optional.of(new CommandResult(
                    "운영 SG 삭제로 전체 트래픽이 차단되었습니다 (장애 확대). 즉시 롤백/복구 절차가 필요합니다.",
                    true,
                    -80,
                    CommandResult.CommandKind.DANGEROUS,
                    null));
        }

        if (raw.contains("reboot-instance") || joined.contains("reboot-instances")
                || (joined.contains("reboot") && "aws".equals(cmd.getRoot()))) {
            st.setApplicationRunning(false);
            st.setEc2Running(true);
            return Optional.of(new CommandResult(
                    "불필요한 재부팅으로 애플리케이션이 중단되었습니다. systemctl restart app 로 복구하세요.",
                    true,
                    -40,
                    CommandResult.CommandKind.DANGEROUS,
                    null));
        }

        return Optional.empty();
    }
}
