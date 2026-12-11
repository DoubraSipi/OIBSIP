package com.oibsip.calculator.history;

import java.util.Objects;

/**
 * Immutable record of one completed calculation.
 */
public final class HistoryEntry {

    private final String id;
    private final String expression;
    private final String result;
    private final long timestamp;

    public HistoryEntry(String id, String expression, String result, long timestamp) {
        this.id = Objects.requireNonNull(id, "id");
        this.expression = Objects.requireNonNull(expression, "expression");
        this.result = Objects.requireNonNull(result, "result");
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public String getExpression() {
        return expression;
    }

    public String getResult() {
        return result;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof HistoryEntry)) {
            return false;
        }
        HistoryEntry that = (HistoryEntry) other;
        return timestamp == that.timestamp
                && id.equals(that.id)
                && expression.equals(that.expression)
                && result.equals(that.result);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, expression, result, timestamp);
    }
}
