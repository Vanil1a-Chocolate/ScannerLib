package io.scannerlib.fabric;

import net.fabricmc.loader.api.ModContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Resolves the class roots that can be scanned for a Fabric mod.
 *
 * <p>Production mods are rooted at a mod jar or an extracted directory. In a
 * Loom development environment, the mod root is usually
 * {@code build/resources/main}; the sibling {@code build/classes/java/main} and
 * {@code build/classes/kotlin/main} directories are added so source mods are
 * scanned too.</p>
 */
final class ModRootResolver {
    private ModRootResolver() {
    }

    static Set<Path> rootsFor(ModContainer mod) {
        Set<Path> roots = new LinkedHashSet<>();
        for (Path path : mod.getRootPaths()) {
            addRoot(roots, path);
        }
        for (Path path : mod.getOrigin().getPaths()) {
            addRoot(roots, path);
        }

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

    static Path devClassesRoot(Path root, String language) {
        if (!Files.isDirectory(root) || root.getFileName() == null
                || !"main".equals(root.getFileName().toString())) {
            return null;
        }
        Path resources = root.getParent();
        if (resources == null || resources.getFileName() == null
                || !"resources".equals(resources.getFileName().toString())) {
            return null;
        }
        Path build = resources.getParent();
        if (build == null) {
            return null;
        }
        Path classes = build.resolve("classes").resolve(language).resolve("main");
        return Files.isDirectory(classes) ? classes : null;
    }
}
