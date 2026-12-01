package io.scannerlib.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanFilterTest {
    @Test
    void packagePrefixMatchesSubpackagesAndNestedClasses() {
        ScanFilter filter = ScanFilter.of(List.of("com.example.mod"), List.of());

        assertTrue(filter.matches("com.example.mod"));
        assertTrue(filter.matches("com.example.mod.Sample"));
        assertTrue(filter.matches("com.example.mod.sub.Sample"));
        assertTrue(filter.matches("com.example.mod.Sample$Inner"));
        assertFalse(filter.matches("com.example.mod2.Sample"));
        assertFalse(filter.matches("com.example.modding.Sample"));
        assertFalse(filter.matches("com.example"));
    }

    @Test
    void fullClassNameMatchesOnlyThatClassAndItsNestedClasses() {
        ScanFilter filter = ScanFilter.of(List.of("com.example.mod.Sample"), List.of());

        assertTrue(filter.matches("com.example.mod.Sample"));
        assertTrue(filter.matches("com.example.mod.Sample$Inner"));
        assertFalse(filter.matches("com.example.mod.Sample2"));
        assertFalse(filter.matches("com.example.mod.Other"));
    }

    @Test
    void excludeWinsOverInclude() {
        ScanFilter filter = ScanFilter.of(
                List.of("com.example.mod"),
                List.of("com.example.mod.internal")
        );

        assertTrue(filter.matches("com.example.mod.Sample"));
        assertFalse(filter.matches("com.example.mod.internal.Sample"));
    }

    @Test
    void emptyIncludeIsUnrestricted() {
        ScanFilter filter = ScanFilter.of(List.of(), List.of("com.example.mod.internal"));

        assertTrue(filter.matches("any.other.Class"));
        assertFalse(filter.matches("com.example.mod.internal.Sample"));
        assertFalse(filter.isUnrestricted());
    }

    @Test
    void mergeUnionsIncludesAndExcludes() {
        ScanFilter merged = ScanFilter.of(List.of("a"), List.of("x"))
                .merge(ScanFilter.of(List.of("b"), List.of("y")));

        assertEquals(Set.of("a", "b"), merged.include());
        assertEquals(Set.of("x", "y"), merged.exclude());
    }

    @Test
    void mergeWithUnrestrictedIncludeDropsIncludeRestriction() {
        ScanFilter merged = ScanFilter.of(List.of(), List.of("x"))
                .merge(ScanFilter.of(List.of("b"), List.of("y")));

        assertTrue(merged.include().isEmpty());
        assertEquals(Set.of("x", "y"), merged.exclude());
    }

    @Test
    void normalizesWhitespaceAndTrailingDots() {
        ScanFilter filter = ScanFilter.of(List.of(" com.example.mod. ", "", "   "), List.of());

        assertEquals(Set.of("com.example.mod"), filter.include());
        assertTrue(filter.matches("com.example.mod.Sample"));
    }

    @Test
    void nullFilterIsHandled() {
        ScanFilter filter = ScanFilter.of(List.of("a"), List.of());
        assertEquals(filter, filter.merge(null));
    }
}
