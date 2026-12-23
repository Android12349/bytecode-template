package org.example.coverage;

import java.lang.instrument.Instrumentation;

public final class CoverageAgent {
    private CoverageAgent() {
    }

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        String targetPackage = agentArgs == null || agentArgs.isBlank() ? "org.example" : agentArgs.strip();
        instrumentation.addTransformer(new LineCoverageTransformer(targetPackage));
        System.err.println("Coverage agent started");
    }
}
