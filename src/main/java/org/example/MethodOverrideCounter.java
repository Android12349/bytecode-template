package org.example;

import org.objectweb.asm.Opcodes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class MethodOverrideCounter {
    private static final int EXCLUDED_FLAGS = Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE
            | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE;

    private final Map<String, ClassInfo> classes;

    MethodOverrideCounter(Map<String, ClassInfo> classes) {
        this.classes = classes;
    }

    int count(ClassInfo classInfo) {
        Set<MethodSignature> ancestorMethods = accessibleAncestorMethods(classInfo);
        Set<MethodSignature> bridgeTargets = new HashSet<>();
        for (ClassInfo.MethodBridge bridge : classInfo.methodBridges()) {
            if (ancestorMethods.contains(new MethodSignature(bridge.name(), bridge.descriptor()))) {
                bridgeTargets.add(new MethodSignature(bridge.name(), bridge.targetDescriptor()));
            }
        }

        int count = 0;
        for (ClassInfo.Member method : classInfo.methods()) {
            if (isEligible(method)) {
                MethodSignature signature = new MethodSignature(method.name(), method.descriptor());
                if (ancestorMethods.contains(signature) || bridgeTargets.contains(signature)) {
                    count++;
                }
            }
        }
        return count;
    }

    private Set<MethodSignature> accessibleAncestorMethods(ClassInfo classInfo) {
        Set<MethodSignature> methods = new HashSet<>();
        Set<String> visited = new HashSet<>();
        visited.add(classInfo.name());
        String childPackage = packageName(classInfo.name());
        Deque<String> pending = new ArrayDeque<>();
        addParents(classInfo, pending);

        while (!pending.isEmpty()) {
            String name = pending.pop();
            if (!visited.add(name)) {
                continue;
            }
            ClassInfo ancestor = classes.get(name);
            if (ancestor == null) {
                continue;
            }

            boolean samePackage = childPackage.equals(packageName(name));
            for (ClassInfo.Member method : ancestor.methods()) {
                if (isEligible(method) && (method.access() & Opcodes.ACC_FINAL) == 0
                        && (samePackage || (method.access() & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0)) {
                    methods.add(new MethodSignature(method.name(), method.descriptor()));
                }
            }
            addParents(ancestor, pending);
        }
        return methods;
    }

    private static void addParents(ClassInfo classInfo, Deque<String> pending) {
        if (classInfo.superName() != null && !classInfo.isInterface()) {
            pending.push(classInfo.superName());
        }
        pending.addAll(classInfo.interfaces());
    }

    private static boolean isEligible(ClassInfo.Member method) {
        return (method.access() & EXCLUDED_FLAGS) == 0 && !method.name().startsWith("<");
    }

    private static String packageName(String className) {
        return className.substring(0, className.lastIndexOf('/') + 1);
    }

    private record MethodSignature(String name, String descriptor) {
    }
}
