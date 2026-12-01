package io.scannerlib.api;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Loader-specific scan backend. Implementations return annotation usages
 * discovered from every loaded mod, with raw values normalized to plain Java
 * types (class values become class-name strings, arrays become lists, enums
 * become constant-name strings).
 */
public interface ScannerBackend {
    String loaderName();

    /**
     * Returns usages of the requested annotations that match their class-name filters.
     * The returned list may be in any order and may be empty.
     */
    List<AnnotationHit> find(Collection<ScanRequest> requests);

    /**
     * Mod ids that were scanned by this backend.
     */
    Set<String> modIds();
}
