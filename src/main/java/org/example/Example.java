package org.example;

import java.io.IOException;
import java.nio.file.Path;

public class Example {
    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: Example [path-to-jar]");
            System.exit(1);
        }

        String jarPath = args.length == 0 ? "src/main/resources/sample.jar" : args[0];
        try {
            for (ClassInfo classInfo : new JarClassReader().read(Path.of(jarPath)).values()) {
                System.out.println(classInfo.name());
                System.out.println("  Superclass: " + classInfo.superName());
                System.out.println("  Interfaces: " + classInfo.interfaces());
                System.out.println("  Fields:");
                for (ClassInfo.Member field : classInfo.fields()) {
                    System.out.println("    " + field.name() + " " + field.descriptor());
                }
                System.out.println("  Methods:");
                for (ClassInfo.Member method : classInfo.methods()) {
                    System.out.println("    " + method.name() + method.descriptor());
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not read JAR " + jarPath + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
