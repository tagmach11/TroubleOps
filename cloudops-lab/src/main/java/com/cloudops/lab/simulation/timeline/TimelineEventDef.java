package com.cloudops.lab.simulation.timeline;

public record TimelineEventDef(
        int atMinute,
        String channel,
        String message
) {
}
