package io.scannerlib.test.fabric.excluded;

import io.scannerlib.test.fabric.TestEntry;

public final class ExcludedHolder {
    private ExcludedHolder() {
    }

    @TestEntry("excluded-value")
    public static final String EXCLUDED = "excluded";
}
