package io.scannerlib.test.neoforge;

import com.mojang.logging.LogUtils;
import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.AnnotationScan;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

import java.lang.annotation.ElementType;

@Mod(ScannerLibTestMod.MODID)
public final class ScannerLibTestMod {
    public static final String MODID = "scannerlib_test";
    private static final Logger LOGGER = LogUtils.getLogger();

    public ScannerLibTestMod(IEventBus modEventBus) {
        modEventBus.addListener(this::onLoadComplete);
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        AnnotationIndex index = AnnotationScan.index();
        LOGGER.info("[ScannerLibTest] Indexed {} annotation types from {} mods",
                index.scannedAnnotationNames().size(), index.modIds().size());
        for (AnnotationHit hit : index.find(TestEntry.class, ElementType.FIELD)) {
            TestEntry annotation = hit.readAnnotation(TestEntry.class);
            LOGGER.info("[ScannerLibTest] hit owner={}, field={}#{}, raw={}, resolved={}",
                    hit.ownerModId(), hit.className(), hit.memberName(),
                    hit.string("value"), annotation == null ? null : annotation.value());
        }
    }
}
