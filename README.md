<p align="center">
  <img src="assets/icon/scannerlib-icon-cyan-128.png" width="112" alt="ScannerLib icon">
</p>

# ScannerLib

[English](README.en.md) | 简体中文

一个跨加载器的注解扫描底层模组。它只负责**发现注解并建立全局索引**，不包含物品、方块、注册表或 datagen 逻辑。

统一 Mod ID：`scannerlib`

## 兼容性

| ScannerLib | Minecraft | NeoForge | Fabric Loader | Java |
| --- | --- | --- | --- | --- |
| 1.1.0 | 1.21.1 | 21.1.0+ | 0.15.11+ | 21+ |

- Minecraft 只支持 **1.21.1**。1.21.2+ 的映射和加载器 API 不同，需要单独构建，不能靠放宽版本范围解决。
- NeoForge 在 **21.1.222** 上完成运行验证，声明范围覆盖整个 21.1.x。
- Fabric 在 **0.15.11** 和 **0.16.14** 上完成运行验证。
- 加载器只使用对应版本的稳定 API；版本范围见 `gradle.properties`。

### 游戏内描述

- NeoForge 模组列表通过 `assets/scannerlib/lang/zh_cn.json` 中的 `fml.menu.mods.info.description.scannerlib` 显示中文。
- Fabric 通过 Mod Menu 的 `modmenu.descriptionTranslation.scannerlib` 显示中文；未安装 Mod Menu 时使用 `fabric.mod.json` 的英文描述。
- 英文是 fallback，中文客户端会自动切换。

## 特性

- **一次扫描，全局共享**：每个加载器后端只扫描一次所有已加载模组，查询走缓存。
- **声明式扫描**：用 `@ScanAnnotations(MyAnnotation.class)` 声明要索引的注解。
- **统一 API**：NeoForge 和 Fabric 使用完全相同的查询代码。
- **原始值 + 默认值**：
  - `AnnotationHit` 提供源码中显式写出的原始值。
  - `readAnnotation(...)` 通过反射返回带默认值的注解实例。
- **来源标记**：每条结果带 `ownerModId`，可以只看某个模组。
- **多目标**：TYPE、FIELD、METHOD、CONSTRUCTOR。
- **无注册语义**：不关心 Item、Block、Registry、资源生成。

## 架构

```
scannerlib-api          # 纯 Java API + SPI + 通用扫描引擎
      ↑
scannerlib-neoforge     # ModFileScanData 后端 + @Mod 入口
scannerlib-fabric       # ASM 扫描 mod roots + preLaunch 入口
```

- `scannerlib-api` 不依赖 Minecraft、NeoForge 或 Fabric Loader。
- 各加载器 jar **自包含** API 与通用引擎，运行时只需要安装对应加载器的 jar。
- 加载器入口只负责安装后端，查询代码完全一致。

包边界：

| 包 | 面向 | 稳定性 |
| --- | --- | --- |
| `io.scannerlib.api` | 模组作者 | major 内保持源码兼容 |
| `io.scannerlib.spi` | 加载器实现者 | minor 可能演进 |
| `io.scannerlib.internal` | ScannerLib 内部 | 无保证 |

## 项目结构

```
api/                    # 公共 API、SPI、扫描引擎
neoforge/               # NeoForge 后端
fabric/                 # Fabric ASM 后端
test-neoforge/          # NeoGradle 集成测试 mod
test-fabric/            # 独立 Loom 集成测试 mod
docs/                   # 架构与发布文档
```

## 安装

### 下载

从 [GitHub Releases](../../releases) 下载对应加载器的 jar：

- `scannerlib-neoforge-1.1.0.jar` → 放入 NeoForge 的 `mods/`
- `scannerlib-fabric-1.1.0.jar` → 放入 Fabric 的 `mods/`
- `scannerlib-api-1.1.0.jar` → **仅开发用，不要放入 `mods/`**

### 产物

```
io.scannerlib:scannerlib-api:1.1.0          # 编译用，纯 Java
io.scannerlib:scannerlib-neoforge:1.1.0     # NeoForge mod
io.scannerlib:scannerlib-fabric:1.1.0       # Fabric mod
```

当前只发布 GitHub Release jar，不发布公共 Maven 仓库。本地开发可以发布到 Maven Local：

```bash
gradlew.bat :api:publishToMavenLocal
gradlew.bat :neoforge:publishToMavenLocal
gradlew.bat :fabric:publishToMavenLocal
```

### NeoForge

```groovy
repositories {
    mavenLocal()
}

dependencies {
    // 编译时使用 API（只用于编译，不要作为 mod 安装）
    compileOnly "io.scannerlib:scannerlib-api:1.1.0"

    // 运行时加载 NeoForge 实现
    implementation "io.scannerlib:scannerlib-neoforge:1.1.0"
}
```

