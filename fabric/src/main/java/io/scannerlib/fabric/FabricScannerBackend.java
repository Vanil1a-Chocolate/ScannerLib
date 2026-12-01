package io.scannerlib.fabric;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.ScanFilter;
import io.scannerlib.spi.ScanRequest;
import io.scannerlib.spi.ScanRequests;
import io.scannerlib.spi.ScannerBackend;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Fabric backend. Fabric does not expose a ModFileScanData equivalent, so this
 * backend scans the class files in every mod's origin paths with ASM.
 */
public final class FabricScannerBackend implements ScannerBackend {
    private static final Logger LOGGER = Logger.getLogger("ScannerLib/Fabric");
    private static final Set<String> BUILTIN_MODS = Set.of("minecraft", "java", "fabricloader");

    @Override
    public String loaderName() {
        return "fabric";
    }

    @Override
    public List<AnnotationHit> find(Collection<ScanRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }

        Map<String, ScanFilter> filters = ScanRequests.merge(requests);
        if (filters.isEmpty()) {
            return List.of();
        }

        List<AnnotationHit> hits = new ArrayList<>();
        Set<String> seenModIds = new HashSet<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String modId = mod.getMetadata().getId();
            if (BUILTIN_MODS.contains(modId) || !seenModIds.add(modId)) {
                continue;
            }
            for (Path root : ModRootResolver.rootsFor(mod)) {
                try {
                    int before = hits.size();
                    ClassFileScanner.scanRoot(root, modId, filters, hits);
                    LOGGER.fine(() -> "[ScannerLib/Fabric] scanned " + modId + " root " + root
                            + " (+" + (hits.size() - before) + " hits)");
                } catch (IOException | RuntimeException exception) {
                    LOGGER.log(Level.WARNING, "[ScannerLib/Fabric] Failed to scan " + root + " for mod " + modId, exception);
                }
            }
        }
        return hits;
    }

    @Override
    public Set<String> modIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String modId = mod.getMetadata().getId();
            if (!BUILTIN_MODS.contains(modId)) {
                ids.add(modId);
            }
        }
        return ids;
    }
}
