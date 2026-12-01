package io.scannerlib.fabric;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.ScanFilter;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.annotation.ElementType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Scans class files under a mod root (directory or jar) for requested annotations.
 */
final class ClassFileScanner {
    private ClassFileScanner() {
    }

    static void scanRoot(Path root, String ownerModId, Map<String, ScanFilter> filters,
                         List<AnnotationHit> out) throws IOException {
        if (Files.isDirectory(root)) {
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".class"))
                        .forEach(path -> {
                            try {
                                scanClass(Files.readAllBytes(path), ownerModId, filters, out);
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                        });
            } catch (UncheckedIOException e) {
                throw e.getCause();
            }
            return;
        }

        if (Files.isRegularFile(root) && root.toString().endsWith(".jar")) {
            try (JarFile jar = new JarFile(root.toFile())) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.isDirectory() || !entry.getName().endsWith(".class")) {
                        continue;
                    }
                    try (InputStream stream = jar.getInputStream(entry)) {
                        scanClass(stream.readAllBytes(), ownerModId, filters, out);
                    }
                }
            }
        }
    }

    static void scanClass(byte[] bytes, String ownerModId, Map<String, ScanFilter> filters,
                          List<AnnotationHit> out) {
        ClassReader reader = new ClassReader(bytes);
        String className = reader.getClassName().replace('/', '.');
        boolean anyRequested = filters.values().stream().anyMatch(filter -> filter.matches(className));
        if (!anyRequested) {
            return;
        }
        reader.accept(new ClassScanner(reader.getClassName(), ownerModId, filters, out),
                ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private static String annotationName(String descriptor) {
        return Type.getType(descriptor).getClassName();
    }

    private static Object normalize(Object value) {
        if (value instanceof Type type) {
            return type.getClassName();
        }
        return value;
    }

    private static final class ClassScanner extends ClassVisitor {
        private final String ownerModId;
        private final Map<String, ScanFilter> filters;
        private final List<AnnotationHit> out;
        private final String className;

        private ClassScanner(String internalClassName, String ownerModId,
                             Map<String, ScanFilter> filters, List<AnnotationHit> out) {
            super(Opcodes.ASM9);
            this.className = internalClassName.replace('/', '.');
            this.ownerModId = ownerModId;
            this.filters = filters;
            this.out = out;
        }

        private boolean accepts(String annotationName) {
            ScanFilter filter = filters.get(annotationName);
            return filter != null && filter.matches(className);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
            String annotationName = annotationName(descriptor);
            return accepts(annotationName)
                    ? new HitCollector(annotationName, ownerModId, ElementType.TYPE, className, null, out)
                    : null;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            return new FieldVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    String annotationName = annotationName(annotationDescriptor);
                    return accepts(annotationName)
                            ? new HitCollector(annotationName, ownerModId, ElementType.FIELD, className, name, out)
                            : null;
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            ElementType targetType = "<init>".equals(name) ? ElementType.CONSTRUCTOR : ElementType.METHOD;
            String memberName = name + descriptor;
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                    String annotationName = annotationName(annotationDescriptor);
                    return accepts(annotationName)
                            ? new HitCollector(annotationName, ownerModId, targetType, className, memberName, out)
                            : null;
                }
            };
        }
    }

    private static final class HitCollector extends AnnotationVisitor {
        private final String annotationName;
        private final String ownerModId;
        private final ElementType targetType;
        private final String className;
        private final String memberName;
        private final List<AnnotationHit> out;
        private final Map<String, Object> values = new LinkedHashMap<>();

        private HitCollector(String annotationName, String ownerModId, ElementType targetType,
                             String className, String memberName, List<AnnotationHit> out) {
            super(Opcodes.ASM9);
            this.annotationName = annotationName;
            this.ownerModId = ownerModId;
            this.targetType = targetType;
            this.className = className;
            this.memberName = memberName;
            this.out = out;
        }

        @Override
        public void visit(String name, Object value) {
            if (name != null) {
                values.put(name, normalize(value));
            }
        }

        @Override
        public void visitEnum(String name, String descriptor, String value) {
            if (name != null) {
                values.put(name, value);
            }
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String descriptor) {
            Map<String, Object> nested = new LinkedHashMap<>();
            return new MapCollector(nested, () -> {
                if (name != null) {
                    values.put(name, nested);
                }
            });
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            List<Object> list = new ArrayList<>();
            return new ArrayCollector(list, () -> {
                if (name != null) {
                    values.put(name, list);
                }
            });
        }

        @Override
        public void visitEnd() {
            out.add(new AnnotationHit(annotationName, ownerModId, targetType, className, memberName, values));
        }
    }

    private static final class MapCollector extends AnnotationVisitor {
        private final Map<String, Object> values;
        private final Runnable onEnd;

        private MapCollector(Map<String, Object> values, Runnable onEnd) {
            super(Opcodes.ASM9);
            this.values = values;
            this.onEnd = onEnd;
        }

        @Override
        public void visit(String name, Object value) {
            if (name != null) {
                values.put(name, normalize(value));
            }
        }

        @Override
        public void visitEnum(String name, String descriptor, String value) {
            if (name != null) {
                values.put(name, value);
            }
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String descriptor) {
            Map<String, Object> nested = new LinkedHashMap<>();
            return new MapCollector(nested, () -> {
                if (name != null) {
                    values.put(name, nested);
                }
            });
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            List<Object> list = new ArrayList<>();
            return new ArrayCollector(list, () -> {
                if (name != null) {
                    values.put(name, list);
                }
            });
        }

        @Override
        public void visitEnd() {
            onEnd.run();
        }
    }

    private static final class ArrayCollector extends AnnotationVisitor {
        private final List<Object> values;
        private final Runnable onEnd;

        private ArrayCollector(List<Object> values, Runnable onEnd) {
            super(Opcodes.ASM9);
            this.values = values;
            this.onEnd = onEnd;
        }

        @Override
        public void visit(String name, Object value) {
            values.add(normalize(value));
        }

        @Override
        public void visitEnum(String name, String descriptor, String value) {
            values.add(value);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String descriptor) {
            Map<String, Object> nested = new LinkedHashMap<>();
            return new MapCollector(nested, () -> values.add(nested));
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            List<Object> nested = new ArrayList<>();
            return new ArrayCollector(nested, () -> values.add(nested));
        }

        @Override
        public void visitEnd() {
            onEnd.run();
        }
    }
}
