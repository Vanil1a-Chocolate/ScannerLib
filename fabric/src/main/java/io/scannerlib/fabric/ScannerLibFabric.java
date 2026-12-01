package io.scannerlib.fabric;

import io.scannerlib.api.ScannerPlatform;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Installs the Fabric backend before normal mod initializers run.
 */
public final class ScannerLibFabric implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        ScannerPlatform.install(new FabricScannerBackend());
    }
}
