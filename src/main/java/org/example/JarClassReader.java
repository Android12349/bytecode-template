package org.example;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarClassReader {
    public Map<String, ClassInfo> read(Path path) throws IOException {
        Map<String, ClassInfo> classes = new LinkedHashMap<>();
        try (JarFile jar = new JarFile(path.toFile())) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (!isClassEntry(entry)) {
                    continue;
                }

                ClassInfoVisitor visitor = new ClassInfoVisitor();
                try (InputStream input = jar.getInputStream(entry)) {
                    ClassReader reader = new ClassReader(input);
                    reader.accept(visitor, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                } catch (IllegalArgumentException | IndexOutOfBoundsException | NegativeArraySizeException e) {
                    throw new IOException("Invalid class entry " + entry.getName() + ": " + e.getMessage(), e);
                }
                ClassInfo classInfo = visitor.toClassInfo();
                classes.put(classInfo.name(), classInfo);
            }
        }
        return classes;
    }

    private static boolean isClassEntry(JarEntry entry) {
        String name = entry.getName();
        return !entry.isDirectory()
                && name.endsWith(".class")
                && !name.startsWith("META-INF/versions/")
                && !name.equals("module-info.class")
                && !name.equals("package-info.class")
                && !name.endsWith("/package-info.class");
    }

    private static class ClassInfoVisitor extends ClassVisitor {
        private String name;
        private String superName;
        private List<String> interfaces;
        private int access;
        private final List<ClassInfo.Member> fields = new ArrayList<>();
        private final List<ClassInfo.Member> methods = new ArrayList<>();
        private final List<ClassInfo.MethodBridge> methodBridges = new ArrayList<>();
        private final AbcInstructionCounter abcCounter = new AbcInstructionCounter();

        ClassInfoVisitor() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            this.name = name;
            this.superName = superName;
            this.interfaces = List.of(interfaces);
            this.access = access;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            fields.add(new ClassInfo.Member(name, descriptor, access));
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            methods.add(new ClassInfo.Member(name, descriptor, access));
            if ((access & Opcodes.ACC_BRIDGE) == 0 || (access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) != 0) {
                return abcCounter;
            }
            return new MethodVisitor(Opcodes.ASM9, abcCounter) {
                @Override
                public void visitMethodInsn(int opcode, String owner, String targetName, String targetDescriptor,
                                            boolean isInterface) {
                    super.visitMethodInsn(opcode, owner, targetName, targetDescriptor, isInterface);
                    if (opcode != Opcodes.INVOKESTATIC && ClassInfoVisitor.this.name.equals(owner)
                            && name.equals(targetName) && !descriptor.equals(targetDescriptor)) {
                        methodBridges.add(new ClassInfo.MethodBridge(name, descriptor, targetDescriptor));
                    }
                }
            };
        }

        ClassInfo toClassInfo() {
            return new ClassInfo(name, superName, interfaces, access, fields, methods, abcCounter.metrics(), methodBridges);
        }
    }
}
