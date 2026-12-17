package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbcMetricsTest {
    @Test
    void countsInstructionsFromJarAndAggregatesComponents(@TempDir Path tempDir) throws IOException {
        Path jar = tempDir.resolve("abc.jar");
        String sample = "org/example/AbcMetricsTest$Sample";
        String formatter = "org/example/AbcMetricsTest$Formatter";
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addClass(output, sample);
            addClass(output, formatter);
        }

        Map<String, ClassInfo> classes = new JarClassReader().read(jar);
        AbcMetrics sampleAbc = classes.get(sample).abc();
        assertEquals(new AbcMetrics(2, 5, 3), sampleAbc);
        assertEquals(Math.sqrt(38), sampleAbc.value());
        assertEquals(new AbcMetrics(0, 1, 0), classes.get(formatter).abc());

        ClassMetricsCalculator.Result result = new ClassMetricsCalculator().calculate(classes);
        assertEquals(1, result.byClass().size());
        assertEquals(new AbcMetrics(2, 6, 3), result.abc());
        assertEquals(7.0, result.abc().value());
    }

    private void addClass(JarOutputStream output, String name) throws IOException {
        String resource = name + ".class";
        try (InputStream input = getClass().getResourceAsStream("/" + resource)) {
            if (input == null) {
                throw new IOException("Missing test class: " + resource);
            }
            output.putNextEntry(new JarEntry(resource));
            input.transferTo(output);
            output.closeEntry();
        }
    }

    static final class Sample {
        static int initial = seed();

        static int seed() {
            return 1;
        }

        static int measure(int value) {
            int current = value;
            current++;
            if (current == 0) {
                current = seed();
            }
            switch (current) {
                case 0, 1, 2:
                    return seed();
                default:
                    return sparse(current);
            }
        }

        static int sparse(int value) {
            return switch (value) {
                case 1, 100 -> 1;
                default -> 0;
            };
        }
    }

    interface Formatter {
        void noCode();

        default String format(int value) {
            return "number=" + value;
        }
    }
}
