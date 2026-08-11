package com.cloudops.lab.simulation.observability;

/**
 * Single CloudWatch Logs event in a log stream.
 */
public record LogEventRecord(long eventId, long timestamp, long ingestionTime, String message) {
}
