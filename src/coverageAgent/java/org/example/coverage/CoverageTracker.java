package org.example.coverage;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CoverageTracker {
    private static final Map<String, Set<Integer>> EXECUTED_LINES = new ConcurrentHashMap<>();
    private static final Map<String, Set<Integer>> LOADED_CLASS_LINES = new ConcurrentHashMap<>();

    private CoverageTracker() {
    }

    public static void hit(String className, int lineNumber) {
        if (EXECUTED_LINES.computeIfAbsent(className, name -> ConcurrentHashMap.newKeySet()).add(lineNumber)) {
            System.err.println("Coverage hit: " + className + ":" + lineNumber);
        }
    }

    static void registerClass(String className, Set<Integer> executableLines) {
        LOADED_CLASS_LINES.computeIfAbsent(className, name -> ConcurrentHashMap.newKeySet()).addAll(executableLines);
    }

    static Map<String, Set<Integer>> loadedClassLines() {
        return Map.copyOf(LOADED_CLASS_LINES);
    }

    static Set<Integer> executedLines(String className) {
        return Set.copyOf(EXECUTED_LINES.getOrDefault(className, Set.of()));
    }
}
