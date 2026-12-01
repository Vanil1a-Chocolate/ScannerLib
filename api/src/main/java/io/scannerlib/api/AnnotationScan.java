package io.scannerlib.api;

import io.scannerlib.internal.ScanEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point for the global annotation index.
 *
 * <p>The first call to {@link #index()} asks the installed loader backend to
 * scan every loaded mod once. The resulting index is cached.</p>
 */
public final class AnnotationScan {
    private static final Logger LOGGER = Logger.getLogger("ScannerLib");
    private static final Object LOCK = new Object();
    private static final List<Consumer<AnnotationIndex>> WAITERS = new ArrayList<>();

    private static volatile AnnotationIndex index;

    private AnnotationScan() {
    }

    public static AnnotationIndex index() {
        AnnotationIndex local = index;
        if (local != null) {
            return local;
        }

        List<Consumer<AnnotationIndex>> callbacks = List.of();
        synchronized (LOCK) {
            if (index == null) {
                index = ScanEngine.scan();
                LOGGER.info(() -> "[ScannerLib] Indexed " + index.scannedAnnotationNames().size()
                        + " annotation types, " + index.totalHits() + " usages from "
                        + index.modIds().size() + " mods");
                callbacks = List.copyOf(WAITERS);
                WAITERS.clear();
            }
            local = index;
        }
        runCallbacks(callbacks, local);
        return local;
    }

    public static boolean isReady() {
        return index != null;
    }

    public static void whenReady(Consumer<AnnotationIndex> callback) {
        if (callback == null) {
            return;
        }
        AnnotationIndex local;
        synchronized (LOCK) {
            local = index;
            if (local == null) {
                WAITERS.add(callback);
                return;
            }
        }
        callback.accept(local);
    }

    private static void runCallbacks(List<Consumer<AnnotationIndex>> callbacks, AnnotationIndex index) {
        for (Consumer<AnnotationIndex> callback : callbacks) {
            try {
                callback.accept(index);
            } catch (Throwable throwable) {
                LOGGER.log(Level.SEVERE, "[ScannerLib] AnnotationScan.whenReady callback failed", throwable);
            }
        }
    }
}
