package org.example;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class JsonReportWriter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    void write(Path inputJar, Path output, AnalysisReport report) throws IOException {
        Path target = output.toAbsolutePath();
        if (Files.exists(target) && Files.isSameFile(inputJar, target)) {
            throw new IOException("Output path points to the input JAR");
        }
        Path directory = target.getParent();
        if (directory == null || Files.isDirectory(target)) {
            throw new IOException("Output path is a directory");
        }

        Files.createDirectories(directory);
        Path temporaryFile = Files.createTempFile(directory, ".bytecode-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporaryFile)) {
                GSON.toJson(report, writer);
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
}
