package org.example.coverage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

record CoverageReport(String targetPackage, Summary summary, Map<String, ClassCoverage> classes) {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static CoverageReport from(String targetPackage, Map<String, Set<Integer>> classPathLines) {
        Map<String, Set<Integer>> executable = new TreeMap<>(classPathLines);
        executable.putAll(CoverageTracker.loadedClassLines());

        Map<String, ClassCoverage> classes = new TreeMap<>();
        long totalLines = 0;
        long coveredLines = 0;
        for (var entry : executable.entrySet()) {
            String name = entry.getKey();
            Set<Integer> executed = CoverageTracker.executedLines(name);
            List<Integer> covered = new ArrayList<>();
            List<Integer> missed = new ArrayList<>();
            for (int line : entry.getValue().stream().sorted().toList()) {
                (executed.contains(line) ? covered : missed).add(line);
            }
            int total = covered.size() + missed.size();
            classes.put(name, new ClassCoverage(total, covered.size(), percent(covered.size(), total), covered, missed));
            totalLines += total;
            coveredLines += covered.size();
        }

        Summary summary = new Summary(classes.size(), totalLines, coveredLines, percent(coveredLines, totalLines));
        return new CoverageReport(targetPackage, summary, classes);
    }

    void write(Path output) throws IOException {
        Path target = output.toAbsolutePath();
        if (target.getParent() == null || Files.isDirectory(target)) {
            throw new IOException("Output path is a directory");
        }

        Path directory = Files.createDirectories(target.getParent());
        Path temporaryFile = Files.createTempFile(directory, ".coverage-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporaryFile)) {
                GSON.toJson(this, writer);
                writer.newLine();
            }
            try {
                Files.move(temporaryFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private static double percent(long covered, long total) {
        return total == 0 ? 0.0 : 100.0 * covered / total;
    }

    record Summary(int classCount, long totalLines, long coveredLineCount, double coveragePercentage) {
    }

    record ClassCoverage(int totalLines, int coveredLineCount, double coveragePercentage,
                         List<Integer> coveredLines, List<Integer> missedLines) {
    }
}
