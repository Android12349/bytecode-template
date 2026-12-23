package org.example;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoverageAgentTest {
    private static final String DEMO_CLASS = "demo.CoverageDemo";

    @TempDir
    Path tempDir;

    @Test
    void reportsExecutedAndUnloadedClassesFromAClasspathDirectory() throws Exception {
        Path classes = compileDemo("-g");
        Run run = runAgent(List.of("-cp", classes.toString(), DEMO_CLASS), "true", "true");

        assertEquals(2, run.output().lines().filter("80"::equals).count());
        assertEquals(1, run.output().lines().filter("Coverage hit: demo.CoverageDemo:12"::equals).count());
        assertTrue(run.output().contains("[class,load] demo.CoverageDemo "));
        assertFalse(run.output().contains("[class,load] demo.Unused "));
        assertEquals("demo", run.report().get("targetPackage").getAsString());
        assertSummary(run.report(), 9, 5);
        assertLines(run, DEMO_CLASS, List.of(5, 6, 8, 11, 12), List.of(3, 14));
        assertLines(run, "demo.Unused", List.of(), List.of(18, 20));
    }

    @Test
    void reportsTheOtherBranchFromAnExecutableJar() throws Exception {
        Path jar = packageDemo(compileDemo("-g"));
        Run run = runAgent(List.of("-jar", jar.toString()), "false");

        assertTrue(run.output().lines().anyMatch("100"::equals));
        assertFalse(run.output().contains("[class,load] demo.Unused "));
        assertSummary(run.report(), 9, 5);
        assertLines(run, DEMO_CLASS, List.of(5, 6, 8, 11, 14), List.of(3, 12));
        assertLines(run, "demo.Unused", List.of(), List.of(18, 20));
    }

    @Test
    void combinesBothBranchesWhenTheyRunInTheSameJvm() throws Exception {
        Path classes = compileDemo("-g");
        Run run = runAgent(List.of("-cp", classes.toString(), DEMO_CLASS), "true", "false");

        assertSummary(run.report(), 9, 6);
        assertLines(run, DEMO_CLASS, List.of(5, 6, 8, 11, 12, 14), List.of(3));
        assertLines(run, "demo.Unused", List.of(), List.of(18, 20));
    }

    @Test
    void emitsAnEmptyLineCountWhenDebugLineNumbersAreAbsent() throws Exception {
        Path classes = compileDemo("-g:none");
        Run run = runAgent(List.of("-cp", classes.toString(), DEMO_CLASS), "true");

        assertTrue(run.output().lines().anyMatch("80"::equals));
        assertFalse(run.output().contains("Coverage hit:"));
        assertSummary(run.report(), 0, 0);
        assertLines(run, DEMO_CLASS, List.of(), List.of());
        assertLines(run, "demo.Unused", List.of(), List.of());
    }

    private Path compileDemo(String debugOption) throws IOException {
        Path classes = Files.createDirectory(tempDir.resolve("demo classes"));
        int status = ToolProvider.getSystemJavaCompiler().run(null, null, null, debugOption,
                "-d", classes.toString(), "src/test/resources/coverage/CoverageDemo.java");
        assertEquals(0, status, "Could not compile the coverage demo");
        return classes;
    }

    private Path packageDemo(Path classes) throws IOException {
        Path jar = tempDir.resolve("coverage demo.jar");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, DEMO_CLASS);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            for (String entry : List.of("demo/CoverageDemo.class", "demo/Unused.class")) {
                out.putNextEntry(new JarEntry(entry));
                Files.copy(classes.resolve(entry), out);
                out.closeEntry();
            }
        }
        return jar;
    }

    private Run runAgent(List<String> launcher, String... appArguments) throws Exception {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        if (!Files.isRegularFile(java)) {
            java = java.resolveSibling("java.exe");
        }
        Path output = tempDir.resolve("reports/coverage report.json");
        Path log = tempDir.resolve("java.log");
        String agentJar = System.getProperty("coverageAgentJar");
        assertTrue(agentJar != null && Files.isRegularFile(Path.of(agentJar)), "Missing coverage agent JAR");
        List<String> command = new ArrayList<>(List.of(java.toString(), "-Xverify:all", "-Xlog:class+load=info",
                "-javaagent:" + agentJar + "=demo," + output));
        command.addAll(launcher);
        command.addAll(List.of(appArguments));

        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Coverage demo did not exit");
            String console = Files.readString(log);
            assertEquals(0, process.exitValue(), console);
            assertTrue(Files.isRegularFile(output), console);
            return new Run(console, JsonParser.parseString(Files.readString(output)).getAsJsonObject());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private void assertSummary(JsonObject report, int total, int covered) {
        JsonObject summary = report.getAsJsonObject("summary");
        assertEquals(2, summary.get("classCount").getAsInt());
        assertEquals(total, summary.get("totalLines").getAsInt());
        assertEquals(covered, summary.get("coveredLineCount").getAsInt());
        assertEquals(total == 0 ? 0.0 : 100.0 * covered / total,
                summary.get("coveragePercentage").getAsDouble(), 1e-10);
    }

    private void assertLines(Run run, String className, List<Integer> covered, List<Integer> missed) {
        JsonObject coverage = run.report().getAsJsonObject("classes").getAsJsonObject(className);
        int total = covered.size() + missed.size();
        assertEquals(total, coverage.get("totalLines").getAsInt());
        assertEquals(covered.size(), coverage.get("coveredLineCount").getAsInt());
        assertEquals(total == 0 ? 0.0 : 100.0 * covered.size() / total,
                coverage.get("coveragePercentage").getAsDouble(), 1e-10);
        assertEquals(covered, coverage.getAsJsonArray("coveredLines").asList().stream().map(JsonElement::getAsInt).toList());
        assertEquals(missed, coverage.getAsJsonArray("missedLines").asList().stream().map(JsonElement::getAsInt).toList());
    }

    private record Run(String output, JsonObject report) {
    }
}
