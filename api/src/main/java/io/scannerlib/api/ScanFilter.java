package io.scannerlib.api;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Class-name prefix filter for annotation scanning.
 *
 * <p>Prefixes are package names or full class names. A package prefix
 * {@code com.example.mod} matches {@code com.example.mod} and its subpackages,
 * but not {@code com.example.mod2}. Excludes take priority over includes.</p>
 */
public record ScanFilter(Set<String> include, Set<String> exclude) {
    public static final ScanFilter ALL = new ScanFilter(Set.of(), Set.of());

    public ScanFilter {
        include = normalize(include);
        exclude = normalize(exclude);
    }

    public static ScanFilter of(Collection<String> include, Collection<String> exclude) {
        return new ScanFilter(toSet(include), toSet(exclude));
    }

    /**
     * Merges two filters. Includes are unioned; if either side has no include
     * restriction, the merged filter has no include restriction. Excludes are
     * always unioned.
     */
    public ScanFilter merge(ScanFilter other) {
        if (other == null) {
            return this;
        }
        Set<String> mergedInclude;
        if (include.isEmpty() || other.include.isEmpty()) {
            mergedInclude = Set.of();
        } else {
            mergedInclude = new LinkedHashSet<>(include);
            mergedInclude.addAll(other.include);
        }
        Set<String> mergedExclude = new LinkedHashSet<>(exclude);
        mergedExclude.addAll(other.exclude);
        return new ScanFilter(mergedInclude, mergedExclude);
    }

    public boolean matches(String className) {
        if (className == null || className.isEmpty()) {
            return false;
        }
        if (!include.isEmpty() && include.stream().noneMatch(prefix -> matchesPrefix(className, prefix))) {
            return false;
        }
        return exclude.stream().noneMatch(prefix -> matchesPrefix(className, prefix));
    }

    public boolean isUnrestricted() {
        return include.isEmpty() && exclude.isEmpty();
    }

    private static boolean matchesPrefix(String className, String prefix) {
        return className.equals(prefix)
                || className.startsWith(prefix + ".")
                || className.startsWith(prefix + "$");
    }

    private static Set<String> normalize(Set<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String normalized = value.trim();
            while (normalized.endsWith(".")) {
                normalized = normalized.substring(0, normalized.length() - 1);
            }
            if (!normalized.isEmpty()) {
                result.add(normalized);
            }
        }
        return Set.copyOf(result);
    }

    private static Set<String> toSet(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        return new LinkedHashSet<>(values);
    }
}
