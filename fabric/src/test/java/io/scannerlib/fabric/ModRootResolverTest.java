package io.scannerlib.fabric;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ModRootResolverTest {
    @Test
    void resolvesJavaClassesNextToResources(@TempDir Path temp) throws IOException {
        Path resources = temp.resolve("build/resources/main");
        Path classes = temp.resolve("build/classes/java/main");
        Files.createDirectories(resources);
        Files.createDirectories(classes);

        assertEquals(classes, ModRootResolver.devClassesRoot(resources, "java"));
    }

    @Test
    void resolvesKotlinClassesNextToResources(@TempDir Path temp) throws IOException {
        Path resources = temp.resolve("build/resources/main");
        Path classes = temp.resolve("build/classes/kotlin/main");
        Files.createDirectories(resources);
        Files.createDirectories(classes);

        assertEquals(classes, ModRootResolver.devClassesRoot(resources, "kotlin"));
    }

    @Test
    void ignoresNonLoomLayouts(@TempDir Path temp) {
        assertNull(ModRootResolver.devClassesRoot(temp.resolve("src/main"), "java"));
        assertNull(ModRootResolver.devClassesRoot(temp.resolve("build/resources/other"), "java"));
    }

    @Test
    void ignoresMissingClassesDirectory(@TempDir Path temp) throws IOException {
        Path resources = temp.resolve("build/resources/main");
        Files.createDirectories(resources);

        assertNull(ModRootResolver.devClassesRoot(resources, "java"));
    }
}
