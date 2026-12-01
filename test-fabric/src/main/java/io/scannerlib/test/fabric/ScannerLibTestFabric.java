package io.scannerlib.test.fabric;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.AnnotationScan;
import net.fabricmc.api.ModInitializer;

import java.lang.annotation.ElementType;

public final class ScannerLibTestFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        AnnotationIndex index = AnnotationScan.index();
        System.out.println("[ScannerLibTest/Fabric] Indexed " + index.scannedAnnotationNames().size()
                + " annotation types from " + index.modIds().size() + " mods");
        for (AnnotationHit hit : index.find(TestEntry.class, ElementType.FIELD)) {
            TestEntry annotation = hit.readAnnotation(TestEntry.class);
            System.out.println("[ScannerLibTest/Fabric] hit owner=" + hit.ownerModId()
                    + ", field=" + hit.className() + "#" + hit.memberName()
                    + ", raw=" + hit.string("value")
                    + ", resolved=" + (annotation == null ? null : annotation.value()));
        }
    }
}