`neoforge.mods.toml`：

```toml
[[dependencies.你的modid]]
modId = "scannerlib"
type = "required"
versionRange = "[1.1.0,)"
ordering = "AFTER"
side = "BOTH"
```

把 `scannerlib-neoforge-1.1.0.jar` 放入 `mods/`。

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

`fabric.mod.json`：

```json
{
  "depends": {
    "fabricloader": ">=0.15.11",
    "minecraft": "1.21.1",
    "scannerlib": ">=1.1.0"
  }
}
```

把 `scannerlib-fabric-1.1.0.jar` 放入 `mods/`。

> `scannerlib-api` 是编译用普通 jar，不要把它当作 mod 放进 `mods/`。运行时 API 类已经包含在加载器 jar 中。

## 快速开始

### 1. 定义注解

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

### 2. 声明扫描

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

声明是全局的：ScannerLib 会索引所有模组中的 `@MyEntry` 使用点。`include` / `exclude` 可选，用于按包或类名前缀限制范围。

### 3. 查询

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

    // 显式写出的原始值
    String raw = hit.string("value");

    // 带默认值的注解实例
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

- 只能标在类/接口/枚举上。
- 可以声明多个：`@ScanAnnotations({A.class, B.class})`。
- 可以出现在多个类上，ScannerLib 会合并去重。
- 声明是全局的。

### 扫描范围

`include` / `exclude` 接受类名前缀，可以是包名或完整类名：

```java
@ScanAnnotations(
        value = MyEntry.class,
        include = {"com.example.mymod"},
        exclude = {"com.example.mymod.datagen", "com.example.mymod.test"}
)
```

- `include` 为空表示不限制包。
- `com.example.mymod` 匹配该包、子包，以及 `com.example.mymod.Sample$Inner` 这样的嵌套类。
- 不会误匹配 `com.example.mymod2`。
- `exclude` 优先级高于 `include`。
- 过滤是**全局**的：如果 `MyEntry` 被其他模组使用，但类不在 include 范围内，也不会被索引。
- 多个声明同一个注解时：
  - `exclude` 取并集；
  - 只要有一个声明 `include` 为空，就视为不限制包；
  - 否则 `include` 取并集。

> 发现 `@ScanAnnotations` 声明本身仍然需要扫描所有 class；`include/exclude` 主要减少后续注解索引以及 Fabric 对无关 class 的解析。

### `AnnotationScan`

```java
AnnotationIndex index = AnnotationScan.index();
```

- 第一次调用时让加载器后端扫描所有模组，之后返回缓存。
- 加载器入口只安装后端；NeoForge 和 Fabric 都是懒加载，第一次查询时扫描。
- 可以在 `RegisterEvent`、`FMLCommonSetupEvent`、Fabric initializer、datagen 等阶段查询。

```java
boolean ready = AnnotationScan.isReady();

AnnotationScan.whenReady(index -> {
    // 索引准备好后执行；已经准备好则立即执行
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

示例：

```java
// 所有模组的 @MyEntry
index.find(MyEntry.class);

// 字段上的
index.find(MyEntry.class, ElementType.FIELD);

// 只看 testmod
index.find(MyEntry.class, "testmod");

// 当前声明了哪些注解
index.scannedAnnotationNames();

