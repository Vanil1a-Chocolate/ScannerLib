package io.scannerlib.api;

/**
 * One annotation type requested from a scanner backend, together with its
 * class-name filter.
 */
public record ScanRequest(String annotationClassName, ScanFilter filter) {
    public ScanRequest {
        if (annotationClassName == null || annotationClassName.isBlank()) {
            throw new IllegalArgumentException("annotationClassName must not be blank");
        }
        filter = filter == null ? ScanFilter.ALL : filter;
    }
}
