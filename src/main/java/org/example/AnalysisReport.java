package org.example;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

record AnalysisReport(String inputJar, ProjectMetrics project, Map<String, TypeMetrics> types) {
    static AnalysisReport from(Path inputJar, Map<String, ClassInfo> classes, ClassMetricsCalculator.Result result) {
        Map<String, TypeMetrics> types = new LinkedHashMap<>();
        for (ClassInfo classInfo : classes.values()) {
            String kind = classInfo.isInterface() ? "interface" : "class";
            types.put(classInfo.name(), new TypeMetrics(kind, result.byClass().get(classInfo.name()),
                    AbcReport.from(classInfo.abc())));
        }

        ProjectMetrics project = new ProjectMetrics(result.byClass().size(), result.maxInheritanceDepth(),
                result.averageInheritanceDepth(), result.averageFieldCount(), result.averageOverriddenMethodCount(),
                AbcReport.from(result.abc()));
        return new AnalysisReport(inputJar.toString(), project, Collections.unmodifiableMap(types));
    }

    record ProjectMetrics(
            int classCount,
            int maxInheritanceDepth,
            double averageInheritanceDepth,
            double averageFieldCount,
            double averageOverriddenMethodCount,
            AbcReport abc
    ) {
    }

    record TypeMetrics(String kind, ClassMetricsCalculator.ClassMetrics classMetrics, AbcReport abc) {
    }

    record AbcReport(long assignments, long branches, long conditions, double value) {
        static AbcReport from(AbcMetrics abc) {
            return new AbcReport(abc.assignments(), abc.branches(), abc.conditions(), abc.value());
        }
    }
}
