package com.cloudops.lab.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandServiceChainTest {

    @Test
    void splitCommandChain_respectsQuotes() {
        List<String> parts = CommandService.splitCommandChain("nginx set upstream localhost:8080 && systemctl restart nginx");
        assertEquals(2, parts.size());
        assertEquals("nginx set upstream localhost:8080", parts.get(0));
        assertEquals("systemctl restart nginx", parts.get(1));
    }
}
