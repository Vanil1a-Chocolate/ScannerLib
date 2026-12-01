package io.scannerlib.neoforge;

import io.scannerlib.spi.ScannerPlatform;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * NeoForge entry point. Installs the scan backend; the index is built lazily on
 * the first {@code AnnotationScan.index()} call.
 */
@Mod(ScannerLibNeoForge.MODID)
public final class ScannerLibNeoForge {
    public static final String MODID = "scannerlib";

    public ScannerLibNeoForge(IEventBus modEventBus) {
        ScannerPlatform.install(new NeoForgeScannerBackend());
    }
}
