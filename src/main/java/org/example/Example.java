package org.example;

import com.google.gson.JsonIOException;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public class Example {
    private static final String DEFAULT_JAR = "src/main/resources/sample.jar";
    private static final String USAGE = "Usage: bytecode-template [path-to-jar] [path-to-json]";

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            out.println(USAGE);
            out.println("Default input: " + DEFAULT_JAR);
            out.println("Default output: build/reports/bytecode/<jar-name>.json");
            return 0;
        }
        if (args.length > 2 || (args.length >= 1 && args[0].isBlank())
                || (args.length == 2 && args[1].isBlank())) {
            err.println(USAGE);
            return 1;
        }

        Path inputJar;
        Path output;
        try {
            inputJar = Path.of(args.length == 0 ? DEFAULT_JAR : args[0]);
            output = args.length == 2 ? Path.of(args[1]) : defaultOutput(inputJar);
        } catch (InvalidPathException e) {
            err.println("Invalid path: " + e.getMessage());
            return 1;
        }

        Map<String, ClassInfo> classes;
        AnalysisReport report;
        try {
            classes = new JarClassReader().read(inputJar);
            ClassMetricsCalculator.Result metrics = new ClassMetricsCalculator().calculate(classes);
            report = AnalysisReport.from(inputJar, classes, metrics);
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            err.println("Could not analyze JAR " + inputJar + ": " + e.getMessage());
            return 1;
        }

        try {
            new JsonReportWriter().write(inputJar, output, report);
        } catch (IOException | JsonIOException | SecurityException e) {
            err.println("Could not write JSON report " + output + ": " + e.getMessage());
            return 1;
        }

        printReport(classes, report, out);
        out.println("JSON report: " + output);
        return 0;
    }

    private static Path defaultOutput(Path inputJar) {
        Path fileName = inputJar.getFileName();
        String name = fileName == null ? "report" : fileName.toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            name = name.substring(0, name.length() - 4);
        }
        return Path.of("build", "reports", "bytecode", name + ".json");
    }

    private static void printReport(Map<String, ClassInfo> classes, AnalysisReport report, PrintStream out) {
        for (ClassInfo classInfo : classes.values()) {
            out.println(classInfo.name());
            out.println("  Superclass: " + classInfo.superName());
            out.println("  Interfaces: " + classInfo.interfaces());
            out.println("  Fields:");
            for (ClassInfo.Member field : classInfo.fields()) {
                out.println("    " + field.name() + " " + field.descriptor());
            }
            out.println("  Methods:");
            for (ClassInfo.Member method : classInfo.methods()) {
                out.println("    " + method.name() + method.descriptor());
            }

            AnalysisReport.TypeMetrics type = report.types().get(classInfo.name());
            ClassMetricsCalculator.ClassMetrics classMetrics = type.classMetrics();
            if (classMetrics != null) {
                out.println("  Inheritance depth: " + classMetrics.inheritanceDepth());
                out.println("  Declared field count: " + classMetrics.fieldCount());
                out.println("  Overridden method count: " + classMetrics.overriddenMethodCount());
            }
            printAbc(type.abc(), out);
        }

        AnalysisReport.ProjectMetrics project = report.project();
        out.println();
        out.println("Project metrics:");
        out.println("  Analyzed classes: " + project.classCount());
        out.println("  Maximum inheritance depth: " + project.maxInheritanceDepth());
        out.println("  Average inheritance depth: " + project.averageInheritanceDepth());
        out.println("  Average declared field count: " + project.averageFieldCount());
        out.println("  Average overridden method count: " + project.averageOverriddenMethodCount());
        printAbc(project.abc(), out);
    }

    private static void printAbc(AnalysisReport.AbcReport abc, PrintStream out) {
        out.println("  ABC: A=" + abc.assignments() + ", B=" + abc.branches()
                + ", C=" + abc.conditions() + ", value=" + abc.value());
    }
}
