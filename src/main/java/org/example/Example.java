package org.example;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public class Example {
    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: Example [path-to-jar]");
            System.exit(1);
        }

        String jarPath = args.length == 0 ? "src/main/resources/sample.jar" : args[0];
        try {
            Map<String, ClassInfo> classes = new JarClassReader().read(Path.of(jarPath));
            ClassMetricsCalculator.Result metrics = new ClassMetricsCalculator().calculate(classes);

            for (ClassInfo classInfo : classes.values()) {
                System.out.println(classInfo.name());
                System.out.println("  Superclass: " + classInfo.superName());
                System.out.println("  Interfaces: " + classInfo.interfaces());
                System.out.println("  Fields:");
                for (ClassInfo.Member field : classInfo.fields()) {
                    System.out.println("    " + field.name() + " " + field.descriptor());
                }
                System.out.println("  Methods:");
                for (ClassInfo.Member method : classInfo.methods()) {
                    System.out.println("    " + method.name() + method.descriptor());
                }

                ClassMetricsCalculator.ClassMetrics classMetrics = metrics.byClass().get(classInfo.name());
                if (classMetrics != null) {
                    System.out.println("  Inheritance depth: " + classMetrics.inheritanceDepth());
                    System.out.println("  Declared field count: " + classMetrics.fieldCount());
                    System.out.println("  Overridden method count: " + classMetrics.overriddenMethodCount());
                }
                printAbc(classInfo.abc());
            }

            System.out.println();
            System.out.println("Project metrics:");
            System.out.println("  Analyzed classes: " + metrics.byClass().size());
            System.out.println("  Maximum inheritance depth: " + metrics.maxInheritanceDepth());
            System.out.println("  Average inheritance depth: " + metrics.averageInheritanceDepth());
            System.out.println("  Average declared field count: " + metrics.averageFieldCount());
            System.out.println("  Average overridden method count: " + metrics.averageOverriddenMethodCount());
            printAbc(metrics.abc());
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not analyze JAR " + jarPath + ": " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printAbc(AbcMetrics abc) {
        System.out.println("  ABC: A=" + abc.assignments() + ", B=" + abc.branches()
                + ", C=" + abc.conditions() + ", value=" + abc.value());
    }
}
