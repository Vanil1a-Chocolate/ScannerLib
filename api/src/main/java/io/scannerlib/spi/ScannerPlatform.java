package io.scannerlib.spi;

import io.scannerlib.api.AnnotationScan;

/**
 * Holds the active loader backend. The loader implementation must install it
 * before any mod calls {@link AnnotationScan#index()}.
 *
 * <p>This is a service-provider hook for loader integrations, not the
 * consumer-facing API.</p>
 *
 * @since 1.1.0
 */
public final class ScannerPlatform {
    private static volatile ScannerBackend backend;

    private ScannerPlatform() {
    }

    public static void install(ScannerBackend newBackend) {
        if (newBackend == null) {
            throw new IllegalArgumentException("ScannerBackend must not be null");
        }
        ScannerBackend current = backend;
        if (current != null) {
            if (current.getClass().equals(newBackend.getClass())) {
                return;
            }
            throw new IllegalStateException("A different ScannerBackend is already installed: "
                    + current.getClass().getName() + " (new: " + newBackend.getClass().getName() + ")");
        }
        backend = newBackend;
    }

    public static ScannerBackend backend() {
        return backend;
    }

    public static boolean isInstalled() {
        return backend != null;
    }

    public static String loaderName() {
        ScannerBackend current = backend;
        return current == null ? "unknown" : current.loaderName();
    }
}
