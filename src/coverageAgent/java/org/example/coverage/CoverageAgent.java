package org.example.coverage;

import java.lang.instrument.Instrumentation;

public final class CoverageAgent {
    private CoverageAgent() {
    }

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        System.err.println("Coverage agent started");
    }
}
