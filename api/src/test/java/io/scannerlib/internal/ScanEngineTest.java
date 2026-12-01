package io.scannerlib.internal;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.ScanAnnotations;
import io.scannerlib.api.ScanFilter;
import io.scannerlib.spi.ScanRequest;
import io.scannerlib.spi.ScanRequests;
import io.scannerlib.spi.ScannerBackend;
import io.scannerlib.spi.ScannerPlatform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanEngineTest {
    private static final FakeBackend BACKEND = new FakeBackend();

    @BeforeAll
    static void installBackend() {
        ScannerPlatform.install(BACKEND);
    }

    @BeforeEach
    void resetBackend() {
        BACKEND.reset();
    }

    @Test
    void indexesOnlyHitsMatchingTheDeclaredFilter() {
        String annotation = TestEntry.class.getName();
        BACKEND.hits.add(declare(annotation, List.of("test.included"), List.of("test.excluded")));
        BACKEND.hits.add(usage(annotation, "test.included.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.excluded.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.other.Sample", "mod-a"));
        BACKEND.modIds = Set.of("mod-a");

        AnnotationIndex index = ScanEngine.scan();

        assertEquals(1, index.totalHits());
        assertEquals(List.of("test.included.Sample"), index.find(TestEntry.class).stream()
                .map(AnnotationHit::className)
                .toList());
        assertEquals(Set.of(annotation), index.scannedAnnotationNames());
        assertEquals(Set.of("mod-a"), index.modIds());
    }

    @Test
    void mergesMultipleDeclarationsBeforeQueryingTheBackend() {
        String annotation = TestEntry.class.getName();
        BACKEND.hits.add(declare(annotation, List.of("test.a"), List.of("test.a.skip")));
        BACKEND.hits.add(declare(annotation, List.of("test.b"), List.of("test.b.skip")));
        BACKEND.hits.add(usage(annotation, "test.a.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.a.skip.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.b.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.c.Sample", "mod-a"));

        AnnotationIndex index = ScanEngine.scan();

        assertEquals(Set.of("test.a.Sample", "test.b.Sample"), new HashSet<>(index.find(TestEntry.class).stream()
                .map(AnnotationHit::className)
                .toList()));
        ScanRequest request = BACKEND.lastRequests.get(0);
        assertEquals(Set.of("test.a", "test.b"), request.filter().include());
        assertEquals(Set.of("test.a.skip", "test.b.skip"), request.filter().exclude());
    }

    @Test
    void unrestrictedDeclarationRemovesTheIncludeRestriction() {
        String annotation = TestEntry.class.getName();
        BACKEND.hits.add(declare(annotation, List.of("test.a"), List.of()));
        BACKEND.hits.add(declare(annotation, List.of(), List.of("test.skip")));
        BACKEND.hits.add(usage(annotation, "other.Sample", "mod-a"));
        BACKEND.hits.add(usage(annotation, "test.skip.Sample", "mod-a"));

        AnnotationIndex index = ScanEngine.scan();

        assertEquals(List.of("other.Sample"), index.find(TestEntry.class).stream()
                .map(AnnotationHit::className)
                .toList());
    }

    @Test
    void noDeclarationsProducesAnEmptyIndex() {
        BACKEND.hits.add(usage(TestEntry.class.getName(), "test.Sample", "mod-a"));

        AnnotationIndex index = ScanEngine.scan();

        assertEquals(0, index.totalHits());
        assertTrue(index.scannedAnnotationNames().isEmpty());
        assertTrue(index.find(TestEntry.class).isEmpty());
    }

    @Test
    void sortsHitsByModAndClass() {
        String annotation = TestEntry.class.getName();
        BACKEND.hits.add(declare(annotation, List.of(), List.of()));
        BACKEND.hits.add(usage(annotation, "test.Zeta", "mod-b"));
        BACKEND.hits.add(usage(annotation, "test.Alpha", "mod-a"));

        AnnotationIndex index = ScanEngine.scan();

        assertEquals(List.of("test.Alpha", "test.Zeta"), index.find(TestEntry.class).stream()
                .map(AnnotationHit::className)
                .toList());
    }

    private static AnnotationHit declare(String annotation, List<String> include, List<String> exclude) {
        return new AnnotationHit(
                ScanAnnotations.class.getName(),
                "declarations",
                ElementType.TYPE,
                "test.Declarations",
                null,
                Map.of("value", List.of(annotation), "include", include, "exclude", exclude)
        );
    }

    private static AnnotationHit usage(String annotation, String className, String modId) {
        return new AnnotationHit(annotation, modId, ElementType.TYPE, className, null, Map.of());
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @interface TestEntry {
    }

    private static final class FakeBackend implements ScannerBackend {
        private final List<AnnotationHit> hits = new ArrayList<>();
        private List<ScanRequest> lastRequests = List.of();
        private Set<String> modIds = Set.of();

        @Override
        public String loaderName() {
            return "fake";
        }

        @Override
        public List<AnnotationHit> find(Collection<ScanRequest> requests) {
            lastRequests = List.copyOf(requests);
            Map<String, ScanFilter> filters = ScanRequests.merge(requests);
            return hits.stream()
                    .filter(hit -> filters.containsKey(hit.annotationClassName()))
                    .filter(hit -> filters.get(hit.annotationClassName()).matches(hit.className()))
                    .toList();
        }

        @Override
        public Set<String> modIds() {
            return modIds;
        }

        private void reset() {
            hits.clear();
            lastRequests = List.of();
            modIds = Set.of();
        }
    }
}
