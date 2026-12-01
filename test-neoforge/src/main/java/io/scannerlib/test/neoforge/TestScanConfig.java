package io.scannerlib.test.neoforge;

import io.scannerlib.api.ScanAnnotations;

@ScanAnnotations(
        value = TestEntry.class,
        include = {"io.scannerlib.test.neoforge"},
        exclude = {"io.scannerlib.test.neoforge.excluded"}
)
final class TestScanConfig {
    private TestScanConfig() {
    }
}
