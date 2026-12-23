package org.example.coverage;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

final class LineCoverageTransformer implements ClassFileTransformer {
    private static final String TRACKER_OWNER = Type.getInternalName(CoverageTracker.class);

    private final String packagePrefix;

    LineCoverageTransformer(String targetPackage) {
        packagePrefix = targetPackage.replace('.', '/') + "/";
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null || !className.startsWith(packagePrefix)
                || className.startsWith("org/example/coverage/") || className.startsWith("org/objectweb/asm/")
                || !canAccessTracker(loader)) {
            return null;
        }

        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            ClassNode type = new ClassNode();
            reader.accept(type, 0);

            String sourceClass = className.replace('/', '.');
            boolean changed = false;
            for (MethodNode method : type.methods) {
                changed |= insertProbes(method, sourceClass);
            }
            if (!changed) {
                return null;
            }

            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            System.err.println("Could not instrument " + className + ": " + e.getMessage());
            return null;
        }
    }

    private static boolean insertProbes(MethodNode method, String className) {
        boolean changed = false;
        int pendingLine = -1;

        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction instanceof LineNumberNode line) {
                pendingLine = line.line;
            } else if (pendingLine >= 0 && instruction.getOpcode() >= 0) {
                InsnList probe = new InsnList();
                probe.add(new LdcInsnNode(className));
                probe.add(new LdcInsnNode(pendingLine));
                probe.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TRACKER_OWNER, "hit", "(Ljava/lang/String;I)V", false));
                method.instructions.insertBefore(instruction, probe);
                pendingLine = -1;
                changed = true;
            }
        }
        return changed;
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
