package io.scannerlib.api;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Builds JVM descriptors without depending on ASM.
 */
final class DescriptorUtils {
    private DescriptorUtils() {
    }

    static String methodDescriptor(Method method) {
        StringBuilder builder = new StringBuilder("(");
        for (Class<?> parameter : method.getParameterTypes()) {
            appendType(builder, parameter);
        }
        builder.append(')');
        appendType(builder, method.getReturnType());
        return builder.toString();
    }

    static String constructorDescriptor(Constructor<?> constructor) {
        StringBuilder builder = new StringBuilder("(");
        for (Class<?> parameter : constructor.getParameterTypes()) {
            appendType(builder, parameter);
        }
        builder.append(")V");
        return builder.toString();
    }

    private static void appendType(StringBuilder builder, Class<?> type) {
        if (type.isArray()) {
            builder.append('[');
            appendType(builder, type.getComponentType());
            return;
        }
        if (type == void.class) {
            builder.append('V');
        } else if (type == boolean.class) {
            builder.append('Z');
        } else if (type == byte.class) {
            builder.append('B');
        } else if (type == char.class) {
            builder.append('C');
        } else if (type == short.class) {
            builder.append('S');
        } else if (type == int.class) {
            builder.append('I');
        } else if (type == long.class) {
            builder.append('J');
        } else if (type == float.class) {
            builder.append('F');
        } else if (type == double.class) {
            builder.append('D');
        } else {
            builder.append('L').append(type.getName().replace('.', '/')).append(';');
        }
    }
}
