package org.example;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExampleTest {
    private static final Path SAMPLE_JAR = Path.of("src/main/resources/sample.jar");

    @TempDir
    Path tempDir;

    @Test
    void writesProjectAndTypeMetricsToJson() throws IOException {
        Path input = Files.copy(SAMPLE_JAR, tempDir.resolve("sample archive.jar"));
        Path output = tempDir.resolve("nested/sample report.json");

        Invocation result = invoke(input.toString(), output.toString());

        assertEquals(0, result.status());
        assertEquals("", result.error());
        assertTrue(result.output().contains("Average overridden method count: 0.75"));
        assertTrue(result.output().contains("JSON report: " + output));

        JsonObject report = JsonParser.parseString(Files.readString(output)).getAsJsonObject();
        assertEquals(input.toString(), report.get("inputJar").getAsString());
        JsonObject project = report.getAsJsonObject("project");
        assertEquals(8, project.get("classCount").getAsInt());
        assertEquals(1, project.get("maxInheritanceDepth").getAsInt());
        assertEquals(0.625, project.get("averageInheritanceDepth").getAsDouble());
        assertEquals(0.875, project.get("averageFieldCount").getAsDouble());
        assertEquals(0.75, project.get("averageOverriddenMethodCount").getAsDouble());
        JsonObject abc = project.getAsJsonObject("abc");
        assertEquals(6, abc.get("assignments").getAsInt());
        assertEquals(35, abc.get("branches").getAsInt());
        assertEquals(7, abc.get("conditions").getAsInt());
        assertEquals(Math.sqrt(1310), abc.get("value").getAsDouble());

        JsonObject types = report.getAsJsonObject("types");
        JsonObject point = types.getAsJsonObject("Point");
        assertEquals("class", point.get("kind").getAsString());
        JsonObject pointMetrics = point.getAsJsonObject("classMetrics");
        assertEquals(1, pointMetrics.get("inheritanceDepth").getAsInt());
        assertEquals(1, pointMetrics.get("fieldCount").getAsInt());
        assertEquals(1, pointMetrics.get("overriddenMethodCount").getAsInt());
        assertEquals(1, point.getAsJsonObject("abc").get("branches").getAsInt());
        JsonObject y = types.getAsJsonObject("Y");
        assertEquals("interface", y.get("kind").getAsString());
        assertFalse(y.has("classMetrics"));
        assertEquals(0.0, y.getAsJsonObject("abc").get("value").getAsDouble());
    }

    @Test
    void leavesExistingReportUntouchedWhenInputIsMissingOrInvalid() throws IOException {
        Path output = Files.writeString(tempDir.resolve("report.json"), "{}");
        Path invalidJar = Files.writeString(tempDir.resolve("invalid.jar"), "not an archive");
        for (Path input : new Path[]{tempDir.resolve("missing.jar"), invalidJar}) {
            Invocation result = invoke(input.toString(), output.toString());

            assertEquals(1, result.status());
            assertTrue(result.error().contains("Could not analyze JAR " + input));
            assertEquals("", result.output());
            assertEquals("{}", Files.readString(output));
        }
    }

    @Test
    void identifiesTheEntryWhenClassBytesAreInvalid() throws IOException {
        Path input = tempDir.resolve("broken-class.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(input))) {
            jar.putNextEntry(new JarEntry("Broken.class"));
            jar.write(new byte[]{1, 2, 3});
            jar.closeEntry();
        }
        Path output = tempDir.resolve("report.json");

        Invocation result = invoke(input.toString(), output.toString());

        assertEquals(1, result.status());
        assertTrue(result.error().contains("Invalid class entry Broken.class"));
        assertFalse(Files.exists(output));
    }

    @Test
    void reportsWriteErrorsSeparately() throws IOException {
        Path parent = Files.writeString(tempDir.resolve("file"), "keep this");
        Path output = parent.resolve("report.json");

        Invocation result = invoke(SAMPLE_JAR.toString(), output.toString());

        assertEquals(1, result.status());
        assertTrue(result.error().contains("Could not write JSON report " + output));
        assertEquals("", result.output());
        assertEquals("keep this", Files.readString(parent));
    }

    @Test
    void rejectsUsingTheInputJarAsTheOutputFile() throws IOException {
        Path input = Files.copy(SAMPLE_JAR, tempDir.resolve("sample.jar"));

        Invocation result = invoke(input.toString(), input.toString());

        assertEquals(1, result.status());
        assertTrue(result.error().contains("Output path points to the input JAR"));
        assertArrayEquals(Files.readAllBytes(SAMPLE_JAR), Files.readAllBytes(input));
    }

    @Test
    void printsHelpAndRejectsExtraArguments() {
        Invocation help = invoke("--help");
        assertEquals(0, help.status());
        assertTrue(help.output().contains("Usage: bytecode-template"));

        Invocation badArguments = invoke("input.jar", "report.json", "extra");
        assertEquals(1, badArguments.status());
        assertTrue(badArguments.error().contains("Usage: bytecode-template"));
    }

    private Invocation invoke(String... args) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, false, StandardCharsets.UTF_8);
             PrintStream err = new PrintStream(error, false, StandardCharsets.UTF_8)) {
            return new Invocation(Example.run(args, out, err), output.toString(StandardCharsets.UTF_8),
                    error.toString(StandardCharsets.UTF_8));
        }
    }

    private record Invocation(int status, String output, String error) {
    }
}
