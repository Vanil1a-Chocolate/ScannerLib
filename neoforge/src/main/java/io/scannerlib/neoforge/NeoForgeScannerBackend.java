package io.scannerlib.neoforge;

import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.ScanFilter;
import io.scannerlib.api.ScanRequest;
import io.scannerlib.api.ScannerBackend;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.objectweb.asm.Type;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NeoForge backend using the precomputed {@link ModFileScanData} index.
 */
public final class NeoForgeScannerBackend implements ScannerBackend {
    private final Object lock = new Object();
    private Map<String, List<AnnotationHit>> byAnnotation;
    private Set<String> modIds;

    @Override
    public String loaderName() {
        return "neoforge";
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

        ensureBuilt();
        List<AnnotationHit> result = new ArrayList<>();
        filters.forEach((annotation, filter) -> {
            List<AnnotationHit> hits = byAnnotation.get(annotation);
            if (hits != null) {
                for (AnnotationHit hit : hits) {
                    if (filter.matches(hit.className())) {
                        result.add(hit);
                    }
                }
            }
        });
        return result;
    }

    @Override
    public Set<String> modIds() {
        ensureBuilt();
        return modIds;
    }

    private void ensureBuilt() {
        if (byAnnotation != null) {
            return;
        }
        synchronized (lock) {
            if (byAnnotation != null) {
                return;
            }

            ModList modList = ModList.get();
            if (modList == null) {
                throw new IllegalStateException("[ScannerLib] Mod list is not ready yet");
            }

            Map<String, List<AnnotationHit>> found = new LinkedHashMap<>();
            Set<String> ids = new LinkedHashSet<>();
            Set<IModFileInfo> seenFiles = Collections.newSetFromMap(new IdentityHashMap<>());

            for (IModInfo info : modList.getMods()) {
                String modId = info.getModId();
                if ("minecraft".equals(modId) || "neoforge".equals(modId)) {
                    continue;
                }
                IModFileInfo file = info.getOwningFile();
                if (file == null || !seenFiles.add(file)) {
                    continue;
                }
                ModFileScanData scan = file.getFile().getScanResult();
                if (scan == null) {
                    continue;
                }
                ids.add(modId);
                for (ModFileScanData.AnnotationData data : scan.getAnnotations()) {
                    AnnotationHit hit = new AnnotationHit(
                            data.annotationType().getClassName(),
                            modId,
                            data.targetType(),
                            data.clazz().getClassName(),
                            data.memberName(),
                            normalizeMap(data.annotationData())
                    );
                    found.computeIfAbsent(hit.annotationClassName(), key -> new ArrayList<>()).add(hit);
                }
            }

            Map<String, List<AnnotationHit>> immutable = new LinkedHashMap<>();
            found.forEach((annotation, hits) -> immutable.put(annotation, List.copyOf(hits)));
            byAnnotation = Collections.unmodifiableMap(immutable);
            modIds = Collections.unmodifiableSet(ids);
        }
    }

    private static Map<String, Object> normalizeMap(Map<String, Object> raw) {
        Map<String, Object> result = new LinkedHashMap<>();
        raw.forEach((key, value) -> result.put(key, normalize(value)));
        return result;
    }

    private static Object normalize(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Type type) {
            return type.getClassName();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, nested) -> result.put(String.valueOf(key), normalize(nested)));
            return result;
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> result = new ArrayList<>();
            iterable.forEach(element -> result.add(normalize(element)));
            return result;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            List<Object> result = new ArrayList<>(length);
            for (int i = 0; i < length; i++) {
                result.add(normalize(Array.get(value, i)));
            }
            return result;
        }
        return value;
    }
}
