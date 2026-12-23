package org.example.coverage;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

public final class CoverageAgent {
    private CoverageAgent() {
    }

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        String[] options = (agentArgs == null ? "" : agentArgs).split(",", 2);
        String targetPackage = options[0].isBlank() ? "org.example" : options[0].strip();
        String output = options.length == 2 && !options[1].isBlank()
                ? options[1].strip() : "build/reports/coverage/coverage.json";
        CoverageClassFilter filter = new CoverageClassFilter(targetPackage);
        Map<String, Set<Integer>> classPathLines = new ClassPathLineScanner(filter).scan();

        instrumentation.addTransformer(new LineCoverageTransformer(filter));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> writeReport(targetPackage, output, classPathLines),
                "coverage-report"));
        System.err.println("Coverage agent started");
    }

    private static void writeReport(String targetPackage, String output, Map<String, Set<Integer>> classPathLines) {
        try {
            CoverageReport.from(targetPackage, classPathLines).write(Path.of(output));
            System.err.println("Coverage report: " + output);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not write coverage report " + output + ": " + e.getMessage());
        }
    }
}
