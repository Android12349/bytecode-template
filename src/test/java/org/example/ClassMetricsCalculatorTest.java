package org.example;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassMetricsCalculatorTest {
    private final ClassMetricsCalculator calculator = new ClassMetricsCalculator();

    @Test
    void countsDeclaredFieldsAndSuperclassLinksInsideTheJar() {
        ClassInfo.Member instanceField = new ClassInfo.Member("value", "I", Opcodes.ACC_PRIVATE);
        ClassInfo.Member generatedStaticField = new ClassInfo.Member(
                "generated", "I", Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC);
        ClassInfo.Member interfaceConstant = new ClassInfo.Member(
                "CONSTANT", "I", Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL);

        Map<String, ClassInfo> classes = new LinkedHashMap<>();
        classes.put("Leaf", new ClassInfo("Leaf", "Middle", List.of(), 0, List.of(), List.of(), AbcMetrics.ZERO, List.of()));
        classes.put("Middle", new ClassInfo("Middle", "Root", List.of("Marker"), 0,
                List.of(generatedStaticField), List.of(), AbcMetrics.ZERO, List.of()));
        classes.put("Root", new ClassInfo("Root", "external/Base", List.of(), Opcodes.ACC_ABSTRACT,
                List.of(instanceField), List.of(), AbcMetrics.ZERO, List.of()));
        classes.put("Separate", new ClassInfo("Separate", "java/lang/Object", List.of(), 0,
                List.of(), List.of(), AbcMetrics.ZERO, List.of()));
        classes.put("Marker", new ClassInfo("Marker", "java/lang/Object", List.of(), Opcodes.ACC_INTERFACE,
                List.of(interfaceConstant), List.of(), AbcMetrics.ZERO, List.of()));

        ClassMetricsCalculator.Result result = calculator.calculate(classes);

        assertEquals(new ClassMetricsCalculator.ClassMetrics(0, 1, 0), result.byClass().get("Root"));
        assertEquals(new ClassMetricsCalculator.ClassMetrics(1, 1, 0), result.byClass().get("Middle"));
        assertEquals(new ClassMetricsCalculator.ClassMetrics(2, 0, 0), result.byClass().get("Leaf"));
        assertEquals(new ClassMetricsCalculator.ClassMetrics(0, 0, 0), result.byClass().get("Separate"));
        assertFalse(result.byClass().containsKey("Marker"));
        assertEquals(2, result.maxInheritanceDepth());
        assertEquals(0.75, result.averageInheritanceDepth());
        assertEquals(0.5, result.averageFieldCount());
    }

    @Test
    void returnsZerosWhenThereAreNoClassesToCount() {
        ClassInfo marker = new ClassInfo("Marker", "java/lang/Object", List.of(), Opcodes.ACC_INTERFACE,
                List.of(), List.of(), AbcMetrics.ZERO, List.of());

        ClassMetricsCalculator.Result result = calculator.calculate(Map.of("Marker", marker));

        assertTrue(result.byClass().isEmpty());
        assertEquals(0, result.maxInheritanceDepth());
        assertEquals(0.0, result.averageInheritanceDepth());
        assertEquals(0.0, result.averageFieldCount());
        assertEquals(0.0, result.averageOverriddenMethodCount());
    }

    @Test
    void rejectsCyclicSuperclassChains() {
        ClassInfo first = new ClassInfo("First", "Second", List.of(), 0, List.of(), List.of(), AbcMetrics.ZERO, List.of());
        ClassInfo second = new ClassInfo("Second", "First", List.of(), 0, List.of(), List.of(), AbcMetrics.ZERO, List.of());

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(Map.of("First", first, "Second", second)));
    }
}
