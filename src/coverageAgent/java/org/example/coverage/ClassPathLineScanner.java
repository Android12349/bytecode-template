package org.example.coverage;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

final class ClassPathLineScanner {
    private final CoverageClassFilter filter;
    private final Map<String, Set<Integer>> classes = new HashMap<>();

    ClassPathLineScanner(CoverageClassFilter filter) {
        this.filter = filter;
    }

    Map<String, Set<Integer>> scan() {
        String classPath = System.getProperty("java.class.path", "");
        for (String entry : classPath.split(Pattern.quote(File.pathSeparator), -1)) {
            try {
                Path path = Path.of(entry.isEmpty() ? "." : entry);
                if (Files.isDirectory(path)) {
                    scanDirectory(path.resolve(filter.internalPrefix()));
                } else if (Files.isRegularFile(path)) {
                    scanJar(path);
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("Could not scan coverage classpath entry " + entry + ": " + e.getMessage());
            }
        }
        return Map.copyOf(classes);
    }

    private void scanDirectory(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var files = Files.walk(directory)) {
            files.filter(path -> Files.isRegularFile(path) && path.toString().endsWith(".class"))
                    .forEach(path -> readClass(path.toString(), () -> Files.newInputStream(path)));
        }
    }

    private void scanJar(Path path) throws IOException {
        try (JarFile jar = new JarFile(path.toFile(), false, ZipFile.OPEN_READ, JarFile.runtimeVersion());
             var entries = jar.versionedStream()) {
            entries.filter(entry -> entry.getName().endsWith(".class") && entry.getName().startsWith(filter.internalPrefix()))
                    .forEach(entry -> readJarClass(path, jar, entry));
        }
    }

    private void readJarClass(Path path, JarFile jar, JarEntry entry) {
        readClass(path + "!/" + entry.getName(), () -> jar.getInputStream(entry));
    }

    private void readClass(String source, ClassInput classInput) {
        try (InputStream input = classInput.open()) {
            ClassReader reader = new ClassReader(input);
            String internalName = reader.getClassName();
            String className = internalName.replace('/', '.');
            if (!filter.includes(internalName) || classes.containsKey(className)) {
                return;
            }

            ClassNode type = new ClassNode();
            reader.accept(type, ClassReader.SKIP_FRAMES);
            Set<Integer> lines = new HashSet<>();
            for (MethodNode method : type.methods) {
                ExecutableLines.forEach(method, (instruction, line) -> lines.add(line));
            }
            classes.put(className, Set.copyOf(lines));
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not read coverage lines from " + source + ": " + e.getMessage());
        }
    }

    @FunctionalInterface
    private interface ClassInput {
        InputStream open() throws IOException;
    }
}
