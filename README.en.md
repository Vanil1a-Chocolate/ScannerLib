<p align="center">
  <img src="assets/icon/scannerlib-icon-cyan-128.png" width="112" alt="ScannerLib icon">
</p>

# ScannerLib

English | [简体中文](README.md)

A cross-loader annotation scanning library for Minecraft. ScannerLib only **discovers annotations and builds a global index**. It does not register items, blocks, registries, or datagen resources.

Mod ID: `scannerlib`

## Compatibility

| ScannerLib | Minecraft | NeoForge | Fabric Loader | Java |
| --- | --- | --- | --- | --- |
| 1.1.0 | 1.21.1 | 21.1.0+ | 0.15.11+ | 21+ |

- Minecraft is pinned to **1.21.1**. Minecraft 1.21.2+ uses different mappings and loader APIs, so it needs a separate build rather than a wider version range.
- NeoForge runtime verification was done on **21.1.222**; the declared range covers the 21.1.x line.
- Fabric runtime verification was done on **0.15.11** and **0.16.14**.
- Only stable loader APIs are used.

### In-game description

- NeoForge localizes the mod-list description through `fml.menu.mods.info.description.scannerlib` in `assets/scannerlib/lang/zh_cn.json`.
- Fabric uses Mod Menu's `modmenu.descriptionTranslation.scannerlib`; without Mod Menu, the English `fabric.mod.json` description is shown.
- English is the fallback; Chinese clients switch automatically.

## Features

- **Scan once, share globally**: each loader backend scans all loaded mods once; queries use a cached index.
- **Declarative scanning**: declare annotation types with `@ScanAnnotations(MyAnnotation.class)`.
- **Loader-neutral API**: identical query code on NeoForge and Fabric.
- **Raw values and defaults**:
  - `AnnotationHit` exposes values explicitly written in source.
  - `readAnnotation(...)` returns an annotation instance with defaults applied.
- **Source ownership**: every hit carries `ownerModId`.
- **Multiple targets**: TYPE, FIELD, METHOD, CONSTRUCTOR.
- **No registration semantics**: ScannerLib does not care about Item, Block, Registry, or resources.

## Architecture

```text
scannerlib-api          # pure-Java API + SPI + scan engine
      ↑
scannerlib-neoforge     # ModFileScanData backend + @Mod entry point
scannerlib-fabric       # ASM mod-root scanner + preLaunch entry point
```

- `scannerlib-api` does not depend on Minecraft, NeoForge, or Fabric Loader.
- Each loader jar is **self-contained**: it embeds the API and scan engine. Only the loader jar goes into `mods/`.
- Loader entry points only install the backend; the index is built lazily on the first query.

Package boundaries:

| Package | Audience | Stability |
| --- | --- | --- |
| `io.scannerlib.api` | Mod authors | Source-compatible within a major version |
| `io.scannerlib.spi` | Loader backend implementers | May evolve in minor releases |
| `io.scannerlib.internal` | ScannerLib internals | No guarantees |

## Project layout

```text
api/                    # public API, SPI, scan engine
neoforge/               # NeoForge backend
fabric/                 # Fabric ASM backend
test-neoforge/          # NeoGradle integration test mod
test-fabric/            # standalone Loom integration test mod
docs/                   # architecture and release docs
```

## Installation

### Download

Download the jar for your loader from [GitHub Releases](../../releases):

- `scannerlib-neoforge-1.1.0.jar` → NeoForge `mods/`
- `scannerlib-fabric-1.1.0.jar` → Fabric `mods/`
- `scannerlib-api-1.1.0.jar` → **development only; do not put it in `mods/`**

### Artifacts

```text
io.scannerlib:scannerlib-api:1.1.0          # compile-only, pure Java
io.scannerlib:scannerlib-neoforge:1.1.0     # NeoForge mod
io.scannerlib:scannerlib-fabric:1.1.0       # Fabric mod
```

Only GitHub Release jars are published right now; there is no public Maven repository. For local development, publish to Maven Local:

```bash
./gradlew :api:publishToMavenLocal
./gradlew :neoforge:publishToMavenLocal
./gradlew :fabric:publishToMavenLocal
```

### NeoForge

```groovy
repositories {
    mavenLocal()
}

dependencies {
    // Compile-only API; never install this jar as a mod.
    compileOnly "io.scannerlib:scannerlib-api:1.1.0"

    // Runtime backend.
    implementation "io.scannerlib:scannerlib-neoforge:1.1.0"
}
```

`neoforge.mods.toml`:

```toml
[[dependencies.your_mod_id]]
modId = "scannerlib"
type = "required"
versionRange = "[1.1.0,)"
ordering = "AFTER"
side = "BOTH"
```

### Fabric

```groovy
repositories {
    mavenLocal()
}

dependencies {
    compileOnly "io.scannerlib:scannerlib-api:1.1.0"
    modImplementation "io.scannerlib:scannerlib-fabric:1.1.0"
}
```

`fabric.mod.json`:

