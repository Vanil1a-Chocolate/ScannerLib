package io.scannerlib.api;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.util.List;
import java.util.Set;

/**
 * Immutable, global index of annotation usages collected from every loaded mod.
 */
public interface AnnotationIndex {
    List<AnnotationHit> find(Class<? extends Annotation> annotation);

    List<AnnotationHit> find(Class<? extends Annotation> annotation, ElementType targetType);

    List<AnnotationHit> find(Class<? extends Annotation> annotation, String modId);

    Set<String> scannedAnnotationNames();

    Set<String> modIds();

    int totalHits();
}
