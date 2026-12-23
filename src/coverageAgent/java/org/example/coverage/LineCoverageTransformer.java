package org.example.coverage;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.HashSet;
import java.util.Set;

final class LineCoverageTransformer implements ClassFileTransformer {
    private static final String TRACKER_OWNER = Type.getInternalName(CoverageTracker.class);

    private final CoverageClassFilter filter;

    LineCoverageTransformer(CoverageClassFilter filter) {
        this.filter = filter;
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!filter.includes(className) || !canAccessTracker(loader)) {
            return null;
        }

        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            ClassNode type = new ClassNode();
            reader.accept(type, 0);

            String sourceClass = className.replace('/', '.');
            Set<Integer> executableLines = new HashSet<>();
            for (MethodNode method : type.methods) {
                ExecutableLines.forEach(method, (instruction, line) -> {
                    executableLines.add(line);
                    insertProbe(method, instruction, sourceClass, line);
                });
            }
            if (executableLines.isEmpty()) {
                CoverageTracker.registerClass(sourceClass, executableLines);
                return null;
            }

            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            byte[] transformed = writer.toByteArray();
            CoverageTracker.registerClass(sourceClass, executableLines);
            return transformed;
        } catch (RuntimeException e) {
            System.err.println("Could not instrument " + className + ": " + e.getMessage());
            return null;
        }
    }

    private static void insertProbe(MethodNode method, AbstractInsnNode instruction, String className, int line) {
        InsnList probe = new InsnList();
        probe.add(new LdcInsnNode(className));
        probe.add(new LdcInsnNode(line));
        probe.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TRACKER_OWNER, "hit", "(Ljava/lang/String;I)V", false));
        method.instructions.insertBefore(instruction, probe);
    }

    private static boolean canAccessTracker(ClassLoader loader) {
        ClassLoader trackerLoader = CoverageTracker.class.getClassLoader();
        for (ClassLoader current = loader; current != null; current = current.getParent()) {
            if (current == trackerLoader) {
                return true;
            }
        }
        return false;
    }
}
