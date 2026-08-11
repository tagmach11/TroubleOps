package com.cloudops.lab.simulation.observability;

import java.util.Collection;
import java.util.Map;

/** Minimal AWS CLI v2 JSON serializer (pretty-printed). */
public final class AwsCliJsonWriter {

    private AwsCliJsonWriter() {
    }

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        appendValue(sb, value, 0);
        sb.append('\n');
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendValue(StringBuilder sb, Object value, int indent) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Map<?, ?> map) {
            appendObject(sb, (Map<String, Object>) map, indent);
        } else if (value instanceof Collection<?> col) {
            appendArray(sb, col, indent);
        } else if (value instanceof String s) {
            sb.append('"').append(escape(s)).append('"');
        } else if (value instanceof Boolean || value instanceof Number) {
            sb.append(value);
        } else {
            sb.append('"').append(escape(String.valueOf(value))).append('"');
        }
    }

    private static void appendObject(StringBuilder sb, Map<String, Object> map, int indent) {
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (i++ > 0) {
                sb.append(",\n");
            }
            indent(sb, indent + 1);
            sb.append('"').append(escape(e.getKey())).append("\": ");
            appendValue(sb, e.getValue(), indent + 1);
        }
        sb.append('\n');
        indent(sb, indent);
        sb.append('}');
    }

    private static void appendArray(StringBuilder sb, Collection<?> items, int indent) {
        sb.append("[\n");
        int i = 0;
        for (Object item : items) {
            if (i++ > 0) {
                sb.append(",\n");
            }
            indent(sb, indent + 1);
            appendValue(sb, item, indent + 1);
        }
        sb.append('\n');
        indent(sb, indent);
        sb.append(']');
    }

    private static void indent(StringBuilder sb, int level) {
        sb.append("  ".repeat(Math.max(0, level)));
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
