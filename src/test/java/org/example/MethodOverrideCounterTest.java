package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class MethodOverrideCounterTest {
    @Test
    void countsDeclarationsOnceAcrossSuperclassAndInterfaceChains(@TempDir Path tempDir) throws IOException {
        Path jar = tempDir.resolve("overrides.jar");
        String prefix = "org/example/MethodOverrideCounterTest$";
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String type : List.of("First", "Second", "Third", "Transform", "Base", "Middle", "Leaf", "Inherited")) {
                String entryName = prefix + type + ".class";
                try (InputStream input = getClass().getResourceAsStream("/" + entryName)) {
                    assertNotNull(input, entryName);
                    output.putNextEntry(new JarEntry(entryName));
                    input.transferTo(output);
                    output.closeEntry();
                }
            }
        }

        Map<String, ClassInfo> classes = new JarClassReader().read(jar);
        ClassMetricsCalculator.Result result = new ClassMetricsCalculator().calculate(classes);

        assertEquals(4, result.byClass().size());
        assertEquals(0, result.byClass().get(prefix + "Base").overriddenMethodCount());
        assertEquals(0, result.byClass().get(prefix + "Middle").overriddenMethodCount());
        assertEquals(3, result.byClass().get(prefix + "Leaf").overriddenMethodCount());
        assertEquals(0, result.byClass().get(prefix + "Inherited").overriddenMethodCount());
        assertEquals(0.75, result.averageOverriddenMethodCount());
        assertEquals(4, classes.get(prefix + "Leaf").abc().branches());
    }

    @Test
    void checksAccessFlagsAndOnlyLooksInsideTheJar() {
        ClassInfo parent = type("first/Parent", "external/Base",
                method("<init>", 0), method("<clinit>", Opcodes.ACC_STATIC), method("packageOnly", 0),
                method("protectedMethod", Opcodes.ACC_PROTECTED), method("hidden", Opcodes.ACC_PRIVATE),
                method("staticMethod", Opcodes.ACC_STATIC), method("generated", Opcodes.ACC_SYNTHETIC),
                method("bridge", Opcodes.ACC_BRIDGE), method("finalMethod", Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL),
                method("childSynthetic", Opcodes.ACC_PUBLIC), method("childBridge", Opcodes.ACC_PUBLIC));
        ClassInfo samePackage = type("first/Child", parent.name(), method("packageOnly", 0));
        ClassInfo otherPackage = type("other/Child", parent.name(),
                method("<init>", 0), method("<clinit>", Opcodes.ACC_STATIC), method("packageOnly", 0),
                method("protectedMethod", Opcodes.ACC_PROTECTED), method("hidden", 0),
                method("staticMethod", Opcodes.ACC_STATIC), method("generated", 0), method("bridge", 0),
                method("finalMethod", Opcodes.ACC_PUBLIC),
                method("childSynthetic", Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC),
                method("childBridge", Opcodes.ACC_PUBLIC | Opcodes.ACC_BRIDGE),
                method("fromExternalBase", Opcodes.ACC_PUBLIC));
        MethodOverrideCounter counter = new MethodOverrideCounter(Map.of(
                parent.name(), parent, samePackage.name(), samePackage, otherPackage.name(), otherPackage));

        assertEquals(0, counter.count(parent));
        assertEquals(1, counter.count(samePackage));
        assertEquals(1, counter.count(otherPackage));
    }

    private ClassInfo type(String name, String parent, ClassInfo.Member... methods) {
        return new ClassInfo(name, parent, List.of(), 0, List.of(), List.of(methods), AbcMetrics.ZERO, List.of());
    }

    private ClassInfo.Member method(String name, int access) {
        return new ClassInfo.Member(name, "()V", access);
    }

    interface First {
        void work(int value);
    }

    interface Second extends First {
    }

    interface Third {
        void work(int value);
    }

    interface Transform<T> {
        T transform(T value);
    }

    abstract static class Base implements Second {
        protected Number value() {
            return 1;
        }
    }

    abstract static class Middle extends Base {
    }

    static class Leaf extends Middle implements Third, Transform<String> {
        @Override
        public void work(int value) {
        }

        void work(String value) {
        }

        @Override
        public Integer value() {
            return 2;
        }

        @Override
        public String transform(String value) {
            return value;
        }
    }

    static class Inherited extends Leaf {
    }
}