// 扫描了哪些模组
index.modIds();
```

### `AnnotationHit`

| 方法 | 说明 |
| --- | --- |
| `annotationClassName()` | 注解类名 |
| `ownerModId()` | 来源模组 id |
| `targetType()` | `TYPE` / `FIELD` / `METHOD` / `CONSTRUCTOR` |
| `className()` | 注解所在类名 |
| `memberName()` | 字段名、方法签名或构造器签名；TYPE 为 `null` |
| `rawValues()` | 原始值 Map |

取值辅助：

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

反射读取：

```java
MyEntry entry = hit.readAnnotation(MyEntry.class);
```

- 支持 TYPE、FIELD、METHOD、CONSTRUCTOR。
- 返回的注解实例包含默认值。
- 目标注解必须是 `RetentionPolicy.RUNTIME`。
- 目标元素没有该注解时返回 `null`。
- 只在调用时加载目标类，不会触发静态初始化。
- 可以读取同一元素上的其他注解，例如 `hit.readAnnotation(OtherAnnotation.class)`。

类加载：

```java
Class<?> clazz = hit.loadClass();           // initialize = false
Class<?> initialized = hit.loadClass(true); // 会触发静态初始化
```

## 原始值格式

加载器后端会把注解值统一成普通 Java 类型：

- 类值 → `String` 类名
- 枚举 → `String` 枚举名
- 数组 → `List`
- 基本类型 / String → 原样

API 不暴露 ASM `Type`。

## 扫描原理

### NeoForge

1. 遍历 `ModList`；
2. 读取每个 mod 的 `ModFileScanData.getAnnotations()`；
3. 过滤 `@ScanAnnotations` 声明的注解；
4. 转换成统一 `AnnotationHit`；
5. 构建索引。

### Fabric

Fabric 没有 `ModFileScanData`，所以：

1. 遍历 `FabricLoader.getAllMods()`；
2. 使用 `ModContainer.getRootPaths()` / `getOrigin().getPaths()` 获取 mod 根；
3. 遍历目录/jar 中的 `.class`；
4. 用 ASM 解析 TYPE、FIELD、METHOD、CONSTRUCTOR 注解；
5. 两遍扫描：先找声明，再找声明的注解使用点；
6. 缓存索引。

开发环境下，Fabric Loom 的源码 mod 根路径通常只有 `build/resources/main`；后端会额外识别同级的 `build/classes/java/main` / `build/classes/kotlin/main`，保证开发环境也能扫描到类。

## 加载顺序

- NeoForge/Fabric 的加载器入口会安装后端。
  - NeoForge：`@Mod` 构造函数。
  - Fabric：`fabric.mod.json` 的 `preLaunch` entrypoint。
- 查询方应声明 `scannerlib` 依赖，并使用 `ordering="AFTER"`。
- 索引是懒加载的；即使查询发生在后端安装之前，也会在安装后第一次查询时扫描，但推荐按上述顺序声明依赖。

## 限制

- **全局扫描**：声明会扫描所有模组，不是只扫描声明者自己的模组；需要隔离时用 `ownerModId` 过滤。
- **显式声明**：必须通过 `@ScanAnnotations` 声明，不会自动索引所有注解。
- **原始值不含默认值**：需要默认值用 `readAnnotation`。
- **RUNTIME 限制**：`readAnnotation` 只能读取 RUNTIME 注解；CLASS 保留只能用原始值。
- **多 mod 单 jar**：`ownerModId` 使用文件对应的第一个 mod id；推荐一个 jar 一个 mod。
- **Fabric 开发环境根路径**：依赖 Loom 的标准 `build/resources/main` + `build/classes/java/main` 布局；自定义输出目录可能需要自行补充扫描根。
- **Fabric 嵌套 Jar**：当前按 Fabric Loader 提供的 mod 根扫描；复杂 JiJ 结构需要单独验证。
- **Fabric ASM**：使用 Fabric Loader 自带的 ASM，不额外打包 ASM。
- **重复注解**：暂不特殊展开 `@Repeatable` 容器。
- **嵌套注解值**：原始 Map 保留；辅助方法不会递归解码。
- **无编译期生成**：运行时扫描，不生成注册代码。
- **无注册语义**：ScannerLib 不注册 Item/Block，也不生成资源。

## 构建

根工程：

```bash
gradlew.bat build
gradlew.bat test
gradlew.bat :api:build
gradlew.bat :neoforge:build
gradlew.bat :fabric:build
gradlew.bat :test-neoforge:build
```

本地发布（开发用）：

```bash
gradlew.bat :api:publishToMavenLocal
gradlew.bat :neoforge:publishToMavenLocal
gradlew.bat :fabric:publishToMavenLocal
```

Fabric 游戏内验证是一个独立 Gradle 工程：

```bash
cd test-fabric
gradlew.bat build
gradlew.bat runServer

# 额外验证 0.16.14 兼容性
gradlew.bat runServer -PtestFabricLoaderVersion=0.16.14
```

它使用 Fabric Loom 1.10.5、Gradle 8.13，默认编译/运行在 Fabric Loader 0.15.11 上。

## 发布

当前发布方式是本地 Git 提交 + GitHub Release jar，流程见 [docs/RELEASING.md](docs/RELEASING.md)。

## 验证状态

已在本机验证：

- 根工程 `gradlew.bat clean build` 通过，`verifyJar` 通过
- API 单元测试通过：
  - `ScanFilterTest`
  - `ScanRequestsTest`
  - `ScanEngineTest`
- Fabric 单元测试通过：
  - `ClassFileScannerTest`
  - `ModRootResolverTest`
- NeoForge `runServer`（21.1.222）启动成功：
  - 索引 1 种注解、2 个使用点
  - `raw=null` + `resolved=default`
  - `raw=explicit-value` + `resolved=explicit-value`
  - `excluded` 包中的注解没有被索引
- Fabric `runServer`（Loader 0.15.11 和 0.16.14）启动成功：
  - 索引 1 种注解、2 个使用点
  - 默认值和显式值均正确读取
  - `excluded` 包中的注解没有被索引

## 许可

MIT

作者：香子兰 (Vanilla)
