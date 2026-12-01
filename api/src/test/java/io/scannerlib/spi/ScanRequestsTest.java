package io.scannerlib.spi;

import io.scannerlib.api.ScanFilter;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanRequestsTest {
    @Test
    void mergeUnionsFiltersForTheSameAnnotation() {
        Map<String, ScanFilter> merged = ScanRequests.merge(List.of(
                new ScanRequest("test.Entry", ScanFilter.of(List.of("a"), List.of("x"))),
                new ScanRequest("test.Entry", ScanFilter.of(List.of("b"), List.of("y")))
        ));

        assertEquals(Set.of("a", "b"), merged.get("test.Entry").include());
        assertEquals(Set.of("x", "y"), merged.get("test.Entry").exclude());
    }

    @Test
    void unrestrictedIncludeDropsTheIncludeRestriction() {
        Map<String, ScanFilter> merged = ScanRequests.merge(List.of(
                new ScanRequest("test.Entry", ScanFilter.of(List.of("a"), List.of("x"))),
                new ScanRequest("test.Entry", ScanFilter.of(List.of(), List.of("y")))
        ));

        assertTrue(merged.get("test.Entry").include().isEmpty());
        assertEquals(Set.of("x", "y"), merged.get("test.Entry").exclude());
    }

    @Test
    void preservesDistinctAnnotationsAndRequestOrder() {
        Map<String, ScanFilter> merged = ScanRequests.merge(List.of(
                new ScanRequest("test.First", ScanFilter.ALL),
                new ScanRequest("test.Second", ScanFilter.ALL)
        ));

        assertEquals(List.of("test.First", "test.Second"), List.copyOf(merged.keySet()));
    }

    @Test
    void nullAndEmptyRequestsAreIgnored() {
        assertTrue(ScanRequests.merge(null).isEmpty());
        assertTrue(ScanRequests.merge(List.of()).isEmpty());
        assertTrue(ScanRequests.merge(Arrays.asList(null, null)).isEmpty());
    }
}
