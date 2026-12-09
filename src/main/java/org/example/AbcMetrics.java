package org.example;

public record AbcMetrics(long assignments, long branches, long conditions) {
    public static final AbcMetrics ZERO = new AbcMetrics(0, 0, 0);

    public AbcMetrics plus(AbcMetrics other) {
        return new AbcMetrics(assignments + other.assignments, branches + other.branches,
                conditions + other.conditions);
    }

    public double value() {
        return Math.sqrt((double) assignments * assignments
                + (double) branches * branches
                + (double) conditions * conditions);
    }
}
