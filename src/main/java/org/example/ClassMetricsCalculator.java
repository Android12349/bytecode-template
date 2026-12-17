package org.example;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class ClassMetricsCalculator {
    public Result calculate(Map<String, ClassInfo> classes) {
        Map<String, Integer> depths = new HashMap<>();
        Map<String, ClassMetrics> metricsByClass = new LinkedHashMap<>();
        MethodOverrideCounter overrideCounter = new MethodOverrideCounter(classes);
        int maxDepth = 0;
        long totalDepth = 0;
        long totalFields = 0;
        long totalOverrides = 0;
        AbcMetrics projectAbc = AbcMetrics.ZERO;

        for (ClassInfo classInfo : classes.values()) {
            projectAbc = projectAbc.plus(classInfo.abc());
            if (classInfo.isInterface()) {
                continue;
            }

            int depth = inheritanceDepth(classInfo, classes, depths);
            int fieldCount = classInfo.fields().size();
            int overrideCount = overrideCounter.count(classInfo);
            metricsByClass.put(classInfo.name(), new ClassMetrics(depth, fieldCount, overrideCount));
            maxDepth = Math.max(maxDepth, depth);
            totalDepth += depth;
            totalFields += fieldCount;
            totalOverrides += overrideCount;
        }

        int classCount = metricsByClass.size();
        double averageDepth = classCount == 0 ? 0.0 : (double) totalDepth / classCount;
        double averageFields = classCount == 0 ? 0.0 : (double) totalFields / classCount;
        double averageOverrides = classCount == 0 ? 0.0 : (double) totalOverrides / classCount;
        return new Result(Collections.unmodifiableMap(metricsByClass), maxDepth, averageDepth, averageFields,
                averageOverrides, projectAbc);
    }

    private int inheritanceDepth(ClassInfo classInfo, Map<String, ClassInfo> classes, Map<String, Integer> depths) {
        Deque<String> path = new ArrayDeque<>();
        ClassInfo current = classInfo;
        int depth = -1;

        while (current != null) {
            Integer knownDepth = depths.get(current.name());
            if (knownDepth != null) {
                depth = knownDepth;
                break;
            }
            if (path.size() == classes.size()) {
                throw new IllegalArgumentException("Cyclic superclass hierarchy for " + classInfo.name());
            }

            path.push(current.name());
            current = current.superName() == null ? null : classes.get(current.superName());
        }

        while (!path.isEmpty()) {
            depths.put(path.pop(), ++depth);
        }
        return depth;
    }

    public record ClassMetrics(int inheritanceDepth, int fieldCount, int overriddenMethodCount) {
    }

    public record Result(
            Map<String, ClassMetrics> byClass,
            int maxInheritanceDepth,
            double averageInheritanceDepth,
            double averageFieldCount,
            double averageOverriddenMethodCount,
            AbcMetrics abc
    ) {
    }
}
