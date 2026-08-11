package com.cloudops.lab.service;

import com.cloudops.lab.model.ParsedCommand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandParserServiceTest {

    private final CommandParserService parser = new CommandParserService();

    @Test
    void parsesCurlWithTarget() {
        ParsedCommand cmd = parser.parse("curl localhost:8080");
        assertEquals("curl", cmd.getRoot());
        assertTrue(cmd.joinedFrom(1).contains("8080"));
    }

    @Test
    void netstatAliasBecomesSs() {
        ParsedCommand cmd = parser.parse("netstat -tulpn");
        assertEquals("ss", cmd.getRoot());
        assertTrue(cmd.isAliasApplied());
    }

    @Test
    void awsPathKey() {
        ParsedCommand cmd = parser.parse("aws ec2 describe-security-groups");
        assertEquals("ec2 describe-security-groups", cmd.awsPathKey());
    }

    @Test
    void tailWithLineCount() {
        ParsedCommand cmd = parser.parse("tail -n 100 /var/log/app.log");
        assertEquals("tail", cmd.getRoot());
        assertTrue(cmd.hasTokenIgnoreCase("/var/log/app.log"));
    }
}
