package io.scannerlib.fabric;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.ScanFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassFileScannerTest {
    private static final String ANNOTATION = "io.scannerlib.fabric.test.TestEntry";

    @Test
    void scansIncludedClassesAndSkipsExcludedPackages(@TempDir Path directory) throws IOException {
        writeClass(directory, "test/included/Sample");
        writeClass(directory, "test/excluded/Excluded");

        List<AnnotationHit> hits = new ArrayList<>();
        Map<String, ScanFilter> filters = Map.of(
                ANNOTATION,
                ScanFilter.of(List.of("test.included"), List.of("test.excluded"))
        );
        ClassFileScanner.scanRoot(directory, "testmod", filters, hits);

        assertEquals(3, hits.size());
        assertTrue(hits.stream().allMatch(hit -> hit.ownerModId().equals("testmod")));
        assertTrue(hits.stream().allMatch(hit -> hit.className().equals("test.included.Sample")));

        AnnotationHit classHit = find(hits, ElementType.TYPE, null);
        assertEquals("class-value", classHit.string("value"));
        assertEquals("java.lang.String", classHit.classValue("type"));
        assertEquals(List.of("a", "b"), classHit.strings("tags"));

        AnnotationHit fieldHit = find(hits, ElementType.FIELD, "FIELD");
        assertEquals("field-value", fieldHit.string("value"));

        AnnotationHit methodHit = find(hits, ElementType.METHOD, "method()V");
        assertEquals("method-value", methodHit.string("value"));
    }

    @Test
    void filterUsesPackageBoundaries() {
        ScanFilter filter = ScanFilter.of(Set.of("com.example.mod"), Set.of());

        assertTrue(filter.matches("com.example.mod"));
        assertTrue(filter.matches("com.example.mod.sub.Sample"));
        assertTrue(filter.matches("com.example.mod.Sample$Inner"));
        assertTrue(!filter.matches("com.example.mod2.Sample"));
    }

    private static AnnotationHit find(List<AnnotationHit> hits, ElementType target, String member) {
        return hits.stream()
                .filter(hit -> hit.targetType() == target)
                .filter(hit -> member == null ? hit.memberName() == null : member.equals(hit.memberName()))
                .findFirst()
                .orElseThrow();
    }

    private static void writeClass(Path directory, String internalName) throws IOException {
        Path classFile = directory.resolve(internalName + ".class");
        Files.createDirectories(classFile.getParent());
        Files.write(classFile, sampleClass(internalName));
    }

    private static byte[] sampleClass(String internalName) {
        String descriptor = "L" + ANNOTATION.replace('.', '/') + ";";
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);

        AnnotationVisitor classAnnotation = writer.visitAnnotation(descriptor, true);
        classAnnotation.visit("value", "class-value");
        classAnnotation.visit("type", Type.getType(String.class));
        AnnotationVisitor tags = classAnnotation.visitArray("tags");
        tags.visit(null, "a");
        tags.visit(null, "b");
        tags.visitEnd();
        classAnnotation.visitEnd();

        FieldVisitor field = writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
                "FIELD", "Ljava/lang/String;", null, null);
        AnnotationVisitor fieldAnnotation = field.visitAnnotation(descriptor, true);
        fieldAnnotation.visit("value", "field-value");
        fieldAnnotation.visitEnd();
        field.visitEnd();

        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
                "method", "()V", null, null);
        AnnotationVisitor methodAnnotation = method.visitAnnotation(descriptor, true);
        methodAnnotation.visit("value", "method-value");
        methodAnnotation.visitEnd();
        method.visitCode();
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();

        writer.visitEnd();
        return writer.toByteArray();
    }
}
