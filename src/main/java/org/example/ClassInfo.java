package org.example;

import org.objectweb.asm.Opcodes;

import java.util.List;

public record ClassInfo(
        String name,
        String superName,
        List<String> interfaces,
        int access,
        List<Member> fields,
        List<Member> methods,
        AbcMetrics abc,
        List<MethodBridge> methodBridges
) {
    public ClassInfo {
        interfaces = List.copyOf(interfaces);
        fields = List.copyOf(fields);
        methods = List.copyOf(methods);
        methodBridges = List.copyOf(methodBridges);
    }

    public boolean isInterface() {
        return (access & Opcodes.ACC_INTERFACE) != 0;
    }

    public record Member(String name, String descriptor, int access) {
    }

    public record MethodBridge(String name, String descriptor, String targetDescriptor) {
    }
}
