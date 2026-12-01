package io.scannerlib.internal;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.ScanAnnotations;
import io.scannerlib.api.ScanFilter;
import io.scannerlib.spi.ScanRequest;
import io.scannerlib.spi.ScannerBackend;
import io.scannerlib.spi.ScannerPlatform;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loader-neutral scan orchestration:
 * resolve declarations, ask the backend for matching usages, build an index.
 */
public final class ScanEngine {
    private ScanEngine() {
    }

    public static AnnotationIndex scan() {
        ScannerBackend backend = ScannerPlatform.backend();
        if (backend == null) {
            throw new IllegalStateException("[ScannerLib] No loader backend is installed. "
                    + "Install a ScannerLib loader implementation for this loader.");
        }

        List<AnnotationHit> declarationHits = backend.find(List.of(
                new ScanRequest(ScanAnnotations.class.getName(), ScanFilter.ALL)
        ));
        Map<String, ScanFilter> filters = new LinkedHashMap<>();
        for (AnnotationHit hit : declarationHits) {
            ScanFilter filter = ScanFilter.of(hit.strings("include"), hit.strings("exclude"));
            Set<String> annotations = new LinkedHashSet<>();
            collectClassNames(hit.raw("value"), annotations);
            annotations.remove(ScanAnnotations.class.getName());
            for (String annotation : annotations) {
                filters.merge(annotation, filter, ScanFilter::merge);
            }
        }

        List<AnnotationHit> hits = filters.isEmpty()
                ? List.of()
                : backend.find(filters.entrySet().stream()
                        .map(entry -> new ScanRequest(entry.getKey(), entry.getValue()))
                        .toList());

        List<AnnotationHit> filtered = new ArrayList<>();
        for (AnnotationHit hit : hits) {
            ScanFilter filter = filters.get(hit.annotationClassName());
            if (filter != null && filter.matches(hit.className())) {
                filtered.add(hit);
            }
        }

        List<AnnotationHit> sorted = new ArrayList<>(filtered);
        sorted.sort(Comparator
                .comparing(AnnotationHit::ownerModId)
                .thenComparing(hit -> hit.targetType().name())
                .thenComparing(AnnotationHit::className)
                .thenComparing(hit -> hit.memberName() == null ? "" : hit.memberName()));

        Map<String, List<AnnotationHit>> byAnnotation = new LinkedHashMap<>();
        for (AnnotationHit hit : sorted) {
            byAnnotation.computeIfAbsent(hit.annotationClassName(), key -> new ArrayList<>()).add(hit);
        }
        Map<String, List<AnnotationHit>> immutable = new LinkedHashMap<>();
        byAnnotation.forEach((annotation, list) -> immutable.put(annotation, List.copyOf(list)));

        Set<String> modIds = backend.modIds();
        return new IndexImpl(
                Collections.unmodifiableMap(immutable),
                Collections.unmodifiableSet(new LinkedHashSet<>(filters.keySet())),
                modIds == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(modIds))
        );
    }

    private static void collectClassNames(Object value, Set<String> result) {
        if (value == null) {
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object element : iterable) {
                collectClassNames(element, result);
            }
            return;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                collectClassNames(Array.get(value, i), result);
            }
            return;
        }
        String name;
        if (value instanceof Class<?> clazz) {
            name = clazz.getName();
        } else {
            name = String.valueOf(value);
        }
        if (!name.isBlank()) {
            result.add(name);
        }
    }

    private static final class IndexImpl implements AnnotationIndex {
        private final Map<String, List<AnnotationHit>> byAnnotation;
        private final Set<String> annotationNames;
        private final Set<String> modIds;
        private final int totalHits;

        private IndexImpl(Map<String, List<AnnotationHit>> byAnnotation,
                          Set<String> annotationNames,
                          Set<String> modIds) {
            this.byAnnotation = byAnnotation;
            this.annotationNames = annotationNames;
            this.modIds = modIds;
            this.totalHits = byAnnotation.values().stream().mapToInt(List::size).sum();
        }

        @Override
        public List<AnnotationHit> find(java.lang.Class<? extends java.lang.annotation.Annotation> annotation) {
            return byAnnotation.getOrDefault(annotation.getName(), List.of());
        }

        @Override
        public List<AnnotationHit> find(java.lang.Class<? extends java.lang.annotation.Annotation> annotation,
                                       java.lang.annotation.ElementType targetType) {
            List<AnnotationHit> hits = find(annotation);
            if (targetType == null) {
                return hits;
            }
            return hits.stream().filter(hit -> hit.targetType() == targetType).toList();
        }

        @Override
        public List<AnnotationHit> find(java.lang.Class<? extends java.lang.annotation.Annotation> annotation,
                                       String modId) {
            List<AnnotationHit> hits = find(annotation);
            if (modId == null) {
                return hits;
            }
            return hits.stream().filter(hit -> modId.equals(hit.ownerModId())).toList();
        }

        @Override
        public Set<String> scannedAnnotationNames() {
            return annotationNames;
        }

        @Override
        public Set<String> modIds() {
            return modIds;
        }

        @Override
        public int totalHits() {
            return totalHits;
        }
    }
}
