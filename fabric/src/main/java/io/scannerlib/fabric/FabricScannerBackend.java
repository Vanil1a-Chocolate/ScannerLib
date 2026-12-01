package io.scannerlib.fabric;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.ScanFilter;
import io.scannerlib.api.ScanRequest;
import io.scannerlib.api.ScannerBackend;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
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

        Map<String, ScanFilter> filters = new LinkedHashMap<>();
        for (ScanRequest request : requests) {
            filters.merge(request.annotationClassName(), request.filter(), ScanFilter::merge);
        }

        List<AnnotationHit> hits = new ArrayList<>();
        Set<String> seenModIds = new HashSet<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String modId = mod.getMetadata().getId();
            if (BUILTIN_MODS.contains(modId) || !seenModIds.add(modId)) {
                continue;
            }
            for (Path root : rootsFor(mod)) {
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

    private static Set<Path> rootsFor(ModContainer mod) {
        Set<Path> roots = new LinkedHashSet<>();
        for (Path path : mod.getRootPaths()) {
            addRoot(roots, path);
        }
        for (Path path : mod.getOrigin().getPaths()) {
            addRoot(roots, path);
        }

        // Fabric Loom source mods expose only build/resources/main as their root.
        // Add the sibling classes directory so development environments are scanned too.
        List<Path> discovered = new ArrayList<>(roots);
        for (Path root : discovered) {
            addRoot(roots, devClassesRoot(root, "java"));
            addRoot(roots, devClassesRoot(root, "kotlin"));
        }
        return roots;
    }

    private static void addRoot(Set<Path> roots, Path path) {
        if (path == null || path.equals(path.getRoot())) {
            return;
        }
        if (Files.isDirectory(path) || (Files.isRegularFile(path) && path.toString().endsWith(".jar"))) {
            roots.add(path);
        }
    }

    private static Path devClassesRoot(Path root, String language) {
        if (!Files.isDirectory(root) || root.getFileName() == null || !"main".equals(root.getFileName().toString())) {
            return null;
        }
        Path resources = root.getParent();
        if (resources == null || resources.getFileName() == null || !"resources".equals(resources.getFileName().toString())) {
            return null;
        }
        Path build = resources.getParent();
        if (build == null) {
            return null;
        }
        Path classes = build.resolve("classes").resolve(language).resolve("main");
        return Files.isDirectory(classes) ? classes : null;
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
