package io.scannerlib.spi;

import io.scannerlib.api.AnnotationHit;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Loader-specific scan backend. Implementations return annotation usages
 * discovered from every loaded mod, with raw values normalized to plain Java
 * types (class values become class-name strings, arrays become lists, enums
 * become constant-name strings).
 *
 * <p>This is a service-provider interface for loader integrations, not the
 * consumer-facing API. Mods should use {@code io.scannerlib.api.AnnotationScan}
 * instead.</p>
 *
 * @since 1.1.0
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
