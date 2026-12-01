package io.scannerlib.spi;

import io.scannerlib.api.ScanFilter;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Utilities for working with {@link ScanRequest} collections.
 *
 * @since 1.1.0
 */
public final class ScanRequests {
    private ScanRequests() {
    }

    /**
     * Merges requests by annotation class name. Includes are unioned unless
     * either side has no include restriction; excludes are always unioned.
     *
     * <p>The returned map preserves request order and is empty when the input
     * is {@code null} or empty.</p>
     */
    public static Map<String, ScanFilter> merge(Collection<ScanRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return Map.of();
        }
        Map<String, ScanFilter> filters = new LinkedHashMap<>();
        for (ScanRequest request : requests) {
            if (request == null) {
                continue;
            }
            filters.merge(request.annotationClassName(), request.filter(), ScanFilter::merge);
        }
        return filters;
    }
}
