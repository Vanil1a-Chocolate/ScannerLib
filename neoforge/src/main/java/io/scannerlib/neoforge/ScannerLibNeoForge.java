package io.scannerlib.neoforge;

import com.mojang.logging.LogUtils;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.AnnotationScan;
import io.scannerlib.api.ScannerPlatform;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent;
import org.slf4j.Logger;

/**
 * NeoForge entry point. Installs the NeoForge scan backend and warms the index.
 */
@Mod(ScannerLibNeoForge.MODID)
public final class ScannerLibNeoForge {
    public static final String MODID = "scannerlib";
    private static final Logger LOGGER = LogUtils.getLogger();

    public ScannerLibNeoForge(IEventBus modEventBus) {
        ScannerPlatform.install(new NeoForgeScannerBackend());
        modEventBus.addListener(this::onConstruct);
    }

    private void onConstruct(FMLConstructModEvent event) {
        AnnotationIndex index = AnnotationScan.index();
        LOGGER.info("[ScannerLib] Indexed {} annotation types, {} usages from {} mods",
                index.scannedAnnotationNames().size(), index.totalHits(), index.modIds().size());
    }
}
