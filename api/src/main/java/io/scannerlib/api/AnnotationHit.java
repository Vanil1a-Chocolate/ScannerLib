package io.scannerlib.api;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One annotation usage found by a loader backend.
 *
 * <p>{@link #rawValues()} contains only values explicitly written in source.
 * Class-valued members are normalized to class-name strings, enum members to
 * enum constant names, and array members to lists. Annotation defaults are not
 * included; use {@link #readAnnotation(Class)} when defaults are needed.</p>
 */
public record AnnotationHit(
        String annotationClassName,
        String ownerModId,
        ElementType targetType,
        String className,
        String memberName,
        Map<String, Object> rawValues
) {
    public AnnotationHit {
        rawValues = rawValues == null ? Map.of() : Map.copyOf(rawValues);
    }

    /** Loads the annotated class without initializing it. */
    public Class<?> loadClass() {
        return loadClass(false);
    }

    public Class<?> loadClass(boolean initialize) {
        ClassLoader tccl = Thread.currentThread().getContextClassLoader();
        if (tccl != null) {
            try {
                return Class.forName(className, initialize, tccl);
            } catch (ClassNotFoundException ignored) {
                // Fall through to ScannerLib's own loader.
            }
        }
        try {
            return Class.forName(className, initialize, AnnotationHit.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Cannot load class " + className + " for " + source(), e);
        }
    }

    /**
     * Reads the annotation on the annotated element, applying annotation defaults.
     * Supports TYPE, FIELD, METHOD and CONSTRUCTOR. Returns {@code null} when the
     * annotation is absent or is not retained at runtime.
     */
    public <A extends Annotation> A readAnnotation(Class<A> annotationType) {
        Class<?> clazz = loadClass(false);
        try {
            return switch (targetType) {
                case TYPE -> clazz.getAnnotation(annotationType);
                case FIELD -> {
                    Field field = clazz.getDeclaredField(memberName);
                    yield field.getAnnotation(annotationType);
                }
                case METHOD -> {
                    Method method = findMethod(clazz, memberName);
                    yield method == null ? null : method.getAnnotation(annotationType);
                }
                case CONSTRUCTOR -> {
                    Constructor<?> constructor = findConstructor(clazz, memberName);
                    yield constructor == null ? null : constructor.getAnnotation(annotationType);
                }
                default -> null;
            };
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("Cannot find field " + className + "#" + memberName + " for " + source(), e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot read annotation " + annotationType.getName() + " from " + source(), e);
        }
    }

    public Object raw(String name) {
        return rawValues.get(name);
    }

    public boolean has(String name) {
        return rawValues.containsKey(name);
    }

    public String string(String name) {
        return asString(rawValues.get(name));
    }

    public List<String> strings(String name) {
        Object value = rawValues.get(name);
        if (value == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        collectStrings(value, result);
        return List.copyOf(result);
    }

    public boolean bool(String name) {
        Object value = rawValues.get(name);
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    public int integer(String name) {
        Object value = rawValues.get(name);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public String enumName(String name) {
        return string(name);
    }

    public String classValue(String name) {
        return asString(rawValues.get(name));
    }

    public List<String> classValues(String name) {
        return strings(name);
    }

    public String source() {
        return className + (memberName == null ? "" : "#" + memberName) + " (" + targetType + ")";
    }

    private Method findMethod(Class<?> clazz, String signature) {
        if (signature == null) {
            return null;
        }
        int paren = signature.indexOf('(');
        String name = paren >= 0 ? signature.substring(0, paren) : signature;
        String descriptor = paren >= 0 ? signature.substring(paren) : null;
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.getName().equals(name)) {
                continue;
            }
            if (descriptor == null || DescriptorUtils.methodDescriptor(method).equals(descriptor)) {
                return method;
            }
        }
        return null;
    }

    private Constructor<?> findConstructor(Class<?> clazz, String signature) {
        if (signature == null) {
            return null;
        }
        String descriptor = signature.startsWith("<init>")
                ? signature.substring("<init>".length())
                : signature;
        for (Constructor<?> constructor : clazz.getDeclaredConstructors()) {
            if (descriptor.isEmpty() || DescriptorUtils.constructorDescriptor(constructor).equals(descriptor)) {
                return constructor;
            }
        }
        return null;
    }

    private static String asString(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Class<?> clazz) {
            return clazz.getName();
        }
        return String.valueOf(value);
    }

    private static void collectStrings(Object value, List<String> result) {
        if (value == null) {
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object element : iterable) {
                collectStrings(element, result);
            }
            return;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                collectStrings(Array.get(value, i), result);
            }
            return;
        }
        String string = asString(value);
        if (string != null) {
            result.add(string);
        }
    }

    @Override
    public String toString() {
        return "@" + annotationClassName + " on " + source() + " from " + ownerModId;
    }
}
