package org.example.coverage;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.function.ObjIntConsumer;

final class ExecutableLines {
    private ExecutableLines() {
    }

    static void forEach(MethodNode method, ObjIntConsumer<AbstractInsnNode> action) {
        int pendingLine = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction instanceof LineNumberNode line) {
                pendingLine = line.line;
            } else if (pendingLine >= 0 && instruction.getOpcode() >= 0) {
                action.accept(instruction, pendingLine);
                pendingLine = -1;
            }
        }
    }
}