```json
{
  "depends": {
    "fabricloader": ">=0.15.11",
    "minecraft": "1.21.1",
    "scannerlib": ">=1.1.0"
  }
}
```

> `scannerlib-api` is a plain compile-time jar. The loader jars already contain the API classes at runtime.

## Quick start

### 1. Define an annotation

```java
package com.example.mymod;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface MyEntry {
    String value();
    int priority() default 0;
}
```

### 2. Declare scanning

```java
import io.scannerlib.api.ScanAnnotations;

@ScanAnnotations(
        value = MyEntry.class,
        include = {"com.example.mymod"},
        exclude = {"com.example.mymod.datagen"}
)
public final class MyScanConfig {
    private MyScanConfig() {
    }
}
```

The declaration is global: ScannerLib indexes `@MyEntry` usages from all loaded mods. `include` / `exclude` are optional class-name prefix filters.

### 3. Query

```java
import io.scannerlib.api.AnnotationHit;
import io.scannerlib.api.AnnotationIndex;
import io.scannerlib.api.AnnotationScan;

import java.lang.annotation.ElementType;

AnnotationIndex index = AnnotationScan.index();

for (AnnotationHit hit : index.find(MyEntry.class, ElementType.FIELD)) {
    String modId = hit.ownerModId();
    String className = hit.className();
    String fieldName = hit.memberName();

    // Raw value explicitly written in source.
    String raw = hit.string("value");

    // Annotation instance with defaults applied.
    MyEntry entry = hit.readAnnotation(MyEntry.class);
    int priority = entry.priority();
}
```

## API

### `@ScanAnnotations`

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ScanAnnotations {
    Class<? extends Annotation>[] value();

    String[] include() default {};
    String[] exclude() default {};
}
```

- Only valid on classes, interfaces, and enums.
- Multiple annotations can be declared: `@ScanAnnotations({A.class, B.class})`.
- Multiple declarations are merged and de-duplicated.
- Declarations are global.

### Scan filters

`include` / `exclude` accept package names or full class names:

```java
@ScanAnnotations(
        value = MyEntry.class,
        include = {"com.example.mymod"},
        exclude = {"com.example.mymod.datagen", "com.example.mymod.test"}
)
```

- An empty `include` means no package restriction.
- `com.example.mymod` matches that package, its subpackages, and nested classes such as `com.example.mymod.Sample$Inner`.
- It does not match `com.example.mymod2`.
- `exclude` takes priority over `include`.
- Filtering is **global**: a usage in another mod is also filtered out if its class is outside the include set.
- When the same annotation is declared multiple times:
  - excludes are unioned;
  - if any declaration has an empty `include`, the merged filter is unrestricted;
  - otherwise includes are unioned.

> Discovering `@ScanAnnotations` declarations still requires scanning all classes. The filters mainly reduce the annotation index and the number of unrelated classes Fabric parses.

### `AnnotationScan`

```java
AnnotationIndex index = AnnotationScan.index();
```

- The first call asks the loader backend to scan all mods; later calls return the cached index.
- Loader entry points only install the backend. NeoForge and Fabric both build the index lazily on first use.
- Safe to call from `RegisterEvent`, `FMLCommonSetupEvent`, Fabric initializers, datagen, and similar phases.

```java
boolean ready = AnnotationScan.isReady();

AnnotationScan.whenReady(index -> {
    // Runs when the index is ready; runs immediately if it is already built.
});
```

### `AnnotationIndex`

```java
List<AnnotationHit> find(Class<? extends Annotation> annotation);
List<AnnotationHit> find(Class<? extends Annotation> annotation, ElementType targetType);
List<AnnotationHit> find(Class<? extends Annotation> annotation, String modId);

Set<String> scannedAnnotationNames();
Set<String> modIds();
int totalHits();
```

Examples:

```java
// All @MyEntry usages.
index.find(MyEntry.class);

// Field usages only.
index.find(MyEntry.class, ElementType.FIELD);

// Only one mod.
index.find(MyEntry.class, "testmod");

// Declared annotation types.
index.scannedAnnotationNames();

// Scanned mod ids.
index.modIds();
```

### `AnnotationHit`

| Method | Description |
| --- | --- |
| `annotationClassName()` | Annotation class name |
| `ownerModId()` | Owning mod id |
| `targetType()` | `TYPE` / `FIELD` / `METHOD` / `CONSTRUCTOR` |
| `className()` | Class containing the annotation |
| `memberName()` | Field name, method signature, or constructor signature; `null` for TYPE |
| `rawValues()` | Raw value map |

Value helpers:

```java
Object raw = hit.raw("value");
boolean has = hit.has("value");

