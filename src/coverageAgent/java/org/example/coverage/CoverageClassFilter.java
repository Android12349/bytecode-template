package org.example.coverage;

final class CoverageClassFilter {
    private final String internalPrefix;

    CoverageClassFilter(String targetPackage) {
        internalPrefix = targetPackage.replace('.', '/') + "/";
    }

    String internalPrefix() {
        return internalPrefix;
    }

    boolean includes(String internalName) {
        return internalName != null && internalName.startsWith(internalPrefix)
                && !internalName.startsWith("org/example/coverage/")
                && !internalName.startsWith("org/objectweb/asm/")
                && !internalName.startsWith("com/google/gson/");
    }
}
