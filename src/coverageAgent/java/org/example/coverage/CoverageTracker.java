package org.example.coverage;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CoverageTracker {
    private static final Set<SourceLine> EXECUTED_LINES = ConcurrentHashMap.newKeySet();

    private CoverageTracker() {
    }

    public static void hit(String className, int lineNumber) {
        if (EXECUTED_LINES.add(new SourceLine(className, lineNumber))) {
            System.err.println("Coverage hit: " + className + ":" + lineNumber);
        }
    }

    private record SourceLine(String className, int lineNumber) {
    }
}