String text = hit.string("value");
List<String> texts = hit.strings("tags");
boolean enabled = hit.bool("enabled");
int number = hit.integer("priority");
String enumName = hit.enumName("mode");
String className = hit.classValue("type");
List<String> classNames = hit.classValues("types");
```

Reflection:

```java
MyEntry entry = hit.readAnnotation(MyEntry.class);
```

- Supports TYPE, FIELD, METHOD, and CONSTRUCTOR.
- Returns an annotation instance with defaults applied.
- The target annotation must use `RetentionPolicy.RUNTIME`.
- Returns `null` when the element does not have the annotation.
- Loads the target class lazily and does not trigger static initialization.
- Can read other annotations on the same element, e.g. `hit.readAnnotation(OtherAnnotation.class)`.

Class loading:

```java
Class<?> clazz = hit.loadClass();           // initialize = false
Class<?> initialized = hit.loadClass(true); // triggers static initialization
```

## Raw value format

Loader backends normalize annotation values to plain Java types:

- Class value → `String` class name
- Enum value → `String` constant name
- Array → `List`
- Primitive / String → unchanged

The API never exposes ASM `Type`.

## Scanning model

### NeoForge

1. Iterate `ModList`.
2. Read each mod's `ModFileScanData.getAnnotations()`.
3. Filter for annotations declared by `@ScanAnnotations`.
4. Convert to `AnnotationHit`.
5. Build the index.

### Fabric

Fabric has no `ModFileScanData`, so ScannerLib:

1. Iterates `FabricLoader.getAllMods()`.
2. Resolves mod roots via `ModContainer.getRootPaths()` / `getOrigin().getPaths()`.
3. Walks `.class` files in directories or jars.
4. Parses TYPE, FIELD, METHOD, and CONSTRUCTOR annotations with ASM.
5. Scans twice: declarations first, then usages of declared annotations.
6. Caches the index.

In a Loom development environment, a source mod's root is usually `build/resources/main`; the backend also recognizes sibling `build/classes/java/main` and `build/classes/kotlin/main` directories.

## Lifecycle

- The loader entry point installs the backend.
  - NeoForge: `@Mod` constructor.
  - Fabric: `preLaunch` entry point in `fabric.mod.json`.
- Consumers should declare a `scannerlib` dependency and use `ordering = "AFTER"` on NeoForge.
- The index is lazy. If a query happens before the backend is installed, it will scan after installation, but declaring the dependency is still recommended.

## Limitations

- **Global scan**: declarations scan all mods, not just the declaring mod. Use `ownerModId` to isolate.
- **Explicit declarations**: only annotations declared via `@ScanAnnotations` are indexed.
- **No defaults in raw values**: use `readAnnotation` for defaults.
- **RUNTIME only**: `readAnnotation` requires `RetentionPolicy.RUNTIME`; CLASS retention is only available through raw values.
- **Multi-mod jars**: `ownerModId` uses the first mod id associated with the file. One jar per mod is recommended.
- **Fabric dev roots**: relies on Loom's standard `build/resources/main` + `build/classes/java/main` layout. Custom output directories may need extra roots.
- **Fabric nested jars**: scanning follows the roots exposed by Fabric Loader. Complex Jar-in-Jar layouts have not been separately integration-tested.
- **Fabric ASM**: uses the ASM provided by the Fabric Loader runtime; ASM is not bundled.
- **Repeatable annotations**: `@Repeatable` containers are not expanded specially.
- **Nested annotation values**: raw maps are preserved, but helpers do not recursively decode them.
- **No compile-time generation**: scanning happens at runtime.
- **No registration semantics**: ScannerLib does not register items/blocks or generate resources.

## Building

Root project:

```bash
./gradlew build
./gradlew test
./gradlew :api:build
./gradlew :neoforge:build
./gradlew :fabric:build
./gradlew :test-neoforge:build
```

Local publish (development):

```bash
./gradlew :api:publishToMavenLocal
./gradlew :neoforge:publishToMavenLocal
./gradlew :fabric:publishToMavenLocal
```

Fabric in-game verification is a standalone Gradle build:

```bash
cd test-fabric
./gradlew build
./gradlew runServer

# Extra compatibility check on 0.16.14
./gradlew runServer -PtestFabricLoaderVersion=0.16.14
```

It uses Fabric Loom 1.10.5, Gradle 8.13, and defaults to Fabric Loader 0.15.11.

## Release

Releases are currently local Git commits plus GitHub Release jars. See [docs/RELEASING.md](docs/RELEASING.md).

## Verification status

Verified locally:

- Root `./gradlew clean build` passes, including `verifyJar`.
- API unit tests pass:
  - `ScanFilterTest`
  - `ScanRequestsTest`
  - `ScanEngineTest`
- Fabric unit tests pass:
  - `ClassFileScannerTest`
  - `ModRootResolverTest`
- NeoForge `runServer` (21.1.222):
  - 1 annotation type, 2 usages
  - `raw=null` + `resolved=default`
  - `raw=explicit-value` + `resolved=explicit-value`
  - annotations in the `excluded` package are not indexed
- Fabric `runServer` (Loader 0.15.11 and 0.16.14):
  - 1 annotation type, 2 usages
  - defaults and explicit values read correctly
  - annotations in the `excluded` package are not indexed

## License

MIT

Author: Vanilla (香子兰)
