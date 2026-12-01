package io.scannerlib.test.fabric;

import io.scannerlib.api.ScanAnnotations;

@ScanAnnotations(
        value = TestEntry.class,
        include = {"io.scannerlib.test.fabric"},
        exclude = {"io.scannerlib.test.fabric.excluded"}
)
final class TestScanConfig {
    private TestScanConfig() {
    }
}
