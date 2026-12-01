package io.scannerlib.test.neoforge.excluded;

import io.scannerlib.test.neoforge.TestEntry;

public final class ExcludedHolder {
    private ExcludedHolder() {
    }

    @TestEntry("excluded-value")
    public static final String EXCLUDED = "excluded";
}
