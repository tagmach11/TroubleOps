package com.cloudops.lab.service;

import com.cloudops.lab.model.ParsedCommand;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CommandParserService {

    private static final Pattern TOKEN = Pattern.compile("[^\\s\"']+|\"([^\"]*)\"|'([^']*)'");

    public ParsedCommand parse(String rawCommand) {
        if (rawCommand == null || rawCommand.isBlank()) {
            return ParsedCommand.empty();
        }
        String raw = rawCommand.trim();
        List<String> tokens = tokenize(raw);
        if (tokens.isEmpty()) {
            return ParsedCommand.empty();
        }

        boolean alias = false;
        String root = tokens.get(0).toLowerCase(Locale.ROOT);

        if ("netstat".equals(root)) {
            alias = true;
            tokens.set(0, "ss");
            root = "ss";
            if (tokens.size() == 1) {
                tokens = new ArrayList<>(List.of("ss", "-lntp"));
            } else if (!containsIgnoreCase(tokens, "-lntp") && !containsIgnoreCase(tokens, "-tulpn")) {
                tokens.add("-lntp");
            }
        }

        if ("ip".equals(root) && tokens.size() >= 2 && "route".equals(tokens.get(1).toLowerCase(Locale.ROOT))) {
            alias = true;
            tokens = new ArrayList<>(List.of("network", "route-table"));
            root = "network";
        }

        if ("check".equals(root) && tokens.size() >= 2) {
            String sub = tokens.get(1).toLowerCase(Locale.ROOT).replace("-", "");
            alias = true;
            root = switch (sub) {
                case "sg" -> "check-sg";
                case "nacl" -> "check-nacl";
                case "route", "routetable", "route-table" -> "check-route-table";
                default -> root;
            };
            if (!"check".equals(root)) {
                tokens = new ArrayList<>(List.of(root));
            }
        }

        if ("delete".equals(root) && tokens.size() >= 2 && "sg".equalsIgnoreCase(tokens.get(1))) {
            alias = true;
            tokens = new ArrayList<>(List.of("delete-sg"));
            root = "delete-sg";
        }

        if ("describe-target-health".equals(root)) {
            alias = true;
            tokens = new ArrayList<>(List.of("aws", "elbv2", "describe-target-health"));
            root = "aws";
        }

        return new ParsedCommand(raw, tokens, root, alias);
    }

    private static boolean containsIgnoreCase(List<String> tokens, String flag) {
        for (String t : tokens) {
            if (t.equalsIgnoreCase(flag)) {
                return true;
            }
        }
        return false;
    }

    private List<String> tokenize(String input) {
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(input);
        while (m.find()) {
            String g = m.group(1);
            if (g != null) {
                out.add(g);
            } else {
                g = m.group(2);
                if (g != null) {
                    out.add(g);
                } else {
                    out.add(m.group());
                }
            }
        }
        return out;
    }
}
